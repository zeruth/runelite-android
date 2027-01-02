// host-contract: args=build/compat-tests/awt/facts/text-component-api.txt patched-args=shadow
import java.awt.Color;
import java.net.URL;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.Enumeration;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;
import java.util.TreeSet;
import javax.swing.Action;
import javax.swing.JEditorPane;
import javax.swing.JFormattedTextField;
import javax.swing.JLabel;
import javax.swing.JPasswordField;
import javax.swing.JTextPane;
import javax.swing.SwingUtilities;
import javax.swing.event.HyperlinkEvent;
import javax.swing.text.AttributeSet;
import javax.swing.text.DateFormatter;
import javax.swing.text.DefaultEditorKit;
import javax.swing.text.DefaultFormatterFactory;
import javax.swing.text.MaskFormatter;
import javax.swing.text.NumberFormatter;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.Style;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledEditorKit;
import javax.swing.text.html.HTMLDocument;
import javax.swing.text.html.HTMLEditorKit;

/** JTextPane attributes, JEditorPane content types and links, JFormattedTextField formatters, JPasswordField. */
public class TestTextComponentApiContracts {
    public static void main(String[] args) throws Exception {
        ContractFacts facts = new ContractFacts(args);
        SwingUtilities.invokeAndWait(() -> {
            try {
                pane(facts);
                editor(facts);
                formatted(facts);
                password(facts);
            } catch (Exception e) {
                throw new AssertionError(e);
            }
        });
        facts.finish("TestTextComponentApiContracts");
    }

    static String attributes(AttributeSet set) {
        TreeSet<String> out = new TreeSet<>();
        for (Enumeration<?> e = set.getAttributeNames(); e.hasMoreElements();) {
            Object key = e.nextElement(), value = set.getAttribute(key);
            out.add(key + "=" + (value instanceof AttributeSet ? "{" + attributes((AttributeSet) value) + "}"
                : value instanceof Color ? Integer.toHexString(((Color) value).getRGB())
                : value instanceof java.awt.Component ? value.getClass().getSimpleName() : value));
        }
        return out.toString();
    }

    private static void pane(ContractFacts facts) throws Exception {
        JTextPane pane = new JTextPane();
        pane.setText("plain bold end\nsecond");
        SimpleAttributeSet bold = new SimpleAttributeSet();
        StyleConstants.setBold(bold, true);
        pane.select(6, 10);
        pane.setCharacterAttributes(bold, false);
        facts.fact("character attributes", attributes(pane.getCharacterAttributes()));
        pane.setCaretPosition(8);
        facts.fact("input attributes inside bold", attributes(pane.getInputAttributes()));
        pane.replaceSelection("XX");
        facts.fact("typed inside bold", attributes(pane.getStyledDocument().getCharacterElement(9).getAttributes()));
        pane.setCaretPosition(0);
        facts.fact("input attributes at the start", attributes(pane.getInputAttributes()));
        SimpleAttributeSet centred = new SimpleAttributeSet();
        StyleConstants.setAlignment(centred, StyleConstants.ALIGN_RIGHT);
        pane.setParagraphAttributes(centred, false);
        facts.fact("paragraph attributes", attributes(pane.getParagraphAttributes()));
        Style style = pane.addStyle("note", pane.getStyle("default"));
        StyleConstants.setItalic(style, true);
        pane.setLogicalStyle(style);
        facts.fact("logical style", pane.getLogicalStyle().getName() + " " + StyleConstants.isItalic(pane.getCharacterAttributes()));
        pane.removeStyle("note");
        facts.fact("removed style", pane.getStyle("note"));
        pane.setCaretPosition(3);
        pane.insertComponent(new JLabel("x"));
        pane.insertIcon(new javax.swing.ImageIcon(new java.awt.image.BufferedImage(3, 3, 2)));
        StringBuilder runs = new StringBuilder();
        for (int i = 0; i < pane.getDocument().getLength(); i = pane.getStyledDocument().getCharacterElement(i).getEndOffset()) {
            runs.append(i).append(attributes(pane.getStyledDocument().getCharacterElement(i).getAttributes()).replaceAll("icon=[^,\\]]*", "icon")).append('\n');
        }
        facts.fact("runs", runs);
        pane.select(0, 4);
        for (Action a : ((StyledEditorKit) pane.getEditorKit()).getActions()) {
            if (Arrays.asList("font-bold", "font-underline", "font-size-24", "center-justify").contains(a.getValue(Action.NAME))) {
                a.actionPerformed(new java.awt.event.ActionEvent(pane, 1001, null));
            }
        }
        facts.fact("after the styled kit's actions", attributes(pane.getStyledDocument().getCharacterElement(1).getAttributes()) + attributes(pane.getParagraphAttributes()));
        facts.outcome("plain kit in a text pane", () -> { pane.setEditorKit(new DefaultEditorKit()); return "accepted"; });
        facts.outcome("plain document in a text pane", () -> { pane.setDocument(new javax.swing.text.PlainDocument()); return "accepted"; });
    }

