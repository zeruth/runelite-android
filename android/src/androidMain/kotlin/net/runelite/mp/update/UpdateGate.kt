package net.runelite.mp.update

import android.content.Context
import android.content.pm.PackageManager
import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicBoolean

internal sealed interface UpdateState
{
    data object None : UpdateState
    data class Available(val release: UpdateChecker.Release) : UpdateState
    data class Downloading(val release: UpdateChecker.Release, val progress: Float) : UpdateState
    /** Handed to the installer; kept so the user can reopen it if they backed out. */
    data class Ready(val release: UpdateChecker.Release, val apk: java.io.File) : UpdateState
    data class Failed(val release: UpdateChecker.Release, val message: String) : UpdateState
}

/**
 * Runs the update check ahead of the client boot. When a newer release exists, startup
 * halts: it is downloaded and handed to the installer straight away, with the splash
 * showing progress and a Cancel button so the user can skip the update and boot the
 * current build (for example, to back up plugin data first). A cancelled or failed
 * download/install falls through to booting the current build.
 */
internal object UpdateGate
{
    private const val TAG = "UpdateGate"
    private const val CHECK_TIMEOUT_MS = 4_000L
    // Watch wifi is slow to wake; give the check longer since an update there is unattended.
    private const val WATCH_CHECK_TIMEOUT_MS = 10_000L
    // On fast Wi-Fi an APK can finish downloading in ~1-2s; give phone users a brief window
    // to tap Cancel before silent PackageInstaller replacement commits.
    private const val MIN_CANCEL_WINDOW_MS = 3_500L

    var state: UpdateState by mutableStateOf(UpdateState.None)
    var bootStarted: Boolean by mutableStateOf(false)
        private set
    /** Updates install without the card; the splash shows their progress instead. */
    var autoUpdate: Boolean by mutableStateOf(false)
        private set

    /** Boot held back while an auto-update is running or with the installer; run on cancel/failure. */
    private var deferredBoot: (() -> Unit)? = null
    private val cancelled = AtomicBoolean(false)
    private var updateJob: Job? = null
    private var activeSessionId: Int? = null
    private var activeContext: Context? = null

    fun isWatch(context: Context): Boolean =
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_WATCH)

    suspend fun checkThenBoot(context: Context, scope: CoroutineScope, boot: () -> Unit)
    {
        if (bootStarted) return
        autoUpdate = true
        // Blocking IO can't be cancelled, so time out the await rather than the request.
        val check = scope.async(Dispatchers.IO) { UpdateChecker.newerRelease() }
        val release = withTimeoutOrNull(if (isWatch(context)) WATCH_CHECK_TIMEOUT_MS else CHECK_TIMEOUT_MS) { check.await() }
        if (release != null && autoInstall(context, scope, release, boot)) return
        startBoot(boot)
    }

    /** True once the install is committed; the boot then waits on [onInstallFailed] or [cancelUpdate]. */
    private suspend fun autoInstall(context: Context, scope: CoroutineScope, release: UpdateChecker.Release, boot: () -> Unit): Boolean
    {
        cancelled.set(false)
        activeSessionId = null
        activeContext = context.applicationContext
        deferredBoot = boot
        state = UpdateState.Downloading(release, 0f)
        val startedAt = SystemClock.elapsedRealtime()
        val watch = isWatch(context)
        return try
        {
            val apk = supervisorScope {
                val downloadTask = async(Dispatchers.IO) {
                    UpdateChecker.download(context, release, shouldCancel = { cancelled.get() }) { p ->
                        if (!cancelled.get()) scope.launch {
                            if (!cancelled.get() && !bootStarted && state is UpdateState.Downloading)
                            {
                                state = UpdateState.Downloading(release, p)
                            }
                        }
                    }
                }
                updateJob = downloadTask
                try { downloadTask.await() } finally { updateJob = null }
            }

            if (cancelled.get())
            {
                apk.delete()
                return false
            }

            state = UpdateState.Ready(release, apk)

            if (!watch)
            {
                val remaining = MIN_CANCEL_WINDOW_MS - (SystemClock.elapsedRealtime() - startedAt)
                if (remaining > 0L)
                {
                    val endAt = SystemClock.elapsedRealtime() + remaining
                    while (!cancelled.get() && SystemClock.elapsedRealtime() < endAt)
                    {
                        delay(100L)
                    }
                }
                if (cancelled.get())
                {
                    apk.delete()
                    return false
                }
            }

            val sessionId = withContext(Dispatchers.IO) { UpdateChecker.installSession(context, apk) }
            activeSessionId = sessionId
            if (cancelled.get())
            {
                abandonSessionQuietly(context, sessionId)
                activeSessionId = null
                return false
            }
            true
        }
        catch (e: CancellationException)
        {
            updateJob = null
            if (!cancelled.get()) throw e
            Log.i(TAG, "auto-update cancelled by user, booting current build")
            false
        }
        catch (t: Throwable)
        {
            updateJob = null
            if (cancelled.get())
            {
                Log.i(TAG, "auto-update cancelled by user, booting current build")
                return false
            }
            Log.w(TAG, "auto-update failed, booting current build", t)
            deferredBoot = null
            state = UpdateState.Failed(release, t.message ?: t.javaClass.simpleName)
            false
        }
    }

    /** User tapped Cancel during the splash auto-update; abort and boot the current build now. */
    fun cancelUpdate()
    {
        if (!cancelled.compareAndSet(false, true)) return
        Log.i(TAG, "cancelling auto-update at user request")
        UpdateChecker.abortActiveDownload()
        updateJob?.cancel()
        updateJob = null
        val sessionId = activeSessionId
        activeSessionId = null
        val ctx = activeContext
        if (sessionId != null && ctx != null)
        {
            abandonSessionQuietly(ctx, sessionId)
        }
        state = UpdateState.None
        deferredBoot?.let { boot ->
            deferredBoot = null
            startBoot(boot)
        }
    }

    /** The installer rejected or the user cancelled the auto-update; carry on with this build. */
    fun onInstallFailed(message: String)
    {
        activeSessionId = null
        if (cancelled.get()) return
        val release = (state as? UpdateState.Ready)?.release
        if (release != null) state = UpdateState.Failed(release, message)
        deferredBoot?.let { boot ->
            deferredBoot = null
            startBoot(boot)
        }
    }

    private fun abandonSessionQuietly(context: Context, sessionId: Int)
    {
        try { context.packageManager.packageInstaller.abandonSession(sessionId) } catch (_: Throwable) {}
    }

    private fun startBoot(boot: () -> Unit)
    {
        if (bootStarted) return
        bootStarted = true
        boot()
    }

    /** Boot reached login: an update the user didn't act on goes away; one they started stays. */
    fun onBootComplete()
    {
        if (state is UpdateState.Available || state is UpdateState.Failed) state = UpdateState.None
    }
}
