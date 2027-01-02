package net.runelite.client.plugins.mobile;

import java.awt.Rectangle;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executor;
import java.util.function.IntConsumer;
import java.util.function.IntPredicate;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.SpritePixels;
import net.runelite.api.WidgetNode;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.VarClientID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.JavaScriptCallback;
import net.runelite.api.vars.InputType;
import net.runelite.api.widgets.Widget;
import net.runelite.api.widgets.WidgetPositionMode;
import net.runelite.api.widgets.WidgetSizeMode;
import net.runelite.api.widgets.WidgetType;

/**
 * Arranges the Resizable - Modern interface (164) like the official mobile one (601), using 601's sizes
 * and sprites from the game cache. The widgets stay the desktop ones, so plugins keep finding them and
 * clicks are the same clicks; only position, size and sprite change, and {@link #restore} puts them back.
 */
final class MobileInterfaceLayout
{
	static final int GROUP_WIDTH = 85;
	static final int GROUP_COLLAPSED_WIDTH = 58;
	static final int GROUP_HEIGHT = 280;
	private static final int PANEL_WIDTH = 204;
	private static final int PANEL_HEIGHT = 275;
	private static final int CHAT_WIDTH = 519;
	private static final int CHAT_HEIGHT = 165;
	private static final int MAP_WIDTH = 211;
	/** At this height and above, 601 centres the tabs instead of keeping them at the bottom. */
	static final int TALL_HEIGHT = 503;

	private static final int BORDER = 3;
	private static final int CELL = 40;
	private static final int CELL_PITCH = 39;
	private static final int ICON_WIDTH = 33;
	private static final int ICON_HEIGHT = 36;
	private static final int ROWS = 7;
	private static final int OUTER_X = GROUP_WIDTH - BORDER - CELL;

	private static final int SPRITE_STONE = 5767;
	private static final int SPRITE_STONE_SELECTED = 5769;
	private static final int SPRITE_SHOW_LESS = 4795;
	private static final int SPRITE_SHOW_MORE = 4796;
	private static final int SPRITE_MAP_FRAME = 5832;
	/** Frame pieces: top left, top, top right, left, fill, right, bottom left, bottom, bottom right. */
	private static final int[] SPRITE_FRAME = {5814, 5815, 5816, 5817, 5818, 5819, 5820, 5821, 5822};

	/** Ids for the composed tab backgrounds. Negative, so they never collide with a cache sprite. */
	static final int SPRITE_GROUP = -60100;
	static final int SPRITE_GROUP_COLLAPSED = -60101;
	static final int SPRITE_PANEL_RED = -60102;
	private static final int SPRITE_PANEL = 897;
	private static final int INVENTORY_TAB = 3;

	/** Layers the game puts its own displays and windows in, which would be under the chat and left buttons. */
	private static final int[] GAME_LAYERS = {
		InterfaceID.ToplevelPreEoc.HPBAR_HUD,
		InterfaceID.ToplevelPreEoc.HELPER,
		InterfaceID.ToplevelPreEoc.STAT_BOOSTS_HUD,
		InterfaceID.ToplevelPreEoc.BUFF_BAR,
		InterfaceID.ToplevelPreEoc.HUD_CONTAINER_FRONT,
		InterfaceID.ToplevelPreEoc.NOTIFICATIONS,
	};
	/** What the layers above keep free at the right, and the width of a window such as the bank. */
	private static final int HUD_RIGHT = 215;
	private static final int WINDOW_WIDTH = 512;
	private static final int WINDOW_HEIGHT = 334;
	/** The XP tracker and the space at its right. */
	private static final int XP_WIDTH = 117;

	/** {background, text} of the orbs by the minimap. */
	private static final int[][] ORBS = {
		{InterfaceID.Orbs.HEALTH_BACKING, InterfaceID.Orbs.HEALTH_TEXT},
		{InterfaceID.Orbs.PRAYER_BACKING, InterfaceID.Orbs.PRAYER_TEXT},
		{InterfaceID.Orbs.RUNENERGY_BACKING, InterfaceID.Orbs.RUNENERGY_TEXT},
		{InterfaceID.Orbs.SPECENERGY_BACKING, InterfaceID.Orbs.SPECENERGY_TEXT},
	};
	/** {bar, space beside it} of the special attack bars in the combat tab. */
	private static final int[][] SPECIAL_BARS = {
		{InterfaceID.CombatInterface.SP_EMPTY, 4},
		{InterfaceID.CombatInterface.SP_BORDER, 4},
		{InterfaceID.CombatInterface.SP_EMPTY_MAINHAND, 25},
		{InterfaceID.CombatInterface.SP_BORDER_MAINHAND, 25},
		{InterfaceID.CombatInterface.SP_EMPTY_OFFHAND, 25},
		{InterfaceID.CombatInterface.SP_BORDER_OFFHAND, 25},
	};
	private static final int SCRIPT_SPECIAL_BARS = 187;
	/** The input mode of a message that only waits for a tap. */
	private static final int MODE_MESSAGE = 1;

