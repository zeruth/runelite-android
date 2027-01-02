package net.runelite.client.plugins.mobile;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.EnumComposition;
import net.runelite.api.Menu;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.StructComposition;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.VarClientID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.JavaScriptCallback;
import net.runelite.api.widgets.Widget;

/**
 * The mobile app's hotkey bar, showing the hotkeys the player picked there. Hotkeys that only the mobile
 * client has are left out. Tap-to-drop is always offered, since nothing else here does it.
 */
final class MobileHotkeys
{
	static final int TAP_TO_DROP = 1;
	static final int CURE = 20;
	static final int QUICK_PRAYERS = 21;
	static final int RUN = 22;
	static final int SPECIAL_ATTACK = 23;
	private static final int[] DEFAULTS = {TAP_TO_DROP, RUN, QUICK_PRAYERS, SPECIAL_ATTACK};

	private static final int SLOTS = 5;
	/** Hotkey number to a struct with its icon and name. */
	private static final int ENUM_HOTKEYS = 5607;
	private static final int PARAM_ICON = 1988;
	private static final int PARAM_ICON_WIDTH = 1989;
	private static final int PARAM_ICON_HEIGHT = 1990;
	private static final int PARAM_NAME = 1991;

	private static final int VARP_RUN = 173;
	private static final int VARP_SPECIAL_ATTACK = 301;

	private static final int WIDTH = 58;
	private static final int CELL = 40;
	private static final int PITCH = 39;
	private static final int TOGGLE_HEIGHT = 43;
	private static final int SPRITE_STONE = 5767;
	private static final int SPRITE_STONE_SELECTED = 5769;
	private static final int SPRITE_TOGGLE = 5783;
	private static final int SPRITE_TOGGLE_HIDDEN = 5782;
	private static final int SPRITE_HIDE = 4802;
	private static final int SPRITE_SHOW = 4803;

	private final Executor later;
	private Widget layer;
	private final Widget[] stones = new Widget[SLOTS];
	private final Widget[] icons = new Widget[SLOTS];
	private Widget toggle;
	private Widget toggleIcon;
	private List<Integer> shown = new ArrayList<>();
	private boolean collapsed;
	private boolean dropping;

	MobileHotkeys(Executor later)
	{
		this.later = later;
	}

	/**
	 * @param minY the first free row below the buttons above
	 * @param blockedTo rows above this are covered right now; the bar hides if it would be there
	 */
	void update(Client client, Widget frame, int minY, int blockedTo)
	{
		EnumComposition hotkeys = client.getEnum(ENUM_HOTKEYS);
		if (hotkeys == null)
		{
			return;
		}
		if (layer != frame)
		{
			create(client, frame);
		}

		shown = collapsed ? new ArrayList<>() : choose(client);
		int height = shown.size() * PITCH + TOGGLE_HEIGHT;
		int frameHeight = frame.getHeight();
		int y = Math.max(minY, frameHeight >= MobileInterfaceLayout.TALL_HEIGHT
			? (frameHeight - height) / 2 + 60 : frameHeight - 50 - height);
		if (y < blockedTo)
		{
			hideWidgets();
			return;
		}

		for (int i = 0; i < SLOTS; i++)
		{
			boolean used = i < shown.size();
			stones[i].setHidden(!used);
			icons[i].setHidden(!used);
			if (!used)
			{
				continue;
			}
			int id = shown.get(i);
			StructComposition info = client.getStructComposition(hotkeys.getIntValue(id));
			int top = y + i * PITCH;
			move(stones[i], (WIDTH - CELL) / 2, top, CELL, CELL);
			stones[i].setSpriteId(selected(client, id) ? SPRITE_STONE_SELECTED : SPRITE_STONE);
			stones[i].setAction(0, info.getStringValue(PARAM_NAME));
			int width = info.getIntValue(PARAM_ICON_WIDTH);
			int iconHeight = info.getIntValue(PARAM_ICON_HEIGHT);
			move(icons[i], (WIDTH - width) / 2, top + (CELL - iconHeight) / 2, width, iconHeight);
			icons[i].setSpriteId(icon(client, id, info));
		}

		int top = y + shown.size() * PITCH;
		move(toggle, 0, top, WIDTH, TOGGLE_HEIGHT);
		move(toggleIcon, (WIDTH - 33) / 2, top + 3, 33, 36);
		toggle.setSpriteId(collapsed ? SPRITE_TOGGLE_HIDDEN : SPRITE_TOGGLE);
		toggle.setAction(0, collapsed ? "Show hotkeys" : "Hide hotkeys");
		toggleIcon.setSpriteId(collapsed ? SPRITE_SHOW : SPRITE_HIDE);
		toggle.setHidden(false);
		toggleIcon.setHidden(false);
	}

	/** Hides the bar and turns tap-to-drop off, since its button is gone. */
	void hide()
	{
		dropping = false;
		hideWidgets();
	}

	private void hideWidgets()
	{
		if (layer == null)
		{
			return;
		}
		for (int i = 0; i < SLOTS; i++)
		{
			stones[i].setHidden(true);
			icons[i].setHidden(true);
		}
		toggle.setHidden(true);
		toggleIcon.setHidden(true);
	}

