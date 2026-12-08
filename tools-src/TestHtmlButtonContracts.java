// host-contract runs=patched
import javax.swing.JToggleButton;

public class TestHtmlButtonContracts {
    public static void main(String[] args) {
        JToggleButton risk = new JToggleButton("<html><center>High</center></html>");
        JToggleButton plainRisk = new JToggleButton("High");
        check(risk.getPreferredSize().equals(plainRisk.getPreferredSize()), "HTML button sizes to its visible caption");
        check(risk.hostDisplayText().equals("High"), "button paints its visible caption");
        int[] actions = {0};
        risk.addActionListener(event -> actions[0]++);
        risk.doClick();
        check(risk.isSelected() && actions[0] == 1, "HTML toggle selects and dispatches its action");
        risk.putClientProperty("html.disable", Boolean.TRUE);
        check(risk.hostDisplayText().equals(risk.getText()), "HTML-disabled button retains literal text");
        System.out.println("PASS HTML button contracts");
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
