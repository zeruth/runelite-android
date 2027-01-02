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

import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.text.AttributedCharacterIterator;
import java.text.AttributedCharacterIterator.Attribute;
import java.util.Map;
import net.runelite.awt.impl.AwtTextLine;

/**
 * {@code TextLayout} is an immutable graphical representation of styled
 * character data.  It provides automatic bidirectional reordering, cursor
 * movement and hit testing, highlighting, and access to the ascent, descent,
 * leading and advance of the text.
 *
 * <p>The layout itself (runs, glyph positions, carets and hit tests) lives in
 * {@link AwtTextLine}, over one Android glyph vector per style run, so a
 * layout draws and measures exactly as {@code drawString} does. Layouts are
 * never vertical and have no layout path.
 *
 * @see LineBreakMeasurer
 * @see TextAttribute
 * @see TextHitInfo
 */
public final class TextLayout implements Cloneable {

    /**
     * Defines a policy for determining the strong caret location.
     * This class contains one method, {@code getStrongCaret}, which
     * is used to specify the policy that determines the strong caret in
     * dual-caret text.  The strong caret is used to move the caret to the
     * left or right. Instances of this class can be passed to
     * {@code getCaretShapes}, {@code getNextLeftHit} and
     * {@code getNextRightHit} to customize strong caret
     * selection.
     */
    public static class CaretPolicy {

        /** Constructs a {@code CaretPolicy}. */
        public CaretPolicy() {
        }

        /**
         * Chooses one of the specified {@code TextHitInfo} instances as
         * a strong caret in the specified {@code TextLayout}.  The default
         * policy prefers the hit on the character with the lower level, then
         * the leading edge, then {@code hit1}.
         */
        public TextHitInfo getStrongCaret(TextHitInfo hit1, TextHitInfo hit2, TextLayout layout) {
            return layout.getStrongHit(hit1, hit2);
        }
    }

    /**
     * This {@code CaretPolicy} is used when a policy is not specified
     * by the client.
     */
    public static final CaretPolicy DEFAULT_CARET_POLICY = new CaretPolicy();

    private AwtTextLine line;
    private int hashCodeCache;

    /**
     * Constructs a {@code TextLayout} from a {@code String} and a {@link Font}.
     *
     * @throws IllegalArgumentException if {@code string} or {@code font}
     *         is null, or {@code string} is empty
     */
    public TextLayout(String string, Font font, FontRenderContext frc) {
        line = AwtTextLine.create(string, font, frc);
    }

    /**
     * Constructs a {@code TextLayout} from a {@code String} and an
     * attribute set.
     *
     * @throws IllegalArgumentException if {@code string} or
     *         {@code attributes} is null, or {@code string} is empty
     */
    public TextLayout(String string, Map<? extends Attribute, ?> attributes, FontRenderContext frc) {
        line = AwtTextLine.create(string, attributes, frc);
    }

    /**
     * Constructs a {@code TextLayout} from an iterator over styled text.
     *
     * @throws IllegalArgumentException if {@code text} is null or empty
     */
    public TextLayout(AttributedCharacterIterator text, FontRenderContext frc) {
        line = AwtTextLine.create(text, frc);
    }

    /** A line laid out by {@link TextMeasurer}. */
    TextLayout(AwtTextLine line) {
        this.line = line;
    }

    /** Creates a copy of this {@code TextLayout}. */
    protected Object clone() {
        try {
            return super.clone();
        } catch (CloneNotSupportedException e) {
            throw new InternalError(e.toString());
        }
    }

    /**
     * Creates a copy of this {@code TextLayout} justified to the
     * specified width.
     *
     * @throws IllegalArgumentException if {@code justificationWidth} is not positive
     * @throws Error if this layout has already been justified
     */
    public TextLayout getJustifiedLayout(float justificationWidth) {
        if (justificationWidth <= 0) {
            throw new IllegalArgumentException("justificationWidth <= 0 passed to TextLayout.getJustifiedLayout()");
        }
        if (line.isJustified()) {
            throw new Error("Can't justify again.");
        }
        TextLayout result = (TextLayout) clone();
        result.hashCodeCache = 0;
        result.line = line.justify(justificationWidth);
        return result;
    }

    /**
     * Justify this layout.  Overridden by subclassers to control justification
     * (if there were subclassers, that is...).
     *
     * <p>Deliberate no-op, as in the JDK: the class is final and
     * {@link #getJustifiedLayout} never calls it.
     */
    protected void handleJustify(float justificationWidth) {
    }

    /** Returns the baseline for this {@code TextLayout}. */
    public byte getBaseline() {
        return line.getBaseline();
    }

    /** Returns the offsets array for the baselines used for this {@code TextLayout}. */
    public float[] getBaselineOffsets() {
        return line.getBaselineOffsets();
    }

    /** Returns the advance of this {@code TextLayout}. */
    public float getAdvance() {
        return line.getAdvance();
    }

    /** Returns the advance of this {@code TextLayout}, minus trailing whitespace. */
    public float getVisibleAdvance() {
        return line.getVisibleAdvance();
    }

