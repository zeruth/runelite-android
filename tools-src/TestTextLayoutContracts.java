// host-contract: patched-args=shadow
import java.awt.Font;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.font.FontRenderContext;
import java.awt.font.LineMetrics;
import java.awt.font.TextAttribute;
import java.awt.font.TextHitInfo;
import java.awt.font.TextLayout;
import java.awt.geom.AffineTransform;
import java.awt.geom.GeneralPath;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.io.InputStream;
import java.text.AttributedCharacterIterator;
import java.text.AttributedString;
import java.text.BreakIterator;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * TextLayout, TextMeasurer and LineBreakMeasurer: advances, carets, hit tests, highlights,
 * justification and the line ends of a fixed paragraph, on the real JDK and the shadow.
 *
 * Every expected value is derived from the layout's own measurements (caret positions, the
 * measurer's advances), so the assertions hold for any font engine that keeps the JDK's
 * rules: the same checks run against the JDK's Dialog and against a box face.
 *
 * The JDK's TextLayout cannot be replaced on the host (the font natives see its package-
 * private constructor), so with {@code shadow} the run goes through what the shadow's
 * TextLayout, TextMeasurer and LineBreakMeasurer are facades over: AwtTextLine and
 * AwtTextMeasurer, over the {@link HostBackend} face. {@link ShadowEngine}'s breaker keeps
 * the position the way LineBreakMeasurer does and leaves the break rule to the measurer.
 */
public final class TestTextLayoutContracts {
    private static int failures;
    private static int total;
    private static void check(String name, boolean actual) {
        total++;
        if (!actual) failures++;
        System.out.println((actual ? "PASS " : "FAIL ") + name);
    }
    private static boolean within(double a, double b, double tolerance) { return Math.abs(a - b) <= tolerance; }

    private static final String TEXT = "Hello TextLayout";
    private static final String PARAGRAPH = "The quick brown fox jumps over the lazy dog while the five boxing "
        + "wizards jump quickly over twelve tall hedges and a sleepy cat watches.";

