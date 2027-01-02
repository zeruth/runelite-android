package net.runelite.client.plugins.mobile;

import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.gameval.VarbitID;

/**
 * Holds the game's own "simulate mobile" setting on, so its interface scripts choose their mobile versions.
 * Only this client's copy of the value changes; nothing is sent, and the client type stays what it was.
 */
final class MobileSimulation
{
	/** Lays out the chat from scratch, for whichever version the setting now asks for. */
	static final int SCRIPT_CHAT_LAYOUT = 113;

	/** True if this class turned the setting on, so a value the game set itself is left alone. */
	private boolean applied;
	private boolean paused;

	/** Call on the client thread, once per frame: the server's next update of the setting turns it off again. */
	void update(Client client, boolean enabled)
	{
		GameState state = client.getGameState();
		if (enabled ? state != GameState.LOGGED_IN : !applied || state == GameState.LOADING)
		{
			return;
		}
		int wanted = enabled ? 1 : 0;
		applied |= enabled && client.getVarbitValue(VarbitID.OSM_SIMULATE) == 0;
		if (applied && client.getVarbitValue(VarbitID.OSM_SIMULATE) != wanted)
		{
			client.setVarbit(VarbitID.OSM_SIMULATE, wanted);
			if (state == GameState.LOGGED_IN)
			{
				client.runScript(SCRIPT_CHAT_LAYOUT);
			}
		}
		applied &= enabled;
		paused = false;
	}

	/** Turns the setting off while one script runs, for an interface whose desktop version is the better one. */
	void pause(Client client)
	{
		if (applied && client.getVarbitValue(VarbitID.OSM_SIMULATE) == 1)
		{
			client.setVarbit(VarbitID.OSM_SIMULATE, 0);
			paused = true;
		}
	}

	void resume(Client client)
	{
		if (paused)
		{
			client.setVarbit(VarbitID.OSM_SIMULATE, 1);
			paused = false;
		}
	}
}
