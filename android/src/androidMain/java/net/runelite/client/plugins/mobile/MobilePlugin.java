package net.runelite.client.plugins.mobile;

import net.runelite.awt.impl.HeadlessGraphicsConfiguration;
import net.runelite.mp.ui.WindowImpl;
import net.runelite.mp.ui.bridge.PinnedKeys;
import net.runelite.mp.ui.bridge.PluginBridge;
import net.runelite.mp.ui.bridge.ModifierState;
import net.runelite.mp.ui.bridge.SoftKeyboardController;
import net.runelite.mp.ui.bridge.SwingDesktop;
import com.google.inject.Injector;
import com.google.inject.Provides;
import javax.inject.Inject;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.config.Notification;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.config.MobileSettingsEntry;
import net.runelite.client.ui.ClientUI;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.events.NotificationFired;
import net.runelite.client.events.ScreenshotTaken;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Player;
import net.runelite.api.ScriptID;
import net.runelite.api.events.MenuOptionClicked;
import net.runelite.api.events.BeforeRender;
import net.runelite.api.events.FocusChanged;
import net.runelite.api.events.MenuShouldLeftClick;
import net.runelite.api.events.PostClientTick;
import net.runelite.api.events.PostMenuSort;
import net.runelite.api.events.ScriptPostFired;
import net.runelite.api.events.ScriptPreFired;
import net.runelite.client.game.chatbox.ChatboxPanelManager;
import net.runelite.client.game.chatbox.ChatboxTextInput;
import net.runelite.client.plugins.PluginManager;
import net.runelite.client.plugins.grounditems.GroundItemsPlugin;
import net.runelite.client.plugins.groundmarkers.GroundMarkerPlugin;
import net.runelite.client.plugins.npchighlight.NpcIndicatorsPlugin;
import net.runelite.client.callback.ClientThread;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.gameval.InterfaceID;

/**
 * Home for mobile-only client settings. Hidden so it has no on/off toggle; instead it adds
 * a pinned, config-only "Mobile" row to the plugin list (see {@link MobileSettingsEntry}).
 * The sidebar host reads {@link MobileConfig#SIDEBAR_SCALE} straight from the
 * ConfigManager each repaint, so the setting applies live.
 */
@PluginDescriptor(
	name = "Mobile",
	description = "Mobile client settings",
	hidden = true
)
public class MobilePlugin extends Plugin
{
	@Inject private Client client;
	@Inject private ClientThread clientThread;
	@Inject private ClientUI clientUI;
	@Inject private Injector injector;
	@Inject private ConfigManager configManager;
	@Inject private MobileConfig config;
	@Inject private PluginManager pluginManager;
	@Inject private ChatboxPanelManager chatboxPanelManager;
	@Inject private OverlayManager overlayManager;
	@Inject private MobileInventoryOverlay inventoryOverlay;

	private final MobileChatLayout chatLayout = new MobileChatLayout();
	private final MobileInterfaceLayout interfaceLayout = new MobileInterfaceLayout(
		task -> clientThread.invokeLater(task), () -> SoftKeyboardController.INSTANCE.toggle(), chatLayout::restore,
		this::isPluginOn, this::togglePlugin);
	private final MobileSimulation simulation = new MobileSimulation();
	/** Lays out the quest list. Its mobile version more than doubles the space between the quests. */
	private static final int SCRIPT_QUEST_LIST = 2633;
	/** What the game runs for a tap on a prompt, to open the phone's keyboard. */
	private static final int SCRIPT_SHOW_KEYBOARD = 2727;
	private boolean layoutHintShown;
	private boolean actionTextHidden;
	private boolean prompting;
	private boolean openedKeyboard;
	private volatile boolean active;

	@Override
	protected void startUp()
	{
		active = true;
		MobileSettingsEntry.register(injector, configManager, config);
		overlayManager.add(inventoryOverlay);
		MobileDisplaySettings.setPortrait(config.forceVertical());
		PinnedKeys.INSTANCE.update(config);
		WindowImpl.INSTANCE.setSidebarHideButtonEnabled(config.hideSidebarButton());
	}

