package net.runelite.client.plugins.mobile;

import java.util.function.Consumer;

/** Small bridge between RuneLite configuration and the Android activity lifecycle. */
public final class MobileDisplaySettings
{
	private static volatile Consumer<Boolean> listener;
	private static volatile Boolean portrait;
	/** Left edge and width of the game on screen, in device pixels. */
	private static volatile int[] gameArea;
	private MobileDisplaySettings() {}
	public static void setGameArea(int left, int width) { gameArea = new int[]{left, width}; }
	/** How much of the game's left side the camera notch covers, in the game's own pixels. */
	static int notch(int insetLeft, int gameWidth)
	{
		int[] area = gameArea;
		if (area == null || area[1] <= 0 || insetLeft <= area[0])
		{
			return 0;
		}
		return (int) Math.ceil((insetLeft - area[0]) * (double) gameWidth / area[1]);
	}
	public static void attach(Consumer<Boolean> next)
	{
		listener = next;
		Boolean saved = portrait;
		if (saved != null) next.accept(saved);
	}
	public static void detach() { listener = null; }
	public static void setPortrait(boolean value)
	{
		portrait = value;
		Consumer<Boolean> current = listener;
		if (current != null) current.accept(value);
	}
}
