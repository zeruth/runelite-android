// host-contract: args=build/compat-tests/awt/facts/flatlaf.txt patched-args=shadow classpath=flatlaf
import com.formdev.flatlaf.FlatLightLaf;
import java.awt.Component;
import java.awt.image.BufferedImage;
import java.util.Map;
import javax.swing.ImageIcon;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import net.runelite.client.ui.laf.RuneLiteLAF;

/**
 * FlatLaf and RuneLite's own look and feel over it, from the jar the app ships: both install, every
 * component gets the delegate it has on the desktop, and everything paints.
 */
public class TestFlatLafContracts {
    public static void main(String[] args) throws Exception {
        ContractFacts facts = new ContractFacts(args);
        SwingUtilities.invokeAndWait(() -> {
            try {
                facts.fact("FlatLightLaf installs", FlatLightLaf.setup() + " " + UIManager.getLookAndFeel().getClass().getName());
                describe(facts, "light");
                facts.fact("RuneLiteLAF installs", RuneLiteLAF.setup() + " " + UIManager.getLookAndFeel().getName());
                describe(facts, "RuneLite");
                sidebar(facts);
                iconButtons(facts);
            } catch (Exception e) {
                throw new AssertionError(e);
            }
        });
        facts.finish("TestFlatLafContracts");
    }

    private static void describe(ContractFacts facts, String laf) throws Exception {
        for (Map.Entry<String, JComponent> e : LookAndFeelFacts.components().entrySet()) {
            JComponent c = e.getValue();
            facts.fact(laf + " delegate " + e.getKey(), LookAndFeelFacts.ui(c).getClass().getName() + " fg=" + LookAndFeelFacts.value(c.getForeground()) + " bg=" + LookAndFeelFacts.value(c.getBackground())
                + " insets=" + c.getInsets() + " opaque=" + c.isOpaque());
        }
        facts.fact(laf + " painted nothing", LookAndFeelFacts.blank());
    }

    /** ClientUI's sidebar: tabs on the right with no text, where the pane keeps its own strip on Android. */
    private static void sidebar(ContractFacts facts) {
        JTabbedPane sidebar = new JTabbedPane(JTabbedPane.RIGHT);
        for (int i = 0; i < 3; i++) sidebar.addTab(null, new ImageIcon(new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB)), new JPanel(), "tip " + i);
        sidebar.setSize(300, 400);
        sidebar.doLayout();
        sidebar.setSelectedIndex(1);
        sidebar.doLayout();
        BufferedImage image = new BufferedImage(300, 400, BufferedImage.TYPE_INT_ARGB);
        sidebar.paint(image.createGraphics());
        Component page = sidebar.getSelectedComponent();
        java.awt.Rectangle tab = sidebar.getBoundsAt(2);
        facts.fact("sidebar", sidebar.indexAtLocation(tab.x + tab.width / 2, tab.y + tab.height / 2) + " " + sidebar.getToolTipTextAt(2)
            + " page left of the tabs: " + (page.getWidth() > 0 && page.getX() + page.getWidth() <= tab.x + tab.width) + " " + page.isVisible());
    }

    /** SwingUtil.removeButtonDecorations: the buttons of every plugin panel, styled by RuneLiteLAF.properties. */
    private static void iconButtons(ContractFacts facts) {
        for (String style : new String[] {"iconButton", "iconButton legacyIconButton"}) {
            for (javax.swing.AbstractButton b : new javax.swing.AbstractButton[] {new javax.swing.JButton(), new javax.swing.JToggleButton()}) {
                b.setIcon(new ImageIcon(new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB)));
                b.putClientProperty("FlatLaf.styleClass", style);
                b.setSize(b.getPreferredSize());
                BufferedImage image = new BufferedImage(60, 40, BufferedImage.TYPE_INT_ARGB);
                b.paint(image.createGraphics());
                int painted = 0;
                for (int argb : image.getRGB(0, 0, 60, 40, null, 0, 60)) if (argb != 0) painted++;
                facts.fact(style + " " + b.getClass().getSimpleName(), b.getPreferredSize() + " " + b.getInsets() + " border=" + (b.getBorder() == null ? null : b.getBorder().getClass().getName())
                    + " painted=" + painted);
            }
        }
    }
}
