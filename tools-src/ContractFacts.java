import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Rectangle;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Facts a contract observes, one line each. The plain-JDK run writes them to a reference file and the
 * patched run has to observe the same ones, so the JDK itself is the expectation. The reference path is
 * the first argument; {@code shadow} after it marks the patched run.
 */
final class ContractFacts {
    private final Path reference;
    private final boolean shadow;
    private final Map<String, String> facts = new LinkedHashMap<>();

    ContractFacts(String[] args) {
        reference = Paths.get(args[0]);
        shadow = args.length > 1 && "shadow".equals(args[1]);
    }

    boolean shadow() { return shadow; }

    void fact(String name, Object value) {
        String text = value instanceof Rectangle ? rect((Rectangle) value) : String.valueOf(value);
        if (facts.put(name, text.replace("\\", "\\\\").replace("\n", "\\n").replace("\r", "\\r").replace("\t", "\\t")) != null) {
            throw new AssertionError("fact recorded twice: " + name);
        }
    }

    /** The fact that {@code body} throws, by exception class, or what it returns. */
    void outcome(String name, java.util.concurrent.Callable<?> body) {
        Object value;
        try {
            value = body.call();
        } catch (Throwable thrown) {
            value = "throws " + thrown.getClass().getName();
        }
        fact(name, value);
    }

    static String rect(Rectangle r) { return r.x + "," + r.y + " " + r.width + "x" + r.height; }

    void finish(String contract) throws Exception {
        List<String> lines = new ArrayList<>();
        for (Map.Entry<String, String> fact : facts.entrySet()) lines.add(fact.getKey() + "\t" + fact.getValue());
        if (!shadow) {
            Files.createDirectories(reference.toAbsolutePath().getParent());
            Files.write(reference, lines, StandardCharsets.UTF_8);
            System.out.println(contract + ": recorded " + lines.size() + " facts");
            return;
        }
        Map<String, String> expected = new LinkedHashMap<>();
        for (String line : Files.readAllLines(reference, StandardCharsets.UTF_8)) {
            int tab = line.indexOf('\t');
            expected.put(line.substring(0, tab), line.substring(tab + 1));
        }
        int failures = 0;
        for (Map.Entry<String, String> fact : expected.entrySet()) {
            String actual = facts.remove(fact.getKey());
            if (!fact.getValue().equals(actual)) {
                failures++;
                System.out.println("FAIL " + fact.getKey() + "\n  JDK:    " + fact.getValue() + "\n  shadow: " + actual);
            }
        }
        for (String extra : facts.keySet()) {
            failures++;
            System.out.println("FAIL only on the shadow: " + extra);
        }
        if (failures > 0) throw new AssertionError(contract + ": " + failures + " of " + expected.size() + " facts differ");
        System.out.println("PASS " + contract + ": " + expected.size() + " facts as on the JDK");
    }

    /** Seven pixels a character (bold eight), 10 up and 3 down: layout that no installed font can change. */
    static final class FixedMetrics extends FontMetrics {
        private static final long serialVersionUID = 1L;

        FixedMetrics(Font font) { super(new FixedFont(font)); }

        /** The JDK 9+ views measure fractions through the font itself, which would ask the installed one. */
        static final class FixedFont extends Font {
            private static final long serialVersionUID = 1L;
            FixedFont(Font font) { super(font); }
            @Override public java.awt.geom.Rectangle2D getStringBounds(String s, java.awt.font.FontRenderContext c) {
                return getStringBounds(s.toCharArray(), 0, s.length(), c);
            }
            @Override public java.awt.geom.Rectangle2D getStringBounds(char[] data, int begin, int limit, java.awt.font.FontRenderContext c) {
                int width = 0;
                for (int i = begin; i < limit; i++) if (data[i] >= ' ') width += isBold() ? 8 : 7;
                return new java.awt.geom.Rectangle2D.Float(0, -10, width, 13);
            }
        }

        private int cell() { return font.isBold() ? 8 : 7; }
        @Override public int getAscent() { return 10; }
        @Override public int getDescent() { return 3; }
        @Override public int getLeading() { return 0; }
        @Override public int getMaxAdvance() { return 8; }
        @Override public int charWidth(char c) { return c < ' ' ? 0 : cell(); }
        @Override public int charWidth(int c) { return c < ' ' ? 0 : cell(); }
        @Override public int charsWidth(char[] data, int off, int len) {
            int width = 0;
            for (int i = off; i < off + len; i++) width += charWidth(data[i]);
            return width;
        }
        @Override public java.awt.geom.Rectangle2D getStringBounds(String s, java.awt.Graphics g) {
            return new java.awt.geom.Rectangle2D.Float(0, -10, stringWidth(s), 13);
        }
        @Override public java.awt.geom.Rectangle2D getStringBounds(char[] data, int begin, int limit, java.awt.Graphics g) {
            return new java.awt.geom.Rectangle2D.Float(0, -10, charsWidth(data, begin, limit - begin), 13);
        }
        @Override public int stringWidth(String s) { return charsWidth(s.toCharArray(), 0, s.length()); }
        @Override public int[] getWidths() {
            int[] widths = new int[256];
            for (int i = 0; i < 256; i++) widths[i] = charWidth(i);
            return widths;
        }
    }
}
