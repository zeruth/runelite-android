// host-contract
import java.awt.Dimension;
import java.awt.Font;
import javax.swing.JButton;
import javax.swing.JToggleButton;
import javax.swing.plaf.basic.BasicHTML;
import javax.swing.text.View;

/** HTML captions render through the javax.swing.text.html views, as on the JDK. */
public class TestHtmlButtonContracts {
    public static void main(String[] args) throws Exception {
        JToggleButton risk = new JToggleButton("<html><center>High</center></html>");
        View view = (View) risk.getClientProperty(BasicHTML.propertyKey);
        check(view != null, "an HTML caption gets a view");
        String shown = view.getDocument().getText(0, view.getDocument().getLength()).trim();
        check(shown.equals("High"), "the view holds the visible caption, got " + shown);
        check(risk.getText().startsWith("<html>"), "getText keeps the markup");

        JToggleButton plain = new JToggleButton("High");
        check(plain.getClientProperty(BasicHTML.propertyKey) == null, "a plain caption gets no view");
        Dimension html = risk.getPreferredSize(), text = plain.getPreferredSize();
        check(Math.abs(html.width - text.width) <= 4 && Math.abs(html.height - text.height) <= 4,
            "an HTML button sizes to its visible caption: " + html + " against " + text);

        JButton lines = new JButton("<html>one<br>two<br>three</html>");
        lines.setFont(new Font(Font.DIALOG, Font.PLAIN, 12));
        check(lines.getPreferredSize().height > text.height + 15, "line breaks add height: " + lines.getPreferredSize());

        int[] actions = {0};
        risk.addActionListener(event -> actions[0]++);
        risk.doClick();
        check(risk.isSelected() && actions[0] == 1, "HTML toggle selects and dispatches its action");

        risk.setText("Low");
        check(risk.getClientProperty(BasicHTML.propertyKey) == null, "going back to plain text drops the view");

        JButton literal = new JButton();
        literal.putClientProperty("html.disable", Boolean.TRUE);
        literal.setText("<html>High</html>");
        check(literal.getClientProperty(BasicHTML.propertyKey) == null, "html.disable keeps the text literal");
        check(literal.getPreferredSize().width > text.width + 20, "the literal markup is what gets measured");
        System.out.println("PASS HTML button contracts");
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
