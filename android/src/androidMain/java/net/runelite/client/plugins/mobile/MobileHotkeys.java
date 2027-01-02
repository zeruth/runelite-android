package net.runelite.client.plugins.mobile;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Executor;
import java.util.function.IntConsumer;
import java.util.function.IntPredicate;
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
 * The mobile app's hotkey bar, showing the hotkeys the player picked there. Hotkeys for features that only
 * the official client has switch the RuneLite plugin for it instead. Tap-to-drop is always offered, since
 * nothing else here does it.
 */
final class MobileHotkeys
{
	static final int TAP_TO_DROP = 1;
	static final int SINGLE_TAP = 2;
	static final int MARK_TILES = 3;
	static final int WALK = 4;
	static final int INTERACTIONS = 5;
	static final int CURE = 20;
	static final int QUICK_PRAYERS = 21;
	static final int RUN = 22;
	static final int SPECIAL_ATTACK = 23;
	static final int GROUND_ITEMS = 24;
	static final int TAG_NPCS = 25;
	private static final int[] DEFAULTS = {TAP_TO_DROP, RUN, QUICK_PRAYERS, SPECIAL_ATTACK};

	private static final int SLOTS = 5;
	/** Hotkey number to a struct with its icon and name. */
	private static final int ENUM_HOTKEYS = 5607;
	private static final int PARAM_ICON = 1988;
	private static final int PARAM_ICON_WIDTH = 1989;
	private static final int PARAM_ICON_HEIGHT = 1990;
	private static final int PARAM_NAME = 1991;
	/** 1 if the stone is lit while the hotkey is off. */
	private static final int PARAM_INVERTED = 1994;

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
	/** Whether the plugin behind a hotkey is running, and the way to switch it. */
	private final IntPredicate pluginOn;
	private final IntConsumer togglePlugin;
	private Widget layer;
	private final Widget[] stones = new Widget[SLOTS];
	private final Widget[] icons = new Widget[SLOTS];
	private Widget toggle;
	private Widget toggleIcon;
	private List<Integer> shown = new ArrayList<>();
	private boolean collapsed;
	/** The hotkeys of our own that differ from normal play: tap-to-drop or single-tap on, walk or interactions off. */
	private final Set<Integer> changed = new HashSet<>();

	MobileHotkeys(Executor later, IntPredicate pluginOn, IntConsumer togglePlugin)
	{
		this.later = later;
		this.pluginOn = pluginOn;
		this.togglePlugin = togglePlugin;
	}

