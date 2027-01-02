// host-contract: args=build/compat-tests/awt/facts/html.txt patched-args=shadow
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.image.BufferedImage;
import java.io.StringReader;
import java.io.StringWriter;
import java.util.Enumeration;
import java.util.TreeSet;
import javax.swing.JButton;
import javax.swing.JEditorPane;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import javax.swing.plaf.basic.BasicHTML;
import javax.swing.text.AttributeSet;
import javax.swing.text.Element;
import javax.swing.text.StyleConstants;
import javax.swing.text.View;
import javax.swing.text.html.HTML;
import javax.swing.text.html.HTMLDocument;
import javax.swing.text.html.HTMLEditorKit;
import javax.swing.text.html.StyleSheet;

/** HTML through the real parser, document, style sheet and views: trees, attributes, output and label sizes. */
public class TestHtmlContracts {
    private static final String PAGE = "<html><head><title>A &amp; B</title><style>p.note { color: #ff8000; margin-left: 12 } b { color: green }</style></head>"
        + "<body bgcolor=#102030 text=white><!-- remark --><h1>Head</h1><p class=note>Some <b>bold</b>, <i>italic</i> &nbsp;&copy; &#8364; text<br>after"
        + "<p align=center>centre <font color=red size=5 face=Serif>big</font> <a href='x.html' name=n>link</a>"
        + "<ul><li>one<li>two <ol start=3><li>inner</ol></ul><table border=1 cellpadding=2 width=100%><tr><th>h</th><td colspan=2>c</td></tr><tr><td>1<td>2<td>3</table>"
        + "<pre>  kept\n   space</pre><hr><img src='none.png' width=10 height=12><form action=go><input type=text name=q value=v><input type=checkbox checked>"
        + "<select name=s><option>A<option selected>B</select><textarea rows=2 cols=5>area</textarea></form><span style='font-weight:bold; text-decoration: underline'>styled</span></body></html>";

    public static void main(String[] args) throws Exception {
        ContractFacts facts = new ContractFacts(args);
        SwingUtilities.invokeAndWait(() -> {
            try {
                run(facts);
            } catch (Exception e) {
                throw new AssertionError(e);
            }
        });
        facts.finish("TestHtmlContracts");
    }