	private static final int SPRITE_ORB = 1071;
	private static final int SPRITE_ORB_HOVERED = 1072;
	private static final int SPRITE_MOBILE_ORB = 5791;
	private static final int SPRITE_MOBILE_ORB_HOVERED = 5792;

	// {stone, icon} by row. The column next to the panel, then the one at the screen edge; 601's order.
	private static final int[][] INNER = {
		{InterfaceID.ToplevelPreEoc.STONE3, InterfaceID.ToplevelPreEoc.ICON3},
		{InterfaceID.ToplevelPreEoc.STONE4, InterfaceID.ToplevelPreEoc.ICON4},
		{InterfaceID.ToplevelPreEoc.STONE5, InterfaceID.ToplevelPreEoc.ICON5},
		{InterfaceID.ToplevelPreEoc.STONE6, InterfaceID.ToplevelPreEoc.ICON6},
		{InterfaceID.ToplevelPreEoc.STONE0, InterfaceID.ToplevelPreEoc.ICON0},
		{InterfaceID.ToplevelPreEoc.STONE2, InterfaceID.ToplevelPreEoc.ICON2},
	};
	private static final int[][] OUTER = {
		{InterfaceID.ToplevelPreEoc.STONE1, InterfaceID.ToplevelPreEoc.ICON1},
		{InterfaceID.ToplevelPreEoc.STONE12, InterfaceID.ToplevelPreEoc.ICON12},
		{InterfaceID.ToplevelPreEoc.STONE13, InterfaceID.ToplevelPreEoc.ICON13},
		{InterfaceID.ToplevelPreEoc.STONE7, InterfaceID.ToplevelPreEoc.ICON7},
		{InterfaceID.ToplevelPreEoc.STONE9, InterfaceID.ToplevelPreEoc.ICON9},
		{InterfaceID.ToplevelPreEoc.STONE8, InterfaceID.ToplevelPreEoc.ICON8},
		{InterfaceID.ToplevelPreEoc.STONE11, InterfaceID.ToplevelPreEoc.ICON11},
	};
	// The column at the top left: Logout, Toggle Chatbox, Start chatting.
	private static final int COLUMN_WIDTH = 58;
	private static final int COLUMN_Y = 4;
	private static final int SPRITE_BUTTON = 5773;
	private static final int SPRITE_BUTTON_ON = 5774;
	private static final int SPRITE_BUTTON_SELECTED = 5775;
	private static final int SPRITE_LOGOUT = 3560;
	private static final int SPRITE_CHAT = 664;
	private static final int SPRITE_KEYBOARD = 4794;
	private static final int LOGOUT_TAB = 10;
	/** Opens a side panel, or closes it with -1. */
	static final int SCRIPT_OPEN_TAB = 915;
	/** What a chat tab runs when tapped (option, tab); tapping the open one closes the chat. */
	private static final int SCRIPT_CHAT_TAB = 175;
	private static final int CHAT_CLOSED = 1337;
	private static final int SCRIPT_CHAT_VISIBILITY = 923;
	private static final int SCRIPT_CHAT_TAB_SPRITES = 178;

	// The mobile chat: channel tabs on top, and room at the left for the column.
	private static final int CHAT_TABS_HEIGHT = 30;
	private static final int CHAT_AREA_HEIGHT = 115;
	private static final int CHAT_TAB_WIDTH = 58;
	private static final int CHAT_TAB_PITCH = 65;
	private static final int[][] CHAT_TABS = {
		{InterfaceID.Chatbox.CHAT_ALL, InterfaceID.Chatbox.CHAT_ALL_GRAPHIC},
		{InterfaceID.Chatbox.CHAT_GAME, InterfaceID.Chatbox.CHAT_GAME_GRAPHIC},
		{InterfaceID.Chatbox.CHAT_PUBLIC, InterfaceID.Chatbox.CHAT_PUBLIC_GRAPHIC},
		{InterfaceID.Chatbox.CHAT_PRIVATE, InterfaceID.Chatbox.CHAT_PRIVATE_GRAPHIC},
		{InterfaceID.Chatbox.CHAT_FRIENDSCHAT, InterfaceID.Chatbox.CHAT_FRIENDSCHAT_GRAPHIC},
		{InterfaceID.Chatbox.CHAT_CLAN, InterfaceID.Chatbox.CHAT_CLAN_GRAPHIC},
		{InterfaceID.Chatbox.CHAT_TRADE, InterfaceID.Chatbox.CHAT_TRADE_GRAPHIC},
	};

	/** The seven-tab strips drawn behind the desktop stones. */
	private static final int STATIC_STRIP = InterfaceID.ToplevelPreEoc.SIDE_STATIC_BACKGROUND;
	private static final int MOVABLE_STRIP = InterfaceID.ToplevelPreEoc.SIDE_MOVABLE_BACKGROUND;
	private static final int MAP_FRAME = InterfaceID.ToplevelPreEoc.MAP_MINIMAP_GRAPHIC9;

	private static final int ABSOLUTE_START = WidgetPositionMode.ABSOLUTE_LEFT;
	private static final int ABSOLUTE_CENTER = WidgetPositionMode.ABSOLUTE_CENTER;
	private static final int ABSOLUTE_END = WidgetPositionMode.ABSOLUTE_RIGHT;
	private static final int ABSOLUTE_SIZE = WidgetSizeMode.ABSOLUTE;

