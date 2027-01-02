// host-contract: args=build/compat-tests/awt/facts/text-view.txt patched-args=shadow
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.JTextPane;
import javax.swing.text.DefaultHighlighter;
import javax.swing.text.JTextComponent;
import javax.swing.text.Position;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;
import javax.swing.text.TabSet;
import javax.swing.text.TabStop;
import javax.swing.text.Utilities;
import javax.swing.text.View;

/** The view tree over plain and styled documents: spans, breaks, modelToView and viewToModel as the JDK's. */
public class TestTextViewContracts {
    private static final String TEXT = "The quick brown fox\tjumps\nover the lazy dog, again and again until the line wraps.\n\nLast";

    public static void main(String[] args) throws Exception {
        ContractFacts facts = new ContractFacts(args);
        for (int mode = 0; mode < 3; mode++) {
            JTextArea area = new JTextArea() {
                @Override public FontMetrics getFontMetrics(Font f) { return new ContractFacts.FixedMetrics(f); }
            };
            area.setFont(new ContractFacts.FixedMetrics.FixedFont(area.getFont())); // the tab width is the font's own
            area.setLineWrap(mode > 0);
            area.setWrapStyleWord(mode == 2);
            area.setBorder(null);
            area.setMargin(null);
            area.setText(TEXT);
            area.setSize(150, 400);
            describe(facts, new String[] {"plain", "wrap", "wrap words"}[mode], area);
        }
        JTextField field = new JTextField("some text that is longer than the field") {
            @Override public FontMetrics getFontMetrics(Font f) { return new ContractFacts.FixedMetrics(f); }
        };
        field.setBorder(null);
        field.setSize(100, 20);
        describe(facts, "field", field);

        JTextPane pane = new JTextPane() {
            @Override public FontMetrics getFontMetrics(Font f) { return new ContractFacts.FixedMetrics(f); }
        };
        pane.setBorder(null);
        pane.setMargin(null);
        pane.setText(TEXT);
        StyledDocument doc = pane.getStyledDocument();
        SimpleAttributeSet bold = new SimpleAttributeSet();
        StyleConstants.setBold(bold, true);
        StyleConstants.setForeground(bold, Color.RED);
        doc.setCharacterAttributes(4, 11, bold, false);
        doc.setCharacterAttributes(40, 20, bold, false);
        SimpleAttributeSet paragraph = new SimpleAttributeSet();
        StyleConstants.setAlignment(paragraph, StyleConstants.ALIGN_CENTER);
        StyleConstants.setSpaceAbove(paragraph, 4);
        StyleConstants.setLeftIndent(paragraph, 10);
        StyleConstants.setFirstLineIndent(paragraph, 6);
        doc.setParagraphAttributes(30, 5, paragraph, false);
        SimpleAttributeSet tabs = new SimpleAttributeSet();
        StyleConstants.setTabSet(tabs, new TabSet(new TabStop[] {new TabStop(140), new TabStop(170, TabStop.ALIGN_RIGHT, TabStop.LEAD_NONE)}));
        doc.setParagraphAttributes(0, 1, tabs, false);
        pane.setSize(180, 400);
        describe(facts, "styled", pane);

        SimpleAttributeSet icon = new SimpleAttributeSet();
        StyleConstants.setIcon(icon, new javax.swing.ImageIcon(new BufferedImage(20, 30, BufferedImage.TYPE_INT_ARGB)));
        doc.insertString(4, " ", icon);
        pane.setSize(181, 400);
        describe(facts, "styled with an icon", pane);

        JTextArea marked = new JTextArea("highlight me\nplease");
        marked.setSize(200, 60);
        StringBuilder painted = new StringBuilder();
        marked.getHighlighter().addHighlight(2, 15, (Graphics g, int p0, int p1, Shape bounds, JTextComponent c) -> painted.append(p0).append('-').append(p1).append(';'));
        marked.getHighlighter().addHighlight(1, 3, new DefaultHighlighter.DefaultHighlightPainter(Color.YELLOW));
        Graphics g = new BufferedImage(200, 60, BufferedImage.TYPE_INT_RGB).createGraphics();
        marked.paint(g);
        g.dispose();
        facts.fact("highlight painter calls", painted);
        facts.fact("highlights", marked.getHighlighter().getHighlights().length);
        facts.finish("TestTextViewContracts");
    }

    private static void describe(ContractFacts facts, String name, JTextComponent c) throws Exception {
        View root = c.getUI().getRootView(c);
        // The first layout pass sizes the tree; the second sees the flowed rows.
        c.getPreferredSize();
        facts.fact(name + ": preferred", c.getPreferredSize().width + "x" + c.getPreferredSize().height);
        StringBuilder tree = new StringBuilder();
        dump(root.getView(0), 0, tree);
        facts.fact(name + ": tree", tree);
        int length = c.getDocument().getLength();
        StringBuilder rects = new StringBuilder(), rows = new StringBuilder(), next = new StringBuilder();
        for (int i = 0; i <= length; i++) {
            Rectangle r = c.modelToView(i);
            rects.append(i).append('=').append(ContractFacts.rect(r)).append("; ");
            if (!ContractFacts.rect(c.modelToView2D(i).getBounds()).equals(ContractFacts.rect(r))) rects.append("2D differs; ");
            rows.append(Utilities.getRowStart(c, i)).append('-').append(Utilities.getRowEnd(c, i)).append(' ')
                .append(Utilities.getPositionAbove(c, i, r.x)).append('^').append(Utilities.getPositionBelow(c, i, r.x)).append("; ");
            if (i < length) {
                rows.append(Utilities.getWordStart(c, i)).append('w').append(Utilities.getWordEnd(c, i)).append("; ");
            }
            Position.Bias[] bias = new Position.Bias[1];
            for (int direction : new int[] {1, 3, 5, 7}) {
                next.append(c.getUI().getNextVisualPositionFrom(c, i, Position.Bias.Forward, direction, bias)).append(bias[0] == Position.Bias.Forward ? 'f' : 'b').append(' ');
            }
        }
        facts.fact(name + ": modelToView", rects);
        facts.fact(name + ": rows and words", rows);
        facts.fact(name + ": next visual position", next);
        StringBuilder hits = new StringBuilder();
        for (int y = -3; y < 120; y += 9) {
            for (int x = -3; x < 200; x += 11) {
                int hit = c.viewToModel(new Point(x, y));
                hits.append(hit).append(' ');
                if (hit != c.viewToModel2D(new Point2D.Float(x, y))) hits.append("2D differs ");
            }
        }
        facts.fact(name + ": viewToModel", hits);
    }

    private static void dump(View v, int depth, StringBuilder out) {
        String type = v.getClass().getName();
        out.append(depth).append(' ').append(type.substring(type.lastIndexOf('.') + 1)).append(' ')
            .append(v.getStartOffset()).append('-').append(v.getEndOffset());
        for (int axis : new int[] {View.X_AXIS, View.Y_AXIS}) {
            out.append(' ').append(v.getMinimumSpan(axis)).append('/').append(v.getPreferredSpan(axis)).append('/').append(v.getMaximumSpan(axis));
        }
        out.append('\n');
        for (int i = 0; i < v.getViewCount(); i++) dump(v.getView(i), depth + 1, out);
    }
}
