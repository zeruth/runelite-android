/*
 * Copyright (c) 1997, 2013, Oracle and/or its affiliates. All rights reserved.
 * DO NOT ALTER OR REMOVE COPYRIGHT NOTICES OR THIS FILE HEADER.
 *
 * This code is free software; you can redistribute it and/or modify it
 * under the terms of the GNU General Public License version 2 only, as
 * published by the Free Software Foundation.  Oracle designates this
 * particular file as subject to the "Classpath" exception as provided
 * by Oracle in the LICENSE file that accompanied this code.
 *
 * This code is distributed in the hope that it will be useful, but WITHOUT
 * ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or
 * FITNESS FOR A PARTICULAR PURPOSE.  See the GNU General Public License
 * version 2 for more details (a copy is included in the LICENSE file that
 * accompanied this code).
 *
 * You should have received a copy of the GNU General Public License version
 * 2 along with this work; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin St, Fifth Floor, Boston, MA 02110-1301 USA.
 *
 * Please contact Oracle, 500 Oracle Parkway, Redwood Shores, CA 94065 USA
 * or visit www.oracle.com if you need additional information or have any
 * questions.
 */
package net.runelite.awt.impl;

import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Paint;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.font.FontRenderContext;
import java.awt.font.GlyphJustificationInfo;
import java.awt.font.GraphicAttribute;
import java.awt.font.LineMetrics;
import java.awt.font.NumericShaper;
import java.awt.font.TextAttribute;
import java.awt.font.TextHitInfo;
import java.awt.geom.AffineTransform;
import java.awt.geom.GeneralPath;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.text.AttributedCharacterIterator;
import java.text.AttributedCharacterIterator.Attribute;
import java.text.AttributedString;
import java.text.Bidi;
import java.text.CharacterIterator;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Map;

/**
 * One laid-out line of styled text: what {@link java.awt.font.TextLayout} is a facade over,
 * standing in for the JDK's package-private {@code java.awt.font.TextLine} and its
 * {@code sun.font} components. The caret, hit-test, highlight and justification logic is
 * the OpenJDK 8u {@code TextLayout}/{@code TextLine}/{@code TextJustifier} code over
 * per-character arrays; the glyphs are one {@link AndroidGlyphVector} per style and bidi
 * run, so advances are exactly the ones drawString and drawGlyphVector use.
 *
 * <p>It names nothing from {@code android.*} and no {@code TextLayout}, so the host
 * contracts run it over a face of their own (the JDK cannot have its {@code TextLayout}
 * replaced: the font natives see its package-private constructor). Lines are never
 * vertical and have no layout path, as on desktop without the internal path attribute.
 *
 * <p>Styles applied: {@code FONT} (or the font {@code Font.getFont} builds from the
 * attributes), {@code CHAR_REPLACEMENT}, {@code FOREGROUND}, {@code BACKGROUND},
 * {@code UNDERLINE}, {@code STRIKETHROUGH}, {@code RUN_DIRECTION}, {@code BIDI_EMBEDDING},
 * {@code NUMERIC_SHAPING} and {@code JUSTIFICATION}. Input-method highlights,
 * {@code SWAP_COLORS} and superscripts are not drawn; per-font attributes (size, weight,
 * tracking, transform) arrive through the font itself.
 */
public final class AwtTextLine {
    /** What a {@code TextLayout.CaretPolicy} decides, without naming the layout. */
    public interface StrongHit {
        TextHitInfo choose(TextHitInfo hit1, TextHitInfo hit2);
    }

    /** {@code TextJustifier.MAX_PRIORITY}. */
    private static final int MAX_PRIORITY = 3;

    /** A style and bidi run: contiguous logically, one level, one font or one graphic. */
    private static final class Run implements Cloneable {
        int start, limit;
        boolean rtl;
        Font font;
        GraphicAttribute graphic;
        AndroidGlyphVector glyphs;
        LineMetrics metrics;
        Paint foreground, background;
        boolean underline, strikethrough, swapColors;
        /** Pixels of the input method's own underline; 0 for none. */
        int imUnderline;
        float x, y, advance;
        float ascent, descent, leading, italicAngle;
        /** The run's baseline, or a GraphicAttribute TOP/BOTTOM alignment. */
        int baselineIndex;

        Run copy() {
            try {
                return (Run) clone();
            } catch (CloneNotSupportedException e) {
                throw new InternalError(e.toString());
            }
        }
    }

    /** The baseline a line is set on and the offsets of the others from it. */
    static final class Baseline {
        final byte index;
        final float[] offsets;

        Baseline(byte index, float[] offsets) {
            this.index = index;
            this.offsets = offsets;
        }
    }

    private final FontRenderContext frc;
    private final char[] chars;
    private final int characterCount;
    private final byte[] levels;
    private final boolean directionLTR;
    /** Visual to logical and back; null when the two are the same. */
    private final int[] v2l, l2v;
    private final int[] runOf;
    private final Run[] runs;
    private final float[] charX, charAdvance;
    private final float ascent, descent, leading;
    private final float advance, visibleAdvance;
    private final Baseline baseline;
    private final float justifyRatio;
    private final boolean justified;
    private final Rectangle2D naturalBounds;
    private Rectangle2D visualBounds;

    // ---------------------------------------------------------------- creation

    /** {@code new TextLayout(String, Font, FontRenderContext)}. */
    public static AwtTextLine create(String string, Font font, FontRenderContext frc) {
        if (font == null) throw new IllegalArgumentException("Null font passed to TextLayout constructor.");
        if (string == null) throw new IllegalArgumentException("Null string passed to TextLayout constructor.");
        if (string.length() == 0) throw new IllegalArgumentException("Zero length string passed to TextLayout constructor.");
        AttributedString text = new AttributedString(string);
        text.addAttribute(TextAttribute.FONT, font);
        // The font's own bidi attributes decide the run direction, as TextLine.fastCreateTextLine reads them.
        Map<TextAttribute, ?> fontAttributes = font.getAttributes();
        for (TextAttribute key : new TextAttribute[] {TextAttribute.RUN_DIRECTION, TextAttribute.BIDI_EMBEDDING,
                                                      TextAttribute.NUMERIC_SHAPING, TextAttribute.JUSTIFICATION}) {
            Object value = fontAttributes.get(key);
            if (value != null) text.addAttribute(key, value);
        }
        return create(text.getIterator(), frc);
    }

    /** {@code new TextLayout(String, Map, FontRenderContext)}. */
    public static AwtTextLine create(String string, Map<? extends Attribute, ?> attributes, FontRenderContext frc) {
        if (string == null) throw new IllegalArgumentException("Null string passed to TextLayout constructor.");
        if (attributes == null) throw new IllegalArgumentException("Null map passed to TextLayout constructor.");
        if (string.length() == 0) throw new IllegalArgumentException("Zero length string passed to TextLayout constructor.");
        return create(new AttributedString(string, attributes).getIterator(), frc);
    }

    /** {@code new TextLayout(AttributedCharacterIterator, FontRenderContext)}. */
    public static AwtTextLine create(AttributedCharacterIterator text, FontRenderContext frc) {
        if (text == null) throw new IllegalArgumentException("Null iterator passed to TextLayout constructor.");
        int start = text.getBeginIndex();
        int limit = text.getEndIndex();
        if (start == limit) throw new IllegalArgumentException("Zero length iterator passed to TextLayout constructor.");
        char[] chars = shapedChars(text, start, limit);
        Bidi bidi = new Bidi(text);
        byte[] levels = levels(bidi, chars.length);
        return new AwtTextLine(text, start, limit, chars, levels, bidi.baseIsLeftToRight(), frc,
            paragraphBaseline(text, chars, frc), justification(text), false);
    }

