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

import java.awt.font.FontRenderContext;
import java.text.AttributedCharacterIterator;
import java.text.AttributedString;
import java.text.Bidi;
import java.text.BreakIterator;
import java.text.CharacterIterator;
import java.util.Arrays;

/**
 * The paragraph behind {@link java.awt.font.TextMeasurer} and the line-break rule of
 * {@link java.awt.font.LineBreakMeasurer}, from OpenJDK 8u. Advances are those of one
 * {@link AwtTextLine} over the whole paragraph (the JDK's layout window), read in logical
 * order, so a line's width is the sum of the advances its characters have in that line.
 *
 * <p>Like {@link AwtTextLine} it names no {@code java.awt.font} class the JDK keeps, so the
 * host contracts run it over their own face.
 */
public final class AwtTextMeasurer implements Cloneable {
    private final FontRenderContext frc;
    /** A snapshot of the paragraph: the JDK's measurer does not follow later edits either. */
    private AttributedCharacterIterator text;
    private int start;
    private char[] chars;
    private Bidi bidi;
    private AwtTextLine.Baseline baseline;
    private float justifyRatio;
    private AwtTextLine paragraph;

    public AwtTextMeasurer(AttributedCharacterIterator text, FontRenderContext frc) {
        this.frc = frc;
        init(text);
    }

    private void init(AttributedCharacterIterator source) {
        int begin = source.getBeginIndex();
        int end = source.getEndIndex();
        if (end - begin < 1) throw new IllegalArgumentException("Text must contain at least one character.");
        start = begin;
        // The copy is indexed from 0; every public index is translated by start.
        text = new AttributedString(source).getIterator();
        chars = AwtTextLine.shapedChars(text, 0, end - begin);
        bidi = new Bidi(text);
        baseline = AwtTextLine.paragraphBaseline(text, chars, frc);
        justifyRatio = AwtTextLine.justification(text);
        paragraph = AwtTextLine.create(text, 0, chars.length, chars, AwtTextLine.levels(bidi, chars.length),
            bidi.baseIsLeftToRight(), frc, baseline, justifyRatio);
    }

    @Override
    public Object clone() {
        try {
            return super.clone();
        } catch (CloneNotSupportedException e) {
            throw new InternalError(e.toString());
        }
    }

    /** The paragraph's characters, shaped; not a copy. */
    public char[] chars() {
        return chars;
    }

    public int getBeginIndex() {
        return start;
    }

    public int getEndIndex() {
        return start + chars.length;
    }

    /** {@code TextMeasurer.getLineBreakIndex}: the first char whose advance overflows {@code maxAdvance}. */
    public int getLineBreakIndex(int lineStart, float maxAdvance) {
        int local = lineStart - start;
        if (local < 0 || local > chars.length) {
            throw new IllegalArgumentException("start is out of range: " + lineStart);
        }
        float width = maxAdvance;
        int i = local - 1;
        // ExtendedTextSourceLabel.getLineBreakIndex: a char that fits exactly still fits.
        while (width >= 0 && ++i < chars.length) width -= paragraph.charAdvance(i);
        return i + start;
    }

    /** {@code TextMeasurer.getAdvanceBetween}. */
    public float getAdvanceBetween(int from, int limit) {
        int a = from - start, b = limit - start;
        if (a < 0) throw new IllegalArgumentException("Start before beginning of text: " + from);
        if (b > chars.length) throw new IllegalArgumentException("Limit after end of text: " + limit);
        if (a > b) throw new IllegalArgumentException("Start after limit: " + from + " > " + limit);
        float advance = 0;
        for (int i = a; i < b; i++) advance += paragraph.charAdvance(i);
        return advance;
    }

    /** {@code TextMeasurer.getLayout}: the line {@code [from, limit)} with the paragraph's bidi and baseline. */
    public AwtTextLine getLine(int from, int limit) {
        int a = from - start, b = limit - start;
        if (a < 0 || b > chars.length || a >= b) {
            throw new IllegalArgumentException("Invalid range: [" + from + ", " + limit + ")");
        }
        Bidi line = bidi.createLineBidi(a, b);
        return AwtTextLine.create(text, a, b, Arrays.copyOfRange(chars, a, b), AwtTextLine.levels(line, b - a),
            bidi.baseIsLeftToRight(), frc, baseline, justifyRatio);
    }

    /** {@code TextMeasurer.insertChar}/{@code deleteChar}: the JDK re-reads the whole paragraph too. */
    public void reset(AttributedCharacterIterator newParagraph) {
        if (newParagraph == null) throw new NullPointerException("newParagraph");
        init(newParagraph);
    }

    /** The paragraph's characters as a break iterator reads them, indexed from {@link #getBeginIndex}. */
    public CharacterIterator charIterator() {
        return new CharArrayIterator(chars, start);
    }

    /** {@code LineBreakMeasurer.nextOffset}, with the measurer's position passed in. */
    public int nextOffset(BreakIterator breakIter, int pos, float wrappingWidth, int offsetLimit,
                          boolean requireNextWord) {
        int limit = getEndIndex();
        int nextOffset = pos;
        if (pos < limit) {
            if (offsetLimit <= pos) {
                throw new IllegalArgumentException("offsetLimit must be after current position");
            }
            int charAtMaxAdvance = getLineBreakIndex(pos, wrappingWidth);
            if (charAtMaxAdvance == limit) {
                nextOffset = limit;
            } else if (Character.isWhitespace(chars[charAtMaxAdvance - start])) {
                nextOffset = breakIter.following(charAtMaxAdvance);
            } else {
                // Break is in a word; back up to the previous break.
                int testPos = charAtMaxAdvance + 1;
                if (testPos == limit) {
                    breakIter.last();
                    nextOffset = breakIter.previous();
                } else {
                    nextOffset = breakIter.preceding(testPos);
                }
                if (nextOffset <= pos) {
                    // The first word does not fit on the line.
                    nextOffset = requireNextWord ? pos : Math.max(pos + 1, charAtMaxAdvance);
                }
            }
        }
        if (nextOffset > offsetLimit) nextOffset = offsetLimit;
        return nextOffset;
    }

    /** {@code java.awt.font.CharArrayIterator}: a char[] seen from a begin index other than 0. */
    private static final class CharArrayIterator implements CharacterIterator {
        private final char[] chars;
        private final int begin;
        private int pos;

        CharArrayIterator(char[] chars, int begin) {
            this.chars = chars;
            this.begin = begin;
        }

        @Override public char first() {
            pos = 0;
            return current();
        }

        @Override public char last() {
            pos = chars.length > 0 ? chars.length - 1 : 0;
            return current();
        }

        @Override public char current() {
            return pos >= 0 && pos < chars.length ? chars[pos] : DONE;
        }

        @Override public char next() {
            if (pos < chars.length - 1) {
                pos++;
                return chars[pos];
            }
            pos = chars.length;
            return DONE;
        }

        @Override public char previous() {
            if (pos > 0) {
                pos--;
                return chars[pos];
            }
            pos = 0;
            return DONE;
        }

        @Override public char setIndex(int position) {
            int local = position - begin;
            if (local < 0 || local > chars.length) throw new IllegalArgumentException("Invalid index");
            pos = local;
            return current();
        }

        @Override public int getBeginIndex() {
            return begin;
        }

        @Override public int getEndIndex() {
            return begin + chars.length;
        }

        @Override public int getIndex() {
            return begin + pos;
        }

        @Override public Object clone() {
            CharArrayIterator c = new CharArrayIterator(chars, begin);
            c.pos = pos;
            return c;
        }
    }
}
