// host-contract: args=build/compat-tests/awt/facts/nimbus.txt patched-args=shadow
import java.awt.Color;
import java.util.Map;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import javax.swing.UIDefaults;
import javax.swing.UIManager;
import javax.swing.plaf.nimbus.NimbusLookAndFeel;

/** Nimbus: the defaults and derived colours, Synth delegates with a Nimbus style, and every component paints. */
public class TestNimbusContracts {
    public static void main(String[] args) throws Exception {
        ContractFacts facts = new ContractFacts(args);
        SwingUtilities.invokeAndWait(() -> {
            try {
                UIManager.setLookAndFeel("javax.swing.plaf.nimbus.NimbusLookAndFeel");
                UIDefaults defaults = UIManager.getLookAndFeelDefaults();
                for (String name : new String[] {"nimbusBase", "nimbusBlueGrey", "control", "nimbusFocus", "nimbusSelectionBackground", "nimbusBorder", "info", "text"}) {
                    facts.fact("colour " + name, LookAndFeelFacts.value(UIManager.getColor(name)));
                }
                LookAndFeelFacts.defaults(facts, defaults, "AATextInfoPropertyKey"); // JDK 8's private key
                NimbusLookAndFeel nimbus = (NimbusLookAndFeel) UIManager.getLookAndFeel();
                Color derived = nimbus.getDerivedColor("nimbusBase", 0.1f, -0.2f, 0.1f, -30, false);
                facts.fact("derived", Integer.toHexString(derived.getRGB()));
                UIManager.put("nimbusBase", new Color(200, 40, 40));
                facts.fact("derived after a change", Integer.toHexString(derived.getRGB()) + " " + LookAndFeelFacts.value(UIManager.getColor("nimbusSelection")));
                UIManager.put("nimbusBase", null);
                LookAndFeelFacts.delegates(facts);
                for (Map.Entry<String, JComponent> e : LookAndFeelFacts.components().entrySet()) {
                    facts.fact("style " + e.getKey(), NimbusLookAndFeel.getStyle(e.getValue(), NimbusLookAndFeel.getRegion(e.getValue())).getClass().getName());
                }
                facts.fact("painted nothing", LookAndFeelFacts.blank());
            } catch (Exception e) {
                throw new AssertionError(e);
            }
        });
        facts.finish("TestNimbusContracts");
    }
}