    /** Returns the ascent of this {@code TextLayout}. */
    public float getAscent() {
        return line.getAscent();
    }

    /** Returns the descent of this {@code TextLayout}. */
    public float getDescent() {
        return line.getDescent();
    }

    /** Returns the leading of the {@code TextLayout}. */
    public float getLeading() {
        return line.getLeading();
    }

    /** Returns the bounds of this {@code TextLayout}: the ink of its glyphs and decorations. */
    public Rectangle2D getBounds() {
        return line.getBounds();
    }

    /**
     * Returns the pixel bounds of this {@code TextLayout} when rendered in
     * a graphics with the given {@code FontRenderContext} at the given location.
     * A null {@code frc} means this layout's own render context.
     */
    public Rectangle getPixelBounds(FontRenderContext frc, float x, float y) {
        return line.getPixelBounds(frc, x, y);
    }

    /** Returns {@code true} if this {@code TextLayout} has a left-to-right base direction. */
    public boolean isLeftToRight() {
        return line.isLeftToRight();
    }

    /** Returns {@code true} if this {@code TextLayout} is vertical; layouts here never are. */
    public boolean isVertical() {
        return false;
    }

    /** Returns the number of characters represented by this {@code TextLayout}. */
    public int getCharacterCount() {
        return line.getCharacterCount();
    }

    /**
     * Returns information about the caret corresponding to {@code hit}:
     * its offset along the baseline and its slope.
     */
    public float[] getCaretInfo(TextHitInfo hit, Rectangle2D bounds) {
        return line.getCaretInfo(hit, bounds);
    }

    /** Returns information about the caret corresponding to {@code hit}, within the natural bounds. */
    public float[] getCaretInfo(TextHitInfo hit) {
        return line.getCaretInfo(hit);
    }

    /**
     * Returns the hit for the next caret to the right (bottom); if there
     * is no such hit, returns {@code null}.
     */
    public TextHitInfo getNextRightHit(TextHitInfo hit) {
        return line.getNextRightHit(hit);
    }

    /**
     * Returns the hit for the next caret to the right (bottom) of the strong
     * caret at {@code offset}, under {@code policy}.
     */
    public TextHitInfo getNextRightHit(int offset, CaretPolicy policy) {
        return line.getNextRightHit(offset, strongHit(policy, "getNextRightHit"));
    }

    /** {@link #getNextRightHit(int, CaretPolicy)} under the default policy. */
    public TextHitInfo getNextRightHit(int offset) {
        return getNextRightHit(offset, DEFAULT_CARET_POLICY);
    }

    /**
     * Returns the hit for the next caret to the left (top); if no such
     * hit exists, returns {@code null}.
     */
    public TextHitInfo getNextLeftHit(TextHitInfo hit) {
        return line.getNextLeftHit(hit);
    }

    /**
     * Returns the hit for the next caret to the left (top) of the strong
     * caret at {@code offset}, under {@code policy}.
     */
    public TextHitInfo getNextLeftHit(int offset, CaretPolicy policy) {
        return line.getNextLeftHit(offset, strongHit(policy, "getNextLeftHit"));
    }

    /** {@link #getNextLeftHit(int, CaretPolicy)} under the default policy. */
    public TextHitInfo getNextLeftHit(int offset) {
        return getNextLeftHit(offset, DEFAULT_CARET_POLICY);
    }

    /** Returns the hit on the opposite side of the specified hit's caret. */
    public TextHitInfo getVisualOtherHit(TextHitInfo hit) {
        return line.getVisualOtherHit(hit);
    }

    /** Returns a {@link Shape} representing the caret at the specified hit inside {@code bounds}. */
    public Shape getCaretShape(TextHitInfo hit, Rectangle2D bounds) {
        return line.getCaretShape(hit, bounds);
    }

    /** Returns a {@link Shape} representing the caret at the specified hit inside the natural bounds. */
    public Shape getCaretShape(TextHitInfo hit) {
        return line.getCaretShape(hit);
    }

    /** Returns the level of the character at {@code index}; -1 and the count give the base level. */
    public byte getCharacterLevel(int index) {
        return line.getCharacterLevel(index);
    }

    /**
     * Returns two paths corresponding to the strong and weak caret; the
     * second is {@code null} when there is only one caret.
     */
    public Shape[] getCaretShapes(int offset, Rectangle2D bounds, CaretPolicy policy) {
        return line.getCaretShapes(offset, bounds, strongHit(policy, "getCaretShapes"));
    }

    /** {@link #getCaretShapes(int, Rectangle2D, CaretPolicy)} under the default policy. */
    public Shape[] getCaretShapes(int offset, Rectangle2D bounds) {
        return getCaretShapes(offset, bounds, DEFAULT_CARET_POLICY);
    }

    /** {@link #getCaretShapes(int, Rectangle2D)} within the natural bounds. */
    public Shape[] getCaretShapes(int offset) {
        return line.getCaretShapes(offset);
    }