    public static void main(String[] args) throws Exception {
        boolean shadow = Arrays.asList(args).contains("shadow");
        // By name: on the plain JDK run the backend classes do not exist.
        Engine engine = (Engine) Class.forName(shadow ? "TestTextLayoutContracts$ShadowEngine" : "TestTextLayoutContracts$JdkEngine")
            .getDeclaredConstructor().newInstance();
        Font font = new Font(Font.DIALOG, Font.PLAIN, 16);
        FontRenderContext frc = new FontRenderContext(null, true, true);
        int n = TEXT.length();

        // --- construction ---
        boolean threw = false;
        try { engine.layout("", font, frc); } catch (IllegalArgumentException e) { threw = true; }
        check("an empty string is rejected", threw);
        threw = false;
        try { engine.layout(TEXT, null, frc); } catch (IllegalArgumentException e) { threw = true; }
        check("a null font is rejected", threw);

        // --- metrics ---
        Line line = engine.layout(TEXT, font, frc);
        check("character count", line.count() == n);
        check("advance is the string advance within 1px (" + line.advance() + " vs " + engine.stringWidth(font, TEXT, frc) + ")",
            within(line.advance(), engine.stringWidth(font, TEXT, frc), 1));
        check("ascent and descent are positive, leading is not negative",
            line.ascent() > 0 && line.descent() > 0 && line.leading() >= 0);
        check("left to right, roman baseline, level 0", line.ltr() && line.baseline() == Font.ROMAN_BASELINE && line.level(0) == 0);
        Line spaced = engine.layout("Hello   ", font, frc);
        check("visible advance drops trailing whitespace",
            spaced.visibleAdvance() < spaced.advance()
                && within(spaced.visibleAdvance(), engine.layout("Hello", font, frc).advance(), 0.01));

        // --- carets ---
        float[] x = new float[n + 1];
        boolean monotonic = true, slopes = true;
        for (int i = 0; i <= n; i++) {
            float[] info = line.caretInfo(TextHitInfo.leading(i));
            x[i] = info[0];
            slopes &= info[1] == 0;
            if (i > 0) monotonic &= x[i] > x[i - 1];
        }
        check("carets advance left to right from 0 to the advance",
            monotonic && x[0] == 0 && within(x[n], line.advance(), 0.01));
        check("upright text has upright carets", slopes);
        boolean trailing = true;
        for (int i = 0; i < n; i++) trailing &= within(line.caretInfo(TextHitInfo.trailing(i))[0], x[i + 1], 1e-3);
        check("a trailing hit's caret is the next char's leading caret", trailing);
        Rectangle2D caret = line.caretShape(TextHitInfo.leading(3)).getBounds2D();
        check("caret shape is a vertical line at the caret across ascent and descent (" + caret + ")",
            within(caret.getX(), x[3], 1e-3) && within(caret.getWidth(), 0, 1e-3)
                && within(caret.getMinY(), -line.ascent(), 0.01) && within(caret.getHeight(), line.ascent() + line.descent(), 0.01));
        Shape[] carets = line.caretShapes(3);
        check("left-to-right text has one caret per offset",
            carets[0] != null && carets[1] == null && carets[0].getBounds2D().equals(caret));
        Point2D point = new Point2D.Float();
        line.hitToPoint(TextHitInfo.trailing(2), point);
        check("hitToPoint puts a hit on its caret, on the baseline", within(point.getX(), x[3], 1e-3) && point.getY() == 0);

        // --- hit tests ---
        boolean hits = true;
        for (int i = 0; i < n; i++) {
            float mid = (x[i] + x[i + 1]) / 2, quarter = (x[i + 1] - x[i]) / 4;
            hits &= TextHitInfo.leading(i).equals(line.hitTest(mid - quarter, 0))
                && TextHitInfo.trailing(i).equals(line.hitTest(mid + quarter, 0));
        }
        check("the left half of a char hits its leading edge, the right half its trailing edge", hits);
        check("points left of the text hit leading(0)", TextHitInfo.leading(0).equals(line.hitTest(-5, 0)));
        check("points right of the text hit trailing(last)", TextHitInfo.trailing(n - 1).equals(line.hitTest(line.advance() + 5, 0)));

        // --- caret movement ---
        boolean right = true, left = true;
        for (int i = 0; i < n; i++) right &= line.nextRight(TextHitInfo.leading(i)).getInsertionIndex() == i + 1;
        for (int i = 1; i <= n; i++) left &= line.nextLeft(TextHitInfo.leading(i)).getInsertionIndex() == i - 1;
        check("getNextRightHit moves one offset right", right);
        check("getNextLeftHit moves one offset left", left);
        check("no hit past either end", line.nextRight(TextHitInfo.leading(n)) == null && line.nextLeft(TextHitInfo.leading(0)) == null);
        check("getNextRightHit(offset) uses the strong caret", line.nextRight(2).getInsertionIndex() == 3);
        check("getVisualOtherHit is the other side of the caret",
            TextHitInfo.trailing(2).equals(line.visualOther(TextHitInfo.leading(3))));

        // --- highlights ---
        Rectangle2D logical = line.logicalHighlight(2, 5).getBounds2D();
        check("logical highlight spans the carets of its offsets (" + logical + ")",
            within(logical.getMinX(), x[2], 0.01) && within(logical.getMaxX(), x[5], 0.01)
                && within(logical.getHeight(), line.ascent() + line.descent(), 0.01));
        Rectangle2D visual = line.visualHighlight(TextHitInfo.leading(2), TextHitInfo.leading(5)).getBounds2D();
        check("visual highlight of left-to-right text is the logical one",
            within(visual.getMinX(), logical.getMinX(), 0.01) && within(visual.getMaxX(), logical.getMaxX(), 0.01));
        check("logical ranges of a visual selection",
            Arrays.equals(line.logicalRanges(TextHitInfo.leading(2), TextHitInfo.leading(5)), new int[] {2, 5}));
        Rectangle2D blackBox = line.blackBox(0, 1).getBounds2D();
        check("black box of the first char lies in its advance (" + blackBox + ")",
            !blackBox.isEmpty() && blackBox.getMinX() >= x[0] - 0.5 && blackBox.getMaxX() <= x[1] + 0.5);

        // --- bounds and outline ---
        Rectangle2D bounds = line.bounds();
        check("bounds are ink above the baseline inside the advance (" + bounds + ")",
            !bounds.isEmpty() && bounds.getMinY() < 0 && bounds.getMaxY() <= line.descent() + 1
                && bounds.getMaxX() <= line.advance() + 1 && bounds.getMinX() >= -1);
        Rectangle2D outline = line.outline(null).getBounds2D();
        check("outline bounds are the bounds within 1px (" + outline + ")",
            within(outline.getMinX(), bounds.getMinX(), 1) && within(outline.getMaxX(), bounds.getMaxX(), 1)
                && within(outline.getMinY(), bounds.getMinY(), 1) && within(outline.getMaxY(), bounds.getMaxY(), 1));
        Rectangle2D moved = line.outline(AffineTransform.getTranslateInstance(10, 20)).getBounds2D();
        check("getOutline applies its transform",
            within(moved.getMinX(), outline.getMinX() + 10, 1e-3) && within(moved.getMinY(), outline.getMinY() + 20, 1e-3));
        Rectangle pixels = line.pixelBounds(10, 20);
        check("pixel bounds cover the bounds at the location (" + pixels + ")",
            // 2px: the JDK takes them from hinted glyph images, which may lose a column at each end.
            within(pixels.getMinX(), 10 + bounds.getMinX(), 2) && within(pixels.getMaxX(), 10 + bounds.getMaxX(), 2)
                && within(pixels.getMinY(), 20 + bounds.getMinY(), 2) && within(pixels.getMaxY(), 20 + bounds.getMaxY(), 2));

        // --- justification ---
        int space = TEXT.indexOf(' ');
        Line wide = line.justified(line.advance() + 10);
        check("a justified layout has the justification width (" + wide.advance() + ")", within(wide.advance(), line.advance() + 10, 0.5));
        check("whitespace takes the growth", within(wide.caretInfo(TextHitInfo.leading(space))[0], x[space], 0.01)
            && within(wide.caretInfo(TextHitInfo.leading(space + 1))[0], x[space + 1] + 10, 0.5));
        check("the source layout is unchanged", line.advance() == x[n] || within(line.advance(), x[n], 1e-3));
        Line narrow = line.justified(line.advance() - 2);
        check("justification shrinks whitespace too (" + narrow.advance() + ")", within(narrow.advance(), line.advance() - 2, 0.5));
        threw = false;
        try { wide.justified(200); } catch (Error e) { threw = true; }
        check("a justified layout cannot be justified again", threw);
        threw = false;
        try { line.justified(0); } catch (IllegalArgumentException e) { threw = true; }
        check("a width of 0 is rejected", threw);

        // --- right to left ---
        String hebrew = "שלום";
        Line rtl = engine.layout(hebrew, font, frc);
        int h = hebrew.length();
        check("a Hebrew line is right to left at level 1", !rtl.ltr() && rtl.level(0) == 1);
        check("the first char's caret is at the right end, the end's at the left",
            within(rtl.caretInfo(TextHitInfo.leading(0))[0], rtl.advance(), 0.01)
                && within(rtl.caretInfo(TextHitInfo.leading(h))[0], 0, 0.01));
        float lastRight = rtl.caretInfo(TextHitInfo.leading(h - 1))[0];
        check("the left half of the leftmost char hits the trailing edge of the last char",
            TextHitInfo.trailing(h - 1).equals(rtl.hitTest(lastRight / 4, 0)));
        check("moving left goes forward in right-to-left text",
            rtl.nextRight(TextHitInfo.leading(0)) == null && rtl.nextLeft(TextHitInfo.leading(0)).getInsertionIndex() == 1);

        // --- TextMeasurer and LineBreakMeasurer ---
        AttributedString styled = new AttributedString(PARAGRAPH);
        styled.addAttribute(TextAttribute.FONT, font);
        Breaker breaker = engine.breaker(styled.getIterator(), frc);
        int p = PARAGRAPH.length();
        check("the measurer's paragraph advance is the layout's within 1px",
            within(breaker.advanceBetween(0, p), engine.layout(PARAGRAPH, font, frc).advance(), 1));
        float firstLine = breaker.advanceBetween(0, PARAGRAPH.indexOf("jumps")) + 0.5f;
        int overflow = 0;
        while (overflow < p && breaker.advanceBetween(0, overflow + 1) <= firstLine) overflow++;
        check("getLineBreakIndex is the first char past the advance (" + breaker.lineBreakIndex(0, firstLine) + " vs " + overflow + ")",
            breaker.lineBreakIndex(0, firstLine) == overflow);
        for (float width : new float[] {firstLine, firstLine * 2.2f}) {
            breaker.setPosition(0);
            int[] expected = wordWrap(breaker, width);
            check("nextOffset does not move the position", breaker.nextOffset(width) == expected[0] && breaker.position() == 0);
            List<Integer> ends = new ArrayList<Integer>();
            boolean fit = true;
            int count = 0;
            for (Line l; (l = breaker.nextLayout(width)) != null; ) {
                ends.add(breaker.position());
                fit &= l.visibleAdvance() <= width + 1e-3;
                count += l.count();
            }
            int[] actual = new int[ends.size()];
            for (int i = 0; i < actual.length; i++) actual[i] = ends.get(i);
            check("line ends at width " + width + " are the word wrap " + Arrays.toString(expected)
                + " (" + Arrays.toString(actual) + ")", Arrays.equals(actual, expected));
            check("every line fits and the lines cover the paragraph", fit && count == p && breaker.position() == p);
        }
        breaker.setPosition(0);
        float twoChars = breaker.advanceBetween(0, 2) + 0.1f;
        check("a first word that does not fit stays when the next word is required",
            breaker.nextOffset(twoChars, p, true) == 0 && breaker.nextLayout(twoChars, p, true) == null);
        check("otherwise the word is broken at the width", breaker.nextOffset(twoChars, p, false) == 2);
        check("offsetLimit clamps the line", breaker.nextOffset(firstLine, 5, false) == 5);
        threw = false;
        try { breaker.nextOffset(firstLine, 0, false); } catch (IllegalArgumentException e) { threw = true; }
        check("an offsetLimit at the position is rejected", threw);
        threw = false;
        try { breaker.setPosition(p + 1); } catch (IllegalArgumentException e) { threw = true; }
        check("setPosition past the text is rejected", threw);
        Line first = breaker.layout(0, PARAGRAPH.indexOf("jumps"));
        check("getLayout of a line keeps the paragraph's advances",
            within(first.visibleAdvance(), breaker.advanceBetween(0, PARAGRAPH.indexOf("fox") + 3), 0.5));

        System.out.println(total + " checks, " + failures + " failures");
        if (failures != 0) System.exit(1);
    }