    /** A line of {@code text[start, limit)} with the levels of its paragraph; for the measurer. */
    static AwtTextLine create(AttributedCharacterIterator text, int start, int limit, char[] chars, byte[] levels,
                              boolean directionLTR, FontRenderContext frc, Baseline baseline, float justifyRatio) {
        return new AwtTextLine(text, start, limit, chars, levels, directionLTR, frc, baseline, justifyRatio, false);
    }

    /** The paragraph's characters with its numeric shaping applied, as TextMeasurer reads them. */
    static char[] shapedChars(AttributedCharacterIterator text, int start, int limit) {
        char[] chars = new char[limit - start];
        int i = 0;
        for (char c = text.setIndex(start); i < chars.length; c = text.next()) chars[i++] = c;
        text.setIndex(start);
        Object shaper = text.getAttribute(TextAttribute.NUMERIC_SHAPING);
        if (shaper instanceof NumericShaper) ((NumericShaper) shaper).shape(chars, 0, chars.length);
        return chars;
    }

    /** Per-char embedding levels, all zero for a left-to-right paragraph. */
    static byte[] levels(Bidi bidi, int count) {
        byte[] levels = new byte[count];
        if (!bidi.isLeftToRight()) {
            for (int i = 0; i < count; i++) levels[i] = (byte) bidi.getLevelAt(i);
        }
        return levels;
    }

    /** {@code TextAttribute.JUSTIFICATION} of the paragraph's first character, 1 when absent. */
    static float justification(AttributedCharacterIterator text) {
        text.first();
        Object o = text.getAttribute(TextAttribute.JUSTIFICATION);
        float ratio = o instanceof Number ? ((Number) o).floatValue() : 1f;
        return Math.max(0f, Math.min(1f, ratio));
    }

    /**
     * The baseline of the paragraph's first font, or of its first graphic when it has no
     * text (TextMeasurer.initAll), with the offsets normalized to it.
     */
    static Baseline paragraphBaseline(AttributedCharacterIterator text, char[] chars, FontRenderContext frc) {
        int start = text.getBeginIndex();
        GraphicAttribute firstGraphic = null;
        for (char c = text.first(); c != CharacterIterator.DONE; c = text.setIndex(text.getRunLimit())) {
            Map<Attribute, Object> attributes = text.getAttributes();
            Object graphic = attributes.get(TextAttribute.CHAR_REPLACEMENT);
            if (graphic instanceof GraphicAttribute) {
                if (firstGraphic == null) firstGraphic = (GraphicAttribute) graphic;
                if (text.getRunLimit() >= text.getEndIndex()) break;
                continue;
            }
            int at = text.getIndex() - start;
            LineMetrics lm = fontFor(attributes).getLineMetrics(chars, at, at + 1, frc);
            Baseline b = normalized((byte) lm.getBaselineIndex(), lm.getBaselineOffsets());
            text.first();
            return b;
        }
        text.first();
        byte index = firstGraphic == null ? (byte) Font.ROMAN_BASELINE : baselineFromGraphic(firstGraphic);
        LineMetrics lm = Font.getFont(new java.util.HashMap<Attribute, Object>()).getLineMetrics(" ", 0, 1, frc);
        return normalized(index, lm.getBaselineOffsets());
    }

    /** {@code TextLayout.getBaselineFromGraphic}. */
    static byte baselineFromGraphic(GraphicAttribute graphic) {
        byte alignment = (byte) graphic.getAlignment();
        if (alignment == GraphicAttribute.BOTTOM_ALIGNMENT || alignment == GraphicAttribute.TOP_ALIGNMENT) {
            return (byte) GraphicAttribute.ROMAN_BASELINE;
        }
        return alignment;
    }

    private static Baseline normalized(byte index, float[] offsets) {
        float[] result = offsets.clone();
        float base = result[index];
        if (base != 0) {
            for (int i = 0; i < result.length; i++) result[i] -= base;
        }
        return new Baseline(index, result);
    }

    private static Font fontFor(Map<Attribute, Object> attributes) {
        Object font = attributes.get(TextAttribute.FONT);
        return font instanceof Font ? (Font) font : Font.getFont(attributes);
    }

    private AwtTextLine(AttributedCharacterIterator text, int start, int limit, char[] chars, byte[] levels,
                        boolean directionLTR, FontRenderContext frc, Baseline baseline, float justifyRatio,
                        boolean justified) {
        this.frc = frc;
        this.chars = chars;
        this.characterCount = chars.length;
        this.levels = levels;
        this.directionLTR = directionLTR;
        this.baseline = baseline;
        this.justifyRatio = justifyRatio;
        this.justified = justified;
        int n = characterCount;

        boolean identity = true;
        for (byte level : levels) identity &= level == 0;
        if (identity) {
            v2l = l2v = null;
        } else {
            v2l = visualToLogical(levels);
            l2v = new int[n];
            for (int v = 0; v < n; v++) l2v[v2l[v]] = v;
        }

        // Logical runs: one per attribute run and level.
        ArrayList<Run> list = new ArrayList<Run>();
        int i = 0;
        while (i < n) {
            text.setIndex(start + i);
            int attributeLimit = Math.min(text.getRunLimit(), limit) - start;
            Map<Attribute, Object> attributes = text.getAttributes();
            Font font = fontFor(attributes);
            Object graphic = attributes.get(TextAttribute.CHAR_REPLACEMENT);
            for (int s = i; s < attributeLimit; ) {
                int e = s + 1;
                while (e < attributeLimit && levels[e] == levels[s]) e++;
                Run r = new Run();
                r.start = s;
                r.limit = e;
                r.rtl = (levels[s] & 1) != 0;
                r.font = font;
                r.graphic = graphic instanceof GraphicAttribute ? (GraphicAttribute) graphic : null;
                style(r, attributes, font);
                list.add(r);
                s = e;
            }
            i = attributeLimit;
        }
        text.setIndex(start);
        runs = list.toArray(new Run[0]);
        // Visual order: a run is contiguous on screen too, so its leftmost char places it.
        final int[] visualStart = new int[runs.length];
        for (int r = 0; r < runs.length; r++) {
            Run run = runs[r];
            visualStart[r] = logicalToVisual(run.rtl ? run.limit - 1 : run.start);
        }
        Integer[] order = new Integer[runs.length];
        for (int r = 0; r < order.length; r++) order[r] = r;
        Arrays.sort(order, new java.util.Comparator<Integer>() {
            @Override public int compare(Integer a, Integer b) {
                return visualStart[a] - visualStart[b];
            }
        });
        Run[] visual = new Run[runs.length];
        for (int r = 0; r < order.length; r++) visual[r] = runs[order[r]];
        System.arraycopy(visual, 0, runs, 0, runs.length);

        charX = new float[n];
        charAdvance = new float[n];
        runOf = new int[n];
        float pen = 0;
        for (int r = 0; r < runs.length; r++) {
            Run run = runs[r];
            run.x = pen;
            int count = run.limit - run.start;
            for (int c = run.start; c < run.limit; c++) runOf[c] = r;
            if (run.graphic != null) {
                float a = run.graphic.getAdvance();
                for (int k = 0; k < count; k++) {
                    int c = run.rtl ? run.limit - 1 - k : run.start + k;
                    charX[c] = pen + k * a;
                    charAdvance[c] = a;
                }
                run.advance = a * count;
                run.ascent = run.graphic.getAscent();
                run.descent = run.graphic.getDescent();
                run.leading = 0;
                run.italicAngle = 0;
                run.baselineIndex = run.graphic.getAlignment();
            } else {
                int flags = run.rtl ? Font.LAYOUT_RIGHT_TO_LEFT : Font.LAYOUT_LEFT_TO_RIGHT;
                run.glyphs = AndroidGlyphVector.layout(run.font, frc, chars, run.start, run.limit, flags);
                float[] p = run.glyphs.getGlyphPositions(0, count + 1, null);
                for (int g = 0; g < count; g++) {
                    int c = run.start + run.glyphs.getGlyphCharIndex(g);
                    charX[c] = pen + p[2 * g];
                    charAdvance[c] = p[2 * g + 2] - p[2 * g];
                }
                run.advance = p[2 * count];
                LineMetrics lm = run.font.getLineMetrics(chars, run.start, run.limit, frc);
                run.metrics = lm;
                run.ascent = lm.getAscent();
                run.descent = lm.getDescent();
                run.leading = lm.getLeading();
                run.italicAngle = run.font.getItalicAngle();
                run.baselineIndex = lm.getBaselineIndex();
            }
            pen += run.advance;
        }

        // TextLine.TextLineMetrics: graphics aligned to the top or bottom only stretch the line.
        float a = 0, d = 0, l = 0, maxGraphicHeight = 0, maxGraphicHeightWithLeading = 0;
        boolean fitTopAndBottomGraphics = false;
        for (Run run : runs) {
            if (run.baselineIndex >= 0) {
                float offset = baseline.offsets[run.baselineIndex];
                a = Math.max(a, -offset + run.ascent);
                float gd = offset + run.descent;
                d = Math.max(d, gd);
                l = Math.max(l, gd + run.leading);
            } else {
                fitTopAndBottomGraphics = true;
                float height = run.ascent + run.descent;
                maxGraphicHeight = Math.max(maxGraphicHeight, height);
                maxGraphicHeightWithLeading = Math.max(maxGraphicHeightWithLeading, height + run.leading);
            }
        }
        if (fitTopAndBottomGraphics) {
            if (maxGraphicHeight > a + d) d = maxGraphicHeight - a;
            if (maxGraphicHeightWithLeading > a + l) l = maxGraphicHeightWithLeading - a;
        }
        l -= d;
        ascent = a;
        descent = d;
        leading = l;
        for (Run run : runs) {
            if (run.baselineIndex == GraphicAttribute.TOP_ALIGNMENT) run.y = -ascent + run.ascent;
            else if (run.baselineIndex == GraphicAttribute.BOTTOM_ALIGNMENT) run.y = descent - run.descent;
            else run.y = baseline.offsets[run.baselineIndex];
        }
        advance = pen;
        visibleAdvance = computeVisibleAdvance();
        naturalBounds = computeItalicBounds();
    }

