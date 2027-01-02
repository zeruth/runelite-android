package net.runelite.client.plugins.mobile;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;

@ConfigGroup(MobileConfig.GROUP)
public interface MobileConfig extends Config
{
	String GROUP = "mobile";
	String SIDEBAR_SCALE = "sidebarScale";

	@ConfigItem(keyName = "forceVertical", name = "Force vertical",
		description = "Keep the app in portrait orientation. Disable to return to landscape.", position = 2)
	default boolean forceVertical() { return false; }

	@ConfigItem(
		keyName = "invertChat",
		name = "Invert chat",
		description = "Open chat downwards with chat buttons above it and split private messages below.",
		position = 3
	)
	default boolean invertChat()
	{
		return false;
	}

	@ConfigItem(
		keyName = "saveScreenshotsToGallery",
		name = "Save screenshots to Gallery",
		description = "Also copy RuneLite screenshots to your device's Pictures/RuneLite album so they appear in Photos/Gallery.",
		position = 4
	)
	default boolean saveScreenshotsToGallery()
	{
		return true;
	}

	@ConfigItem(
		keyName = "hideSidebarButton",
		name = "Hide sidebar button",
		description = "Show a caret button at the top of the sidebar to hide it completely. Switch away from the app and back to bring it back.",
		position = 5
	)
	default boolean hideSidebarButton()
	{
		return false;
	}

	@ConfigSection(name = "Mobile interface", description = "Official mobile app style layout", position = 1)
	String mobileInterface = "mobileInterface";

	@ConfigItem(keyName = "mobileLayout", name = "Mobile interface", section = mobileInterface, position = 0,
		description = "Arrange the game interface like the official mobile app. Needs the game's"
			+ " 'Resizable - Modern' layout. Turn off to return to the desktop interface.")
	default boolean mobileLayout() { return false; }

	@ConfigItem(keyName = "mobileChatOnTop", name = "Chat at the top", section = mobileInterface, position = 1,
		description = "With the mobile interface on, put the chat in the top left corner. Overlays docked there may cover it;"
			+ " drag them elsewhere or turn this off.")
	default boolean mobileChatOnTop() { return true; }

	@ConfigItem(keyName = "mobileSimulate", name = "Mobile behaviour (test)", section = mobileInterface, position = 2,
		description = "With the mobile interface on, ask the game's own interfaces to use their mobile versions."
			+ " Experimental: some may misbehave. Screens already open change when opened again.",
		warning = "This turns on the game's own 'simulate mobile' setting on this device only. It affects many of the"
			+ " game's interfaces, including some that send your input to the server. Account risk"
			+ " can't be ruled out.")
	default boolean mobileSimulate() { return false; }

	@ConfigItem(keyName = "inventoryScale", name = "Inventory scale", description = "Saved pinch size", hidden = true)
	default int inventoryScale() { return 100; }

	@ConfigItem(keyName = "chatScale", name = "Chat scale", description = "Saved pinch size", hidden = true)
	default int chatScale() { return 100; }

	@ConfigItem(keyName = "minimapScale", name = "Minimap scale", description = "Saved pinch size", hidden = true)
	default int minimapScale() { return 100; }

	@ConfigItem(keyName = "staticTabsScale", name = "Static tabs scale", description = "Saved pinch size", hidden = true)
	default int staticTabsScale() { return 100; }

	@ConfigItem(keyName = "movableTabsScale", name = "Movable tabs scale", description = "Saved pinch size", hidden = true)
	default int movableTabsScale() { return 100; }


	@ConfigSection(name = "Haptic feedback", description = "Vibrate on game actions", position = 2)
	String haptics = "haptics";

	@ConfigItem(keyName = "redClicks", name = "Red clicks", section = haptics, position = 0,
		description = "Vibrate when interacting with NPCs, players, objects or ground items.")
	default boolean redClicks() { return false; }

	@ConfigItem(keyName = "yellowClicks", name = "Yellow clicks", section = haptics, position = 1,
		description = "Vibrate when selecting Walk here.")
	default boolean yellowClicks() { return false; }

	enum FeedbackStrength
	{
		LIGHT("Light"), MEDIUM("Medium"), STRONG("Strong");

		private final String label;
		FeedbackStrength(String label) { this.label = label; }
		@Override public String toString() { return label; }
	}

	@ConfigItem(keyName = "feedbackStrength", name = "Feedback strength", section = haptics, position = 2,
		description = "Choose a system haptic effect. Strength varies by device.")
	default FeedbackStrength feedbackStrength() { return FeedbackStrength.MEDIUM; }

	@ConfigItem(keyName = "vibrateOnNotification", name = "Vibrate on notifications", section = haptics, position = 3,
		description = "Vibrate when RuneLite fires a notification (e.g. idle, tree fell, low HP/prayer).")
	default boolean vibrateOnNotification() { return false; }

	@ConfigSection(name = "Pinned keys", description = "Keys shown on the mobile toolbar", position = 3)
	String pinnedKeys = "pinnedKeys";

