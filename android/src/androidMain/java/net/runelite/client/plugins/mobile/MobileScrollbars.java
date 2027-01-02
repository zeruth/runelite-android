package net.runelite.client.plugins.mobile;

import java.awt.Rectangle;
import java.util.function.IntConsumer;

/** Immutable scrollbar geometry published by the client thread for touch taps. */
public final class MobileScrollbars
{
    private static volatile Target[] targets = new Target[0];

    /** One notch of the game's own mouse wheel scrolling. */
    private static final int ARROW_STEP = 45;
    private static final int ARROW = 16;
    /** How far beside the bar, in the game's pixels, a drag still counts as on it. */
    private static final int REACH = 8;

    private MobileScrollbars() {}

    static final class Target
    {
        final Rectangle bounds;
        final double scaleY;
        final IntConsumer tap;

        Target(Rectangle bounds, double scaleY, IntConsumer tap)
        {
            this.bounds = bounds;
            this.scaleY = scaleY;
            this.tap = tap;
        }
    }

    static void publish(Target[] snapshot)
    {
        targets = snapshot;
    }

    public static boolean tap(int x, int y)
    {
        for (Target target : targets)
        {
            if (target.bounds.contains(x, y))
            {
                target.tap.accept((int) ((y - target.bounds.y) / target.scaleY));
                return true;
            }
        }
        return false;
    }

    /** Starts dragging the bar at this point, from anywhere between its arrows, or returns null. */
    public static Drag drag(int x, int y, int dx, int dy)
    {
        for (Target target : targets)
        {
            if (target.bounds.contains(x, y)) return new Drag(target);
        }
        if (Math.abs(dy) <= Math.abs(dx)) return null;
        for (Target target : targets)
        {
            Rectangle near = new Rectangle(target.bounds);
            near.grow((int) (REACH * target.scaleY), 0);
            if (near.contains(x, y)) return new Drag(target);
        }
        return null;
    }

    /** Keeps the middle of the thumb under the finger. */
    public static final class Drag
    {
        private final Target target;
        private int last = -1;

        private Drag(Target target)
        {
            this.target = target;
        }

        public void move(int y)
        {
            int height = (int) Math.round(target.bounds.height / target.scaleY);
            int next = (int) ((y - target.bounds.y) / target.scaleY);
            next = Math.max(ARROW, Math.min(height - ARROW - 1, next));
            if (next != last)
            {
                last = next;
                target.tap.accept(next);
            }
        }
    }

    static int scrollPosition(int y, int height, int contentHeight, int current)
    {
        int max = Math.max(0, contentHeight - height);
        if (max == 0) return 0;
        int next;
        if (y < ARROW) next = current - ARROW_STEP;
        else if (y >= height - ARROW) next = current + ARROW_STEP;
        else
        {
            int thumb = Math.max(8, (height - 32) * height / contentHeight);
            int track = height - 32 - thumb;
            next = track > 0 ? (y - 16 - thumb / 2) * max / track : current;
        }
        return Math.max(0, Math.min(max, next));
    }
}