    /** A justified copy: the same runs with new positions and advances. */
    private AwtTextLine(AwtTextLine src, Run[] runs, float[] charX, float[] charAdvance) {
        this.frc = src.frc;
        this.chars = src.chars;
        this.characterCount = src.characterCount;
        this.levels = src.levels;
        this.directionLTR = src.directionLTR;
        this.v2l = src.v2l;
        this.l2v = src.l2v;
        this.runOf = src.runOf;
        this.runs = runs;
        this.charX = charX;
        this.charAdvance = charAdvance;
        this.ascent = src.ascent;
        this.descent = src.descent;
        this.leading = src.leading;
        this.baseline = src.baseline;
        this.justifyRatio = src.justifyRatio;
        this.justified = true;
        float pen = 0;
        for (Run run : runs) pen += run.advance;
        this.advance = pen;
        this.visibleAdvance = computeVisibleAdvance();
        this.naturalBounds = computeItalicBounds();
    }

    private static void style(Run r, Map<Attribute, Object> attributes, Font font) {
        Map<TextAttribute, ?> fontAttributes = font.getAttributes();
        attributes = mapHighlight(attributes);
        Object fg = attribute(attributes, fontAttributes, TextAttribute.FOREGROUND);
        Object bg = attribute(attributes, fontAttributes, TextAttribute.BACKGROUND);
        Object ul = attribute(attributes, fontAttributes, TextAttribute.UNDERLINE);
        Object st = attribute(attributes, fontAttributes, TextAttribute.STRIKETHROUGH);
        r.foreground = fg instanceof Paint ? (Paint) fg : null;
        r.background = bg instanceof Paint ? (Paint) bg : null;
        r.underline = ul instanceof Number && ((Number) ul).intValue() >= 0;
        r.strikethrough = Boolean.TRUE.equals(st);
        r.swapColors = Boolean.TRUE.equals(attribute(attributes, fontAttributes, TextAttribute.SWAP_COLORS));
        // The dotted, grey and dashed styles are drawn solid.
        Object im = attribute(attributes, fontAttributes, TextAttribute.INPUT_METHOD_UNDERLINE);
        r.imUnderline = !(im instanceof Number) || ((Number) im).intValue() < 0 ? 0
            : TextAttribute.UNDERLINE_LOW_TWO_PIXEL.equals(im) ? 2 : 1;
    }

    /** {@code StyledParagraph.addInputMethodAttrs}: a highlight stands for the style the toolkit maps it to. */
    private static Map<Attribute, Object> mapHighlight(Map<Attribute, Object> attributes) {
        Object value = attributes.get(TextAttribute.INPUT_METHOD_HIGHLIGHT);
        if (value instanceof java.text.Annotation) value = ((java.text.Annotation) value).getValue();
        if (!(value instanceof java.awt.im.InputMethodHighlight)) return attributes;
        java.awt.im.InputMethodHighlight highlight = (java.awt.im.InputMethodHighlight) value;
        Map<TextAttribute, ?> style = highlight.getStyle();
        if (style == null) style = java.awt.Toolkit.getDefaultToolkit().mapInputMethodHighlight(highlight);
        if (style == null) return attributes;
        Map<Attribute, Object> merged = new java.util.HashMap<Attribute, Object>(attributes);
        merged.putAll(style);
        return merged;
    }

    private static Object attribute(Map<Attribute, Object> attributes, Map<TextAttribute, ?> fontAttributes,
                                    TextAttribute key) {
        Object value = attributes.get(key);
        return value != null ? value : fontAttributes.get(key);
    }

    /** {@code BidiUtils.createVisualToLogicalMap}. */
    private static int[] visualToLogical(byte[] levels) {
        int len = levels.length;
        int[] mapping = new int[len];
        byte lowestOddLevel = (byte) (Bidi.DIRECTION_LEFT_TO_RIGHT + 126);
        byte highestLevel = 0;
        for (int i = 0; i < len; i++) {
            mapping[i] = i;
            byte level = levels[i];
            if (level > highestLevel) highestLevel = level;
            if ((level & 0x01) != 0 && level < lowestOddLevel) lowestOddLevel = level;
        }
        while (highestLevel >= lowestOddLevel) {
            int i = 0;
            for (;;) {
                while (i < len && levels[i] < highestLevel) i++;
                int begin = i++;
                if (begin == len) break;
                while (i < len && levels[i] >= highestLevel) i++;
                int end = i - 1;
                while (begin < end) {
                    int temp = mapping[begin];
                    mapping[begin] = mapping[end];
                    mapping[end] = temp;
                    ++begin;
                    --end;
                }
            }
            --highestLevel;
        }
        return mapping;
    }

    private float computeVisibleAdvance() {
        int n = characterCount;
        if (directionLTR) {
            int lastNonSpace = n - 1;
            while (lastNonSpace != -1 && Character.isSpaceChar(chars[visualToLogical(lastNonSpace)])) --lastNonSpace;
            if (lastNonSpace == n - 1) return advance;
            if (lastNonSpace == -1) return 0;
            int logIndex = visualToLogical(lastNonSpace);
            return charX[logIndex] + charAdvance[logIndex];
        }
        int leftmostNonSpace = 0;
        while (leftmostNonSpace != n && Character.isSpaceChar(chars[visualToLogical(leftmostNonSpace)])) ++leftmostNonSpace;
        if (leftmostNonSpace == n) return 0;
        if (leftmostNonSpace == 0) return advance;
        return advance - charX[visualToLogical(leftmostNonSpace)];
    }