	/** In placing order, so a parent is restored before the children aligned to it. */
	private final Map<Widget, Placement> owned = new LinkedHashMap<>();
	private final Set<Widget> keep = Collections.newSetFromMap(new IdentityHashMap<>());
	private boolean collapsed;
	private Widget expandLayer;
	private Widget expandIcon;
	private Widget clickThroughLayer;
	private Widget columnLayer;
	/** {stone, icon} for each button of the left column. */
	private final Widget[][] column = new Widget[3][];
	private boolean ownsChat;
	private boolean shown;
	private int notch;
	private int columnX;
	private Rectangle overlayAnchor;
	private int lastChatTab;

	private final Executor later;
	private final Runnable toggleKeyboard;
	private final Runnable releaseChat;
	private final MobileHotkeys hotkeys;

	/**
	 * @param later runs a task on the client thread, outside the script that handled the click
	 * @param toggleKeyboard shows or hides the phone keyboard
	 * @param releaseChat undoes any other chat placement before this one starts
	 */
	MobileInterfaceLayout(Executor later, Runnable toggleKeyboard, Runnable releaseChat,
		IntPredicate pluginOn, IntConsumer togglePlugin)
	{
		this.later = later;
		this.toggleKeyboard = toggleKeyboard;
		this.releaseChat = releaseChat;
		hotkeys = new MobileHotkeys(later, pluginOn, togglePlugin);
	}

	/** Sets how many pixels at the left the camera notch covers. */
	void setNotch(int notch)
	{
		this.notch = notch;
	}

	/** Where overlays should take the chatbox to be, or null if it is at the bottom as usual. */
	Rectangle overlayAnchor()
	{
		return overlayAnchor;
	}

	MobileHotkeys hotkeys()
	{
		return hotkeys;
	}

	/** True while the chat has the mobile layout. */
	boolean ownsChat()
	{
		return ownsChat;
	}