	/**
	 * @param x the left edge, clear of the notch
	 * @param minY the first free row below the buttons above
	 * @param blockedTo rows above this are covered right now; the bar hides if it would be there
	 */
	void update(Client client, Widget frame, int x, int minY, int blockedTo)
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
			move(stones[i], x + (WIDTH - CELL) / 2, top, CELL, CELL);
			boolean inverted = plugin(id) == null && info.getIntValue(PARAM_INVERTED) == 1;
			stones[i].setSpriteId(selected(client, id) != inverted ? SPRITE_STONE_SELECTED : SPRITE_STONE);
			stones[i].setAction(0, info.getStringValue(PARAM_NAME));
			int width = info.getIntValue(PARAM_ICON_WIDTH);
			int iconHeight = info.getIntValue(PARAM_ICON_HEIGHT);
			move(icons[i], x + (WIDTH - width) / 2, top + (CELL - iconHeight) / 2, width, iconHeight);
			icons[i].setSpriteId(icon(client, id, info));
		}

		int top = y + shown.size() * PITCH;
		move(toggle, x, top, WIDTH, TOGGLE_HEIGHT);
		move(toggleIcon, x + (WIDTH - 33) / 2, top + 3, 33, 36);
		toggle.setSpriteId(collapsed ? SPRITE_TOGGLE_HIDDEN : SPRITE_TOGGLE);
		toggle.setAction(0, collapsed ? "Show hotkeys" : "Hide hotkeys");
		toggleIcon.setSpriteId(collapsed ? SPRITE_SHOW : SPRITE_HIDE);
		toggle.setHidden(false);
		toggleIcon.setHidden(false);
	}

	/** Hides the bar and goes back to normal play, since the buttons for that are gone. */
	void hide()
	{
		changed.clear();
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

	static void move(Widget widget, int x, int y, int width, int height)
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

	/** The player's own picks from the mobile app. */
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
		if (id >= TAP_TO_DROP && id <= TAG_NPCS && !picks.contains(id))
		{
			picks.add(id);
		}
	}

	/** For a feature this client doesn't have, the plugin that does the same job. Otherwise null. */
	private static String plugin(int id)
	{
		switch (id)
		{
			case MARK_TILES: return "Ground Markers";
			case GROUND_ITEMS: return "Ground Items";
			case TAG_NPCS: return "NPC Indicators";
			default: return null;
		}
	}

	private static String message(int id, boolean changed)
	{
		switch (id)
		{
			case TAP_TO_DROP: return changed ? "Tap-to-drop enabled!" : "Tap-to-drop disabled!";
			case SINGLE_TAP: return changed ? "Single-tap mode enabled!" : "Single-tap mode disabled!";
			case WALK: return changed ? "Walk disabled!" : "Walk enabled!";
			case INTERACTIONS: return changed ? "Interactions disabled!" : "Interactions enabled!";
			default: return null;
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
		if (message(id, false) != null)
		{
			if (!changed.remove(id))
			{
				changed.add(id);
			}
			client.addChatMessage(ChatMessageType.GAMEMESSAGE, "", message(id, changed.contains(id)), null);
		}
		else if (plugin(id) != null)
		{
			client.addChatMessage(ChatMessageType.GAMEMESSAGE, "",
				plugin(id) + (pluginOn.test(id) ? " disabled!" : " enabled!"), null);
			togglePlugin.accept(id);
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
			case SINGLE_TAP:
			case WALK:
			case INTERACTIONS:
				return changed.contains(id);
			case MARK_TILES:
			case GROUND_ITEMS:
			case TAG_NPCS:
				return pluginOn.test(id);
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

	boolean dropping()
	{
		return changed.contains(TAP_TO_DROP);
	}

	/** True if a tap should open the menu: single-tap mode is on and there is more to choose from than Cancel. */
	boolean tapOpensMenu(Client client)
	{
		return changed.contains(SINGLE_TAP) && client.getMenu().getMenuEntries().length > 2;
	}

	/** Applies walk, interactions and tap-to-drop to what is under the finger. */
	void sortMenu(Client client)
	{
		if (changed.isEmpty() || client.isMenuOpen())
		{
			return;
		}
		Menu menu = client.getMenu();
		MenuEntry[] entries = menu.getMenuEntries();
		if (changed.contains(WALK) || changed.contains(INTERACTIONS))
		{
			List<MenuEntry> kept = new ArrayList<>();
			for (MenuEntry entry : entries)
			{
				if (!(changed.contains(WALK) && entry.getType() == MenuAction.WALK
					|| changed.contains(INTERACTIONS) && inWorld(entry.getType())))
				{
					kept.add(entry);
				}
			}
			if (kept.size() != entries.length)
			{
				entries = kept.toArray(new MenuEntry[0]);
				menu.setMenuEntries(entries);
			}
		}
		if (changed.contains(TAP_TO_DROP))
		{
			dropFirst(menu, entries);
		}
	}

	/** Options on objects, NPCs, ground items, players and boats, but not Walk here. */
	private static boolean inWorld(MenuAction action)
	{
		int id = action.getId();
		return id >= MenuAction.ITEM_USE_ON_GAME_OBJECT.getId() && id <= MenuAction.GROUND_ITEM_FIFTH_OPTION.getId()
			|| id >= MenuAction.PLAYER_FIRST_OPTION.getId() && id <= MenuAction.PLAYER_EIGHTH_OPTION.getId()
			|| id >= MenuAction.WORLD_ENTITY_FIRST_OPTION.getId() && id <= MenuAction.WORLD_ENTITY_FIFTH_OPTION.getId()
			|| id >= MenuAction.GAME_OBJECT_FIFTH_OPTION.getId() && id <= MenuAction.EXAMINE_ITEM_GROUND.getId()
			|| action == MenuAction.EXAMINE_WORLD_ENTITY;
	}

	/** Makes Drop what a tap on an inventory item does. */
	private static void dropFirst(Menu menu, MenuEntry[] entries)
	{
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