    /** {@code TextLine.getItalicBounds}: logical extents of the runs, slanted by their italic angle. */
    private Rectangle2D computeItalicBounds() {
        float left = Float.MAX_VALUE, right = -Float.MAX_VALUE;
        float top = Float.MAX_VALUE, bottom = -Float.MAX_VALUE;
        for (Run run : runs) {
            float l = 0, r = run.advance, t = -run.ascent, b = run.descent;
            float ia = run.italicAngle;
            if (ia > 0) {
                l -= ia * b;
                r -= ia * t;
            } else if (ia < 0) {
                l -= ia * t;
                r -= ia * b;
            }
            left = Math.min(left, run.x + l);
            right = Math.max(right, run.x + r);
            top = Math.min(top, run.y + t);
            bottom = Math.max(bottom, run.y + b);
        }
        return new Rectangle2D.Float(left, top, right - left, bottom - top);
    }

    // ---------------------------------------------------------------- TextLine queries

    private int visualToLogical(int visualIndex) {
        return v2l == null ? visualIndex : v2l[visualIndex];
    }

    private int logicalToVisual(int logicalIndex) {
        return l2v == null ? logicalIndex : l2v[logicalIndex];
    }

    private boolean isCharLTR(int index) {
        return (levels[index] & 1) == 0;
    }

    private Run runAt(int index) {
        return runs[runOf[index]];
    }

    /** {@code TextLine.caretAtOffsetIsValid}: no caret inside a char that has no advance. */
    private boolean caretAtOffsetIsValid(int offset) {
        if (offset == 0 || offset == characterCount) return true;
        char c = chars[offset];
        if (c == '\t' || c == '\n' || c == '\r') return true;
        Run run = runAt(offset);
        return offset == run.start || run.graphic != null || charAdvance[offset] != 0;
    }

    /** The edge of the char a hit with this bias lies on. */
    private float charLinePosition(int index, boolean leading) {
        return isCharLTR(index) == leading ? charX[index] : charX[index] + charAdvance[index];
    }

    private Rectangle2D charBounds(int index) {
        Run run = runAt(index);
        Rectangle2D r;
        if (run.graphic != null) {
            r = run.graphic.getBounds();
            r.setRect(r.getX() + charX[index], r.getY() + run.y, r.getWidth(), r.getHeight());
        } else {
            int g = run.rtl ? run.limit - 1 - index : index - run.start;
            r = run.glyphs.getGlyphVisualBounds(g).getBounds2D();
            if (!r.isEmpty()) r.setRect(r.getX() + run.x, r.getY() + run.y, r.getWidth(), r.getHeight());
        }
        return r;
    }

    // ---------------------------------------------------------------- metrics

    public int getCharacterCount() { return characterCount; }

    public byte getBaseline() { return baseline.index; }

    public float[] getBaselineOffsets() { return baseline.offsets.clone(); }

    public float getAdvance() { return advance; }

    public float getVisibleAdvance() { return visibleAdvance; }

    public float getAscent() { return ascent; }

    public float getDescent() { return descent; }

    public float getLeading() { return leading; }

    public boolean isLeftToRight() { return directionLTR; }

    /** The advance of logical char {@code index}; for the measurer. */
    float charAdvance(int index) { return charAdvance[index]; }

    /** The bounds carets and highlights default to. */
    public Rectangle2D getNaturalBounds() {
        return new Rectangle2D.Float((float) naturalBounds.getX(), (float) naturalBounds.getY(),
            (float) naturalBounds.getWidth(), (float) naturalBounds.getHeight());
    }

    /** {@code TextLine.getVisualBounds}: the ink of every run, decorations included. */
    public Rectangle2D getBounds() {
        if (visualBounds == null) {
            Rectangle2D result = null;
            for (Run run : runs) {
                Rectangle2D r = null;
                if (run.graphic != null) {
                    for (int c = run.start; c < run.limit; c++) r = union(r, charBounds(c));
                } else {
                    Rectangle2D ink = run.glyphs.getVisualBounds();
                    if (!ink.isEmpty()) {
                        r = new Rectangle2D.Float((float) (ink.getX() + run.x), (float) (ink.getY() + run.y),
                            (float) ink.getWidth(), (float) ink.getHeight());
                    }
                    for (Rectangle2D deco : decorations(run)) r = union(r, deco);
                }
                if (r != null) result = union(result, r);
            }
            visualBounds = result != null ? result : new Rectangle2D.Float();
        }
        return new Rectangle2D.Float((float) visualBounds.getX(), (float) visualBounds.getY(),
            (float) visualBounds.getWidth(), (float) visualBounds.getHeight());
    }

    private static Rectangle2D union(Rectangle2D a, Rectangle2D b) {
        if (a == null) return b;
        a.add(b);
        return a;
    }

    private Rectangle2D[] decorations(Run run) {
        if (run.metrics == null || !(run.underline || run.strikethrough || run.imUnderline > 0)) return new Rectangle2D[0];
        ArrayList<Rectangle2D> result = new ArrayList<Rectangle2D>(3);
        LineMetrics lm = run.metrics;
        if (run.underline) {
            result.add(new Rectangle2D.Float(run.x, run.y + lm.getUnderlineOffset(), run.advance,
                Math.max(1f, lm.getUnderlineThickness())));
        }
        if (run.imUnderline > 0) {
            result.add(new Rectangle2D.Float(run.x, run.y + lm.getUnderlineOffset(), run.advance, run.imUnderline));
        }
        if (run.strikethrough) {
            result.add(new Rectangle2D.Float(run.x, run.y + lm.getStrikethroughOffset(), run.advance,
                Math.max(1f, lm.getStrikethroughThickness())));
        }
        return result.toArray(new Rectangle2D[0]);
    }

    /** {@code TextLine.getPixelBounds}: the ink rendered at (x, y) under {@code frc}, in device pixels. */
    public Rectangle getPixelBounds(FontRenderContext frc, float x, float y) {
        Rectangle2D ink = getBounds();
        if (ink.isEmpty()) return new Rectangle();
        AffineTransform tx = (frc != null ? frc : this.frc).getTransform();
        tx.translate(x, y);
        Rectangle2D device = tx.createTransformedShape(ink).getBounds2D();
        int left = (int) Math.floor(device.getMinX());
        int top = (int) Math.floor(device.getMinY());
        return new Rectangle(left, top, (int) Math.ceil(device.getMaxX()) - left, (int) Math.ceil(device.getMaxY()) - top);
    }

    /** {@code TextLine.getOutline}: the runs' glyph outlines and decorations, the font transforms applied. */
    public Shape getOutline(AffineTransform tx) {
        GeneralPath result = new GeneralPath(GeneralPath.WIND_NON_ZERO);
        for (Run run : runs) {
            if (run.graphic != null) {
                for (int c = run.start; c < run.limit; c++) {
                    result.append(run.graphic.getOutline(AffineTransform.getTranslateInstance(charX[c], run.y)), false);
                }
            } else {
                result.append(run.glyphs.getOutline(run.x, run.y), false);
                for (Rectangle2D deco : decorations(run)) result.append(deco, false);
            }
        }
        return tx == null ? result : tx.createTransformedShape(result);
    }

    /** Draws each run with drawGlyphVector, so unedited runs take drawString's own path. */
    public void draw(Graphics2D g2, float x, float y) {
        for (Run run : runs) {
            Paint saved = g2.getPaint();
            try {
                Paint background = run.background, foreground = run.foreground;
                if (run.swapColors) { // sun.font.Decoration
                    Paint swapped = background;
                    background = foreground == null ? saved : foreground;
                    if (swapped != null) {
                        foreground = swapped;
                    } else if (background instanceof java.awt.Color) {
                        java.awt.Color c = (java.awt.Color) background;
                        foreground = 33 * c.getRed() + 53 * c.getGreen() + 14 * c.getBlue() > 18500
                            ? java.awt.Color.black : java.awt.Color.white;
                    } else {
                        foreground = java.awt.Color.white;
                    }
                }
                if (background != null) {
                    g2.setPaint(background);
                    g2.fill(new Rectangle2D.Float(x + run.x, y + run.y - run.ascent, run.advance,
                        run.ascent + run.descent + run.leading));
                    g2.setPaint(saved);
                }
                if (foreground != null) g2.setPaint(foreground);
                if (run.graphic != null) {
                    for (int k = 0; k < run.limit - run.start; k++) {
                        int c = run.rtl ? run.limit - 1 - k : run.start + k;
                        run.graphic.draw(g2, x + charX[c], y + run.y);
                    }
                } else {
                    g2.drawGlyphVector(run.glyphs, x + run.x, y + run.y);
                    for (Rectangle2D deco : decorations(run)) {
                        g2.fill(new Rectangle2D.Double(deco.getX() + x, deco.getY() + y, deco.getWidth(), deco.getHeight()));
                    }
                }
            } finally {
                g2.setPaint(saved);
            }
        }
    }