	private void create(Client client, Widget frame)
	{
		layer = frame;
		for (int i = 0; i < SLOTS; i++)
		{
			int slot = i;
			stones[i] = button(frame, () ->
			{
				if (slot < shown.size())
				{
					use(client, shown.get(slot));
				}
			});
			icons[i] = MobileInterfaceLayout.child(frame, 0, 0, 0, 0);
		}
		toggle = button(frame, () -> collapsed = !collapsed);
		toggleIcon = MobileInterfaceLayout.child(frame, 0, 0, 0, 0);
	}

	private Widget button(Widget frame, Runnable action)
	{
		Widget button = MobileInterfaceLayout.child(frame, 0, 0, 0, 0);
		button.setNoClickThrough(true);
		button.setOnOpListener((JavaScriptCallback) event -> later.execute(action));
		button.setHasListener(true);
		return button;
	}

	private static void move(Widget widget, int x, int y, int width, int height)
	{
		if (widget.getOriginalX() != x || widget.getOriginalY() != y
			|| widget.getOriginalWidth() != width || widget.getOriginalHeight() != height)
		{
			widget.setOriginalX(x);
			widget.setOriginalY(y);
			widget.setOriginalWidth(width);
			widget.setOriginalHeight(height);
			widget.revalidate();
		}
	}

	/** The player's own picks from the mobile app, as far as they work here. */
	private static List<Integer> choose(Client client)
	{
		List<Integer> picks = new ArrayList<>();
		for (int i = 0; i < SLOTS; i++)
		{
			add(picks, client.getVarbitValue(VarbitID.OSM_HOTKEY_0 + i));
		}
		if (picks.isEmpty())
		{
			for (int id : DEFAULTS)
			{
				picks.add(id);
			}
		}
		else if (!picks.contains(TAP_TO_DROP))
		{
			picks.add(0, TAP_TO_DROP);
		}
		return picks.size() > SLOTS ? picks.subList(0, SLOTS) : picks;
	}

	private static void add(List<Integer> picks, int id)
	{
		if ((id == TAP_TO_DROP || tab(id) != -1 || orb(id) != -1) && !picks.contains(id))
		{
			picks.add(id);
		}
	}

	/** The side panel a hotkey opens, or -1. */
	private static int tab(int id)
	{
		switch (id)
		{
			case 6: return 3;
			case 7: return 4;
			case 8: return 5;
			case 9: return 6;
			case 10: return 0;
			case 11: return 2;
			case 12: return 1;
			case 13: return 12;
			case 14: return 13;
			case 15: return 7;
			case 16: return 9;
			case 17: return 8;
			case 18: return 11;
			case 19: return 10;
			default: return -1;
		}
	}

	/** The minimap orb a hotkey stands for, or -1. */
	private static int orb(int id)
	{
		switch (id)
		{
			case CURE: return InterfaceID.Orbs.HEALTHBUTTON;
			case QUICK_PRAYERS: return InterfaceID.Orbs.PRAYERBUTTON;
			case RUN: return InterfaceID.Orbs.RUNBUTTON;
			case SPECIAL_ATTACK: return InterfaceID.Orbs.SPECBUTTON;
			default: return -1;
		}
	}

	private void use(Client client, int id)
	{
		if (id == TAP_TO_DROP)
		{
			dropping = !dropping;
			client.addChatMessage(ChatMessageType.GAMEMESSAGE, "",
				dropping ? "Tap-to-drop enabled!" : "Tap-to-drop disabled!", null);
		}
		else if (tab(id) != -1)
		{
			client.runScript(MobileInterfaceLayout.SCRIPT_OPEN_TAB, selected(client, id) ? -1 : tab(id));
		}
		else if (client.getWidget(orb(id)) != null)
		{
			// The same single press as tapping the orb by the minimap.
			client.menuAction(-1, orb(id), MenuAction.CC_OP, 1, -1, "", "");
		}
	}

	private boolean selected(Client client, int id)
	{
		switch (id)
		{
			case TAP_TO_DROP:
				return dropping;
			case CURE:
				return false;
			case QUICK_PRAYERS:
				return client.getVarbitValue(VarbitID.QUICKPRAYER_ACTIVE) == 1;
			case RUN:
				return client.getVarpValue(VARP_RUN) == 1;
			case SPECIAL_ATTACK:
				return client.getVarpValue(VARP_SPECIAL_ATTACK) > 0;
			default:
				return client.getVarcIntValue(VarClientID.TOPLEVEL_PANEL) == tab(id);
		}
	}

	private int icon(Client client, int id, StructComposition info)
	{
		switch (id)
		{
			case QUICK_PRAYERS:
				return selected(client, id) ? 1058 : 1068;
			case RUN:
				return selected(client, id) ? 1070 : 1069;
			default:
				return info.getIntValue(PARAM_ICON);
		}
	}

	/** With tap-to-drop on, makes Drop what a tap on an inventory item does. */
	void sortMenu(Client client)
	{
		if (!dropping || client.isMenuOpen())
		{
			return;
		}
		Menu menu = client.getMenu();
		MenuEntry[] entries = menu.getMenuEntries();
		// The last entry is the one a tap uses.
		int top = entries.length - 1;
		for (int i = top - 1; i >= 0; i--)
		{
			MenuEntry entry = entries[i];
			if (entry.getParam1() == InterfaceID.Inventory.ITEMS && "Drop".equals(entry.getOption()))
			{
				entries[i] = entries[top];
				entries[top] = entry;
				// It is a low priority entry, which a tap would not use.
				entry.setType(MenuAction.CC_OP);
				menu.setMenuEntries(entries);
				return;
			}
		}
	}
}