    /** Greedy wrap at the spaces of PARAGRAPH: a word stays while its end fits, its trailing spaces with it. */
    private static int[] wordWrap(Breaker breaker, float width) {
        int n = PARAGRAPH.length();
        List<Integer> ends = new ArrayList<Integer>();
        int pos = 0;
        while (pos < n) {
            int best = -1;
            for (int i = pos; i < n; ) {
                int wordEnd = i;
                while (wordEnd < n && PARAGRAPH.charAt(wordEnd) != ' ') wordEnd++;
                if (breaker.advanceBetween(pos, wordEnd) > width) break;
                int next = wordEnd;
                while (next < n && PARAGRAPH.charAt(next) == ' ') next++;
                best = next;
                i = next;
            }
            if (best == -1) throw new IllegalStateException("a word is wider than " + width);
            ends.add(best);
            pos = best;
        }
        int[] result = new int[ends.size()];
        for (int i = 0; i < result.length; i++) result[i] = ends.get(i);
        return result;
    }

    // ---------------------------------------------------------------- the two engines

    public abstract static class Engine {
        abstract Line layout(String text, Font font, FontRenderContext frc);
        abstract Breaker breaker(AttributedCharacterIterator text, FontRenderContext frc);
        abstract double stringWidth(Font font, String text, FontRenderContext frc);
    }