    private static void editor(ContractFacts facts) throws Exception {
        for (String type : new String[] {"text/plain", "text/html", "text/rtf", "application/rtf", "text/none"}) {
            facts.fact("kit for " + type, JEditorPane.getEditorKitClassNameForContentType(type));
            JEditorPane pane = new JEditorPane();
            pane.setContentType(type);
            facts.fact("content type " + type, pane.getContentType() + " " + pane.getEditorKit().getClass().getName() + " " + pane.getDocument().getClass().getName());
        }
        JEditorPane.registerEditorKitForContentType("text/x-contract", Kit.class.getName(), TestTextComponentApiContracts.class.getClassLoader());
        JEditorPane custom = new JEditorPane("text/x-contract; charset=utf-8", "body");
        facts.fact("registered kit", custom.getEditorKit().getClass().getName() + " " + custom.getContentType() + " " + custom.getText());

        JEditorPane html = new JEditorPane("text/html", "<html><body><p id='a'>See <a href='page.html#x' target='_top'>the page</a></p></body></html>");
        ((HTMLDocument) html.getDocument()).setBase(new URL("http://example.org/dir/"));
        html.setEditable(false);
        html.setSize(300, 100);
        List<String> links = new ArrayList<>();
        html.addHyperlinkListener(e -> links.add(e.getEventType() + " " + e.getURL() + " " + e.getDescription() + " " + (e.getSourceElement() != null)));
        int inside = html.getDocument().getText(0, html.getDocument().getLength()).indexOf("page") + 1;
        java.awt.Rectangle at = html.modelToView(inside);
        HTMLEditorKit.LinkController controller = new HTMLEditorKit.LinkController();
        controller.mouseClicked(new java.awt.event.MouseEvent(html, java.awt.event.MouseEvent.MOUSE_CLICKED, 0, 0, at.x + 1, at.y + at.height / 2, 1, false, java.awt.event.MouseEvent.BUTTON1));
        html.fireHyperlinkUpdate(new HyperlinkEvent(html, HyperlinkEvent.EventType.ENTERED, null, "by hand"));
        facts.fact("hyperlinks", links);

        java.nio.file.Path file = java.nio.file.Files.createTempFile("contract", ".html");
        java.nio.file.Files.write(file, "<html><head><title>T</title></head><body>paged <b>text</b></body></html>".getBytes("UTF-8"));
        JEditorPane paged = new JEditorPane();
        // Read the page on this thread, so the facts do not race the page loader.
        paged.setEditorKitForContentType("text/html", new HTMLEditorKit() {
            @Override public javax.swing.text.Document createDefaultDocument() {
                javax.swing.text.Document made = super.createDefaultDocument();
                ((javax.swing.text.AbstractDocument) made).setAsynchronousLoadPriority(-1);
                return made;
            }
        });
        paged.addPropertyChangeListener("page", e -> facts.fact("page event", e.getOldValue() + " " + (e.getNewValue() != null)));
        paged.setPage(file.toUri().toURL());
        facts.fact("page", paged.getContentType() + " " + paged.getPage().getPath().endsWith(".html") + " " + paged.getDocument().getText(0, paged.getDocument().getLength())
            + " " + paged.getDocument().getProperty(javax.swing.text.Document.TitleProperty));
        file.toFile().deleteOnExit(); // the pane leaves the stream to the collector
    }

    public static final class Kit extends DefaultEditorKit {
        private static final long serialVersionUID = 1L;
        @Override public String getContentType() { return "text/x-contract"; }
    }

