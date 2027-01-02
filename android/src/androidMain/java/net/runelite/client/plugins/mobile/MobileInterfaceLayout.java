package net.runelite.client.plugins.mobile;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.SpritePixels;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.JavaScriptCallback;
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

	/** True when the layout is showing. Call on the client thread, once per frame. */
	boolean update(Client client, boolean enabled, boolean chatOnTop)
	{
		if (!enabled || client.getGameState() != GameState.LOGGED_IN
			|| client.getTopLevelInterfaceId() != InterfaceID.TOPLEVEL_PRE_EOC || !loadSprites(client))
		{
			restore();
			return false;
		}

		Widget fixedLayer = client.getWidget(InterfaceID.ToplevelPreEoc.SIDE_STATIC_LAYER);
		Widget movableLayer = client.getWidget(InterfaceID.ToplevelPreEoc.SIDE_MOVABLE_LAYER);
		Widget panel = client.getWidget(InterfaceID.ToplevelPreEoc.SIDE_CONTAINER);
		Widget frame = movableLayer == null ? null : movableLayer.getParent();
		if (fixedLayer == null || panel == null || frame == null || frame.getHeight() <= 0)
		{
			restore();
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

		column(client, INNER, BORDER, true);
		column(client, OUTER, OUTER_X, !collapsed);
		expandStone(movableLayer);

		Widget chat = client.getWidget(InterfaceID.ToplevelPreEoc.CHAT_CONTAINER);
		// On a canvas too narrow for both, the chat would cover the minimap.
		if (chatOnTop && chat != null && frame.getWidth() >= CHAT_WIDTH + MAP_WIDTH)
		{
			place(chat, 0, 0, ABSOLUTE_START, ABSOLUTE_START, CHAT_WIDTH, CHAT_HEIGHT);
		}

		release(keep);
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
	void restore()
	{
		release(Collections.emptySet());
		if (expandIcon != null)
		{
			expandIcon.setHidden(true);
		}
	}

	private void release(Set<Widget> kept)
	{
		Iterator<Map.Entry<Widget, Placement>> iterator = owned.entrySet().iterator();
		while (iterator.hasNext())
		{
			Map.Entry<Widget, Placement> entry = iterator.next();
			if (!kept.contains(entry.getKey()))
			{
				entry.getValue().restore(entry.getKey());
				iterator.remove();
			}
		}
	}

	private void place(Widget widget, int x, int y, int xMode, int yMode, int width, int height)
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
			placement.apply(widget, desired);
		}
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

	private static void write(Widget w, int[] from, int[] to)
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
			w.revalidate();
		}
	}

	private static final class Placement
	{
		private final int[] original;
		private int[] applied;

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

		private void apply(Widget widget, int[] desired)
		{
			write(widget, applied, desired);
			applied = desired;
		}

		private void restore(Widget widget)
		{
			observe(read(widget));
			write(widget, applied, original);
		}
	}

	private static boolean loadSprites(Client client)
	{
		Map<Integer, SpritePixels> overrides = client.getSpriteOverrides();
		if (overrides.containsKey(SPRITE_GROUP) && overrides.containsKey(SPRITE_GROUP_COLLAPSED))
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
		if (stone == null)
		{
			return false;
		}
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