    /** What the contract reads from a TextLayout. */
    public abstract static class Line {
        abstract int count();
        abstract float advance();
        abstract float visibleAdvance();
        abstract float ascent();
        abstract float descent();
        abstract float leading();
        abstract boolean ltr();
        abstract byte baseline();
        abstract byte level(int index);
        abstract float[] caretInfo(TextHitInfo hit);
        abstract Shape caretShape(TextHitInfo hit);
        abstract Shape[] caretShapes(int offset);
        abstract void hitToPoint(TextHitInfo hit, Point2D point);
        abstract TextHitInfo hitTest(float x, float y);
        abstract TextHitInfo nextRight(TextHitInfo hit);
        abstract TextHitInfo nextLeft(TextHitInfo hit);
        abstract TextHitInfo nextRight(int offset);
        abstract TextHitInfo visualOther(TextHitInfo hit);
        abstract Shape logicalHighlight(int start, int limit);
        abstract Shape visualHighlight(TextHitInfo a, TextHitInfo b);
        abstract int[] logicalRanges(TextHitInfo a, TextHitInfo b);
        abstract Shape blackBox(int start, int limit);
        abstract Rectangle2D bounds();
        abstract Shape outline(AffineTransform tx);
        abstract Rectangle pixelBounds(float x, float y);
        abstract Line justified(float width);
    }

