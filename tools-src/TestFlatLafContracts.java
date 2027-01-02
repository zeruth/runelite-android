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
                infoPanel(facts);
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

    /** InfoPanel: its HTML sign-in line takes the component's font and colour, and a bare panel is dark. */
    private static void infoPanel(ContractFacts facts) {
        javax.swing.JEditorPane line = new javax.swing.JEditorPane();
        line.setEditable(false);
        line.setOpaque(false);
        line.setBorder(javax.swing.BorderFactory.createEmptyBorder());
        javax.swing.text.html.HTMLEditorKit kit = (javax.swing.text.html.HTMLEditorKit) line.getEditorKitForContentType("text/html");
        kit.getStyleSheet().addRule("a {color: #DDDDDD }");
        line.setForeground(java.awt.Color.WHITE);
        line.setFont(new java.awt.Font(java.awt.Font.DIALOG, java.awt.Font.PLAIN, 16));
        line.setContentType("text/html");
        line.setText("<a href=\"https://runelite.net\">Sign in</a> to sync settings to the cloud.");
        line.setSize(205, 100);
        line.getPreferredSize();
        javax.swing.text.html.HTMLDocument document = (javax.swing.text.html.HTMLDocument) line.getDocument();
        for (String word : new String[] {"Sign", "sync"}) {
            int at;
            try {
                at = document.getText(0, document.getLength()).indexOf(word);
            } catch (javax.swing.text.BadLocationException e) {
                throw new AssertionError(e);
            }
            javax.swing.text.AttributeSet style = document.getCharacterElement(at).getAttributes();
            java.awt.Font font = document.getStyleSheet().getFont(document.getStyleSheet().getViewAttributes(
                view(line.getUI().getRootView(line), at)));
            facts.fact("sign-in line " + word, font.getFamily() + " " + font.getSize() + " link="
                + style.isDefined(javax.swing.text.html.HTML.Tag.A) + " underline=" + javax.swing.text.StyleConstants.isUnderline(view(line.getUI().getRootView(line), at).getAttributes())
                + " " + LookAndFeelFacts.value(document.getStyleSheet().getForeground(view(line.getUI().getRootView(line), at).getAttributes())));
        }

        facts.fact("sign-in line rows", Math.round(line.getPreferredSize().height / (float) line.getFontMetrics(line.getFont()).getHeight()));
        facts.fact("bare panel", LookAndFeelFacts.value(new JPanel().getBackground()));
    }

    private static javax.swing.text.View view(javax.swing.text.View from, int at) {
        for (int i = 0; i < from.getViewCount(); i++) {
            javax.swing.text.View child = from.getView(i);
            if (child.getStartOffset() <= at && at < child.getEndOffset()) return view(child, at);
        }
        return from;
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