    private static void formatted(ContractFacts facts) throws Exception {
        DecimalFormat format = new DecimalFormat("#,##0.##", DecimalFormatSymbols.getInstance(Locale.ROOT));
        NumberFormatter number = new NumberFormatter(format);
        number.setValueClass(Integer.class);
        number.setMinimum(0);
        number.setMaximum(5000);
        FocusField field = new FocusField(number);
        field.setValue(1234);
        facts.fact("number text", field.getText() + " " + field.isEditValid());
        for (String text : new String[] {"2,500", "9999", "abc", ""}) {
            field.setValue(1234);
            field.setText(text);
            facts.fact("valid " + text, field.isEditValid());
            facts.outcome("commit " + text, () -> { field.commitEdit(); return field.getValue() + " " + field.getValue().getClass().getSimpleName(); });
        }
        for (int behaviour : new int[] {JFormattedTextField.COMMIT, JFormattedTextField.COMMIT_OR_REVERT, JFormattedTextField.REVERT, JFormattedTextField.PERSIST}) {
            for (String text : new String[] {"77", "bad"}) {
                field.setFocusLostBehavior(behaviour);
                field.setValue(10);
                field.setText(text);
                field.lostFocus();
                facts.fact("focus lost " + behaviour + " " + text, field.getText() + " " + field.getValue());
            }
        }
        facts.outcome("bad behaviour", () -> { field.setFocusLostBehavior(9); return "accepted"; });

        MaskFormatter mask = new MaskFormatter("(###) UL-'#H");
        mask.setPlaceholderCharacter('_');
        JFormattedTextField masked = new JFormattedTextField(mask);
        facts.fact("empty mask", masked.getText());
        masked.setText("(123) Ab-#F");
        masked.commitEdit();
        facts.fact("masked", masked.getText() + " " + masked.getValue());
        masked.setCaretPosition(1);
        masked.replaceSelection("9");
        facts.fact("masked typing", masked.getText() + " " + masked.getCaretPosition());
        masked.replaceSelection("x");
        facts.fact("masked refusal", masked.getText() + " " + masked.getCaretPosition());
        mask.setValueContainsLiteralCharacters(false);
        facts.fact("mask without literals", mask.stringToValue("(123) Ab-#F") + " " + mask.valueToString("456Cd0"));
        facts.outcome("mask mismatch", () -> mask.stringToValue("nope"));

        SimpleDateFormat dates = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ROOT);
        dates.setTimeZone(TimeZone.getTimeZone("UTC"));
        JFormattedTextField date = new JFormattedTextField(new DefaultFormatterFactory(new DateFormatter(dates)));
        date.setValue(new Date(86400000L * 365));
        date.setCaretPosition(6);
        facts.fact("date", date.getText());
        Action increment = date.getActionMap().get("increment");
        facts.fact("has increment", increment != null);
        if (increment != null) increment.actionPerformed(new java.awt.event.ActionEvent(date, 1001, null));
        facts.fact("incremented", date.getText() + " [" + date.getSelectedText() + "]");
        facts.fact("default factories", new JFormattedTextField(5).getFormatter().getClass().getName() + " " + new JFormattedTextField("s").getFormatter().getClass().getName()
            + " " + new JFormattedTextField(new Date(0)).getFormatter().getClass().getName());
    }

    /** Takes focus events directly: a headless JDK's focus manager drops them. */
    private static final class FocusField extends JFormattedTextField {
        FocusField(JFormattedTextField.AbstractFormatter formatter) { super(formatter); }
        void lostFocus() { processFocusEvent(new java.awt.event.FocusEvent(this, java.awt.event.FocusEvent.FOCUS_LOST)); }
    }

    private static void password(ContractFacts facts) {
        JPasswordField field = new JPasswordField("secret", 10);
        facts.fact("password", new String(field.getPassword()) + " " + field.echoCharIsSet() + " " + (int) field.getEchoChar() + " " + field.getUIClassID());
        facts.fact("password actions", String.valueOf(field.getActionMap().get(DefaultEditorKit.copyAction) != null));
        field.setEchoChar('#');
        field.select(0, 6);
        field.cut();
        field.copy();
        facts.fact("cut refused", new String(field.getPassword()));
        field.setEchoChar((char) 0);
        facts.fact("echo off", field.echoCharIsSet());
        facts.fact("selected", field.getSelectedText());
    }
}