    /**
     * Returns the logical ranges of text corresponding to a visual selection,
     * as pairs of start and limit offsets.
     */
    public int[] getLogicalRangesForVisualSelection(TextHitInfo firstEndpoint, TextHitInfo secondEndpoint) {
        return line.getLogicalRangesForVisualSelection(firstEndpoint, secondEndpoint);
    }

    /** Returns a path enclosing the visual selection between the two hits, extended to {@code bounds}. */
    public Shape getVisualHighlightShape(TextHitInfo firstEndpoint, TextHitInfo secondEndpoint, Rectangle2D bounds) {
        return line.getVisualHighlightShape(firstEndpoint, secondEndpoint, bounds);
    }

    /** Returns a {@code Shape} enclosing the visual selection, extended to the natural bounds. */
    public Shape getVisualHighlightShape(TextHitInfo firstEndpoint, TextHitInfo secondEndpoint) {
        return line.getVisualHighlightShape(firstEndpoint, secondEndpoint);
    }

    /** Returns a {@code Shape} enclosing the logical selection, extended to {@code bounds}. */
    public Shape getLogicalHighlightShape(int firstEndpoint, int secondEndpoint, Rectangle2D bounds) {
        return line.getLogicalHighlightShape(firstEndpoint, secondEndpoint, bounds);
    }

    /** Returns a {@code Shape} enclosing the logical selection, extended to the natural bounds. */
    public Shape getLogicalHighlightShape(int firstEndpoint, int secondEndpoint) {
        return line.getLogicalHighlightShape(firstEndpoint, secondEndpoint);
    }

    /** Returns the black box bounds of the characters in the specified range. */
    public Shape getBlackBoxBounds(int firstEndpoint, int secondEndpoint) {
        return line.getBlackBoxBounds(firstEndpoint, secondEndpoint);
    }

    /**
     * Returns a {@code TextHitInfo} corresponding to the specified point;
     * points outside {@code bounds} hit the first or last character.
     */
    public TextHitInfo hitTestChar(float x, float y, Rectangle2D bounds) {
        return line.hitTestChar(x, y, bounds);
    }

    /** Returns a {@code TextHitInfo} corresponding to the specified point, within the natural bounds. */
    public TextHitInfo hitTestChar(float x, float y) {
        return line.hitTestChar(x, y);
    }

    /** Returns the hash code of this {@code TextLayout}. */
    public int hashCode() {
        if (hashCodeCache == 0) hashCodeCache = line.hashCode();
        return hashCodeCache;
    }

    /**
     * Returns {@code true} if the specified {@code Object} is a
     * {@code TextLayout} with the same line as this one (a clone is equal,
     * two layouts of the same text are not, as in the JDK).
     */
    public boolean equals(Object obj) {
        return (obj instanceof TextLayout) && equals((TextLayout) obj);
    }

    /** Returns {@code true} if the two layouts share their line. */
    public boolean equals(TextLayout rhs) {
        if (rhs == null) return false;
        if (rhs == this) return true;
        return line == rhs.line;
    }

    /** Returns debugging information for this {@code TextLayout}. */
    public String toString() {
        return line.toString();
    }

    /**
     * Renders this {@code TextLayout} at the specified location in the
     * specified {@link java.awt.Graphics2D Graphics2D} context.
     *
     * @throws IllegalArgumentException if {@code g2} is null
     */
    public void draw(Graphics2D g2, float x, float y) {
        if (g2 == null) {
            throw new IllegalArgumentException("Null Graphics2D passed to TextLayout.draw()");
        }
        line.draw(g2, x, y);
    }

    /** Returns a {@code Shape} representing the outline of this {@code TextLayout}, transformed by {@code tx}. */
    public Shape getOutline(AffineTransform tx) {
        return line.getOutline(tx);
    }

    /**
     * Return the LayoutPath, or null if the layout path is the
     * default path (x maps to advance, y maps to offset); always the
     * default here, the internal path attribute is not supported.
     *
     * @since 1.6
     */
    public LayoutPath getLayoutPath() {
        return null;
    }

    /**
     * Convert a hit to a point in standard coordinates.  The point is
     * on the baseline of the character at the leading or trailing
     * edge of the character, as appropriate.
     *
     * @throws NullPointerException if {@code hit} or {@code point} is null
     * @since 1.6
     */
    public void hitToPoint(TextHitInfo hit, Point2D point) {
        if (hit == null || point == null) {
            throw new NullPointerException((hit == null ? "hit" : "point") + " can't be null");
        }
        line.hitToPoint(hit, point);
    }

    private TextHitInfo getStrongHit(TextHitInfo hit1, TextHitInfo hit2) {
        return line.getStrongHit(hit1, hit2);
    }

    private AwtTextLine.StrongHit strongHit(final CaretPolicy policy, String method) {
        if (policy == null) {
            throw new IllegalArgumentException("Null CaretPolicy passed to TextLayout." + method + "()");
        }
        if (policy == DEFAULT_CARET_POLICY) return null;
        return new AwtTextLine.StrongHit() {
            @Override public TextHitInfo choose(TextHitInfo hit1, TextHitInfo hit2) {
                return policy.getStrongCaret(hit1, hit2, TextLayout.this);
            }
        };
    }
}