    /** What the contract reads from a TextMeasurer and a LineBreakMeasurer over the same paragraph. */
    public abstract static class Breaker {
        abstract float advanceBetween(int start, int limit);
        abstract int lineBreakIndex(int start, float width);
        abstract Line layout(int start, int limit);
        abstract int nextOffset(float width);
        abstract int nextOffset(float width, int offsetLimit, boolean requireNextWord);
        abstract Line nextLayout(float width);
        abstract Line nextLayout(float width, int offsetLimit, boolean requireNextWord);
        abstract int position();
        abstract void setPosition(int position);
    }

    public static final class JdkEngine extends Engine {
        @Override Line layout(String text, Font font, FontRenderContext frc) { return new JdkLine(new TextLayout(text, font, frc)); }
        @Override double stringWidth(Font font, String text, FontRenderContext frc) { return font.getStringBounds(text, frc).getWidth(); }
        @Override Breaker breaker(AttributedCharacterIterator text, FontRenderContext frc) {
            final java.awt.font.TextMeasurer measurer = new java.awt.font.TextMeasurer(text, frc);
            final java.awt.font.LineBreakMeasurer lines = new java.awt.font.LineBreakMeasurer(text, frc);
            return new Breaker() {
                @Override float advanceBetween(int start, int limit) { return measurer.getAdvanceBetween(start, limit); }
                @Override int lineBreakIndex(int start, float width) { return measurer.getLineBreakIndex(start, width); }
                @Override Line layout(int start, int limit) { return new JdkLine(measurer.getLayout(start, limit)); }
                @Override int nextOffset(float width) { return lines.nextOffset(width); }
                @Override int nextOffset(float width, int offsetLimit, boolean req) { return lines.nextOffset(width, offsetLimit, req); }
                @Override Line nextLayout(float width) { return JdkLine.of(lines.nextLayout(width)); }
                @Override Line nextLayout(float width, int offsetLimit, boolean req) { return JdkLine.of(lines.nextLayout(width, offsetLimit, req)); }
                @Override int position() { return lines.getPosition(); }
                @Override void setPosition(int position) { lines.setPosition(position); }
            };
        }
    }

    static final class JdkLine extends Line {
        final TextLayout t;
        JdkLine(TextLayout t) { this.t = t; }
        static Line of(TextLayout t) { return t == null ? null : new JdkLine(t); }
        @Override int count() { return t.getCharacterCount(); }
        @Override float advance() { return t.getAdvance(); }
        @Override float visibleAdvance() { return t.getVisibleAdvance(); }
        @Override float ascent() { return t.getAscent(); }
        @Override float descent() { return t.getDescent(); }
        @Override float leading() { return t.getLeading(); }
        @Override boolean ltr() { return t.isLeftToRight(); }
        @Override byte baseline() { return t.getBaseline(); }
        @Override byte level(int index) { return t.getCharacterLevel(index); }
        @Override float[] caretInfo(TextHitInfo hit) { return t.getCaretInfo(hit); }
        @Override Shape caretShape(TextHitInfo hit) { return t.getCaretShape(hit); }
        @Override Shape[] caretShapes(int offset) { return t.getCaretShapes(offset); }
        @Override void hitToPoint(TextHitInfo hit, Point2D point) { t.hitToPoint(hit, point); }
        @Override TextHitInfo hitTest(float x, float y) { return t.hitTestChar(x, y); }
        @Override TextHitInfo nextRight(TextHitInfo hit) { return t.getNextRightHit(hit); }
        @Override TextHitInfo nextLeft(TextHitInfo hit) { return t.getNextLeftHit(hit); }
        @Override TextHitInfo nextRight(int offset) { return t.getNextRightHit(offset); }
        @Override TextHitInfo visualOther(TextHitInfo hit) { return t.getVisualOtherHit(hit); }
        @Override Shape logicalHighlight(int start, int limit) { return t.getLogicalHighlightShape(start, limit); }
        @Override Shape visualHighlight(TextHitInfo a, TextHitInfo b) { return t.getVisualHighlightShape(a, b); }
        @Override int[] logicalRanges(TextHitInfo a, TextHitInfo b) { return t.getLogicalRangesForVisualSelection(a, b); }
        @Override Shape blackBox(int start, int limit) { return t.getBlackBoxBounds(start, limit); }
        @Override Rectangle2D bounds() { return t.getBounds(); }
        @Override Shape outline(AffineTransform tx) { return t.getOutline(tx); }
        @Override Rectangle pixelBounds(float x, float y) { return t.getPixelBounds(null, x, y); }
        @Override Line justified(float width) { return new JdkLine(t.getJustifiedLayout(width)); }
    }

