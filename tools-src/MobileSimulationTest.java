package net.runelite.client.plugins.mobile;

import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.gameval.VarbitID;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class MobileSimulationTest
{
	private final Client client = mock(Client.class);
	private final MobileSimulation simulation = new MobileSimulation();
	private int value;

	@Before
	public void loggedIn()
	{
		when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
		when(client.getVarbitValue(VarbitID.OSM_SIMULATE)).thenAnswer(c -> value);
		doAnswer(c -> value = c.getArgument(1)).when(client).setVarbit(eq(VarbitID.OSM_SIMULATE), anyInt());
	}

	@Test
	public void offTouchesNothing()
	{
		simulation.update(client, false);
		verify(client, never()).setVarbit(anyInt(), anyInt());
		verify(client, never()).runScript(any());
	}

	@Test
	public void pausesForOneScript()
	{
		simulation.pause(client);
		simulation.resume(client);
		assertEquals(0, value);
		simulation.update(client, true);
		simulation.pause(client);
		assertEquals(0, value);
		simulation.resume(client);
		assertEquals(1, value);
		verify(client, times(1)).runScript(MobileSimulation.SCRIPT_CHAT_LAYOUT);
	}

	@Test
	public void setsOnceAndClears()
	{
		simulation.update(client, true);
		simulation.update(client, true);
		assertEquals(1, value);
		verify(client, times(1)).runScript(MobileSimulation.SCRIPT_CHAT_LAYOUT);
		simulation.update(client, false);
		simulation.update(client, false);
		assertEquals(0, value);
		verify(client, times(2)).runScript(MobileSimulation.SCRIPT_CHAT_LAYOUT);
	}

	@Test
	public void setsAgainAfterTheServerClearsIt()
	{
		simulation.update(client, true);
		value = 0;
		simulation.update(client, true);
		assertEquals(1, value);
	}

	@Test
	public void leavesTheGamesOwnValue()
	{
		value = 1;
		simulation.update(client, true);
		simulation.update(client, false);
		assertEquals(1, value);
		verify(client, never()).setVarbit(anyInt(), anyInt());
	}

	@Test
	public void loadingKeepsIt()
	{
		simulation.update(client, true);
		when(client.getGameState()).thenReturn(GameState.LOADING);
		simulation.update(client, false);
		assertEquals(1, value);
		when(client.getGameState()).thenReturn(GameState.LOGIN_SCREEN);
		simulation.update(client, false);
		assertEquals(0, value);
		verify(client, times(1)).runScript(MobileSimulation.SCRIPT_CHAT_LAYOUT);
	}
}
