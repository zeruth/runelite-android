// host-contract: args=build/compat-tests/awt/facts/rtf.txt patched-args=shadow
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Enumeration;
import java.util.TreeSet;
import javax.swing.text.AttributeSet;
import javax.swing.text.DefaultStyledDocument;
import javax.swing.text.Element;
import javax.swing.text.rtf.RTFEditorKit;

/** RTF read into a styled document and written back: text, runs and paragraphs are the JDK's. */
public class TestRtfContracts {
    private static final String RTF = "{\\rtf1\\ansi\\deff0{\\fonttbl{\\f0\\fswiss Dialog;}{\\f1\\froman Serif;}}{\\colortbl;\\red255\\green0\\blue0;\\red0\\green0\\blue255;}"
        + "{\\stylesheet{\\s1\\b Heading;}}\\pard\\qc\\f0\\fs24 Plain {\\b bold} {\\i italic} {\\cf1 red} {\\ul under}\\par\n"
        + "\\pard\\li360\\fi-180\\f1\\fs32 Second \\'e9 \\u8364? \\{brace\\}\\tab end\\par}";

    public static void main(String[] args) throws Exception {
        ContractFacts facts = new ContractFacts(args);
        RTFEditorKit kit = new RTFEditorKit();
        facts.fact("content type", kit.getContentType());
        DefaultStyledDocument doc = new DefaultStyledDocument();
        kit.read(new ByteArrayInputStream(RTF.getBytes(StandardCharsets.ISO_8859_1)), doc, 0);
        String first = describe(doc);
        facts.fact("read", first);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        kit.write(out, doc, 0, doc.getLength());
        facts.fact("written", out.toString("ISO-8859-1"));
        DefaultStyledDocument again = new DefaultStyledDocument();
        kit.read(new ByteArrayInputStream(out.toByteArray()), again, 0);
        facts.fact("read again", describe(again));
        facts.fact("same text", doc.getText(0, doc.getLength()).trim().equals(again.getText(0, again.getLength()).trim()));
        facts.outcome("not rtf", () -> {
            DefaultStyledDocument plain = new DefaultStyledDocument();
            kit.read(new ByteArrayInputStream("just text".getBytes("US-ASCII")), plain, 0);
            return plain.getText(0, plain.getLength());
        });
        facts.finish("TestRtfContracts");
    }

    private static String describe(DefaultStyledDocument doc) throws Exception {
        StringBuilder out = new StringBuilder();
        Element root = doc.getDefaultRootElement();
        for (int p = 0; p < root.getElementCount(); p++) {
            Element paragraph = root.getElement(p);
            out.append("P ").append(attributes(paragraph.getAttributes())).append('\n');
            for (int r = 0; r < paragraph.getElementCount(); r++) {
                Element run = paragraph.getElement(r);
                out.append("  ").append(doc.getText(run.getStartOffset(), run.getEndOffset() - run.getStartOffset())).append(' ').append(attributes(run.getAttributes())).append('\n');
            }
        }
        return out.toString();
    }

    private static String attributes(AttributeSet set) {
        TreeSet<String> out = new TreeSet<>();
        for (Enumeration<?> e = set.getAttributeNames(); e.hasMoreElements();) {
            Object key = e.nextElement(), value = set.getAttribute(key);
            out.add(key + "=" + (value instanceof javax.swing.text.Style ? "style " + ((javax.swing.text.Style) value).getName() : value));
        }
        return out.toString();
    }
}
