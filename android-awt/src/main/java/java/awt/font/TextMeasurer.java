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
import net.runelite.awt.impl.AwtTextMeasurer;

/**
 * The {@code TextMeasurer} class provides the primitive operations
 * needed for line break: measuring up to a given advance, determining the
 * advance of a range of characters, and generating a
 * {@code TextLayout} for a range of characters. It also provides
 * methods for incremental editing of paragraphs.
 *
 * <p>The measuring is {@link AwtTextMeasurer}'s, shared with
 * {@link LineBreakMeasurer}.
 *
 * @see LineBreakMeasurer
 * @since 1.3
 */
public final class TextMeasurer implements Cloneable {

    private AwtTextMeasurer measurer;

    /**
     * Constructs a {@code TextMeasurer} from the source text.
     * The source text should be a single entire paragraph.
     *
     * @throws IllegalArgumentException if {@code text} has no characters
     */
    public TextMeasurer(AttributedCharacterIterator text, FontRenderContext frc) {
        measurer = new AwtTextMeasurer(text, frc);
    }

    protected Object clone() {
        try {
            TextMeasurer other = (TextMeasurer) super.clone();
            other.measurer = (AwtTextMeasurer) measurer.clone();
            return other;
        } catch (CloneNotSupportedException e) {
            throw new Error("Cloning not supported");
        }
    }

    /** The paragraph's characters, for {@link LineBreakMeasurer}. */
    AwtTextMeasurer measurer() {
        return measurer;
    }

    /**
     * Returns the index of the first character which will not fit on
     * on a line beginning at {@code start} and possible
     * measuring up to {@code maxAdvance} in graphical width.
     */
    public int getLineBreakIndex(int start, float maxAdvance) {
        return measurer.getLineBreakIndex(start, maxAdvance);
    }

    /**
     * Returns the graphical width of a line beginning at {@code start}
     * and including characters up to {@code limit}.
     *
     * @throws IllegalArgumentException if {@code limit} is less than {@code start}
     *         or the range is outside the text
     */
    public float getAdvanceBetween(int start, int limit) {
        return measurer.getAdvanceBetween(start, limit);
    }

    /**
     * Returns a {@code TextLayout} on the given character range.
     *
     * @throws IllegalArgumentException if the range is empty or outside the text
     */
    public TextLayout getLayout(int start, int limit) {
        return new TextLayout(measurer.getLine(start, limit));
    }

    /**
     * Updates the {@code TextMeasurer} after a single character has
     * been inserted into the paragraph currently represented by this
     * {@code TextMeasurer}.
     */
    public void insertChar(AttributedCharacterIterator newParagraph, int insertPos) {
        measurer.reset(newParagraph);
    }

    /**
     * Updates the {@code TextMeasurer} after a single character has
     * been deleted from the paragraph currently represented by this
     * {@code TextMeasurer}.
     */
    public void deleteChar(AttributedCharacterIterator newParagraph, int deletePos) {
        measurer.reset(newParagraph);
    }
}