	@Override
	protected void shutDown()
	{
		active = false;
		ModifierState.INSTANCE.reset();
		WindowImpl.INSTANCE.setSidebarHideButtonEnabled(false);
		clientThread.invokeLater(() ->
		{
			if (!active)
			{
				chatLayout.restore();
				interfaceLayout.restore(client);
				simulation.update(client, false);
				hideActionText(false);
				updateKeyboard(false);
				SoftKeyboardController.INSTANCE.setGameHasButton(false);
				overlayManager.setChatAnchor(null);
				inventoryOverlay.setMobileLayout(false);
			}
		});
		overlayManager.remove(inventoryOverlay);
		MobileInventoryOverlay.clear();
		MobileDisplaySettings.setPortrait(false);
	}

	@Subscribe(priority = -1000)
	public void onMenuOptionClicked(MenuOptionClicked event)
	{
		if (active && !event.isConsumed() && ClickHaptics.enabled(event.getMenuAction(), config))
		{
			ClickHaptics.perform(config.feedbackStrength());
		}
	}

	@Subscribe
	public void onNotificationFired(NotificationFired event)
	{
		if (!active)
		{
			return;
		}
		if (config.vibrateOnNotification())
		{
			ClickHaptics.vibrateNotification(config.feedbackStrength());
		}
		// Upstream Notifier treats Android as Linux (trying `notify-send`) and skips TrayIcon
		// creation under HEADLESS_CHROME, so forward tray notifications directly to SwingDesktop
		// while respecting RuneLite's tray + sendWhenFocused + focus checks.
		Notification notification = event.getNotification();
		if (notification != null && notification.isTray()
			&& (notification.isSendWhenFocused() || !clientUI.isFocused()))
		{
			SwingDesktop.postNotification(buildNotificationTitle(), event.getMessage(), event.getType());
		}
	}

	private String buildNotificationTitle()
	{
		Player player = client.getLocalPlayer();
		String name = player != null ? player.getName() : null;
		return (name != null && !name.isEmpty()) ? ("RuneLite - " + name) : "RuneLite";
	}

	@Subscribe
	public void onScreenshotTaken(ScreenshotTaken event)
	{
		if (active && config.saveScreenshotsToGallery())
		{
			ScreenshotGallery.export(event.getPath());
		}
	}

	@Subscribe
	public void onPostClientTick(PostClientTick event)
	{
		ModifierState.INSTANCE.afterClientTick(client);
	}

	@Subscribe
	public void onFocusChanged(FocusChanged event)
	{
		ModifierState.INSTANCE.onCanvasFocusChanged(event.isFocused());
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		if (MobileConfig.GROUP.equals(event.getGroup()))
		{
			MobileDisplaySettings.setPortrait(config.forceVertical());
			PinnedKeys.INSTANCE.update(config);
			WindowImpl.INSTANCE.setSidebarHideButtonEnabled(config.hideSidebarButton());
		}
	}

	// Update native widget positions before MobileInputPlugin publishes touch bounds.
	@Subscribe(priority = 1)
	public void onBeforeRender(BeforeRender event)
	{
		updateInterfaceLayout();
		updateChatLayout();
		inventoryOverlay.validateVisibility();
	}

	/** The plugin that does what a hotkey of the mobile app does. */
	private Plugin hotkeyPlugin(int hotkey)
	{
		Class<? extends Plugin> type = hotkey == MobileHotkeys.MARK_TILES ? GroundMarkerPlugin.class
			: hotkey == MobileHotkeys.GROUND_ITEMS ? GroundItemsPlugin.class : NpcIndicatorsPlugin.class;
		for (Plugin plugin : pluginManager.getPlugins())
		{
			if (plugin.getClass() == type)
			{
				return plugin;
			}
		}
		return null;
	}

	private boolean isPluginOn(int hotkey)
	{
		Plugin plugin = hotkeyPlugin(hotkey);
		return plugin != null && pluginManager.isPluginActive(plugin);
	}

	private void togglePlugin(int hotkey)
	{
		Plugin plugin = hotkeyPlugin(hotkey);
		if (plugin != null)
		{
			PluginBridge.INSTANCE.setEnabled(plugin, !pluginManager.isPluginActive(plugin));
		}
	}