    // ---------------------------------------------------------------- carets (TextLayout 8u)

    private void checkTextHit(TextHitInfo hit) {
        if (hit == null) throw new IllegalArgumentException("TextHitInfo is null.");
        if (hit.getInsertionIndex() < 0 || hit.getInsertionIndex() > characterCount) {
            throw new IllegalArgumentException("TextHitInfo is out of range");
        }
    }

    private int hitToCaret(TextHitInfo hit) {
        int hitIndex = hit.getCharIndex();
        if (hitIndex < 0) return directionLTR ? 0 : characterCount;
        if (hitIndex >= characterCount) return directionLTR ? characterCount : 0;
        int visIndex = logicalToVisual(hitIndex);
        if (hit.isLeadingEdge() != isCharLTR(hitIndex)) ++visIndex;
        return visIndex;
    }

    private TextHitInfo caretToHit(int caret) {
        if (caret == 0 || caret == characterCount) {
            if ((caret == characterCount) == directionLTR) return TextHitInfo.leading(characterCount);
            return TextHitInfo.trailing(-1);
        }
        int charIndex = visualToLogical(caret);
        return isCharLTR(charIndex) ? TextHitInfo.leading(charIndex) : TextHitInfo.trailing(charIndex);
    }

    private boolean caretIsValid(int caret) {
        if (caret == characterCount || caret == 0) return true;
        int offset = visualToLogical(caret);
        if (!isCharLTR(offset)) {
            offset = visualToLogical(caret - 1);
            if (isCharLTR(offset)) return true;
        }
        return caretAtOffsetIsValid(offset);
    }

    /** Position and inverse slope of the caret at a visual caret index, against {@code bounds}. */
    private float[] caretInfo(int caret, Rectangle2D bounds, float[] info) {
        float top1X, top2X, bottom1X, bottom2X;
        if (caret == 0 || caret == characterCount) {
            float pos;
            int logIndex;
            if (caret == characterCount) {
                logIndex = visualToLogical(characterCount - 1);
                pos = charX[logIndex] + charAdvance[logIndex];
            } else {
                logIndex = visualToLogical(caret);
                pos = charX[logIndex];
            }
            Run run = runAt(logIndex);
            float angle = run.italicAngle;
            top1X = top2X = pos + angle * run.ascent;
            bottom1X = bottom2X = pos - angle * run.descent;
        } else {
            int logIndex = visualToLogical(caret - 1);
            Run run = runAt(logIndex);
            float pos1 = charX[logIndex] + charAdvance[logIndex];
            if (run.italicAngle != 0) {
                top1X = pos1 + run.italicAngle * run.ascent;
                bottom1X = pos1 - run.italicAngle * run.descent;
            } else {
                top1X = bottom1X = pos1;
            }
            logIndex = visualToLogical(caret);
            run = runAt(logIndex);
            float pos2 = charX[logIndex];
            if (run.italicAngle != 0) {
                top2X = pos2 + run.italicAngle * run.ascent;
                bottom2X = pos2 - run.italicAngle * run.descent;
            } else {
                top2X = bottom2X = pos2;
            }
        }
        float topX = (top1X + top2X) / 2;
        float bottomX = (bottom1X + bottom2X) / 2;
        if (info == null) info = new float[2];
        info[1] = (float) ((topX - bottomX) / bounds.getHeight());
        info[0] = (float) (bottomX + info[1] * bounds.getMaxY());
        return info;
    }

    /**
     * {@code TextLayout.getCaretInfo}: position and slope of the caret, then its two ends
     * from the hit character's own ascent and descent.
     */
    public float[] getCaretInfo(TextHitInfo hit, Rectangle2D bounds) {
        checkTextHit(hit);
        if (bounds == null) throw new IllegalArgumentException("Null Rectangle2D passed to TextLayout.getCaretInfo()");
        float[] info = new float[6];
        caretInfo(hitToCaret(hit), bounds, info);
        double p1x, p1y, p2x, p2y;
        int charix = hit.getCharIndex();
        if (charix == -1 || charix == characterCount) {
            boolean low = directionLTR == (charix == -1);
            p1x = p2x = low ? 0 : advance;
            p1y = -ascent;
            p2y = descent;
        } else {
            Run run = runAt(charix);
            double angle = run.italicAngle;
            double xbase = charLinePosition(charix, hit.isLeadingEdge());
            if (run.baselineIndex < 0) {
                p1x = p2x = xbase;
                double height = run.ascent + run.descent;
                if (run.baselineIndex == GraphicAttribute.TOP_ALIGNMENT) {
                    p1y = -ascent;
                    p2y = p1y + height;
                } else {
                    p2y = descent;
                    p1y = p2y - height;
                }
            } else {
                float bo = baseline.offsets[run.baselineIndex];
                p1x = xbase + angle * run.ascent;
                p2x = xbase - angle * run.descent;
                p1y = bo - run.ascent;
                p2y = bo + run.descent;
            }
        }
        info[2] = (float) p1x;
        info[3] = (float) p1y;
        info[4] = (float) p2x;
        info[5] = (float) p2y;
        return info;
    }

    public float[] getCaretInfo(TextHitInfo hit) {
        return getCaretInfo(hit, naturalBounds);
    }

    /** The caret of a visual caret index across {@code bounds}, optionally kept inside it. */
    private double[] caretPath(int caret, Rectangle2D bounds, boolean clipToBounds) {
        float[] info = caretInfo(caret, bounds, null);
        double pos = info[0];
        double slope = info[1];
        double left = bounds.getX();
        double right = left + bounds.getWidth();
        double top = bounds.getY();
        double bottom = top + bounds.getHeight();
        double x0 = pos - top * slope;
        double x1 = pos - bottom * slope;
        if (clipToBounds && slope != 0) {
            // A slanted caret leaving the box runs along its edge instead, so highlights stay inside.
            if (x0 > right) {
                return new double[] {right, top, right, (pos - right) / slope, x1, bottom};
            }
            if (x0 < left) {
                return new double[] {left, top, left, (pos - left) / slope, x1, bottom};
            }
            if (x1 < left) {
                return new double[] {x0, top, left, (pos - left) / slope, left, bottom};
            }
            if (x1 > right) {
                return new double[] {x0, top, right, (pos - right) / slope, right, bottom};
            }
        }
        return new double[] {x0, top, x1, bottom};
    }

    private double[] caretPath(TextHitInfo hit, Rectangle2D bounds) {
        float[] info = getCaretInfo(hit, bounds);
        return new double[] {info[2], info[3], info[4], info[5]};
    }

    private static GeneralPath pathToShape(double[] path, boolean close) {
        GeneralPath result = new GeneralPath(GeneralPath.WIND_EVEN_ODD, path.length);
        result.moveTo((float) path[0], (float) path[1]);
        for (int i = 2; i < path.length; i += 2) result.lineTo((float) path[i], (float) path[i + 1]);
        if (close) result.closePath();
        return result;
    }

    public Shape getCaretShape(TextHitInfo hit, Rectangle2D bounds) {
        checkTextHit(hit);
        if (bounds == null) throw new IllegalArgumentException("Null Rectangle2D passed to TextLayout.getCaret()");
        return pathToShape(caretPath(hit, bounds), false);
    }