    public static final class ShadowEngine extends Engine {
        public ShadowEngine() { HostBackend.install(); }
        @Override Line layout(String text, Font font, FontRenderContext frc) {
            return new ShadowLine(net.runelite.awt.impl.AwtTextLine.create(text, font, frc));
        }
        @Override double stringWidth(Font font, String text, FontRenderContext frc) {
            return net.runelite.awt.impl.FontBackend.get().stringBounds(font, text).getWidth();
        }
        @Override Breaker breaker(AttributedCharacterIterator text, FontRenderContext frc) {
            final net.runelite.awt.impl.AwtTextMeasurer m = new net.runelite.awt.impl.AwtTextMeasurer(text, frc);
            final BreakIterator breakIter = BreakIterator.getLineInstance();
            breakIter.setText(m.charIterator());
            return new Breaker() {
                int pos = m.getBeginIndex();
                @Override float advanceBetween(int start, int limit) { return m.getAdvanceBetween(start, limit); }
                @Override int lineBreakIndex(int start, float width) { return m.getLineBreakIndex(start, width); }
                @Override Line layout(int start, int limit) { return new ShadowLine(m.getLine(start, limit)); }
                @Override int nextOffset(float width) { return nextOffset(width, m.getEndIndex(), false); }
                @Override int nextOffset(float width, int offsetLimit, boolean req) {
                    return m.nextOffset(breakIter, pos, width, offsetLimit, req);
                }
                @Override Line nextLayout(float width) { return nextLayout(width, m.getEndIndex(), false); }
                @Override Line nextLayout(float width, int offsetLimit, boolean req) {
                    if (pos >= m.getEndIndex()) return null;
                    int end = nextOffset(width, offsetLimit, req);
                    if (end == pos) return null;
                    Line l = layout(pos, end);
                    pos = end;
                    return l;
                }
                @Override int position() { return pos; }
                @Override void setPosition(int position) {
                    if (position < m.getBeginIndex() || position > m.getEndIndex()) {
                        throw new IllegalArgumentException("position is out of range");
                    }
                    pos = position;
                }
            };
        }
    }

    static final class ShadowLine extends Line {
        final net.runelite.awt.impl.AwtTextLine t;
        ShadowLine(net.runelite.awt.impl.AwtTextLine t) { this.t = t; }
        @Override int count() { return t.getCharacterCount(); }
        @Override float advance() { return t.getAdvance(); }
        @Override float visibleAdvance() { return t.getVisibleAdvance(); }
        @Override float ascent() { return t.getAscent(); }
        @Override float descent() { return t.getDescent(); }
        @Override float leading() { return t.getLeading(); }
        @Override boolean ltr() { return t.isLeftToRight(); }
        @Override byte baseline() { return t.getBaseline(); }
        @Override byte level(int index) { return t.getCharacterLevel(index); }
        @Override float[] caretInfo(TextHitInfo hit) { return t.getCaretInfo(hit); }
        @Override Shape caretShape(TextHitInfo hit) { return t.getCaretShape(hit); }
        @Override Shape[] caretShapes(int offset) { return t.getCaretShapes(offset); }
        @Override void hitToPoint(TextHitInfo hit, Point2D point) { t.hitToPoint(hit, point); }
        @Override TextHitInfo hitTest(float x, float y) { return t.hitTestChar(x, y); }
        @Override TextHitInfo nextRight(TextHitInfo hit) { return t.getNextRightHit(hit); }
        @Override TextHitInfo nextLeft(TextHitInfo hit) { return t.getNextLeftHit(hit); }
        @Override TextHitInfo nextRight(int offset) { return t.getNextRightHit(offset, null); }
        @Override TextHitInfo visualOther(TextHitInfo hit) { return t.getVisualOtherHit(hit); }
        @Override Shape logicalHighlight(int start, int limit) { return t.getLogicalHighlightShape(start, limit); }
        @Override Shape visualHighlight(TextHitInfo a, TextHitInfo b) { return t.getVisualHighlightShape(a, b); }
        @Override int[] logicalRanges(TextHitInfo a, TextHitInfo b) { return t.getLogicalRangesForVisualSelection(a, b); }
        @Override Shape blackBox(int start, int limit) { return t.getBlackBoxBounds(start, limit); }
        @Override Rectangle2D bounds() { return t.getBounds(); }
        @Override Shape outline(AffineTransform tx) { return t.getOutline(tx); }
        @Override Rectangle pixelBounds(float x, float y) { return t.getPixelBounds(null, x, y); }
        @Override Line justified(float width) { return new ShadowLine(t.justify(width)); }
    }