	/** True when the layout is showing. Call on the client thread, once per frame. */
	boolean update(Client client, boolean enabled, boolean chatOnTop)
	{
		if (enabled && client.getGameState() == GameState.LOADING)
		{
			// The interface stays up while a new area loads.
			return shown;
		}
		if (!enabled || client.getGameState() != GameState.LOGGED_IN
			|| client.getTopLevelInterfaceId() != InterfaceID.TOPLEVEL_PRE_EOC || !loadSprites(client))
		{
			restore(client);
			return false;
		}

		Widget fixedLayer = client.getWidget(InterfaceID.ToplevelPreEoc.SIDE_STATIC_LAYER);
		Widget movableLayer = client.getWidget(InterfaceID.ToplevelPreEoc.SIDE_MOVABLE_LAYER);
		Widget panel = client.getWidget(InterfaceID.ToplevelPreEoc.SIDE_CONTAINER);
		Widget frame = movableLayer == null ? null : movableLayer.getParent();
		if (fixedLayer == null || panel == null || frame == null || frame.getHeight() <= 0)
		{
			restore(client);
			return false;
		}

		keep.clear();
		boolean tall = frame.getHeight() >= TALL_HEIGHT;
		int y = tall ? 87 : 4;
		int yMode = tall ? ABSOLUTE_CENTER : ABSOLUTE_END;
		int width = collapsed ? GROUP_COLLAPSED_WIDTH : GROUP_WIDTH;

		place(fixedLayer, 0, y, ABSOLUTE_END, yMode, width, GROUP_HEIGHT);
		place(movableLayer, 0, y, ABSOLUTE_END, yMode, width, GROUP_HEIGHT);
		place(panel, width, y, ABSOLUTE_END, yMode, PANEL_WIDTH, PANEL_HEIGHT);

		place(client.getWidget(InterfaceID.ToplevelPreEoc.SIDE_STATIC), 0, 0, 0, 0, width, GROUP_HEIGHT);
		place(client.getWidget(InterfaceID.ToplevelPreEoc.SIDE_MOVABLE), 0, 0, 0, 0, width, GROUP_HEIGHT);

		Widget background = client.getWidget(STATIC_STRIP);
		place(background, 0, 0, 0, 0, width, GROUP_HEIGHT);
		sprite(background, collapsed ? SPRITE_GROUP_COLLAPSED : SPRITE_GROUP);
		sprite(client.getWidget(MOVABLE_STRIP), -1);
		sprite(client.getWidget(MAP_FRAME), SPRITE_MAP_FRAME);

		// The two tab layers share one place, and the upper one would swallow taps meant for the lower.
		if (movableLayer.getNoClickThrough())
		{
			movableLayer.setNoClickThrough(false);
			clickThroughLayer = movableLayer;
		}

		column(client, INNER, BORDER, true);
		column(client, OUTER, OUTER_X, !collapsed);
		expandStone(movableLayer);

		Widget chat = client.getWidget(InterfaceID.ToplevelPreEoc.CHAT_CONTAINER);
		// On a canvas too narrow for both, the chat would cover the minimap.
		boolean top = chatOnTop && chat != null && frame.getWidth() >= notch + CHAT_WIDTH + MAP_WIDTH;
		boolean dialogue = dialogueOpen(client);
		int chatTab = client.getVarcIntValue(VarClientID.CHAT_VIEW);
		boolean chatOpen = chatTab != CHAT_CLOSED;
		if (chatOpen)
		{
			lastChatTab = chatTab;
		}

		// Dialogues are made for the desktop chat's size and need the column's space.
		boolean mobileChat = top && !dialogue;
		if (mobileChat && !ownsChat)
		{
			releaseChat.run();
		}
		ownsChat = mobileChat;
		// The world map needs the full height, and so does any window on a canvas this low.
		boolean covered = top && !dialogue && (worldMapOpen(client)
			|| frame.getHeight() < CHAT_HEIGHT + WINDOW_HEIGHT
				&& client.getComponentTable().get(InterfaceID.ToplevelPreEoc.MAINMODAL) != null);
		if (top)
		{
			// Moved away and not resized, since the game wraps new messages to the chat's size.
			place(chat, notch, covered ? -CHAT_HEIGHT : 0, ABSOLUTE_START, ABSOLUTE_START, CHAT_WIDTH, CHAT_HEIGHT);
		}
		boolean chatMoved = mobileChat && mobileChat(client, chatOpen);

		if (top && dialogue)
		{
			hideColumn();
		}
		else
		{
			leftColumn(client, frame, chatOpen);
			place(client.getWidget(InterfaceID.ToplevelPreEoc.STONE10), 0, 0, 0, 0, 0, 0);
			place(client.getWidget(InterfaceID.ToplevelPreEoc.ICON10), 0, 0, 0, 0, 0, 0);
		}

		int left = notch + COLUMN_WIDTH;
		overlayAnchor = top ? new Rectangle(left, frame.getHeight(), CHAT_WIDTH, 0) : null;
		// Not where that would leave too little room for a window.
		int dx = frame.getWidth() - HUD_RIGHT - left >= WINDOW_WIDTH ? left : 0;
		int dy = top && !covered && (chatOpen || dialogue) ? CHAT_HEIGHT : 0;
		for (int id : GAME_LAYERS)
		{
			offset(client.getWidget(id), dx, dy, top);
		}
		// The XP tracker in this layer stays at the top if it fits beside the chat. The rest of it goes below.
		int xpDy = frame.getWidth() - HUD_RIGHT - XP_WIDTH >= notch + CHAT_WIDTH ? 0 : dy;
		offset(client.getWidget(InterfaceID.ToplevelPreEoc.HUD_CONTAINER_BACK), dx, xpDy, top);
		offset(client.getWidget(InterfaceID.ToplevelPreEoc.OVERLAY_HUD), 0, dy - xpDy, top);
		offset(client.getWidget(InterfaceID.ToplevelPreEoc.ZEAH), 0, dy - xpDy, top);
		xpDrops(client.getWidget(InterfaceID.ToplevelPreEoc.XP_DROPS));
		orbs(client);
		specialBars(client);

		if (hotkeys.dropping() && client.getVarcIntValue(VarClientID.TOPLEVEL_PANEL) == INVENTORY_TAB)
		{
			sprite(client.getWidget(InterfaceID.ToplevelPreEoc.SIDE_BACKGROUND), SPRITE_PANEL_RED);
		}

		hotkeys.update(client, frame, notch, COLUMN_Y + column.length * CELL_PITCH + 5,
			top && dialogue ? CHAT_HEIGHT : 0);

		if (release(keep) | chatMoved)
		{
			// Wraps the messages again for the new width.
			client.refreshChat();
		}
		shown = true;
		return true;
	}

	private void column(Client client, int[][] tabs, int x, boolean shown)
	{
		for (int row = 0; row < tabs.length; row++)
		{
			Widget stone = client.getWidget(tabs[row][0]);
			Widget icon = client.getWidget(tabs[row][1]);
			int y = BORDER + row * CELL_PITCH;
			// The game owns the hidden flags (tabs without a panel), so a collapsed tab gets no size instead.
			place(stone, x, y, 0, 0, shown ? CELL : 0, shown ? CELL : 0);
			place(icon, x + (CELL - ICON_WIDTH) / 2, y + (CELL - ICON_HEIGHT) / 2, 0, 0,
				shown ? ICON_WIDTH : 0, shown ? ICON_HEIGHT : 0);
			if (stone != null)
			{
				// The game sets a sprite on the open tab's stone and -1 on the others.
				Placement placement = owned.get(stone);
				sprite(stone, placement.original[SPRITE] == -1 ? -1 : SPRITE_STONE_SELECTED);
			}
		}
	}

	/** The game's mobile scripts keep the minimap's width free here, which the layer around it already does. */
	private void xpDrops(Widget layer)
	{
		if (layer != null && layer.getWidthMode() == WidgetSizeMode.MINUS)
		{
			Placement placement = own(layer);
			placement.layer = true;
			// The desktop's own value too, so turning the layout off brings that back.
			placement.original[WIDTH] = 0;
			placement.apply(layer, placement.original.clone());
		}
	}

