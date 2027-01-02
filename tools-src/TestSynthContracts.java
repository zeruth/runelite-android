// host-contract: args=build/compat-tests/awt/facts/synth.txt patched-args=shadow
import java.awt.Font;
import java.awt.Graphics;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.plaf.synth.ColorType;
import javax.swing.plaf.synth.Region;
import javax.swing.plaf.synth.SynthConstants;
import javax.swing.plaf.synth.SynthContext;
import javax.swing.plaf.synth.SynthLookAndFeel;
import javax.swing.plaf.synth.SynthPainter;
import javax.swing.plaf.synth.SynthStyle;

/** A Synth look and feel from XML: resolved colours, fonts and insets, and the painter calls a paint makes. */
public class TestSynthContracts {
    static final List<String> CALLS = new ArrayList<>();

    private static final String XML = "<synth><style id='base'><opaque value='TRUE'/><font name='Dialog' size='14'/>"
        + "<state><color value='#101820' type='BACKGROUND'/><color value='WHITE' type='FOREGROUND'/><color value='#f0f0f0' type='TEXT_FOREGROUND'/></state></style>"
        + "<bind style='base' type='region' key='.*'/>"
        + "<style id='button' clone='base'><insets top='3' left='5' bottom='7' right='9'/><property key='Button.textShiftOffset' type='integer' value='2'/>"
        + "<object id='painter' class='TestSynthContracts$Recorder'/><painter method='buttonBackground' idref='painter'/><painter method='buttonBorder' idref='painter'/>"
        + "<state value='PRESSED'><color value='#ff0000' type='BACKGROUND'/><font name='Dialog' size='14' style='BOLD'/></state>"
        + "<state value='DISABLED'><color value='#808080' type='TEXT_FOREGROUND'/></state></style>"
        + "<bind style='button' type='region' key='Button'/>"
        + "<style id='named' clone='base'><state><color value='GREEN' type='TEXT_FOREGROUND'/></state></style><bind style='named' type='name' key='special.*'/></synth>";

    public static class Recorder extends SynthPainter {
        @Override public void paintButtonBackground(SynthContext c, Graphics g, int x, int y, int w, int h) { record("background", c, x, y, w, h); }
        @Override public void paintButtonBorder(SynthContext c, Graphics g, int x, int y, int w, int h) { record("border", c, x, y, w, h); }
        private static void record(String what, SynthContext c, int x, int y, int w, int h) {
            CALLS.add(what + " " + c.getRegion() + " " + c.getComponentState() + " " + x + "," + y + " " + w + "x" + h);
        }
    }

    public static void main(String[] args) throws Exception {
        ContractFacts facts = new ContractFacts(args);
        SwingUtilities.invokeAndWait(() -> {
            try {
                SynthLookAndFeel synth = new SynthLookAndFeel();
                synth.load(new ByteArrayInputStream(XML.getBytes("UTF-8")), TestSynthContracts.class);
                UIManager.setLookAndFeel(synth);
                facts.fact("look and feel", synth.getID() + " " + synth.getName() + " " + synth.isNativeLookAndFeel());
                JButton button = new JButton("press");
                JLabel label = new JLabel("label");
                JLabel named = new JLabel("named");
                named.setName("special one");
                SwingUtilities.updateComponentTreeUI(named);
                describe(facts, "button", button, Region.BUTTON);
                describe(facts, "label", label, Region.LABEL);
                describe(facts, "named label", named, Region.LABEL);
                facts.fact("button insets", button.getInsets());
                button.setSize(90, 30);
                Graphics g = new BufferedImage(90, 30, BufferedImage.TYPE_INT_RGB).createGraphics();
                button.paint(g);
                button.getModel().setArmed(true);
                button.getModel().setPressed(true);
                button.paint(g);
                button.getModel().setPressed(false);
                button.setEnabled(false);
                button.paint(g);
                g.dispose();
                facts.fact("painter calls", CALLS);
                LookAndFeelFacts.delegates(facts);
                facts.fact("painted nothing", LookAndFeelFacts.blank());
                facts.outcome("bad XML", () -> { new SynthLookAndFeel().load(new ByteArrayInputStream("<synth><style/></synth>".getBytes("UTF-8")), TestSynthContracts.class); return "loaded"; });
            } catch (Exception e) {
                throw new AssertionError(e);
            }
        });
        facts.finish("TestSynthContracts");
    }

    private static void describe(ContractFacts facts, String name, JComponent c, Region region) {
        SynthStyle style = SynthLookAndFeel.getStyle(c, region);
        for (int state : new int[] {SynthConstants.ENABLED, SynthConstants.ENABLED | SynthConstants.PRESSED, SynthConstants.DISABLED}) {
            SynthContext context = new SynthContext(c, region, style, state);
            Font font = style.getFont(context);
            facts.fact(name + " in state " + state, LookAndFeelFacts.value(style.getColor(context, ColorType.BACKGROUND)) + " " + LookAndFeelFacts.value(style.getColor(context, ColorType.TEXT_FOREGROUND))
                + " " + font.getSize() + " " + font.getStyle() + " " + style.getInsets(context, null) + " " + style.isOpaque(context) + " " + style.getInt(context, "Button.textShiftOffset", -1));
        }
    }
}