    /**
     * A face with box glyphs, as in TestGlyphVectorContracts: every non-space char is a
     * rectangle from 0.05 em to its advance less 0.05 em, 0.7 em tall on the baseline, and
     * advances vary per char so sums and breaks are checked.
     */
    public static final class HostBackend extends net.runelite.awt.impl.FontBackend {
        public static void install() {
            net.runelite.awt.impl.FontBackend.install(new HostBackend());
        }

        static float width(char c, float size) {
            if (Character.isLowSurrogate(c)) return 0;
            return Character.isWhitespace(c) ? 0.3f * size : (0.45f + (c % 5) * 0.05f) * size;
        }

        @Override public String register(InputStream in) { throw new UnsupportedOperationException("register"); }
        @Override public boolean canDisplay(Font font, int codePoint) { return true; }
        @Override public int numGlyphs(Font font) { return 0x10000; }
        @Override public float italicAngle(Font font) { return 0; }
        @Override public Rectangle2D stringBounds(Font font, String text) {
            float size = font.getSize2D(), w = 0;
            for (int i = 0; i < text.length(); i++) w += width(text.charAt(i), size);
            return new Rectangle2D.Float(0, -0.8f * size, w, size);
        }
        @Override public Rectangle2D maxCharBounds(Font font) { return stringBounds(font, "W"); }
        @Override public LineMetrics lineMetrics(Font font, int numChars) {
            float size = font.getSize2D();
            return new LineMetrics() {
                @Override public int getNumChars() { return numChars; }
                @Override public float getAscent() { return 0.8f * size; }
                @Override public float getDescent() { return 0.2f * size; }
                @Override public float getLeading() { return 0; }
                @Override public float getHeight() { return size; }
                @Override public int getBaselineIndex() { return Font.ROMAN_BASELINE; }
                @Override public float[] getBaselineOffsets() { return new float[] {0, -0.3f * size, -0.8f * size}; }
                @Override public float getStrikethroughOffset() { return -0.3f * size; }
                @Override public float getStrikethroughThickness() { return size / 18; }
                @Override public float getUnderlineOffset() { return 0.1f * size; }
                @Override public float getUnderlineThickness() { return size / 18; }
            };
        }

        @Override
        public net.runelite.awt.impl.GlyphFace glyphFace(Font font, FontRenderContext frc) {
            final float size = font.getSize2D();
            return new net.runelite.awt.impl.GlyphFace() {
                @Override public float ascent() { return 0.8f * size; }
                @Override public float descent() { return 0.2f * size; }
                @Override public float leading() { return 0; }
                @Override public void advances(char[] text, int start, int count, int contextStart, int contextCount,
                                               boolean rtl, float[] out) {
                    for (int i = 0; i < count; i++) out[i] = width(text[start + i], size);
                }
                @Override public float advance(String cluster) { return width(cluster.charAt(0), size); }
                @Override public int glyphCode(int codePoint) { return codePoint + 3; }
                @Override public int codePointForGlyph(int glyphCode) { return glyphCode > 3 ? glyphCode - 3 : -1; }
                @Override public GeneralPath outline(String cluster) {
                    GeneralPath path = new GeneralPath();
                    char c = cluster.charAt(0);
                    if (Character.isWhitespace(c)) return path;
                    float w = width(c, size);
                    path.append(new Rectangle2D.Float(0.05f * size, -0.7f * size, w - 0.1f * size, 0.7f * size), false);
                    return path;
                }
            };
        }
    }
}