    public Shape getCaretShape(TextHitInfo hit) {
        return getCaretShape(hit, naturalBounds);
    }

    /** The default caret policy: the lower level wins, then the leading edge, then hit1. */
    public TextHitInfo getStrongHit(TextHitInfo hit1, TextHitInfo hit2) {
        byte hit1Level = getCharacterLevel(hit1.getCharIndex());
        byte hit2Level = getCharacterLevel(hit2.getCharIndex());
        if (hit1Level == hit2Level) {
            return hit2.isLeadingEdge() && !hit1.isLeadingEdge() ? hit2 : hit1;
        }
        return hit1Level < hit2Level ? hit1 : hit2;
    }

    private TextHitInfo strong(StrongHit policy, TextHitInfo hit1, TextHitInfo hit2) {
        return policy == null ? getStrongHit(hit1, hit2) : policy.choose(hit1, hit2);
    }

    public byte getCharacterLevel(int index) {
        if (index < -1 || index > characterCount) {
            throw new IllegalArgumentException("Index is out of range in getCharacterLevel.");
        }
        if (index == -1 || index == characterCount) return (byte) (directionLTR ? 0 : 1);
        return levels[index];
    }

    /** {@code policy} null means the default policy. */
    public Shape[] getCaretShapes(int offset, Rectangle2D bounds, StrongHit policy) {
        if (offset < 0 || offset > characterCount) {
            throw new IllegalArgumentException("Offset out of bounds in TextLayout.getCaretShapes()");
        }
        if (bounds == null) throw new IllegalArgumentException("Null Rectangle2D passed to TextLayout.getCaretShapes()");
        Shape[] result = new Shape[2];
        TextHitInfo hit = TextHitInfo.afterOffset(offset);
        int hitCaret = hitToCaret(hit);
        Shape hitShape = pathToShape(caretPath(hit, bounds), false);
        TextHitInfo otherHit = hit.getOtherHit();
        int otherCaret = hitToCaret(otherHit);
        if (hitCaret == otherCaret) {
            result[0] = hitShape;
        } else {
            Shape otherShape = pathToShape(caretPath(otherHit, bounds), false);
            if (strong(policy, hit, otherHit).equals(hit)) {
                result[0] = hitShape;
                result[1] = otherShape;
            } else {
                result[0] = otherShape;
                result[1] = hitShape;
            }
        }
        return result;
    }

    public Shape[] getCaretShapes(int offset, Rectangle2D bounds) {
        return getCaretShapes(offset, bounds, null);
    }

    public Shape[] getCaretShapes(int offset) {
        return getCaretShapes(offset, naturalBounds, null);
    }

    public TextHitInfo getNextRightHit(TextHitInfo hit) {
        checkTextHit(hit);
        int caret = hitToCaret(hit);
        if (caret == characterCount) return null;
        do {
            ++caret;
        } while (!caretIsValid(caret));
        return caretToHit(caret);
    }

    public TextHitInfo getNextRightHit(int offset, StrongHit policy) {
        if (offset < 0 || offset > characterCount) {
            throw new IllegalArgumentException("Offset out of bounds in TextLayout.getNextRightHit()");
        }
        TextHitInfo hit1 = TextHitInfo.afterOffset(offset);
        TextHitInfo hit2 = hit1.getOtherHit();
        TextHitInfo nextHit = getNextRightHit(strong(policy, hit1, hit2));
        if (nextHit == null) return null;
        return strong(policy, getVisualOtherHit(nextHit), nextHit);
    }

    public TextHitInfo getNextLeftHit(TextHitInfo hit) {
        checkTextHit(hit);
        int caret = hitToCaret(hit);
        if (caret == 0) return null;
        do {
            --caret;
        } while (!caretIsValid(caret));
        return caretToHit(caret);
    }

    public TextHitInfo getNextLeftHit(int offset, StrongHit policy) {
        if (offset < 0 || offset > characterCount) {
            throw new IllegalArgumentException("Offset out of bounds in TextLayout.getNextLeftHit()");
        }
        TextHitInfo hit1 = TextHitInfo.afterOffset(offset);
        TextHitInfo hit2 = hit1.getOtherHit();
        TextHitInfo nextHit = getNextLeftHit(strong(policy, hit1, hit2));
        if (nextHit == null) return null;
        return strong(policy, getVisualOtherHit(nextHit), nextHit);
    }

    public TextHitInfo getVisualOtherHit(TextHitInfo hit) {
        checkTextHit(hit);
        int hitCharIndex = hit.getCharIndex();
        int charIndex;
        boolean leading;
        if (hitCharIndex == -1 || hitCharIndex == characterCount) {
            boolean atLeft = directionLTR == (hitCharIndex == -1);
            charIndex = visualToLogical(atLeft ? 0 : characterCount - 1);
            leading = atLeft ? isCharLTR(charIndex) : !isCharLTR(charIndex);
        } else {
            int visIndex = logicalToVisual(hitCharIndex);
            boolean movedToRight;
            if (isCharLTR(hitCharIndex) == hit.isLeadingEdge()) {
                --visIndex;
                movedToRight = false;
            } else {
                ++visIndex;
                movedToRight = true;
            }
            if (visIndex > -1 && visIndex < characterCount) {
                charIndex = visualToLogical(visIndex);
                leading = movedToRight == isCharLTR(charIndex);
            } else {
                charIndex = (movedToRight == directionLTR) ? characterCount : -1;
                leading = charIndex == characterCount;
            }
        }
        return leading ? TextHitInfo.leading(charIndex) : TextHitInfo.trailing(charIndex);
    }

    public void hitToPoint(TextHitInfo hit, Point2D point) {
        if (hit == null || point == null) {
            throw new NullPointerException((hit == null ? "hit" : "point") + " can't be null");
        }
        checkTextHit(hit);
        float adv = 0, off = 0;
        int ix = hit.getCharIndex();
        if (ix == -1 || ix == characterCount) {
            adv = (directionLTR == (ix == -1)) ? 0 : advance;
        } else {
            adv = charLinePosition(ix, hit.isLeadingEdge());
            off = runAt(ix).y;
        }
        point.setLocation(adv, off);
    }

    /**
     * {@code TextLayout.hitTestChar}: the nearest char centre wins, along the baseline
     * twice as strongly as across it, then the side of its (slanted) centre line.
     */
    public TextHitInfo hitTestChar(float x, float y, Rectangle2D bounds) {
        if (x < bounds.getMinX()) {
            return directionLTR ? TextHitInfo.leading(0) : TextHitInfo.trailing(characterCount - 1);
        } else if (x >= bounds.getMaxX()) {
            return directionLTR ? TextHitInfo.trailing(characterCount - 1) : TextHitInfo.leading(0);
        }
        double distance = Double.MAX_VALUE;
        int index = 0;
        int trail = -1;
        int lastRun = -1;
        float icx = 0, icy = 0, ia = 0, cy = 0, dya = 0, ydsq = 0;
        for (int i = 0; i < characterCount; ++i) {
            if (!caretAtOffsetIsValid(i)) continue;
            if (trail == -1) trail = i;
            Run run = runAt(i);
            if (runOf[i] != lastRun) {
                lastRun = runOf[i];
                if (run.baselineIndex == GraphicAttribute.TOP_ALIGNMENT) {
                    cy = -(ascent - run.ascent);
                } else if (run.baselineIndex == GraphicAttribute.BOTTOM_ALIGNMENT) {
                    cy = descent - run.descent;
                } else {
                    cy = baseline.offsets[run.baselineIndex];
                }
                float dy = (run.descent - run.ascent) / 2 - cy;
                dya = dy * run.italicAngle;
                cy += dy;
                ydsq = (cy - y) * (cy - y);
            }
            float cx = charX[i] + charAdvance[i] / 2 - dya;
            double nd = Math.sqrt(4 * (cx - x) * (cx - x) + ydsq);
            if (nd < distance) {
                distance = nd;
                index = i;
                trail = -1;
                icx = cx;
                icy = cy;
                ia = run.italicAngle;
            }
        }
        boolean left = x < icx - (y - icy) * ia;
        boolean leading = isCharLTR(index) == left;
        if (trail == -1) trail = characterCount;
        return leading ? TextHitInfo.leading(index) : TextHitInfo.trailing(trail - 1);
    }