	/** Gives all orbs the mobile background, which sits higher than the desktop one, and moves the text with it. */
	private void orbs(Client client)
	{
		for (int[] orb : ORBS)
		{
			Widget background = client.getWidget(orb[0]);
			Widget text = client.getWidget(orb[1]);
			if (background == null || text == null)
			{
				continue;
			}
			int[] original = own(background).original;
			if (original[SPRITE] == SPRITE_MOBILE_ORB)
			{
				original[SPRITE] = SPRITE_ORB;
			}
			else if (original[SPRITE] == SPRITE_MOBILE_ORB_HOVERED)
			{
				original[SPRITE] = SPRITE_ORB_HOVERED;
			}
			sprite(background, original[SPRITE] == SPRITE_ORB ? SPRITE_MOBILE_ORB
				: original[SPRITE] == SPRITE_ORB_HOVERED ? SPRITE_MOBILE_ORB_HOVERED : original[SPRITE]);

			Placement placement = own(text);
			int[] desired = placement.original.clone();
			desired[X] -= 1;
			desired[Y] -= 4;
			placement.apply(text, desired);
		}
	}

	/**
	 * The combat tab gives these bars the fixed width they have at that moment, so they keep the desktop's
	 * after its panel grows to the mobile size. Lets them follow the panel, as the interface itself has them.
	 */
	private void specialBars(Client client)
	{
		boolean resized = false;
		for (int[] bar : SPECIAL_BARS)
		{
			Widget widget = client.getWidget(bar[0]);
			Widget parent = widget == null ? null : widget.getParent();
			if (parent != null && widget.getWidthMode() == ABSOLUTE_SIZE && parent.getWidth() > bar[1])
			{
				resized |= widget.getWidth() != parent.getWidth() - bar[1];
				widget.setWidthMode(WidgetSizeMode.MINUS);
				widget.setOriginalWidth(bar[1]);
				widget.revalidate();
			}
		}
		if (resized)
		{
			// Fills the bars again for their new width.
			later.execute(() -> client.runScript(SCRIPT_SPECIAL_BARS, 0));
		}
	}

	/** True while the chatbox asks for text, such as an amount or a name. */
	static boolean prompting(Client client)
	{
		Widget input = client.getWidget(InterfaceID.Chatbox.MES_LAYER);
		int mode = client.getVarcIntValue(VarClientID.MESLAYERMODE);
		// RuneLite's own panels there are not all for typing.
		return input != null && !input.isSelfHidden() && mode != InputType.NONE.getType() && mode != MODE_MESSAGE
			&& mode != InputType.RUNELITE_CHATBOX_PANEL.getType();
	}

	private static boolean worldMapOpen(Client client)
	{
		WidgetNode floater = client.getComponentTable().get(InterfaceID.ToplevelPreEoc.FLOATER);
		return floater != null && floater.getId() == InterfaceID.WORLDMAP;
	}

	private static boolean dialogueOpen(Client client)
	{
		Widget input = client.getWidget(InterfaceID.Chatbox.MES_LAYER);
		return input != null && !input.isSelfHidden()
			|| client.getComponentTable().get(InterfaceID.Chatbox.CHATMODAL) != null
			|| client.getComponentTable().get(InterfaceID.Chatbox.CHATOVERLAY) != null;
	}

	/** Returns true if the message area changed size. */
	private boolean mobileChat(Client client, boolean open)
	{
		int width = CHAT_WIDTH - COLUMN_WIDTH;
		int tabsHeight = CHAT_TABS_HEIGHT - 2;
		// A closed mobile chat has no tabs either; the column's button opens it again.
		placeLayer(client.getWidget(InterfaceID.Chatbox.CONTROLS), 0, 0, ABSOLUTE_END, 0,
			open ? width : 0, open ? tabsHeight : 0);
		// The mobile tabs have nothing behind them.
		placeLayer(client.getWidget(InterfaceID.Chatbox.CONTROLS_BACKGROUND), 0, 0, 0, 0, 0, 0);
		for (int i = 0; i < CHAT_TABS.length; i++)
		{
			placeLayer(client.getWidget(CHAT_TABS[i][0]), 6 + (CHAT_TABS.length - 1 - i) * CHAT_TAB_PITCH, 0,
				ABSOLUTE_END, 0, CHAT_TAB_WIDTH, tabsHeight);
			Widget graphic = client.getWidget(CHAT_TABS[i][1]);
			if (graphic != null)
			{
				place(graphic, 0, 1, ABSOLUTE_CENTER, ABSOLUTE_END, CHAT_TAB_WIDTH, 24);
				sprite(graphic, chatTabSprite(owned.get(graphic).original[SPRITE]));
			}
		}
		placeLayer(client.getWidget(InterfaceID.Chatbox.REPORTABUSE), 0, 0, 0, 0, 0, 0);

		boolean moved = placeLayer(client.getWidget(InterfaceID.Chatbox.CHATAREA), 0, CHAT_TABS_HEIGHT,
			ABSOLUTE_END, 0, CHAT_WIDTH, CHAT_AREA_HEIGHT);
		moved |= placeLayer(client.getWidget(InterfaceID.Chatbox.CHAT_BACKGROUND), 0, 0, ABSOLUTE_END, 0,
			width, CHAT_AREA_HEIGHT);
		// The parchment has a frame for the text to clear, as on desktop; the see-through chat has none.
		boolean framed = client.getVarbitValue(VarbitID.CHATBOX_TRANSPARENCY) == 0;
		int insetX = framed ? 7 : 2, insetY = framed ? 6 : 0;
		moved |= placeLayer(client.getWidget(InterfaceID.Chatbox.CHATDISPLAY), insetX, insetY, ABSOLUTE_END, 0,
			width - 2 * insetX, CHAT_AREA_HEIGHT - 2 * insetY);
		return moved;
	}

