package net.runelite.client.plugins.mobile;

import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.HashTable;
import net.runelite.api.SpritePixels;
import net.runelite.api.WidgetNode;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.VarClientID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.JavaScriptCallback;
import net.runelite.api.widgets.Widget;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class MobileInterfaceLayoutTest
{
	private static final int X = 0, WIDTH = 4, SPRITE = 8;

	/** x, y, x mode, y mode, width, height, width mode, height mode, sprite. */
	private static final class Box
	{
		final Widget widget = mock(Widget.class);
		final int[] v;

		Box(int... values)
		{
			v = values;
			when(widget.getOriginalX()).thenAnswer(c -> v[0]);
			when(widget.getOriginalY()).thenAnswer(c -> v[1]);
			when(widget.getXPositionMode()).thenAnswer(c -> v[2]);
			when(widget.getYPositionMode()).thenAnswer(c -> v[3]);
			when(widget.getOriginalWidth()).thenAnswer(c -> v[4]);
			when(widget.getOriginalHeight()).thenAnswer(c -> v[5]);
			when(widget.getWidthMode()).thenAnswer(c -> v[6]);
			when(widget.getHeightMode()).thenAnswer(c -> v[7]);
			when(widget.getSpriteId()).thenAnswer(c -> v[8]);
			when(widget.setOriginalX(anyInt())).thenAnswer(c -> set(0, c.getArgument(0)));
			when(widget.setOriginalY(anyInt())).thenAnswer(c -> set(1, c.getArgument(0)));
			when(widget.setXPositionMode(anyInt())).thenAnswer(c -> set(2, c.getArgument(0)));
			when(widget.setYPositionMode(anyInt())).thenAnswer(c -> set(3, c.getArgument(0)));
			when(widget.setOriginalWidth(anyInt())).thenAnswer(c -> set(4, c.getArgument(0)));
			when(widget.setOriginalHeight(anyInt())).thenAnswer(c -> set(5, c.getArgument(0)));
			when(widget.setWidthMode(anyInt())).thenAnswer(c -> set(6, c.getArgument(0)));
			when(widget.setHeightMode(anyInt())).thenAnswer(c -> set(7, c.getArgument(0)));
			when(widget.setSpriteId(anyInt())).thenAnswer(c -> set(8, c.getArgument(0)));
		}

		private Widget set(int i, int value)
		{
			v[i] = value;
			return widget;
		}
	}

	private final Client client = mock(Client.class);
	private final Map<Integer, Box> boxes = new HashMap<>();
	private final Map<Integer, int[]> before = new HashMap<>();
	private final Map<Integer, SpritePixels> overrides = new HashMap<>();
	private final Widget frame = mock(Widget.class);
	private final Widget icon = mock(Widget.class);
	private final List<Widget> column = new ArrayList<>();
	@SuppressWarnings("unchecked")
	private final HashTable<WidgetNode> open = mock(HashTable.class);
	private final Runnable keyboard = mock(Runnable.class);
	private final Runnable releaseChat = mock(Runnable.class);
	private final MobileInterfaceLayout layout = new MobileInterfaceLayout(Runnable::run, keyboard, releaseChat,
		id -> false, id -> { });

	@Before
	public void interface164()
	{
		add(InterfaceID.ToplevelPreEoc.SIDE_STATIC_LAYER, 0, 0, 2, 2, 231, 36, 0, 0, -1);
		add(InterfaceID.ToplevelPreEoc.SIDE_MOVABLE_LAYER, 198, 0, 2, 2, 231, 36, 0, 0, -1);
		add(InterfaceID.ToplevelPreEoc.SIDE_CONTAINER, 0, 36, 2, 2, 204, 275, 0, 0, -1);
		add(InterfaceID.ToplevelPreEoc.SIDE_STATIC, 0, 0, 2, 1, 198, 36, 0, 0, -1);
		add(InterfaceID.ToplevelPreEoc.SIDE_MOVABLE, 0, 0, 1, 1, 231, 36, 0, 0, -1);
		add(InterfaceID.ToplevelPreEoc.SIDE_STATIC_BACKGROUND, 0, 0, 2, 2, 231, 36, 0, 0, 1180);
		add(InterfaceID.ToplevelPreEoc.SIDE_MOVABLE_BACKGROUND, 0, 0, 0, 2, 231, 36, 0, 0, 1180);
		add(InterfaceID.ToplevelPreEoc.MAP_MINIMAP_GRAPHIC9, 0, 0, 2, 0, 182, 166, 0, 0, 1177);
		add(InterfaceID.ToplevelPreEoc.CHAT_CONTAINER, 0, 0, 0, 2, 519, 165, 0, 0, -1);
		for (int i = 0; i < 6; i++)
		{
			add(InterfaceID.ToplevelPreEoc.STONE7 + i, i * 33, 0, 2, 1, 33, 36, 0, 0, -1);
			add(InterfaceID.ToplevelPreEoc.STONE7 + 6 + i, i * 33, 0, 2, 1, 33, 36, 0, 0, 904);
		}
		for (int i = 0; i < 7; i++)
		{
			add(InterfaceID.ToplevelPreEoc.STONE0 + i, i * 33, 0, 0, 0, 33, 36, 0, 0, i == 3 ? 1181 : -1);
			add(InterfaceID.ToplevelPreEoc.ICON0 + i, i * 33, 0, 0, 0, 33, 36, 0, 0, 898);
		}
		add(InterfaceID.ToplevelPreEoc.STONE10, 2, 2, 2, 0, 26, 23, 0, 0, 542);
		add(InterfaceID.ToplevelPreEoc.ICON10, 2, 2, 2, 0, 26, 23, 0, 0, 542);
		add(InterfaceID.ToplevelPreEoc.HPBAR_HUD, 0, 0, 1, 1, 0, 0, 1, 1, -1);
		add(InterfaceID.ToplevelPreEoc.HUD_CONTAINER_FRONT, 0, 0, 0, 0, 215, 165, 1, 1, -1);
		add(InterfaceID.ToplevelPreEoc.HUD_CONTAINER_BACK, 0, 0, 0, 0, 215, 165, 1, 1, -1);
		add(InterfaceID.ToplevelPreEoc.OVERLAY_HUD, 0, 0, 1, 1, 0, 0, 1, 1, -1);
		add(InterfaceID.ToplevelPreEoc.XP_DROPS, 0, 0, 0, 0, 0, 0, 1, 1, -1);
		add(InterfaceID.Orbs.RUNENERGY_BACKING, 0, 0, 0, 0, 57, 34, 0, 0, 1071);
		add(InterfaceID.Orbs.RUNENERGY_TEXT, 4, 16, 0, 0, 23, 13, 0, 0, -1);
		add(InterfaceID.ToplevelPreEoc.NOTIFICATIONS, 0, 10, 1, 0, 178, 100, 0, 0, -1);
		add(InterfaceID.ToplevelPreEoc.SIDE_BACKGROUND, 0, 0, 1, 1, 2, 2, 1, 1, 897);
		add(InterfaceID.Chatbox.CONTROLS, 0, 0, 0, 2, 519, 23, 0, 0, -1);
		add(InterfaceID.Chatbox.CONTROLS_BACKGROUND, 0, 0, 0, 0, 0, 0, 1, 1, -1);
		for (int i = 0; i < 7; i++)
		{
			int tab = i == 0 ? InterfaceID.Chatbox.CHAT_ALL : InterfaceID.Chatbox.CHAT_GAME + (i - 1) * 4;
			add(tab, 3 + i * 62, 0, 0, 1, 56, 0, 0, 1, -1);
			add(tab + 1, 0, 1, 1, 2, 56, 22, 0, 0, i == 0 ? 3053 : 3051);
		}
		add(InterfaceID.Chatbox.REPORTABUSE, 3, 0, 2, 1, 79, 0, 0, 1, -1);
		add(InterfaceID.Chatbox.CHATAREA, 0, 0, 0, 0, 519, 23, 0, 1, -1);
		add(InterfaceID.Chatbox.CHAT_BACKGROUND, 0, 0, 0, 0, 0, 0, 1, 1, -1);
		add(InterfaceID.Chatbox.CHATDISPLAY, 0, 0, 1, 1, 14, 12, 1, 1, -1);
		boxes.forEach((id, box) ->
		{
			before.put(id, box.v.clone());
			when(client.getWidget((int) id)).thenReturn(box.widget);
		});
		Widget movable = box(InterfaceID.ToplevelPreEoc.SIDE_MOVABLE_LAYER).widget;
		when(movable.getParent()).thenReturn(frame);
		when(movable.createChild(anyInt(), anyInt())).thenReturn(icon);
		when(movable.getNoClickThrough()).thenReturn(true);
		when(frame.createChild(anyInt(), anyInt())).thenAnswer(c ->
		{
			Widget child = mock(Widget.class);
			column.add(child);
			return child;
		});
		when(client.getComponentTable()).thenReturn(open);
		when(frame.getHeight()).thenReturn(480);
		when(frame.getWidth()).thenReturn(900);
		when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
		when(client.getTopLevelInterfaceId()).thenReturn(InterfaceID.TOPLEVEL_PRE_EOC);
		when(client.getSpriteOverrides()).thenReturn(overrides);
		when(client.getSprites(any(), anyInt(), anyInt())).thenAnswer(c ->
		{
			int size = (int) c.getArgument(1) == 5767 ? 40 : 3;
			SpritePixels sprite = mock(SpritePixels.class);
			int[] pixels = new int[size * size];
			Arrays.fill(pixels, c.getArgument(1));
			when(sprite.getWidth()).thenReturn(size);
			when(sprite.getHeight()).thenReturn(size);
			when(sprite.getPixels()).thenReturn(pixels);
			return new SpritePixels[]{sprite};
		});
		when(client.createSpritePixels(any(), anyInt(), anyInt())).thenAnswer(c -> mock(SpritePixels.class));
	}

	private void add(int id, int... values)
	{
		boxes.put(id, new Box(values));
	}

	private Box box(int id)
	{
		return boxes.get(id);
	}

	private void assertAt(int id, int... expected)
	{
		assertArrayEquals(Integer.toHexString(id), expected, Arrays.copyOf(box(id).v, expected.length));
	}

	private void assertDesktop()
	{
		before.forEach((id, values) -> assertArrayEquals(Integer.toHexString(id), values, box(id).v));
	}

	@Test
	public void matchesInterface601()
	{
		assertTrue(layout.update(client, true, true));
		assertAt(InterfaceID.ToplevelPreEoc.SIDE_STATIC_LAYER, 0, 4, 2, 2, 85, 280);
		assertAt(InterfaceID.ToplevelPreEoc.SIDE_MOVABLE_LAYER, 0, 4, 2, 2, 85, 280);
		assertAt(InterfaceID.ToplevelPreEoc.SIDE_CONTAINER, 85, 4, 2, 2, 204, 275);
		assertAt(InterfaceID.ToplevelPreEoc.CHAT_CONTAINER, 0, 0, 0, 0, 519, 165);
		// 601: STONE3 is the first stone of TABS_LEFT, STONE11 the last of TABS_RIGHT.
		assertAt(InterfaceID.ToplevelPreEoc.STONE3, 3, 3, 0, 0, 40, 40, 0, 0, 5769);
		assertAt(InterfaceID.ToplevelPreEoc.ICON3, 6, 5, 0, 0, 33, 36, 0, 0, 898);
		assertAt(InterfaceID.ToplevelPreEoc.STONE11, 42, 237, 0, 0, 40, 40, 0, 0, -1);
	}

	@Test
	public void tallCanvasCentresTheTabs()
	{
		when(frame.getHeight()).thenReturn(503);
		layout.update(client, true, true);
		assertAt(InterfaceID.ToplevelPreEoc.SIDE_MOVABLE_LAYER, 0, 87, 2, 1, 85, 280);
		assertAt(InterfaceID.ToplevelPreEoc.SIDE_CONTAINER, 85, 87, 2, 1, 204, 275);
	}

	@Test
	public void turningOffRestoresEverything()
	{
		layout.update(client, true, true);
		layout.update(client, true, true);
		assertFalse(layout.update(client, false, true));
		assertDesktop();
		verify(icon).setHidden(true);
	}

	@Test
	public void secondFrameWritesNothing()
	{
		layout.update(client, true, true);
		org.mockito.Mockito.clearInvocations(box(InterfaceID.ToplevelPreEoc.SIDE_CONTAINER).widget);
		layout.update(client, true, true);
		verify(box(InterfaceID.ToplevelPreEoc.SIDE_CONTAINER).widget, never()).revalidate();
	}

	@Test
	public void gameWritesAreKeptForRestore()
	{
		layout.update(client, true, true);
		// The player opens another tab, and the game lays out its tabs again after a resize.
		box(InterfaceID.ToplevelPreEoc.STONE3).v[SPRITE] = -1;
		box(InterfaceID.ToplevelPreEoc.STONE4).v[SPRITE] = 1181;
		box(InterfaceID.ToplevelPreEoc.SIDE_MOVABLE_LAYER).v[X] = 12;
		layout.update(client, true, true);
		assertEquals(-1, box(InterfaceID.ToplevelPreEoc.STONE3).v[SPRITE]);
		assertEquals(5769, box(InterfaceID.ToplevelPreEoc.STONE4).v[SPRITE]);
		assertEquals(0, box(InterfaceID.ToplevelPreEoc.SIDE_MOVABLE_LAYER).v[X]);
		layout.restore(client);
		assertEquals(-1, box(InterfaceID.ToplevelPreEoc.STONE3).v[SPRITE]);
		assertEquals(1181, box(InterfaceID.ToplevelPreEoc.STONE4).v[SPRITE]);
		assertEquals(12, box(InterfaceID.ToplevelPreEoc.SIDE_MOVABLE_LAYER).v[X]);
	}

	@Test
	public void showLessHidesTheOuterColumn()
	{
		layout.update(client, true, true);
		ArgumentCaptor<Object> listener = ArgumentCaptor.forClass(Object.class);
		verify(icon).setOnOpListener(listener.capture());
		((JavaScriptCallback) listener.getValue()).run(null);
		layout.update(client, true, true);
		assertEquals(58, box(InterfaceID.ToplevelPreEoc.SIDE_STATIC_LAYER).v[WIDTH]);
		assertAt(InterfaceID.ToplevelPreEoc.SIDE_CONTAINER, 58, 4);
		assertEquals(0, box(InterfaceID.ToplevelPreEoc.STONE1).v[WIDTH]);
		assertEquals(40, box(InterfaceID.ToplevelPreEoc.STONE3).v[WIDTH]);
		layout.restore(client);
		assertDesktop();
	}

	private void tap(int button)
	{
		ArgumentCaptor<Object> listener = ArgumentCaptor.forClass(Object.class);
		verify(column.get(button * 2)).setOnOpListener(listener.capture());
		((JavaScriptCallback) listener.getValue()).run(null);
	}

	@Test
	public void tapsReachTheLowerTabLayer()
	{
		Widget movable = box(InterfaceID.ToplevelPreEoc.SIDE_MOVABLE_LAYER).widget;
		layout.update(client, true, true);
		verify(movable).setNoClickThrough(false);
		verify(box(InterfaceID.ToplevelPreEoc.SIDE_STATIC_LAYER).widget, never()).setNoClickThrough(false);
		layout.restore(client);
		verify(movable).setNoClickThrough(true);
	}

	@Test
	public void leftColumnButtons()
	{
		layout.update(client, true, true);
		assertEquals(6, column.size());
		assertEquals(0, box(InterfaceID.ToplevelPreEoc.STONE10).v[WIDTH]);
		tap(0);
		verify(client).runScript(915, 10);
		tap(1);
		verify(client).runScript(175, 1, 0);
		tap(2);
		verify(keyboard).run();
		layout.restore(client);
		column.forEach(widget -> verify(widget).setHidden(true));
	}

	@Test
	public void mobileChat()
	{
		layout.update(client, true, true);
		assertTrue(layout.ownsChat());
		assertAt(InterfaceID.Chatbox.CONTROLS, 0, 0, 2, 0, 461, 28);
		assertAt(InterfaceID.Chatbox.CHAT_ALL, 396, 0, 2, 0, 58, 28);
		assertAt(InterfaceID.Chatbox.CHAT_TRADE, 6, 0, 2, 0, 58, 28);
		assertEquals(5780, box(InterfaceID.Chatbox.CHAT_ALL_GRAPHIC).v[SPRITE]);
		assertEquals(5779, box(InterfaceID.Chatbox.CHAT_GAME_GRAPHIC).v[SPRITE]);
		assertAt(InterfaceID.Chatbox.CHATAREA, 0, 30, 2, 0, 519, 115);
		assertAt(InterfaceID.Chatbox.CHATDISPLAY, 7, 6, 2, 0, 447, 103);
		assertAt(InterfaceID.Chatbox.CONTROLS_BACKGROUND, 0, 0, 0, 0, 0, 0, 0, 0);
		layout.update(client, true, true);
		verify(client, times(1)).refreshChat();
		verify(releaseChat, times(1)).run();
		when(client.getVarbitValue(VarbitID.CHATBOX_TRANSPARENCY)).thenReturn(1);
		layout.update(client, true, true);
		assertAt(InterfaceID.Chatbox.CHATDISPLAY, 2, 0, 2, 0, 457, 115);
	}

	@Test
	public void gameWindowsStartBelowTheChat()
	{
		layout.update(client, true, true);
		assertAt(InterfaceID.ToplevelPreEoc.HPBAR_HUD, 58, 165, 0, 0, 58, 165, 1, 1);
		assertAt(InterfaceID.ToplevelPreEoc.HUD_CONTAINER_FRONT, 58, 165, 0, 0, 273, 165, 1, 1);
		assertAt(InterfaceID.ToplevelPreEoc.NOTIFICATIONS, 0, 175, 1, 0, 178, 100, 0, 0);
		when(client.getVarcIntValue(VarClientID.CHAT_VIEW)).thenReturn(1337);
		layout.update(client, true, true);
		assertAt(InterfaceID.ToplevelPreEoc.HUD_CONTAINER_FRONT, 58, 0, 0, 0, 273, 0, 1, 1);
		// Too narrow for a window beside the left buttons.
		when(frame.getWidth()).thenReturn(740);
		layout.update(client, true, true);
		assertAt(InterfaceID.ToplevelPreEoc.HUD_CONTAINER_FRONT, 0, 0, 0, 0, 215, 0, 1, 1);
		// With the chat at the bottom, the game's own space for it stays.
		layout.update(client, true, false);
		assertAt(InterfaceID.ToplevelPreEoc.HUD_CONTAINER_FRONT, 0, 0, 0, 0, 215, 165, 1, 1);
		layout.restore(client);
		assertDesktop();
	}

	@Test
	public void specialAttackBarFollowsItsPanel()
	{
		Widget panel = mock(Widget.class);
		when(panel.getWidth()).thenReturn(180);
		add(InterfaceID.CombatInterface.SP_EMPTY, 2, 0, 0, 1, 146, 28, 0, 0, -1);
		Box bar = box(InterfaceID.CombatInterface.SP_EMPTY);
		when(client.getWidget(InterfaceID.CombatInterface.SP_EMPTY)).thenReturn(bar.widget);
		when(bar.widget.getParent()).thenReturn(panel);
		when(bar.widget.getWidth()).thenReturn(146);
		layout.update(client, true, true);
		assertAt(InterfaceID.CombatInterface.SP_EMPTY, 2, 0, 0, 1, 4, 28, 1, 0);
		verify(client).runScript(187, 0);
		// The game fixes the width again, now the right one.
		bar.v[4] = 176;
		bar.v[6] = 0;
		when(bar.widget.getWidth()).thenReturn(176);
		layout.update(client, true, true);
		layout.update(client, true, true);
		assertAt(InterfaceID.CombatInterface.SP_EMPTY, 2, 0, 0, 1, 4, 28, 1, 0);
		verify(client).runScript(187, 0);
	}

	@Test
	public void promptsForTextAreRecognised()
	{
		assertEquals(false, MobileInterfaceLayout.prompting(client));
		Widget input = mock(Widget.class);
		when(client.getWidget(InterfaceID.Chatbox.MES_LAYER)).thenReturn(input);
		assertEquals(false, MobileInterfaceLayout.prompting(client));
		when(client.getVarcIntValue(VarClientID.MESLAYERMODE)).thenReturn(7);
		assertEquals(true, MobileInterfaceLayout.prompting(client));
		when(client.getVarcIntValue(VarClientID.MESLAYERMODE)).thenReturn(1);
		assertEquals(false, MobileInterfaceLayout.prompting(client));
		when(client.getVarcIntValue(VarClientID.MESLAYERMODE)).thenReturn(-3);
		assertEquals(false, MobileInterfaceLayout.prompting(client));
		when(client.getVarcIntValue(VarClientID.MESLAYERMODE)).thenReturn(7);
		when(input.isSelfHidden()).thenReturn(true);
		assertEquals(false, MobileInterfaceLayout.prompting(client));
	}

	private void open(int layer, int id)
	{
		WidgetNode node = mock(WidgetNode.class);
		when(node.getId()).thenReturn(id);
		when(open.get(layer)).thenReturn(node);
	}

	@Test
	public void worldMapGetsTheFullHeight()
	{
		when(frame.getHeight()).thenReturn(521);
		open(InterfaceID.ToplevelPreEoc.MAINMODAL, InterfaceID.BANKMAIN);
		layout.update(client, true, true);
		assertAt(InterfaceID.ToplevelPreEoc.HUD_CONTAINER_FRONT, 58, 165, 0, 0, 273, 165, 1, 1);
		open(InterfaceID.ToplevelPreEoc.FLOATER, InterfaceID.WORLDMAP);
		layout.update(client, true, true);
		assertAt(InterfaceID.ToplevelPreEoc.HUD_CONTAINER_FRONT, 58, 0, 0, 0, 273, 0, 1, 1);
		assertAt(InterfaceID.ToplevelPreEoc.CHAT_CONTAINER, 0, -165, 0, 0, 519, 165);
		when(open.get(InterfaceID.ToplevelPreEoc.FLOATER)).thenReturn(null);
		layout.update(client, true, true);
		assertAt(InterfaceID.ToplevelPreEoc.CHAT_CONTAINER, 0, 0, 0, 0, 519, 165);
	}

	@Test
	public void windowsCoverTheChatOnALowCanvas()
	{
		open(InterfaceID.ToplevelPreEoc.MAINMODAL, InterfaceID.BANKMAIN);
		layout.update(client, true, true);
		assertAt(InterfaceID.ToplevelPreEoc.HUD_CONTAINER_FRONT, 58, 0, 0, 0, 273, 0, 1, 1);
		// Typing an amount needs the chat.
		open(InterfaceID.Chatbox.CHATMODAL, 1);
		layout.update(client, true, true);
		assertAt(InterfaceID.ToplevelPreEoc.CHAT_CONTAINER, 0, 0, 0, 0, 519, 165);
	}

	@Test
	public void xpTrackerStaysAtTheTopBesideTheChat()
	{
		layout.update(client, true, true);
		assertAt(InterfaceID.ToplevelPreEoc.HUD_CONTAINER_BACK, 58, 0, 0, 0, 273, 0, 1, 1);
		assertAt(InterfaceID.ToplevelPreEoc.OVERLAY_HUD, 0, 165, 0, 0, 0, 165, 1, 1);
		// Too narrow for both, so it goes below the chat.
		when(frame.getWidth()).thenReturn(840);
		layout.update(client, true, true);
		assertAt(InterfaceID.ToplevelPreEoc.HUD_CONTAINER_BACK, 58, 165, 0, 0, 273, 165, 1, 1);
		assertAt(InterfaceID.ToplevelPreEoc.OVERLAY_HUD, 0, 0, 0, 0, 0, 0, 1, 1);
		layout.restore(client);
		assertDesktop();
	}

	@Test
	public void xpDropsReachTheMinimapAndOrbTextFollowsItsBackground()
	{
		Box xp = box(InterfaceID.ToplevelPreEoc.XP_DROPS), orb = box(InterfaceID.Orbs.RUNENERGY_BACKING);
		layout.update(client, true, true);
		assertEquals(5791, orb.v[8]);
		assertAt(InterfaceID.Orbs.RUNENERGY_TEXT, 3, 12, 0, 0, 23, 13);
		// What the game's mobile scripts write.
		xp.v[4] = 181;
		orb.v[8] = 5792;
		layout.update(client, true, true);
		assertEquals(0, xp.v[4]);
		assertEquals(5792, orb.v[8]);
		orb.v[8] = 5791;
		layout.update(client, true, true);
		assertEquals(5791, orb.v[8]);
		assertAt(InterfaceID.Orbs.RUNENERGY_TEXT, 3, 12, 0, 0, 23, 13);
		layout.restore(client);
		assertDesktop();
	}

	@Test
	public void leftSideStaysClearOfTheNotch()
	{
		layout.setNotch(50);
		layout.update(client, true, true);
		assertAt(InterfaceID.ToplevelPreEoc.CHAT_CONTAINER, 50, 0, 0, 0, 519, 165);
		assertAt(InterfaceID.ToplevelPreEoc.HUD_CONTAINER_FRONT, 108, 165, 0, 0, 323, 165, 1, 1);
		verify(column.get(0)).setOriginalX(50);
		assertEquals(new Rectangle(108, 480, 519, 0), layout.overlayAnchor());
		layout.update(client, true, false);
		assertEquals(null, layout.overlayAnchor());
	}

	@Test
	public void panelTurnsRed()
	{
		assertArrayEquals(new int[]{0, 0x632F2F, 0x540001}, MobileInterfaceLayout.redden(new int[]{0, 0x206464, 1}));
	}

	@Test
	public void loadingAnAreaKeepsTheLayout()
	{
		when(client.getGameState()).thenReturn(GameState.LOADING);
		assertFalse(layout.update(client, true, true));
		when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
		layout.update(client, true, true);
		when(client.getGameState()).thenReturn(GameState.LOADING);
		assertTrue(layout.update(client, true, true));
		assertEquals(85, box(InterfaceID.ToplevelPreEoc.SIDE_STATIC_LAYER).v[WIDTH]);
		assertFalse(layout.update(client, false, true));
		assertDesktop();
	}

	@Test
	public void closedChatHidesItsTabsAndReopensTheSameOne()
	{
		when(client.getVarcIntValue(VarClientID.CHAT_VIEW)).thenReturn(3);
		layout.update(client, true, true);
		when(client.getVarcIntValue(VarClientID.CHAT_VIEW)).thenReturn(1337);
		layout.update(client, true, true);
		assertEquals(0, box(InterfaceID.Chatbox.CONTROLS).v[WIDTH]);
		verify(column.get(4)).setHidden(true);
		tap(1);
		verify(client).runScript(175, 1, 3);
	}

	@Test
	public void chatClosesWithMobileBehaviourOn()
	{
		when(client.getVarbitValue(VarbitID.OSM_SIMULATE)).thenReturn(1);
		layout.update(client, true, true);
		tap(1);
		verify(client).setVarcIntValue(VarClientID.CHAT_VIEW, 1337);
		verify(client).runScript(923);
		verify(client, never()).runScript(175, 1, 0);
	}

	@Test
	public void dialogueGetsTheDesktopChatBack()
	{
		layout.update(client, true, true);
		when(open.get(InterfaceID.Chatbox.CHATMODAL)).thenReturn(mock(WidgetNode.class));
		layout.update(client, true, true);
		assertFalse(layout.ownsChat());
		for (int id : new int[]{InterfaceID.Chatbox.CONTROLS, InterfaceID.Chatbox.CHATAREA,
			InterfaceID.Chatbox.CHATDISPLAY, InterfaceID.ToplevelPreEoc.STONE10})
		{
			assertAt(id, before.get(id));
		}
		assertAt(InterfaceID.ToplevelPreEoc.CHAT_CONTAINER, 0, 0, 0, 0, 519, 165);
		column.forEach(widget -> verify(widget).setHidden(true));
	}

	@Test
	public void otherLayoutsAreLeftAlone()
	{
		when(client.getTopLevelInterfaceId()).thenReturn(InterfaceID.TOPLEVEL_OSRS_STRETCH);
		assertFalse(layout.update(client, true, true));
		assertDesktop();
	}

	@Test
	public void waitsForSprites()
	{
		when(client.getSprites(any(), anyInt(), anyInt())).thenReturn(null);
		assertFalse(layout.update(client, true, true));
		assertDesktop();
	}

	@Test
	public void chatStaysWhenOffOrTooNarrow()
	{
		layout.update(client, true, true);
		layout.update(client, true, false);
		assertAt(InterfaceID.ToplevelPreEoc.CHAT_CONTAINER, 0, 0, 0, 2, 519, 165);
		when(frame.getWidth()).thenReturn(600);
		layout.update(client, true, true);
		assertAt(InterfaceID.ToplevelPreEoc.CHAT_CONTAINER, 0, 0, 0, 2, 519, 165);
	}
}
