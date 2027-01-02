import java.awt.Color;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.image.BufferedImage;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;
import javax.swing.*;
import javax.swing.text.JTextComponent;

/** What the look and feel contracts ask of any look and feel: its defaults, its delegates, and that they paint. */
final class LookAndFeelFacts {
    private LookAndFeelFacts() {}

    static Map<String, JComponent> components() {
        Map<String, JComponent> all = new LinkedHashMap<>();
        // Synth's slider asks for the mouse position as it installs, which a headless JDK refuses.
        boolean sliders = !(UIManager.getLookAndFeel() instanceof javax.swing.plaf.synth.SynthLookAndFeel);
        for (JComponent c : new JComponent[] {new JButton("text"), new JToggleButton("text", true), new JCheckBox("check", true), new JRadioButton("radio", true),
            new JLabel("label"), new JPanel(), new JTextField("field"), new JPasswordField("pass"), new JFormattedTextField("formatted"), new JTextArea("area"),
            new JTextPane(), new JEditorPane(), new JComboBox<>(new String[] {"a", "b"}), new JList<>(new String[] {"a", "b"}), new JTable(3, 3),
            new JTable(1, 1).getTableHeader(), new JTree(), new JScrollBar(), new JScrollPane(new JTextArea("x")), new JViewport(), sliders ? new JSlider() : new JPanel(), new JProgressBar(),
            new JSpinner(), new JSplitPane(), new JTabbedPane(), new JToolBar(), new JToolTip(), new JSeparator(), new JMenuBar(), new JMenu("menu"),
            new JMenuItem("item"), new JCheckBoxMenuItem("check item"), new JRadioButtonMenuItem("radio item"), new JPopupMenu(), new JPopupMenu.Separator(),
            new JInternalFrame("frame", true, true, true, true), new JDesktopPane(), new JOptionPane("message"), new JRootPane(), sliders ? new JColorChooser() : new JPanel()}) {
            all.put(c.getClass().getName().replaceAll(".*\\.", ""), c);
        }
        ((JProgressBar) all.get("JProgressBar")).setValue(40);
        ((JProgressBar) all.get("JProgressBar")).setStringPainted(true);
        JSlider slider = (JSlider) all.get("JSlider");
        if (slider != null) {
            slider.setMajorTickSpacing(25);
            slider.setPaintTicks(true);
            slider.setPaintLabels(true);
        }
        JTabbedPane tabs = (JTabbedPane) all.get("JTabbedPane");
        tabs.addTab("one", new JLabel("first"));
        tabs.addTab("two", new JLabel("second"));
        ((JToolBar) all.get("JToolBar")).add(new JButton("tool"));
        ((JPopupMenu) all.get("JPopupMenu")).add("entry");
        ((JMenuBar) all.get("JMenuBar")).add(new JMenu("m"));
        ((JToolTip) all.get("JToolTip")).setTipText("tip");
        return all;
    }

    /** Every default's key, with the value where it does not depend on the installed fonts. */
    static void defaults(ContractFacts facts, UIDefaults defaults, String... ignored) {
        TreeMap<String, String> values = new TreeMap<>();
        // On Linux the JDK asks fontconfig for Nimbus's font and gets an installed one, such as DejaVu Sans;
        // on Windows, and always in the shadow, it is SansSerif. Only the JDK's own facts are translated.
        Font platform = facts.shadow() ? null : defaults.getFont("defaultFont");
        for (Object key : defaults.keySet().toArray()) {
            String name = String.valueOf(key);
            boolean skip = key instanceof Class || name.contains("@");
            for (String prefix : ignored) skip |= name.matches(prefix);
            if (skip) continue;
            Object value = defaults.get(key);
            if (platform != null && value instanceof Font && ((Font) value).getName().equals(platform.getName())) {
                value = new Font(Font.SANS_SERIF, ((Font) value).getStyle(), ((Font) value).getSize());
            }
            values.put(name, value(value));
        }
        for (Map.Entry<String, String> e : values.entrySet()) facts.fact("default " + e.getKey(), e.getValue());
    }

    static String value(Object v) {
        if (v == null) return "null";
        if (v instanceof Color) return "colour " + Integer.toHexString(((Color) v).getRGB());
        if (v instanceof Font) return "font " + ((Font) v).getName().toLowerCase(java.util.Locale.ROOT) + " " + ((Font) v).getStyle() + " " + ((Font) v).getSize();
        if (v instanceof Insets) { Insets i = (Insets) v; return "insets " + i.top + "," + i.left + "," + i.bottom + "," + i.right; }
        if (v instanceof Dimension) return "size " + ((Dimension) v).width + "x" + ((Dimension) v).height;
        if (v instanceof String || v instanceof Number || v instanceof Boolean || v instanceof Character) return v.toString();
        if (v instanceof Icon) return "icon " + ((Icon) v).getIconWidth() + "x" + ((Icon) v).getIconHeight();
        return v.getClass().isArray() ? "array" : "object";
    }

    static void delegates(ContractFacts facts) throws Exception {
        for (Map.Entry<String, JComponent> e : components().entrySet()) {
            Object ui = ui(e.getValue());
            facts.fact("delegate " + e.getKey(), (ui == null ? null : ui.getClass().getName()) + (e.getValue().getBorder() == null ? "" : " bordered") + " opaque=" + e.getValue().isOpaque()
                + (e.getValue() instanceof JTextComponent ? "" : " fg=" + value(e.getValue().getForeground()) + " bg=" + value(e.getValue().getBackground())));
        }
    }

    static Object ui(JComponent c) throws Exception {
        return c.getClass().getMethod("getUI").invoke(c);
    }

    /** Paints every component; one that leaves its picture untouched is named, a throwing one fails the run. */
    static String blank() {
        StringBuilder blank = new StringBuilder();
        for (Map.Entry<String, JComponent> e : components().entrySet()) {
            JComponent c = e.getValue();
            Dimension size = c.getPreferredSize();
            c.setSize(Math.max(40, size.width), Math.max(24, size.height));
            layout(c);
            BufferedImage image = new BufferedImage(c.getWidth(), c.getHeight(), BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = image.createGraphics();
            try {
                c.paint(g);
            } catch (RuntimeException failure) {
                throw new AssertionError(e.getKey() + " does not paint", failure);
            } finally {
                g.dispose();
            }
            boolean touched = false;
            for (int pixel : image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth())) touched |= pixel != 0;
            if (!touched) blank.append(e.getKey()).append(' ');
        }
        return blank.toString();
    }

    private static void layout(Container c) {
        c.doLayout();
        for (java.awt.Component child : c.getComponents()) if (child instanceof Container) layout((Container) child);
    }
}
