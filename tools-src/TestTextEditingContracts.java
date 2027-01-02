// host-contract: args=build/compat-tests/awt/facts/text-editing.txt patched-args=shadow
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.event.ActionEvent;
import java.util.Arrays;
import java.util.TreeSet;
import javax.swing.Action;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.DefaultEditorKit;
import javax.swing.text.JTextComponent;
import javax.swing.text.Keymap;
import javax.swing.text.NavigationFilter;
import javax.swing.text.PlainDocument;
import javax.swing.text.Position;

/** DefaultEditorKit's actions on a field and an area: text, caret and selection after each are the JDK's. */
public class TestTextEditingContracts {
    private static ContractFacts facts;
    private static int step;

    public static void main(String[] args) throws Exception {
        facts = new ContractFacts(args);
        SwingUtilities.invokeAndWait(() -> {
            try {
                run();
            } catch (Exception e) {
                throw new AssertionError(e);
            }
        });
        facts.finish("TestTextEditingContracts");
    }

    private static void run() throws Exception {
        TreeSet<String> names = new TreeSet<>();
        for (Action a : new DefaultEditorKit().getActions()) names.add(String.valueOf(a.getValue(Action.NAME)));
        facts.fact("DefaultEditorKit actions", names);

        JTextField field = new JTextField("alpha beta  gamma-delta") {
            @Override public FontMetrics getFontMetrics(Font f) { return new ContractFacts.FixedMetrics(f); }
        };
        field.setSize(300, 20);
        JTextArea area = new JTextArea("one two three\nfour five\n\nsix seven eight nine ten\neleven") {
            @Override public FontMetrics getFontMetrics(Font f) { return new ContractFacts.FixedMetrics(f); }
        };
        area.setSize(200, 39);
        // A text UI that has not painted answers -1 for every visual move, so up and down would prove nothing.
        for (JTextComponent c : new JTextComponent[] {field, area}) {
            java.awt.Graphics g = new java.awt.image.BufferedImage(300, 60, java.awt.image.BufferedImage.TYPE_INT_RGB).createGraphics();
            c.paint(g);
            g.dispose();
        }
        for (JTextComponent c : new JTextComponent[] {field, area}) {
            String kind = c instanceof JTextArea ? "area" : "field";
            TreeSet<String> keys = new TreeSet<>();
            for (Object key : c.getActionMap().allKeys()) keys.add(key instanceof String ? (String) key : key.getClass().getName());
            facts.fact(kind + " action map", keys);
            c.setCaretPosition(0);
            act(c, kind, DefaultEditorKit.nextWordAction, DefaultEditorKit.nextWordAction, DefaultEditorKit.forwardAction,
                DefaultEditorKit.selectionNextWordAction, DefaultEditorKit.copyAction, DefaultEditorKit.endLineAction, DefaultEditorKit.pasteAction,
                DefaultEditorKit.deletePrevWordAction, DefaultEditorKit.previousWordAction, DefaultEditorKit.deleteNextWordAction,
                DefaultEditorKit.beginLineAction, DefaultEditorKit.deleteNextCharAction, DefaultEditorKit.endAction, DefaultEditorKit.deletePrevCharAction,
                DefaultEditorKit.beginAction, DefaultEditorKit.selectionForwardAction, DefaultEditorKit.selectionForwardAction, DefaultEditorKit.cutAction,
                DefaultEditorKit.endWordAction, DefaultEditorKit.selectionBeginWordAction, DefaultEditorKit.pasteAction, DefaultEditorKit.selectWordAction,
                DefaultEditorKit.backwardAction, DefaultEditorKit.selectLineAction, DefaultEditorKit.forwardAction, DefaultEditorKit.selectAllAction,
                DefaultEditorKit.backwardAction);
            type(c, kind, "Hi\u00e9 x\u0001\u007f");
            act(c, kind, DefaultEditorKit.insertTabAction, DefaultEditorKit.insertBreakAction);
            c.setEditable(false);
            type(c, kind, "zz");
            act(c, kind, DefaultEditorKit.deletePrevCharAction, DefaultEditorKit.forwardAction, DefaultEditorKit.cutAction);
            c.setEditable(true);
            c.setSelectionStart(1);
            c.setSelectionEnd(4);
            record(c, kind, "select 1..4");
            c.replaceSelection("<>");
            record(c, kind, "replaceSelection");
            c.moveCaretPosition(0);
            record(c, kind, "moveCaretPosition");
        }
        area.setText("first line here\nshort\nthird line is long\n\nfifth\nsixth line\nseventh line\neighth");
        area.setCaretPosition(12);
        // A text UI that has not painted since its view was made answers -1 for every visual move.
        java.awt.Graphics painting = new java.awt.image.BufferedImage(300, 60, java.awt.image.BufferedImage.TYPE_INT_RGB).createGraphics();
        area.paint(painting);
        painting.dispose();
        act(area, "area", DefaultEditorKit.downAction, DefaultEditorKit.downAction, DefaultEditorKit.downAction, DefaultEditorKit.downAction,
            DefaultEditorKit.upAction, DefaultEditorKit.upAction, DefaultEditorKit.selectionUpAction, DefaultEditorKit.selectionDownAction,
            DefaultEditorKit.beginAction, DefaultEditorKit.pageDownAction, DefaultEditorKit.pageDownAction, "selection-page-up", DefaultEditorKit.pageUpAction,
            DefaultEditorKit.beginParagraphAction, DefaultEditorKit.selectionEndParagraphAction, DefaultEditorKit.selectParagraphAction);
        area.setCaretPosition(25); // inside the third line
        act(area, "area", "caret-begin-line-and-up", "caret-begin-line-and-up", "caret-begin-line-and-up", "caret-begin-line-and-up",
            "caret-end-line-and-down", "caret-end-line-and-down", "caret-end-line-and-down");
        facts.outcome("area line of offset", () -> area.getLineCount() + " " + area.getLineOfOffset(20) + " " + area.getLineStartOffset(2) + " " + area.getLineEndOffset(2));

        // A filter that keeps the caret out of the first two characters, and a document that takes digits only.
        JTextField guarded = new JTextField("12345");
        guarded.setNavigationFilter(new NavigationFilter() {
            @Override public void setDot(FilterBypass fb, int dot, Position.Bias bias) { fb.setDot(Math.max(2, dot), bias); }
            @Override public void moveDot(FilterBypass fb, int dot, Position.Bias bias) { fb.moveDot(Math.max(2, dot), bias); }
        });
        guarded.setDocument(new PlainDocument() {
            @Override public void insertString(int offset, String text, AttributeSet a) throws BadLocationException {
                super.insertString(offset, text == null ? null : text.replaceAll("\\D", ""), a);
            }
        });
        type(guarded, "guarded", "1a2b3c4");
        act(guarded, "guarded", DefaultEditorKit.beginAction, DefaultEditorKit.selectionEndAction, DefaultEditorKit.selectionBeginAction);

        Keymap map = JTextComponent.addKeymap("contract", field.getKeymap());
        KeyStroke stroke = KeyStroke.getKeyStroke("ctrl B");
        map.addActionForKeyStroke(stroke, new DefaultEditorKit.BeepAction());
        facts.fact("keymap", JTextComponent.getKeymap("contract").getAction(stroke).getValue(Action.NAME) + " " + map.isLocallyDefined(stroke)
            + " " + map.getResolveParent().getName() + " " + Arrays.toString(map.getBoundKeyStrokes()));
        JTextComponent.removeKeymap("contract");
        facts.fact("removed keymap", JTextComponent.getKeymap("contract"));
    }

    private static void act(JTextComponent c, String kind, String... actions) {
        for (String name : actions) {
            Action action = c.getActionMap().get(name);
            String how = action == null ? " (none)" : "";
            try {
                if (action != null) action.actionPerformed(new ActionEvent(c, ActionEvent.ACTION_PERFORMED, "", 0));
            } catch (IllegalArgumentException refused) {
                how = " refused";
            }
            record(c, kind, name + how);
        }
    }

    private static void type(JTextComponent c, String kind, String text) {
        for (char ch : text.toCharArray()) {
            c.getActionMap().get(DefaultEditorKit.defaultKeyTypedAction).actionPerformed(new ActionEvent(c, ActionEvent.ACTION_PERFORMED, String.valueOf(ch), 0));
        }
        record(c, kind, "typed");
    }

    private static void record(JTextComponent c, String kind, String what) {
        // Some actions leave the JDK's caret outside the document; that is a fact to match, not a test error.
        String selected;
        try {
            selected = c.getSelectedText();
        } catch (IllegalArgumentException outside) {
            selected = "! " + outside.getMessage();
        }
        facts.fact(++step + " " + kind + " " + what, c.getCaret().getDot() + "/" + c.getCaret().getMark() + " [" + selected + "] " + c.getText());
    }
}
