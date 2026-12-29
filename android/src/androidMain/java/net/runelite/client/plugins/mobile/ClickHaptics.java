package net.runelite.client.plugins.mobile;

import android.app.Activity;
import android.content.Context;
import android.media.AudioAttributes;
import android.os.Build;
import android.os.SystemClock;
import android.os.VibrationAttributes;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;
import android.util.Log;
import android.view.HapticFeedbackConstants;
import java.lang.ref.WeakReference;
import java.util.concurrent.atomic.AtomicLong;
import net.runelite.api.MenuAction;

public final class ClickHaptics
{
	private static final String TAG = "ClickHaptics";
	private static final long NOTIFICATION_DEBOUNCE_MS = 500L;
	private static volatile WeakReference<Activity> host = new WeakReference<>(null);
	private static volatile Context appContext;
	private static final AtomicLong lastNotificationMs = new AtomicLong(0L);

	private ClickHaptics() {}

	public static void attach(Activity activity)
	{
		host = new WeakReference<>(activity);
		appContext = activity.getApplicationContext();
	}

	// RuneLite exposes the click sprites but not the active cross colour.
	static boolean enabled(MenuAction action, MobileConfig config)
	{
		switch (action)
		{
			case WALK:
				return config.yellowClicks();
			case ITEM_USE_ON_GAME_OBJECT:
			case WIDGET_TARGET_ON_GAME_OBJECT:
			case GAME_OBJECT_FIRST_OPTION:
			case GAME_OBJECT_SECOND_OPTION:
			case GAME_OBJECT_THIRD_OPTION:
			case GAME_OBJECT_FOURTH_OPTION:
			case GAME_OBJECT_FIFTH_OPTION:
			case EXAMINE_OBJECT:
			case ITEM_USE_ON_NPC:
			case WIDGET_TARGET_ON_NPC:
			case NPC_FIRST_OPTION:
			case NPC_SECOND_OPTION:
			case NPC_THIRD_OPTION:
			case NPC_FOURTH_OPTION:
			case NPC_FIFTH_OPTION:
			case EXAMINE_NPC:
			case ITEM_USE_ON_PLAYER:
			case WIDGET_TARGET_ON_PLAYER:
			case PLAYER_FIRST_OPTION:
			case PLAYER_SECOND_OPTION:
			case PLAYER_THIRD_OPTION:
			case PLAYER_FOURTH_OPTION:
			case PLAYER_FIFTH_OPTION:
			case PLAYER_SIXTH_OPTION:
			case PLAYER_SEVENTH_OPTION:
			case PLAYER_EIGHTH_OPTION:
			case ITEM_USE_ON_GROUND_ITEM:
			case WIDGET_TARGET_ON_GROUND_ITEM:
			case GROUND_ITEM_FIRST_OPTION:
			case GROUND_ITEM_SECOND_OPTION:
			case GROUND_ITEM_THIRD_OPTION:
			case GROUND_ITEM_FOURTH_OPTION:
			case GROUND_ITEM_FIFTH_OPTION:
			case EXAMINE_ITEM_GROUND:
			case WORLD_ENTITY_FIRST_OPTION:
			case WORLD_ENTITY_SECOND_OPTION:
			case WORLD_ENTITY_THIRD_OPTION:
			case WORLD_ENTITY_FOURTH_OPTION:
			case WORLD_ENTITY_FIFTH_OPTION:
			case EXAMINE_WORLD_ENTITY:
				return config.redClicks();
			default:
				return false;
		}
	}

	static void perform(MobileConfig.FeedbackStrength strength)
	{
		Activity activity = host.get();
		if (activity == null) return;
		activity.runOnUiThread(() ->
		{
			if (activity != host.get() || !activity.hasWindowFocus()) return;
			int effect;
			switch (strength)
			{
				case LIGHT:
					effect = HapticFeedbackConstants.CLOCK_TICK;
					break;
				case STRONG:
					effect = HapticFeedbackConstants.LONG_PRESS;
					break;
				default:
					effect = HapticFeedbackConstants.KEYBOARD_TAP;
			}
			activity.getWindow().getDecorView().performHapticFeedback(effect);
		});
	}

	@SuppressWarnings("deprecation")
	static void vibrateNotification(MobileConfig.FeedbackStrength strength)
	{
		Context ctx = appContext;
		if (ctx == null)
		{
			Activity activity = host.get();
			if (activity != null)
			{
				ctx = activity.getApplicationContext();
			}
		}
		if (ctx == null) return;

		long now = SystemClock.uptimeMillis();
		long prev = lastNotificationMs.get();
		if (now - prev < NOTIFICATION_DEBOUNCE_MS) return;
		if (!lastNotificationMs.compareAndSet(prev, now)) return;

		try
		{
			Vibrator vibrator;
			if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
			{
				VibratorManager manager = (VibratorManager) ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE);
				vibrator = manager != null ? manager.getDefaultVibrator() : null;
			}
			else
			{
				vibrator = (Vibrator) ctx.getSystemService(Context.VIBRATOR_SERVICE);
			}
			if (vibrator == null || !vibrator.hasVibrator()) return;

			long[] timings;
			int amplitude;
			switch (strength)
			{
				case LIGHT:
					timings = new long[]{0, 70, 60, 70};
					amplitude = 90;
					break;
				case STRONG:
					timings = new long[]{0, 200, 100, 200};
					amplitude = 255;
					break;
				default:
					timings = new long[]{0, 120, 80, 120};
					amplitude = 170;
					break;
			}

			int amp = vibrator.hasAmplitudeControl() ? amplitude : VibrationEffect.DEFAULT_AMPLITUDE;
			VibrationEffect effect = VibrationEffect.createWaveform(timings, new int[]{0, amp, 0, amp}, -1);

			if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
			{
				VibrationAttributes attrs = new VibrationAttributes.Builder()
					.setUsage(VibrationAttributes.USAGE_NOTIFICATION)
					.build();
				vibrator.vibrate(effect, attrs);
			}
			else
			{
				AudioAttributes attrs = new AudioAttributes.Builder()
					.setUsage(AudioAttributes.USAGE_NOTIFICATION)
					.setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
					.build();
				vibrator.vibrate(effect, attrs);
			}
		}
		catch (Throwable t)
		{
			Log.w(TAG, "Notification vibration failed", t);
		}
	}
}
