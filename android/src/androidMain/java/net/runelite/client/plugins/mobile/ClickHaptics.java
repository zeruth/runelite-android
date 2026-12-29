package net.runelite.client.plugins.mobile;

import android.app.Activity;
import android.view.HapticFeedbackConstants;
import java.lang.ref.WeakReference;
import net.runelite.api.MenuAction;

public final class ClickHaptics
{
	private static volatile WeakReference<Activity> host = new WeakReference<>(null);

	private ClickHaptics() {}

	public static void attach(Activity activity)
	{
		host = new WeakReference<>(activity);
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
}