	private static int chatTabSprite(int desktop)
	{
		switch (desktop)
		{
			case 3051:
				return 5779;
			case 3052: // pointed at
			case 3053: // open
			case 3054: // open and pointed at
				return 5780;
			case 3055: // new messages
				return 5781;
			default:
				return desktop;
		}
	}

	private void leftColumn(Client client, Widget layer, boolean chatOpen)
	{
		if (columnLayer != layer || column[0] == null)
		{
			columnLayer = layer;
			columnX = 0;
			button(layer, 0, 33, 36, 2, () -> client.runScript(SCRIPT_OPEN_TAB,
				client.getVarcIntValue(VarClientID.TOPLEVEL_PANEL) == LOGOUT_TAB ? -1 : LOGOUT_TAB));
			button(layer, 1, 32, 32, 4, () -> toggleChat(client));
			button(layer, 2, 33, 36, 1, toggleKeyboard);
			column[0][1].setSpriteId(SPRITE_LOGOUT);
			column[1][1].setSpriteId(SPRITE_CHAT);
			column[2][1].setSpriteId(SPRITE_KEYBOARD);
			column[0][0].setAction(0, "Logout");
			column[1][0].setAction(0, "Toggle Chatbox");
			column[2][0].setAction(0, "Start chatting");
			column[2][0].setSpriteId(SPRITE_BUTTON_ON);
		}
		if (columnX != notch)
		{
			for (Widget[] button : column)
			{
				for (Widget widget : button)
				{
					widget.setOriginalX(widget.getOriginalX() + notch - columnX);
					widget.revalidate();
				}
			}
			columnX = notch;
		}
		column[0][0].setSpriteId(client.getVarcIntValue(VarClientID.TOPLEVEL_PANEL) == LOGOUT_TAB
			? SPRITE_BUTTON_SELECTED : SPRITE_BUTTON);
		column[1][0].setSpriteId(chatOpen ? SPRITE_BUTTON_ON : SPRITE_BUTTON);
		for (int i = 0; i < column.length; i++)
		{
			boolean hidden = i == 2 && !chatOpen;
			column[i][0].setHidden(hidden);
			column[i][1].setHidden(hidden);
		}
	}

	private void toggleChat(Client client)
	{
		if (client.getVarbitValue(VarbitID.OSM_SIMULATE) == 1
			&& client.getVarcIntValue(VarClientID.CHAT_VIEW) != CHAT_CLOSED)
		{
			// The mobile version of the tab script may not close the chat, so take the same steps here.
			client.setVarcIntValue(VarClientID.CHAT_VIEW, CHAT_CLOSED);
			client.runScript(SCRIPT_CHAT_VISIBILITY);
			client.runScript(SCRIPT_CHAT_TAB_SPRITES);
			return;
		}
		client.runScript(SCRIPT_CHAT_TAB, 1, lastChatTab);
	}

	private void button(Widget layer, int row, int iconWidth, int iconHeight, int iconY, Runnable action)
	{
		int y = COLUMN_Y + row * CELL_PITCH;
		Widget stone = child(layer, 0, y, COLUMN_WIDTH, CELL);
		stone.setNoClickThrough(true);
		stone.setOnOpListener((JavaScriptCallback) event -> later.execute(action));
		stone.setHasListener(true);
		column[row] = new Widget[]{stone,
			child(layer, (COLUMN_WIDTH - iconWidth) / 2, y + iconY, iconWidth, iconHeight)};
	}

	static Widget child(Widget layer, int x, int y, int width, int height)
	{
		Widget child = layer.createChild(-1, WidgetType.GRAPHIC);
		child.setOriginalX(x);
		child.setOriginalY(y);
		child.setOriginalWidth(width);
		child.setOriginalHeight(height);
		child.revalidate();
		return child;
	}

	private void hideColumn()
	{
		for (Widget[] button : column)
		{
			if (button != null)
			{
				button[0].setHidden(true);
				button[1].setHidden(true);
			}
		}
	}