	@ConfigItem(keyName = "pinKeysAtBottom", name = "Pin keys at bottom",
		description = "Place pinned keys below the plugin icons instead of above them.", section = pinnedKeys, position = 0)
	default boolean pinKeysAtBottom() { return false; }

	@ConfigItem(keyName = "pinControl", name = "Pin Control",
		description = "Show Control on the toolbar.", section = pinnedKeys, position = 1)
	default boolean pinControl() { return false; }

	@ConfigItem(keyName = "pinShift", name = "Pin Shift",
		description = "Show Shift on the toolbar.", section = pinnedKeys, position = 2)
	default boolean pinShift() { return true; }

	@ConfigItem(keyName = "pinAlt", name = "Pin Alt",
		description = "Show Alt on the toolbar.", section = pinnedKeys, position = 3)
	default boolean pinAlt() { return true; }

	@ConfigItem(keyName = "pinSpace", name = "Pin Space",
		description = "Show Space on the toolbar.", section = pinnedKeys, position = 4)
	default boolean pinSpace() { return false; }

	@ConfigItem(keyName = "pin0", name = "Pin 0",
		description = "Show 0 on the toolbar.", section = pinnedKeys, position = 5)
	default boolean pin0() { return false; }

	@ConfigItem(keyName = "pin1", name = "Pin 1",
		description = "Show 1 on the toolbar.", section = pinnedKeys, position = 6)
	default boolean pin1() { return false; }

	@ConfigItem(keyName = "pin2", name = "Pin 2",
		description = "Show 2 on the toolbar.", section = pinnedKeys, position = 7)
	default boolean pin2() { return false; }

	@ConfigItem(keyName = "pin3", name = "Pin 3",
		description = "Show 3 on the toolbar.", section = pinnedKeys, position = 8)
	default boolean pin3() { return false; }

	@ConfigItem(keyName = "pin4", name = "Pin 4",
		description = "Show 4 on the toolbar.", section = pinnedKeys, position = 9)
	default boolean pin4() { return false; }

	@ConfigItem(keyName = "pin5", name = "Pin 5",
		description = "Show 5 on the toolbar.", section = pinnedKeys, position = 10)
	default boolean pin5() { return false; }

	@ConfigItem(keyName = "pin6", name = "Pin 6",
		description = "Show 6 on the toolbar.", section = pinnedKeys, position = 11)
	default boolean pin6() { return false; }

	@ConfigItem(keyName = "pin7", name = "Pin 7",
		description = "Show 7 on the toolbar.", section = pinnedKeys, position = 12)
	default boolean pin7() { return false; }

	@ConfigItem(keyName = "pin8", name = "Pin 8",
		description = "Show 8 on the toolbar.", section = pinnedKeys, position = 13)
	default boolean pin8() { return false; }

	@ConfigItem(keyName = "pin9", name = "Pin 9",
		description = "Show 9 on the toolbar.", section = pinnedKeys, position = 14)
	default boolean pin9() { return false; }

	@ConfigItem(keyName = "pinUp", name = "Pin Up arrow",
		description = "Show the Up arrow on the toolbar.", section = pinnedKeys, position = 15)
	default boolean pinUp() { return false; }

	@ConfigItem(keyName = "pinDown", name = "Pin Down arrow",
		description = "Show the Down arrow on the toolbar.", section = pinnedKeys, position = 16)
	default boolean pinDown() { return false; }

	@ConfigItem(keyName = "pinLeft", name = "Pin Left arrow",
		description = "Show the Left arrow on the toolbar.", section = pinnedKeys, position = 17)
	default boolean pinLeft() { return false; }

	@ConfigItem(keyName = "pinRight", name = "Pin Right arrow",
		description = "Show the Right arrow on the toolbar.", section = pinnedKeys, position = 18)
	default boolean pinRight() { return false; }

	@ConfigItem(keyName = "pinEnter", name = "Pin Enter",
		description = "Show Enter on the toolbar.", section = pinnedKeys, position = 19)
	default boolean pinEnter() { return false; }

	@ConfigItem(keyName = "pinEscape", name = "Pin Escape",
		description = "Show Escape on the toolbar.", section = pinnedKeys, position = 20)
	default boolean pinEscape() { return false; }

	// No Lombok here: SwingPanelHost (Kotlin) reads getScale(), and Kotlin compiles
	// against these sources before Lombok has generated anything.
	enum SidebarScale
	{
		P100("100%", 1f),
		P90("90%", 0.9f),
		P80("80%", 0.8f),
		P70("70%", 0.7f),
		P60("60%", 0.6f);

		private final String label;
		private final float scale;

		SidebarScale(String label, float scale)
		{
			this.label = label;
			this.scale = scale;
		}

		public float getScale()
		{
			return scale;
		}

		@Override
		public String toString()
		{
			return label;
		}
	}

	@ConfigItem(
		keyName = SIDEBAR_SCALE,
		name = "Sidebar scale",
		description = "Size of sidebar panels. Lower values draw panels smaller so more fits on screen.",
		position = 1
	)
	default SidebarScale sidebarScale()
	{
		return SidebarScale.P100;
	}
}