    public TextHitInfo hitTestChar(float x, float y) {
        return hitTestChar(x, y, naturalBounds);
    }

    // ---------------------------------------------------------------- highlights

    /** Joins two caret paths into one polygon without letting its sides cross. */
    private static GeneralPath boundingShape(double[] path0, double[] path1) {
        GeneralPath result = pathToShape(path0, false);
        boolean sameDirection = (path0[1] > path0[path0.length - 1]) == (path1[1] > path1[path1.length - 1]);
        int start, limit, increment;
        if (sameDirection) {
            start = path1.length - 2;
            limit = -2;
            increment = -2;
        } else {
            start = 0;
            limit = path1.length;
            increment = 2;
        }
        for (int i = start; i != limit; i += increment) result.lineTo((float) path1[i], (float) path1[i + 1]);
        result.closePath();
        return result;
    }

    private GeneralPath caretBoundingShape(int caret0, int caret1, Rectangle2D bounds) {
        if (caret0 > caret1) {
            int temp = caret0;
            caret0 = caret1;
            caret1 = temp;
        }
        return boundingShape(caretPath(caret0, bounds, true), caretPath(caret1, bounds, true));
    }

    private GeneralPath leftShape(Rectangle2D bounds) {
        double[] path0 = {bounds.getX(), bounds.getY() + bounds.getHeight(), bounds.getX(), bounds.getY()};
        return boundingShape(path0, caretPath(0, bounds, true));
    }

    private GeneralPath rightShape(Rectangle2D bounds) {
        double right = bounds.getX() + bounds.getWidth();
        double[] path1 = {right, bounds.getY() + bounds.getHeight(), right, bounds.getY()};
        return boundingShape(caretPath(characterCount, bounds, true), path1);
    }

    public Shape getVisualHighlightShape(TextHitInfo firstEndpoint, TextHitInfo secondEndpoint, Rectangle2D bounds) {
        checkTextHit(firstEndpoint);
        checkTextHit(secondEndpoint);
        if (bounds == null) {
            throw new IllegalArgumentException("Null Rectangle2D passed to TextLayout.getVisualHighlightShape()");
        }
        GeneralPath result = new GeneralPath(GeneralPath.WIND_EVEN_ODD);
        int firstCaret = hitToCaret(firstEndpoint);
        int secondCaret = hitToCaret(secondEndpoint);
        result.append(caretBoundingShape(firstCaret, secondCaret, bounds), false);
        if (firstCaret == 0 || secondCaret == 0) {
            GeneralPath ls = leftShape(bounds);
            if (!ls.getBounds().isEmpty()) result.append(ls, false);
        }
        if (firstCaret == characterCount || secondCaret == characterCount) {
            GeneralPath rs = rightShape(bounds);
            if (!rs.getBounds().isEmpty()) result.append(rs, false);
        }
        return result;
    }

    public Shape getVisualHighlightShape(TextHitInfo firstEndpoint, TextHitInfo secondEndpoint) {
        return getVisualHighlightShape(firstEndpoint, secondEndpoint, naturalBounds);
    }

    public Shape getLogicalHighlightShape(int firstEndpoint, int secondEndpoint, Rectangle2D bounds) {
        if (bounds == null) {
            throw new IllegalArgumentException("Null Rectangle2D passed to TextLayout.getLogicalHighlightShape()");
        }
        if (firstEndpoint > secondEndpoint) {
            int t = firstEndpoint;
            firstEndpoint = secondEndpoint;
            secondEndpoint = t;
        }
        if (firstEndpoint < 0 || secondEndpoint > characterCount) {
            throw new IllegalArgumentException("Range is invalid in TextLayout.getLogicalHighlightShape()");
        }
        GeneralPath result = new GeneralPath(GeneralPath.WIND_EVEN_ODD);
        int[] carets = new int[10];
        int count = 0;
        if (firstEndpoint < secondEndpoint) {
            int logIndex = firstEndpoint;
            do {
                carets[count++] = hitToCaret(TextHitInfo.leading(logIndex));
                boolean ltr = isCharLTR(logIndex);
                do {
                    logIndex++;
                } while (logIndex < secondEndpoint && isCharLTR(logIndex) == ltr);
                carets[count++] = hitToCaret(TextHitInfo.trailing(logIndex - 1));
                if (count == carets.length) carets = Arrays.copyOf(carets, carets.length + 10);
            } while (logIndex < secondEndpoint);
        } else {
            count = 2;
            carets[0] = carets[1] = hitToCaret(TextHitInfo.leading(firstEndpoint));
        }
        for (int i = 0; i < count; i += 2) result.append(caretBoundingShape(carets[i], carets[i + 1], bounds), false);
        if (firstEndpoint != secondEndpoint) {
            if ((directionLTR && firstEndpoint == 0) || (!directionLTR && secondEndpoint == characterCount)) {
                GeneralPath ls = leftShape(bounds);
                if (!ls.getBounds().isEmpty()) result.append(ls, false);
            }
            if ((directionLTR && secondEndpoint == characterCount) || (!directionLTR && firstEndpoint == 0)) {
                GeneralPath rs = rightShape(bounds);
                if (!rs.getBounds().isEmpty()) result.append(rs, false);
            }
        }
        return result;
    }

    public Shape getLogicalHighlightShape(int firstEndpoint, int secondEndpoint) {
        return getLogicalHighlightShape(firstEndpoint, secondEndpoint, naturalBounds);
    }

    public int[] getLogicalRangesForVisualSelection(TextHitInfo firstEndpoint, TextHitInfo secondEndpoint) {
        checkTextHit(firstEndpoint);
        checkTextHit(secondEndpoint);
        boolean[] included = new boolean[characterCount];
        int startIndex = hitToCaret(firstEndpoint);
        int limitIndex = hitToCaret(secondEndpoint);
        if (startIndex > limitIndex) {
            int t = startIndex;
            startIndex = limitIndex;
            limitIndex = t;
        }
        for (int visIndex = startIndex; visIndex < limitIndex; visIndex++) included[visualToLogical(visIndex)] = true;
        int count = 0;
        boolean inrun = false;
        for (int i = 0; i < characterCount; i++) {
            if (included[i] != inrun) {
                inrun = !inrun;
                if (inrun) count++;
            }
        }
        int[] ranges = new int[count * 2];
        count = 0;
        inrun = false;
        for (int i = 0; i < characterCount; i++) {
            if (included[i] != inrun) {
                ranges[count++] = i;
                inrun = !inrun;
            }
        }
        if (inrun) ranges[count++] = characterCount;
        return ranges;
    }

    public Shape getBlackBoxBounds(int firstEndpoint, int secondEndpoint) {
        if (firstEndpoint > secondEndpoint) {
            int t = firstEndpoint;
            firstEndpoint = secondEndpoint;
            secondEndpoint = t;
        }
        if (firstEndpoint < 0 || secondEndpoint > characterCount) {
            throw new IllegalArgumentException("Invalid range passed to TextLayout.getBlackBoxBounds()");
        }
        GeneralPath result = new GeneralPath(GeneralPath.WIND_NON_ZERO);
        for (int logIndex = firstEndpoint; logIndex < secondEndpoint; logIndex++) {
            Rectangle2D r = charBounds(logIndex);
            if (!r.isEmpty()) result.append(r, false);
        }
        return result;
    }

    // ---------------------------------------------------------------- justification

    public boolean isJustified() { return justified; }