	private void expandStone(Widget layer)
	{
		if (expandLayer != layer || expandIcon == null)
		{
			expandLayer = layer;
			expandIcon = layer.createChild(-1, WidgetType.GRAPHIC);
			expandIcon.setOriginalX(BORDER + (CELL - ICON_WIDTH) / 2);
			expandIcon.setOriginalY(BORDER + (ROWS - 1) * CELL_PITCH + (CELL - ICON_HEIGHT) / 2);
			expandIcon.setOriginalWidth(ICON_WIDTH);
			expandIcon.setOriginalHeight(ICON_HEIGHT);
			expandIcon.setOnOpListener((JavaScriptCallback) event -> collapsed = !collapsed);
			expandIcon.setHasListener(true);
			expandIcon.revalidate();
		}
		expandIcon.setSpriteId(collapsed ? SPRITE_SHOW_MORE : SPRITE_SHOW_LESS);
		expandIcon.setAction(0, collapsed ? "Show More" : "Show Less");
		expandIcon.setHidden(false);
	}

	/** Puts every widget back the way the game last left it. */
	void restore(Client client)
	{
		if (release(Collections.emptySet()))
		{
			client.refreshChat();
		}
		ownsChat = false;
		shown = false;
		overlayAnchor = null;
		hideColumn();
		hotkeys.hide();
		if (clickThroughLayer != null)
		{
			clickThroughLayer.setNoClickThrough(true);
			clickThroughLayer = null;
		}
		if (expandIcon != null)
		{
			expandIcon.setHidden(true);
		}
	}

	/** Returns true if a layer with children of its own was resized. */
	private boolean release(Set<Widget> kept)
	{
		boolean resized = false;
		Iterator<Map.Entry<Widget, Placement>> iterator = owned.entrySet().iterator();
		while (iterator.hasNext())
		{
			Map.Entry<Widget, Placement> entry = iterator.next();
			if (!kept.contains(entry.getKey()))
			{
				Placement placement = entry.getValue();
				resized |= placement.restore(entry.getKey()) && placement.layer;
				iterator.remove();
			}
		}
		return resized;
	}

	/** As {@link #place}, and lays out the widget's children again when its size changes. */
	private boolean placeLayer(Widget widget, int x, int y, int xMode, int yMode, int width, int height)
	{
		if (widget == null)
		{
			return false;
		}
		own(widget).layer = true;
		return place(widget, x, y, xMode, yMode, width, height);
	}

	/** Moves the left and top edges of a layer in, and keeps its other edges where they are. */
	private void offset(Widget widget, int dx, int dy, boolean bottomFree)
	{
		if (widget == null)
		{
			return;
		}
		Placement placement = own(widget);
		placement.layer = true;
		int[] original = placement.original;
		int[] desired = placement.applied.clone();
		if (original[WIDTH_MODE] == WidgetSizeMode.MINUS)
		{
			desired[X] = original[X] + dx;
			desired[X_MODE] = ABSOLUTE_START;
			desired[WIDTH] = original[WIDTH] + dx;
		}
		desired[Y] = original[Y] + dy;
		if (original[HEIGHT_MODE] == WidgetSizeMode.MINUS)
		{
			desired[Y_MODE] = ABSOLUTE_START;
			// Some leave room for the chat at the bottom, where it isn't any more.
			desired[HEIGHT] = bottomFree ? dy : original[HEIGHT];
		}
		placement.apply(widget, desired);
	}

	/** Returns true if the widget had to be moved or resized. */
	private boolean place(Widget widget, int x, int y, int xMode, int yMode, int width, int height)
	{
		if (widget != null)
		{
			Placement placement = own(widget);
			int[] desired = placement.applied.clone();
			desired[X] = x;
			desired[Y] = y;
			desired[X_MODE] = xMode;
			desired[Y_MODE] = yMode;
			desired[WIDTH] = width;
			desired[HEIGHT] = height;
			desired[WIDTH_MODE] = ABSOLUTE_SIZE;
			desired[HEIGHT_MODE] = ABSOLUTE_SIZE;
			return placement.apply(widget, desired);
		}
		return false;
	}

	private void sprite(Widget widget, int spriteId)
	{
		if (widget != null)
		{
			Placement placement = own(widget);
			int[] desired = placement.applied.clone();
			desired[SPRITE] = spriteId;
			placement.apply(widget, desired);
		}
	}

	private Placement own(Widget widget)
	{
		keep.add(widget);
		Placement placement = owned.get(widget);
		if (placement == null)
		{
			placement = new Placement(read(widget));
			owned.put(widget, placement);
		}
		else
		{
			placement.observe(read(widget));
		}
		return placement;
	}

	private static final int X = 0, Y = 1, X_MODE = 2, Y_MODE = 3, WIDTH = 4, HEIGHT = 5, WIDTH_MODE = 6,
		HEIGHT_MODE = 7, SPRITE = 8;

	private static int[] read(Widget w)
	{
		return new int[]{w.getOriginalX(), w.getOriginalY(), w.getXPositionMode(), w.getYPositionMode(),
			w.getOriginalWidth(), w.getOriginalHeight(), w.getWidthMode(), w.getHeightMode(), w.getSpriteId()};
	}

