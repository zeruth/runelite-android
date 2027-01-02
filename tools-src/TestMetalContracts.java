// host-contract: args=build/compat-tests/awt/facts/metal.txt patched-args=shadow
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.plaf.metal.DefaultMetalTheme;
import javax.swing.plaf.metal.MetalLookAndFeel;
import javax.swing.plaf.metal.MetalTheme;
import javax.swing.plaf.metal.OceanTheme;

/** Metal under both of its themes: defaults, theme colours, delegates, and every component paints. */
public class TestMetalContracts {
    public static void main(String[] args) throws Exception {
        ContractFacts facts = new ContractFacts(args);
        SwingUtilities.invokeAndWait(() -> {
            try {
                for (MetalTheme theme : new MetalTheme[] {new DefaultMetalTheme(), new OceanTheme()}) {
                    MetalLookAndFeel.setCurrentTheme(theme);
                    UIManager.setLookAndFeel(new MetalLookAndFeel());
                    ContractFacts own = facts;
                    String name = theme.getName();
                    own.fact(name + " colours", Integer.toHexString(MetalLookAndFeel.getControl().getRGB()) + " " + Integer.toHexString(MetalLookAndFeel.getPrimaryControl().getRGB())
                        + " " + Integer.toHexString(MetalLookAndFeel.getControlDarkShadow().getRGB()) + " " + Integer.toHexString(MetalLookAndFeel.getTextHighlightColor().getRGB())
                        + " " + Integer.toHexString(MetalLookAndFeel.getMenuSelectedBackground().getRGB()) + " " + Integer.toHexString(MetalLookAndFeel.getSystemTextColor().getRGB()));
                    own.fact(name + " painted nothing", LookAndFeelFacts.blank());
                    java.util.TreeMap<String, String> values = new java.util.TreeMap<>();
                    javax.swing.UIDefaults defaults = UIManager.getLookAndFeelDefaults();
                    for (Object key : defaults.keySet().toArray()) {
                        if (!(key instanceof Class) && !String.valueOf(key).contains("@") && !DIFFERENT.contains(String.valueOf(key))) values.put(String.valueOf(key), LookAndFeelFacts.value(defaults.get(key)));
                    }
                    for (java.util.Map.Entry<String, String> e : values.entrySet()) own.fact(name + " default " + e.getKey(), e.getValue());
                }
                LookAndFeelFacts.delegates(facts);
            } catch (Exception e) {
                throw new AssertionError(e);
            }
        });
        facts.finish("TestMetalContracts");
    }

    /** Defaults that say what the host is, not what Metal is. */
    private static final java.util.Set<String> DIFFERENT = new java.util.HashSet<>(java.util.Arrays.asList(
        "AATextInfoPropertyKey")); // JDK 8's private key for what later JDKs keep under the RenderingHints keys
}
