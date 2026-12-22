package net.runelite.client.ui;

import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import javax.swing.JPanel;
import net.runelite.api.Client;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.config.RuneLiteConfig;
import net.runelite.client.eventbus.EventBus;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;

public class SidebarHeadlessTest
{
	@Test
	public void pluginPanelRemainsDetachedInHeadlessChrome()
	{
		Client client = mock(Client.class);
		RuneLiteConfig config = mock(RuneLiteConfig.class);
		ClientToolbarPanel toolbarPanel = mock(ClientToolbarPanel.class);
		ConfigManager configManager = mock(ConfigManager.class);
		EventBus eventBus = new EventBus();

		Sidebar sidebar = new Sidebar(client, config, toolbarPanel, configManager, eventBus);
		sidebar.setVisible(false);

		PluginPanel pluginPanel = new PluginPanel(false)
		{
		};
		JPanel wrapped = pluginPanel.getWrappedPanel();
		wrapped.setVisible(true);
		Rectangle hostBounds = new Rectangle(0, 0, 240, 600);
		wrapped.setBounds(hostBounds);

		NavigationButton nav = NavigationButton.builder()
			.tooltip("Quest Helper")
			.icon(new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB))
			.panel(pluginPanel)
			.build();

		sidebar.add(nav);
		sidebar.setBounds(0, 0, 0, 600);
		sidebar.doLayout();

		if (ClientUI.HEADLESS_CHROME)
		{
			assertNull("Headless chrome must not parent plugin panels under hidden Sidebar", wrapped.getParent());
			assertTrue("Sidebar layout must not hide Compose-hosted plugin panel", wrapped.isVisible());
			assertEquals("Sidebar layout must not clobber Compose-hosted panel bounds", hostBounds, wrapped.getBounds());
		}
		else
		{
			assertSame(sidebar, wrapped.getParent());
		}

		sidebar.remove(nav);
	}
}