    private static void run(ContractFacts facts) throws Exception {
        HTMLEditorKit kit = new HTMLEditorKit();
        HTMLDocument doc = (HTMLDocument) kit.createDefaultDocument();
        doc.setAsynchronousLoadPriority(-1);
        kit.read(new StringReader(PAGE), doc, 0);
        StringBuilder tree = new StringBuilder();
        dump(doc, doc.getDefaultRootElement(), 0, tree);
        facts.fact("element tree", tree);
        facts.fact("title", doc.getProperty(javax.swing.text.Document.TitleProperty));
        StringWriter written = new StringWriter();
        kit.write(written, doc, 0, doc.getLength());
        facts.fact("written", written);

        StyleSheet sheet = doc.getStyleSheet();
        StringBuilder resolved = new StringBuilder();
        for (int i = 0; i < doc.getLength(); i += 3) {
            AttributeSet a = doc.getCharacterElement(i).getAttributes();
            resolved.append(i).append(' ').append(Integer.toHexString(sheet.getForeground(a).getRGB())).append(' ').append(sheet.getFont(a).getStyle())
                .append(' ').append(sheet.getFont(a).getSize()).append(' ').append(StyleConstants.isUnderline(a)).append("; ");
        }
        facts.fact("resolved styles", resolved);
        facts.fact("rule", sheet.getRule("p.note").getAttribute(javax.swing.text.html.CSS.Attribute.COLOR));
        facts.fact("colours", StyleSheet.getIndexOfSize(14f) + " " + sheet.stringToColor("teal") + " " + sheet.stringToColor("#abc") + " " + sheet.stringToColor("rgb(1,2,3)"));
        facts.fact("tags", HTML.getAllTags().length + " " + HTML.getTag("blockquote") + " " + HTML.getAttributeKey("cellspacing"));

        Element body = doc.getElement(doc.getDefaultRootElement(), StyleConstants.NameAttribute, HTML.Tag.BODY);
        doc.insertBeforeEnd(body, "<p id='late'>added <b>late</b></p>");
        doc.insertAfterStart(body, "<div>first</div>");
        doc.setInnerHTML(doc.getElement("late"), "inner");
        doc.setOuterHTML(doc.getElement("late"), "<p id='swap'>outer</p>");
        tree.setLength(0);
        dump(doc, doc.getDefaultRootElement(), 0, tree);
        facts.fact("edited tree", tree);
        StringBuilder anchors = new StringBuilder();
        for (HTMLDocument.Iterator it = doc.getIterator(HTML.Tag.A); it.isValid(); it.next()) anchors.append(it.getStartOffset()).append('-').append(it.getEndOffset()).append(describe(it.getAttributes()));
        facts.fact("anchors", anchors);

        for (String text : new String[] {"<html>plain", "<html><b>bold</b> and <font color=red>red</font>", "<html>one<br>two<br><br>four",
            "<html><body style='width:80px'>wraps when the words do not fit", "<html><table><tr><td>a</td><td>bb</td></tr><tr><td>ccc</td><td>d</td></tr></table>",
            "<html><center>mid</center><p>para</p>", "<html><ul><li>item<li>item two</ul>", "<html><h2>h</h2><hr>", "<html>"}) {
            JLabel label = new JLabel(text) {
                @Override public FontMetrics getFontMetrics(Font f) { return new ContractFacts.FixedMetrics(f); }
            };
            label.setFont(new Font("Dialog", Font.PLAIN, 12));
            Dimension size = label.getPreferredSize();
            facts.fact("label " + text, size.width + "x" + size.height);
            View view = (View) label.getClientProperty(BasicHTML.propertyKey);
            StringBuilder views = new StringBuilder();
            views(view, 0, views);
            facts.fact("label views " + text, views);
            label.setSize(Math.max(1, size.width), Math.max(1, size.height));
            Graphics g = new BufferedImage(200, 200, BufferedImage.TYPE_INT_RGB).createGraphics();
            label.paint(g);
            g.dispose();
        }
        JLabel off = new JLabel();
        off.putClientProperty("html.disable", Boolean.TRUE);
        off.setText("<html>x");
        facts.fact("html.disable", off.getClientProperty(BasicHTML.propertyKey));
        facts.fact("button", new JButton("<html><b>b").getClientProperty(BasicHTML.propertyKey) != null);
        facts.fact("isHTMLString", BasicHTML.isHTMLString("<HTML>") + " " + BasicHTML.isHTMLString(" <html>") + " " + BasicHTML.isHTMLString("<htm"));

        JEditorPane pane = new JEditorPane("text/html", PAGE) {
            @Override public FontMetrics getFontMetrics(Font f) { return new ContractFacts.FixedMetrics(f); }
        };
        pane.setSize(300, 800);
        facts.fact("pane text", pane.getDocument().getText(0, pane.getDocument().getLength()));
        Graphics g = new BufferedImage(300, 800, BufferedImage.TYPE_INT_RGB).createGraphics();
        pane.paint(g);
        g.dispose();
        int table = pane.getDocument().getText(0, pane.getDocument().getLength()).indexOf("c\n1");
        facts.fact("table cell", ContractFacts.rect(pane.modelToView(1)) + (table >= 0));
    }

    static String describe(AttributeSet set) {
        TreeSet<String> out = new TreeSet<>();
        for (Enumeration<?> e = set.getAttributeNames(); e.hasMoreElements();) {
            Object key = e.nextElement(), value = set.getAttribute(key);
            String text = value instanceof AttributeSet ? describe((AttributeSet) value) : String.valueOf(value);
            out.add(key + "=" + (text.matches(".*@[0-9a-f]+.*") || value instanceof javax.swing.text.Document || value instanceof java.util.EventListener ? value.getClass().getSimpleName() : text));
        }
        return out.toString();
    }

    private static void dump(HTMLDocument doc, Element e, int depth, StringBuilder out) throws Exception {
        out.append(depth).append(' ').append(e.getName()).append(' ').append(e.getStartOffset()).append('-').append(e.getEndOffset()).append(' ');
        // The form model is a component-model object whose own toString differs; its class is enough.
        out.append(describe(e.getAttributes()).replaceAll("model=[^,\\]]*(\\[[^]]*\\])?", "model"));
        if (e.isLeaf()) out.append(' ').append(doc.getText(e.getStartOffset(), Math.min(doc.getLength(), e.getEndOffset()) - Math.min(doc.getLength(), e.getStartOffset())));
        out.append('\n');
        for (int i = 0; i < e.getElementCount(); i++) dump(doc, e.getElement(i), depth + 1, out);
    }

    private static void views(View v, int depth, StringBuilder out) {
        if (v == null) return;
        String type = v.getClass().getName();
        out.append(depth).append(' ').append(type.substring(type.lastIndexOf('.') + 1)).append(' ').append(v.getPreferredSpan(View.X_AXIS)).append('x').append(v.getPreferredSpan(View.Y_AXIS)).append('\n');
        for (int i = 0; i < v.getViewCount(); i++) views(v.getView(i), depth + 1, out);
    }
}
