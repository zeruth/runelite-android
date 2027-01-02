package net.runelite.client.plugins.mobile;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.runelite.api.Client;
import net.runelite.api.EnumComposition;
import net.runelite.api.Menu;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.StructComposition;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.JavaScriptCallback;
import net.runelite.api.widgets.Widget;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class MobileHotkeysTest
{
	private final Client client = mock(Client.class);
	private final Widget frame = mock(Widget.class);
	private final Menu menu = mock(Menu.class);
	private final Set<Integer> running = new HashSet<>();
	/** Stone and icon for each of the five slots, then the toggle and its icon. */
	private final List<Widget> widgets = new ArrayList<>();
	private final MobileHotkeys hotkeys = new MobileHotkeys(Runnable::run, running::contains,
		id -> { if (!running.remove(id)) running.add(id); });

	@Before
	public void setUp()
	{
		EnumComposition ids = mock(EnumComposition.class);
		when(ids.getIntValue(anyInt())).thenAnswer(c -> 1000 + (int) c.getArgument(0));
		when(client.getEnum(5607)).thenReturn(ids);
		when(client.getStructComposition(anyInt())).thenAnswer(c ->
		{
			StructComposition info = mock(StructComposition.class);
			when(info.getStringValue(1991)).thenReturn("name " + c.getArgument(0));
			when(info.getIntValue(anyInt())).thenReturn(30);
			return info;
		});
		when(frame.getHeight()).thenReturn(520);
		when(frame.createChild(anyInt(), anyInt())).thenAnswer(c ->
		{
			Widget child = mock(Widget.class);
			widgets.add(child);
			return child;
		});
		when(client.getMenu()).thenReturn(menu);
	}

	private void picks(int... ids)
	{
		for (int i = 0; i < ids.length; i++)
		{
			when(client.getVarbitValue(VarbitID.OSM_HOTKEY_0 + i)).thenReturn(ids[i]);
		}
	}

	private void update()
	{
		hotkeys.update(client, frame, 0, 126, 0);
	}

	private void tap(int widget)
	{
		ArgumentCaptor<Object> listener = ArgumentCaptor.forClass(Object.class);
		verify(widgets.get(widget), atLeastOnce()).setOnOpListener(listener.capture());
		((JavaScriptCallback) listener.getValue()).run(null);
	}

	private void assertNames(int... ids)
	{
		for (int i = 0; i < 5; i++)
		{
			verify(widgets.get(i * 2)).setHidden(i >= ids.length);
			if (i < ids.length)
			{
				verify(widgets.get(i * 2)).setAction(0, "name " + (1000 + ids[i]));
			}
		}
	}

	@Test
	public void defaultsWithoutPicks()
	{
		update();
		assertNames(1, 22, 21, 23);
	}

	@Test
	public void showsEveryPickInOrder()
	{
		picks(22, 1, 3, 4, 25);
		update();
		assertNames(22, 1, 3, 4, 25);
	}

	@Test
	public void pluginHotkeysSwitchThePluginAndShowItsState()
	{
		picks(1, 3, 24, 25);
		update();
		tap(4);
		assertEquals(Set.of(24), running);
		verify(client).addChatMessage(any(), any(), eq("Ground Items enabled!"), any());
		verify(widgets.get(4), never()).setSpriteId(5769);
		update();
		verify(widgets.get(4)).setSpriteId(5769);
		verify(widgets.get(2), never()).setSpriteId(5769);
		tap(4);
		assertTrue(running.isEmpty());
		// Switched on somewhere else, such as the plugin list.
		running.add(25);
		update();
		verify(widgets.get(6)).setSpriteId(5769);
		verify(client, never()).menuAction(anyInt(), anyInt(), any(), anyInt(), anyInt(), any(), any());
		verify(client, never()).runScript(any());
	}

	private MenuEntry entry(MenuAction type)
	{
		MenuEntry entry = mock(MenuEntry.class);
		when(entry.getType()).thenReturn(type);
		return entry;
	}

	private MenuEntry[] sorted()
	{
		clearInvocations(menu);
		hotkeys.sortMenu(client);
		ArgumentCaptor<MenuEntry[]> sorted = ArgumentCaptor.forClass(MenuEntry[].class);
		verify(menu).setMenuEntries(sorted.capture());
		return sorted.getValue();
	}

	@Test
	public void walkAndInteractionsFilterTheMenu()
	{
		MenuEntry cancel = entry(MenuAction.CANCEL), walk = entry(MenuAction.WALK);
		MenuEntry examine = entry(MenuAction.EXAMINE_OBJECT), attack = entry(MenuAction.NPC_SECOND_OPTION);
		MenuEntry button = entry(MenuAction.CC_OP);
		when(menu.getMenuEntries()).thenAnswer(c -> new MenuEntry[]{cancel, examine, walk, attack, button});
		picks(1, 4, 5);
		update();
		tap(2);
		assertArrayEquals(new MenuEntry[]{cancel, examine, attack, button}, sorted());
		tap(2);
		tap(4);
		assertArrayEquals(new MenuEntry[]{cancel, walk, button}, sorted());
	}

	@Test
	public void singleTapOpensMenusWithAChoice()
	{
		MenuEntry any = entry(MenuAction.CC_OP);
		when(menu.getMenuEntries()).thenReturn(new MenuEntry[]{any, any, any});
		picks(1, 2);
		update();
		assertFalse(hotkeys.tapOpensMenu(client));
		tap(2);
		assertTrue(hotkeys.tapOpensMenu(client));
		when(menu.getMenuEntries()).thenReturn(new MenuEntry[]{any, any});
		assertFalse(hotkeys.tapOpensMenu(client));
	}

	@Test
	public void tapToDropIsAlwaysThere()
	{
		picks(6, 7, 8, 9, 10);
		update();
		assertNames(1, 6, 7, 8, 9);
	}

	@Test
	public void tabsAndOrbs()
	{
		picks(1, 6, 22);
		when(client.getWidget(InterfaceID.Orbs.RUNBUTTON)).thenReturn(mock(Widget.class));
		update();
		tap(2);
		verify(client).runScript(915, 3);
		tap(4);
		verify(client).menuAction(-1, InterfaceID.Orbs.RUNBUTTON, MenuAction.CC_OP, 1, -1, "", "");
	}

	@Test
	public void dropMovesToTheTopOnlyWhileOn()
	{
		MenuEntry drop = mock(MenuEntry.class), use = mock(MenuEntry.class), cancel = mock(MenuEntry.class);
		when(drop.getOption()).thenReturn("Drop");
		when(drop.getParam1()).thenReturn(InterfaceID.Inventory.ITEMS);
		when(menu.getMenuEntries()).thenAnswer(c -> new MenuEntry[]{cancel, drop, use});
		update();
		hotkeys.sortMenu(client);
		verify(menu, never()).setMenuEntries(any());

		tap(0);
		hotkeys.sortMenu(client);
		ArgumentCaptor<MenuEntry[]> sorted = ArgumentCaptor.forClass(MenuEntry[].class);
		verify(menu).setMenuEntries(sorted.capture());
		assertSame(drop, sorted.getValue()[2]);
		assertSame(use, sorted.getValue()[1]);
		verify(drop).setType(MenuAction.CC_OP);

		clearInvocations(menu);
		when(client.isMenuOpen()).thenReturn(true);
		hotkeys.sortMenu(client);
		when(client.isMenuOpen()).thenReturn(false);
		hotkeys.hide();
		hotkeys.sortMenu(client);
		verify(menu, never()).setMenuEntries(any());
	}

	@Test
	public void staysClearOfTheNotch()
	{
		hotkeys.update(client, frame, 50, 126, 0);
		verify(widgets.get(0)).setOriginalX(59);
		verify(widgets.get(10)).setOriginalX(50);
	}

	@Test
	public void hidesUnderADialogue()
	{
		update();
		widgets.forEach(org.mockito.Mockito::clearInvocations);
		hotkeys.update(client, frame, 0, 126, 400);
		widgets.forEach(widget -> verify(widget).setHidden(true));
		assertEquals(12, widgets.size());
	}

	@Test
	public void toggleHidesTheSlots()
	{
		update();
		tap(10);
		clearInvocations(widgets.toArray());
		update();
		assertNames();
		verify(widgets.get(10)).setAction(0, "Show hotkeys");
	}
}