    /**
     * {@code TextLine.getJustifiedLine} over the whole line less its trailing whitespace:
     * whitespace grows (up to a font size per side) or shrinks, CJK ideographs take
     * inter-character space, everything else keeps its advance ({@code
     * ExtendedTextSourceLabel.getJustificationInfos}).
     */
    public AwtTextLine justify(float justificationWidth) {
        if (justificationWidth <= 0) {
            throw new IllegalArgumentException("justificationWidth <= 0 passed to TextLayout.getJustifiedLayout()");
        }
        if (justified) throw new Error("Can't justify again.");
        int n = characterCount;
        int limit = n;
        while (limit > 0 && Character.isWhitespace(chars[limit - 1])) --limit;
        float justifyAdvance = 0;
        for (int c = 0; c < limit; c++) justifyAdvance += charAdvance[c];
        float justifyDelta = (justificationWidth - justifyAdvance) * justifyRatio;

        GlyphJustificationInfo[] infos = new GlyphJustificationInfo[n];
        for (int v = 0; v < n; v++) {
            int c = visualToLogical(v);
            if (c >= limit) continue;
            Run run = runAt(c);
            if (run.graphic != null) {
                infos[v] = run.graphic.getJustificationInfo();
                continue;
            }
            float size = run.font.getSize2D();
            char ch = chars[c];
            if (charAdvance[c] == 0) {
                infos[v] = nullInfo();
            } else if (Character.isWhitespace(ch)) {
                infos[v] = new GlyphJustificationInfo(size, true, GlyphJustificationInfo.PRIORITY_WHITESPACE, 0, size,
                    true, GlyphJustificationInfo.PRIORITY_WHITESPACE, 0, size / 4f);
            } else if ((ch >= 0x4e00 && ch < 0xa000) || (ch >= 0xac00 && ch < 0xd7b0) || (ch >= 0xf900 && ch < 0xfb00)) {
                infos[v] = new GlyphJustificationInfo(size, true, GlyphJustificationInfo.PRIORITY_INTERCHAR, size, size,
                    false, GlyphJustificationInfo.PRIORITY_NONE, 0, 0);
            } else {
                infos[v] = nullInfo();
            }
        }
        int infoStart = 0, infoLimit = n;
        while (infoStart < infoLimit && infos[infoStart] == null) ++infoStart;
        while (infoLimit > infoStart && infos[infoLimit - 1] == null) --infoLimit;
        float[] deltas = justifyDeltas(infos, infoStart, infoLimit, justifyDelta);

        // ExtendedTextSourceLabel.applyJustificationDeltas: whitespace widens in place, other
        // glyphs move by their left delta and push what follows by their right one.
        float[] x = charX.clone();
        float[] adv = charAdvance.clone();
        Run[] newRuns = new Run[runs.length];
        float deltaPos = 0;
        for (int r = 0; r < runs.length; r++) {
            Run run = runs[r].copy();
            float before = deltaPos;
            int count = run.limit - run.start;
            for (int k = 0; k < count; k++) {
                int c = run.rtl ? run.limit - 1 - k : run.start + k;
                int v = logicalToVisual(c);
                if (Character.isWhitespace(chars[c])) {
                    x[c] += deltaPos;
                    float deltaAdv = deltas[2 * v] + deltas[2 * v + 1];
                    adv[c] += deltaAdv;
                    deltaPos += deltaAdv;
                } else {
                    deltaPos += deltas[2 * v];
                    x[c] += deltaPos;
                    deltaPos += deltas[2 * v + 1];
                }
            }
            run.x += before;
            run.advance += deltaPos - before;
            if (run.glyphs != null && deltaPos != before) {
                AndroidGlyphVector gv = (AndroidGlyphVector) run.glyphs.clone();
                for (int g = 0; g < count; g++) {
                    int c = run.start + gv.getGlyphCharIndex(g);
                    Point2D p = gv.getGlyphPosition(g);
                    gv.setGlyphPosition(g, new Point2D.Float(x[c] - run.x, (float) p.getY()));
                }
                Point2D end = gv.getGlyphPosition(count);
                gv.setGlyphPosition(count, new Point2D.Float(run.advance, (float) end.getY()));
                run.glyphs = gv;
            }
            newRuns[r] = run;
        }
        return new AwtTextLine(this, newRuns, x, adv);
    }

    private static GlyphJustificationInfo nullInfo() {
        return new GlyphJustificationInfo(0, false, GlyphJustificationInfo.PRIORITY_NONE, 0, 0,
            false, GlyphJustificationInfo.PRIORITY_NONE, 0, 0);
    }

    /**
     * {@code TextJustifier.justify}: passes through the priorities from highest to lowest,
     * each absorbing as much of {@code delta} as its limits allow; the first priority that
     * had any glyph takes what is left. Returns left and right deltas per info.
     */
    private static float[] justifyDeltas(GlyphJustificationInfo[] info, int start, int limit, float delta) {
        float[] deltas = new float[info.length * 2];
        boolean grow = delta > 0;
        int fallbackPriority = -1;
        for (int p = 0; delta != 0; p++) {
            boolean lastPass = p > MAX_PRIORITY;
            if (lastPass) p = fallbackPriority;
            float weight = 0, gslimit = 0, absorbweight = 0;
            for (int i = start; i < limit; i++) {
                GlyphJustificationInfo gi = info[i];
                if (gi == null || (grow ? gi.growPriority : gi.shrinkPriority) != p) continue;
                if (fallbackPriority == -1) fallbackPriority = p;
                if (i != start) {
                    weight += gi.weight;
                    if (grow) {
                        gslimit += gi.growLeftLimit;
                        if (gi.growAbsorb) absorbweight += gi.weight;
                    } else {
                        gslimit += gi.shrinkLeftLimit;
                        if (gi.shrinkAbsorb) absorbweight += gi.weight;
                    }
                }
                if (i + 1 != limit) {
                    weight += gi.weight;
                    if (grow) {
                        gslimit += gi.growRightLimit;
                        if (gi.growAbsorb) absorbweight += gi.weight;
                    } else {
                        gslimit += gi.shrinkRightLimit;
                        if (gi.shrinkAbsorb) absorbweight += gi.weight;
                    }
                }
            }
            if (!grow) gslimit = -gslimit;
            boolean hitLimit = (weight == 0) || (!lastPass && ((delta < 0) == (delta < gslimit)));
            boolean absorbing = hitLimit && absorbweight > 0;
            float weightedDelta = delta / weight;
            float weightedAbsorb = 0;
            if (absorbing) weightedAbsorb = (delta - gslimit) / absorbweight;
            for (int i = start; i < limit; i++) {
                GlyphJustificationInfo gi = info[i];
                if (gi == null || (grow ? gi.growPriority : gi.shrinkPriority) != p) continue;
                int n = i * 2;
                if (i != start) {
                    float d;
                    if (hitLimit) {
                        d = grow ? gi.growLeftLimit : -gi.shrinkLeftLimit;
                        if (absorbing) d += gi.weight * weightedAbsorb;
                    } else {
                        d = gi.weight * weightedDelta;
                    }
                    deltas[n] += d;
                }
                n++;
                if (i + 1 != limit) {
                    float d;
                    if (hitLimit) {
                        d = grow ? gi.growRightLimit : -gi.shrinkRightLimit;
                        if (absorbing) d += gi.weight * weightedAbsorb;
                    } else {
                        d = gi.weight * weightedDelta;
                    }
                    deltas[n] += d;
                }
            }
            if (lastPass || !hitLimit || absorbing) delta = 0;
            else delta -= gslimit;
        }
        return deltas;
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder("TextLine[");
        for (Run run : runs) {
            sb.append('[').append(run.start).append(',').append(run.limit).append(run.rtl ? " rtl " : " ltr ")
                .append(run.graphic != null ? String.valueOf(run.graphic) : String.valueOf(run.font)).append(']');
        }
        return sb.append(", advance=").append(advance).append(']').toString();
    }
}