	private static boolean write(Widget w, int[] from, int[] to, boolean layer)
	{
		if (from[SPRITE] != to[SPRITE])
		{
			w.setSpriteId(to[SPRITE]);
		}
		boolean moved = false;
		for (int i = X; i < SPRITE; i++)
		{
			moved |= from[i] != to[i];
		}
		if (moved)
		{
			w.setOriginalX(to[X]);
			w.setOriginalY(to[Y]);
			w.setXPositionMode(to[X_MODE]);
			w.setYPositionMode(to[Y_MODE]);
			w.setOriginalWidth(to[WIDTH]);
			w.setOriginalHeight(to[HEIGHT]);
			w.setWidthMode(to[WIDTH_MODE]);
			w.setHeightMode(to[HEIGHT_MODE]);
			if (layer)
			{
				w.revalidateScroll();
			}
			else
			{
				w.revalidate();
			}
		}
		return moved;
	}

	private static final class Placement
	{
		private final int[] original;
		private int[] applied;
		private boolean layer;

		private Placement(int[] current)
		{
			original = current.clone();
			applied = current;
		}

		/** A value that is not ours was written by the game, so that is what to go back to. */
		private void observe(int[] current)
		{
			for (int i = 0; i < current.length; i++)
			{
				if (current[i] != applied[i])
				{
					original[i] = current[i];
				}
			}
			applied = current;
		}

		private boolean apply(Widget widget, int[] desired)
		{
			boolean moved = write(widget, applied, desired, layer);
			applied = desired;
			return moved;
		}

		private boolean restore(Widget widget)
		{
			observe(read(widget));
			return write(widget, applied, original, layer);
		}
	}

	private static boolean loadSprites(Client client)
	{
		Map<Integer, SpritePixels> overrides = client.getSpriteOverrides();
		if (overrides.containsKey(SPRITE_GROUP) && overrides.containsKey(SPRITE_GROUP_COLLAPSED)
			&& overrides.containsKey(SPRITE_PANEL_RED))
		{
			return true;
		}
		SpritePixels[] frame = new SpritePixels[SPRITE_FRAME.length];
		for (int i = 0; i < frame.length; i++)
		{
			frame[i] = cacheSprite(client, SPRITE_FRAME[i]);
			if (frame[i] == null)
			{
				return false;
			}
		}
		SpritePixels stone = cacheSprite(client, SPRITE_STONE);
		SpritePixels panel = cacheSprite(client, SPRITE_PANEL);
		if (stone == null || panel == null)
		{
			return false;
		}
		overrides.put(SPRITE_PANEL_RED, client.createSpritePixels(
			redden(panel.getPixels()), panel.getWidth(), panel.getHeight()));
		overrides.put(SPRITE_GROUP, client.createSpritePixels(
			compose(frame, stone, GROUP_WIDTH, BORDER, OUTER_X), GROUP_WIDTH, GROUP_HEIGHT));
		overrides.put(SPRITE_GROUP_COLLAPSED, client.createSpritePixels(
			compose(frame, stone, GROUP_COLLAPSED_WIDTH, BORDER), GROUP_COLLAPSED_WIDTH, GROUP_HEIGHT));
		return true;
	}

	/** Null until the client has the sprite; it is asked for again on the next frame. */
	private static SpritePixels cacheSprite(Client client, int id)
	{
		SpritePixels[] sprites = client.getSprites(client.getIndexSprites(), id, 0);
		return sprites == null || sprites.length == 0 ? null : sprites[0];
	}

	/** The mobile app's tap-to-drop warning: 0xA00000 over the panel, at a transparency of 120 in 255. */
	static int[] redden(int[] pixels)
	{
		int[] red = new int[pixels.length];
		for (int i = 0; i < pixels.length; i++)
		{
			int pixel = pixels[i];
			if (pixel != 0)
			{
				red[i] = pixel & 0xFF000000
					| ((pixel >> 16 & 0xFF) * 120 + 0xA0 * 135) / 255 << 16
					| (pixel >> 8 & 0xFF) * 120 / 255 << 8
					| Math.max(1, (pixel & 0xFF) * 120 / 255);
			}
		}
		return red;
	}

	static int[] compose(SpritePixels[] frame, SpritePixels stone, int width, int... columns)
	{
		int[] pixels = new int[width * GROUP_HEIGHT];
		int[] xs = {0, BORDER, width - BORDER, width};
		int[] ys = {0, BORDER, GROUP_HEIGHT - BORDER, GROUP_HEIGHT};
		for (int i = 0; i < frame.length; i++)
		{
			int column = i % 3, row = i / 3;
			blit(pixels, width, frame[i], xs[column], ys[row],
				xs[column + 1] - xs[column], ys[row + 1] - ys[row]);
		}
		for (int x : columns)
		{
			for (int row = 0; row < ROWS; row++)
			{
				blit(pixels, width, stone, x, BORDER + row * CELL_PITCH, CELL, CELL);
			}
		}
		return pixels;
	}

	/** Nearest-neighbour stretch, as the client draws a widget larger than its sprite. */
	private static void blit(int[] pixels, int stride, SpritePixels sprite, int x, int y, int width, int height)
	{
		int[] source = sprite.getPixels();
		for (int row = 0; row < height; row++)
		{
			int sourceRow = row * sprite.getHeight() / height * sprite.getWidth();
			for (int column = 0; column < width; column++)
			{
				int pixel = source[sourceRow + column * sprite.getWidth() / width];
				if (pixel != 0)
				{
					pixels[(y + row) * stride + x + column] = pixel;
				}
			}
		}
	}
}
