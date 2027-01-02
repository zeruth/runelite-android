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

package java.awt.font;

import java.text.AttributedCharacterIterator;
import java.text.BreakIterator;
import net.runelite.awt.impl.AwtTextMeasurer;

/**
 * The {@code LineBreakMeasurer} class allows styled text to be
 * broken into lines (or segments) that fit within a particular visual
 * advance.  This is useful for clients who wish to display a paragraph of
 * text that fits within a specific width, called the <b>wrapping
 * width</b>.
 *
 * <p>{@code LineBreakMeasurer} is constructed with an iterator over
 * styled text.  The iterator's range should be a single paragraph in the
 * text. The measurer keeps a current position; {@link #nextLayout}
 * returns the layout from the position to the last break (from
 * {@link java.text.BreakIterator#getLineInstance()} unless another is
 * given) whose advance fits the wrapping width, and moves the position
 * there. A word too long for the width is broken at the width unless
 * {@code requireNextWord} is set.
 *
 * @see TextLayout
 */
public final class LineBreakMeasurer {

    private BreakIterator breakIter;
    private int start;
    private int pos;
    private int limit;
    private TextMeasurer measurer;

    /**
     * Constructs a {@code LineBreakMeasurer} for the specified text.
     *
     * @throws IllegalArgumentException if the text has less than one character
     */
    public LineBreakMeasurer(AttributedCharacterIterator text, FontRenderContext frc) {
        this(text, BreakIterator.getLineInstance(), frc);
    }

    /**
     * Constructs a {@code LineBreakMeasurer} for the specified text, breaking
     * where {@code breakIter} allows.
     *
     * @throws IllegalArgumentException if the text has less than one character
     */
    public LineBreakMeasurer(AttributedCharacterIterator text, BreakIterator breakIter, FontRenderContext frc) {
        if (text.getEndIndex() - text.getBeginIndex() < 1) {
            throw new IllegalArgumentException("Text must contain at least one character.");
        }
        this.breakIter = breakIter;
        this.measurer = new TextMeasurer(text, frc);
        this.limit = text.getEndIndex();
        this.pos = this.start = text.getBeginIndex();
        this.breakIter.setText(paragraph().charIterator());
    }

    private AwtTextMeasurer paragraph() {
        return measurer.measurer();
    }

    /**
     * Returns the position at the end of the next layout.  Does NOT
     * update the current position of this {@code LineBreakMeasurer}.
     */
    public int nextOffset(float wrappingWidth) {
        return nextOffset(wrappingWidth, limit, false);
    }

    /**
     * Returns the position at the end of the next layout, ending no
     * later than {@code offsetLimit}.  Does NOT update the current position.
     *
     * @param requireNextWord if {@code true}, the current position is
     *        returned when the entire next word does not fit
     * @throws IllegalArgumentException if {@code offsetLimit} is not after the current position
     */
    public int nextOffset(float wrappingWidth, int offsetLimit, boolean requireNextWord) {
        return paragraph().nextOffset(breakIter, pos, wrappingWidth, offsetLimit, requireNextWord);
    }

    /**
     * Returns the next layout, and updates the current position.
     *
     * @return the next layout, or {@code null} at the end of the text
     */
    public TextLayout nextLayout(float wrappingWidth) {
        return nextLayout(wrappingWidth, limit, false);
    }

    /**
     * Returns the next layout, ending no later than {@code offsetLimit},
     * and updates the current position.
     *
     * @return the next layout, or {@code null} at the end of the text or
     *         when {@code requireNextWord} is set and the next word does not fit
     */
    public TextLayout nextLayout(float wrappingWidth, int offsetLimit, boolean requireNextWord) {
        if (pos < limit) {
            int layoutLimit = nextOffset(wrappingWidth, offsetLimit, requireNextWord);
            if (layoutLimit == pos) {
                return null;
            }
            TextLayout result = measurer.getLayout(pos, layoutLimit);
            pos = layoutLimit;
            return result;
        } else {
            return null;
        }
    }

    /** Returns the current position of this {@code LineBreakMeasurer}. */
    public int getPosition() {
        return pos;
    }

    /**
     * Sets the current position of this {@code LineBreakMeasurer}.
     *
     * @throws IllegalArgumentException if {@code newPosition} is outside the text
     */
    public void setPosition(int newPosition) {
        if (newPosition < start || newPosition > limit) {
            throw new IllegalArgumentException("position is out of range");
        }
        pos = newPosition;
    }

    /**
     * Updates this {@code LineBreakMeasurer} after a single character is
     * inserted into the text, and sets the current position to the
     * beginning of the paragraph.
     */
    public void insertChar(AttributedCharacterIterator newParagraph, int insertPos) {
        measurer.insertChar(newParagraph, insertPos);
        reset(newParagraph);
    }

    /**
     * Updates this {@code LineBreakMeasurer} after a single character is
     * deleted from the text, and sets the current position to the
     * beginning of the paragraph.
     */
    public void deleteChar(AttributedCharacterIterator newParagraph, int deletePos) {
        measurer.deleteChar(newParagraph, deletePos);
        reset(newParagraph);
    }

    private void reset(AttributedCharacterIterator newParagraph) {
        limit = newParagraph.getEndIndex();
        pos = start = newParagraph.getBeginIndex();
        breakIter.setText(paragraph().charIterator());
    }
}
