package net.runelite.mp.ui.bridge

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndColor
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import net.runelite.client.ui.ClientToolbar
import net.runelite.client.ui.NavigationButton

/**
 * Reads the list of side-toolbar buttons that plugins have registered via
 * {@link net.runelite.client.ui.ClientToolbar#addNavigation}. Each entry yields a
 * compose-friendly row containing the icon (converted from {@link java.awt.image.BufferedImage}
 * to an Android {@link Bitmap}), the tooltip, and a click handler that either runs
 * the button's onClick callback. Compose mounts plugin panels itself.
 *
 * Sorted by {@link NavigationButton#priority} — the same order ClientUI uses for the
 * native sidebar — so icons land in their familiar positions.
 */
internal data class NavEntry(
    val key: String,
    val tooltip: String,
    val icon: ImageBitmap?,
    val hasPanel: Boolean,
    val onClick: () -> Unit,
)
{
    val initial: String get() = tooltip.firstOrNull()?.uppercaseChar()?.toString() ?: "?"
}

internal object NavBarBridge
{
    const val PROFILES_PANEL_KEY = "runelite:profiles"

    private var profilesPanel: net.runelite.client.ui.PluginPanel? = null // EDT only

    fun panel(key: String): net.runelite.client.ui.PluginPanel?
    {
        return try {
            onEdt {
                if (key == PROFILES_PANEL_KEY) {
                    // Own the Swing tree; the hidden desktop tab must not relayout it.
                    profilesPanel ?: run {
                        val manager = RuneLiteAccess.instance(net.runelite.client.config.ConfigManager::class.java)
                        if (manager?.profile == null) return@run null
                        val panel = RuneLiteAccess.instance(Class.forName(
                            "net.runelite.client.plugins.config.ProfilePanel")) as? net.runelite.client.ui.PluginPanel
                        panel?.let { created ->
                            RuneLiteAccess.instance(net.runelite.client.eventbus.EventBus::class.java)?.register(created)
                            profilesPanel = created
                        }
                        panel
                    }
                } else buttons().firstOrNull { button -> identityKey(button) == key }?.panel
            }
        } catch (_: Throwable) { null }
    }

    /** Null when [read] threw: our EventQueue logs and swallows EDT exceptions instead of
     *  rethrowing them from invokeAndWait, so a failed read comes back as no result. */
    private fun <T : Any> onEdt(read: () -> T?): T? {
        if (javax.swing.SwingUtilities.isEventDispatchThread()) return read()
        var result: T? = null
        javax.swing.SwingUtilities.invokeAndWait { result = read() }
        return result
    }

    private fun buttons(): List<NavigationButton> =
        RuneLiteAccess.instance(ClientToolbar::class.java)?.navigationButtons.orEmpty()

    fun list(): List<NavEntry>
    {
        val entries = try
        {
            onEdt { buttons() } ?: return emptyList()
        }
        catch (t: Throwable) { return emptyList() }

        val out = ArrayList<NavEntry>(entries.size)
        for (btn in entries)
        {
            val tt = btn.tooltip ?: btn.javaClass.simpleName
            // RL's ConfigPlugin registers a "Configuration" nav whose panel is the
            // TopLevelConfigPanel — same data our Compose plugin list shows. Keeping
            // both would surface two icons that do the same thing.
            if (tt == "Configuration") continue
            val key = identityKey(btn)
            val bitmap = convertIcon(btn)
            val hasPanel = btn.panel != null
            out += NavEntry(
                key = key,
                tooltip = tt,
                icon = bitmap?.asImageBitmap(),
                hasPanel = hasPanel,
                onClick = { invoke(key) },
            )
        }
        return out
    }

    private fun invoke(key: String)
    {
        javax.swing.SwingUtilities.invokeLater {
            try {
                // A Compose row can outlive the NavigationButton that supplied it.
                buttons().firstOrNull { identityKey(it) == key && it.panel == null }?.onClick?.run()
            } catch (t: Throwable) {
                android.util.Log.w("NavBarBridge", "Toolbar action failed", t)
            }
        }
    }

    /**
     * Mirror plugin-initiated ClientToolbar.openPanel calls (Hiscore "Lookup", loot tracker
     * auto-show, ...) into the Compose sidebar. With HEADLESS_CHROME the Swing sidebar is
     * invisible, so without this those calls would silently no-op. Called once at boot.
     */
    fun installPanelOpenHook()
    {
        net.runelite.client.ui.ClientUI.externalPanelOpenListener =
            java.util.function.Consumer { btn ->
                val tt = btn.tooltip
                val key = if (tt == "Configuration") net.runelite.mp.ui.NAV_KEY_PLUGINS else identityKey(btn)
                android.os.Handler(android.os.Looper.getMainLooper()).post {
                    net.runelite.mp.ui.WindowImpl.showPanel(key)
                }
            }
    }

    private fun identityKey(btn: NavigationButton): String =
        if (btn.panel != null) "panel:${btn.id}" else "action:${btn.priority}:${btn.tooltip}"

    /** BufferedImage → Android Bitmap. Walks the AWT image as an int[] of ARGB pixels
     *  and copies straight into an ARGB_8888 bitmap. ~32 × 32 icons so the copy is
     *  free; doing this once per nav rebuild is fine. */
    private fun convertIcon(btn: NavigationButton): Bitmap?
    {
        val img = btn.icon ?: return null
        val w = img.width
        val h = img.height
        if (w <= 0 || h <= 0) return null
        val pixels = IntArray(w * h)
        try
        {
            img.getRGB(0, 0, w, h, pixels, 0, w)
        }
        catch (t: Throwable)
        {
            return null
        }
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        bmp.setPixels(pixels, 0, w, 0, 0, w, h)
        return bmp
    }
}