	@Subscribe
	public void onScriptPreFired(ScriptPreFired event)
	{
		if (active && event.getScriptId() == SCRIPT_QUEST_LIST)
		{
			simulation.pause(client);
		}
		else if (active && prompting && event.getScriptId() == SCRIPT_SHOW_KEYBOARD)
		{
			SoftKeyboardController.INSTANCE.show();
		}
	}

	@Subscribe
	public void onScriptPostFired(ScriptPostFired event)
	{
		if (event.getScriptId() == SCRIPT_QUEST_LIST)
		{
			simulation.resume(client);
		}
		if (event.getScriptId() == ScriptID.BUILD_CHATBOX
			|| event.getScriptId() == ScriptID.SPLITPM_CHANGED
			|| event.getScriptId() == ScriptID.TOPLEVEL_REDRAW)
		{
			updateChatLayout();
		}
	}

	private void updateInterfaceLayout()
	{
		if (!active)
		{
			return;
		}
		boolean enabled = config.mobileLayout();
		interfaceLayout.setNotch(MobileDisplaySettings.notch(
			HeadlessGraphicsConfiguration.getInsets().left, client.getRealDimensions().width));
		boolean shown = interfaceLayout.update(client, enabled, config.mobileChatOnTop());
		inventoryOverlay.setMobileLayout(shown);
		simulation.update(client, shown);
		overlayManager.setChatAnchor(shown ? interfaceLayout.overlayAnchor() : null);
		hideActionText(shown);
		updateKeyboard(shown);
		// Logging in needs no keyboard. In the game's other layouts there is no button but the sidebar's.
		SoftKeyboardController.INSTANCE.setGameHasButton(
			enabled && (shown || client.getGameState() != GameState.LOGGED_IN));

		if (!enabled)
		{
			layoutHintShown = false;
		}
		else if (!layoutHintShown && client.getGameState() == GameState.LOGGED_IN)
		{
			int root = client.getTopLevelInterfaceId();
			if (root == InterfaceID.TOPLEVEL || root == InterfaceID.TOPLEVEL_OSRS_STRETCH)
			{
				layoutHintShown = true;
				client.addChatMessage(ChatMessageType.GAMEMESSAGE, "",
					"The mobile interface needs the 'Resizable - Modern' layout. You can choose it in the game's display settings.", null);
			}
		}
	}

	/** A prompt for text covers the mobile interface's keyboard button, so it opens the keyboard itself. */
	private void updateKeyboard(boolean shown)
	{
		boolean prompt = shown && (MobileInterfaceLayout.prompting(client)
			|| chatboxPanelManager.getCurrentInput() instanceof ChatboxTextInput);
		if (prompt == prompting)
		{
			return;
		}
		prompting = prompt;
		if (prompt)
		{
			openedKeyboard = !SoftKeyboardController.INSTANCE.isKeyboardVisible().getValue();
			SoftKeyboardController.INSTANCE.show();
		}
		else if (openedKeyboard)
		{
			openedKeyboard = false;
			SoftKeyboardController.INSTANCE.hide();
		}
	}

	/** The text in the top left corner naming what a tap does, which would cover the left buttons. */
	private void hideActionText(boolean hide)
	{
		if (hide && client.isMouseoverTextEnabled())
		{
			client.setMouseoverTextEnabled(false);
			actionTextHidden = true;
		}
		else if (!hide && actionTextHidden)
		{
			client.setMouseoverTextEnabled(true);
			actionTextHidden = false;
		}
	}

	// After Menu Entry Swapper, so its choice for an item does not replace Drop.
	@Subscribe(priority = -1)
	public void onPostMenuSort(PostMenuSort event)
	{
		if (active)
		{
			interfaceLayout.hotkeys().sortMenu(client);
		}
	}

	@Subscribe
	public void onMenuShouldLeftClick(MenuShouldLeftClick event)
	{
		if (active && interfaceLayout.hotkeys().tapOpensMenu(client))
		{
			event.setForceRightClick(true);
		}
	}

	private void updateChatLayout()
	{
		if (active)
		{
			chatLayout.update(client, config.invertChat() && !interfaceLayout.ownsChat(), config.chatScale());
		}
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		MobileInventoryOverlay.clear();
		updateChatLayout();
	}

	@Provides
	MobileConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(MobileConfig.class);
	}
}
