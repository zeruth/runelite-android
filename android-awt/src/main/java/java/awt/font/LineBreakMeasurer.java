/*
 * Copyright (c) 2026, Tyler Bochard
 * All rights reserved.
 *
 * Part of android-awt, the Android shadow of the desktop JDK surface used by
 * runelite-android. Original work of this project, not derived from OpenJDK;
 * licensed under the BSD 2-Clause License (see the LICENSE file at the
 * repository root). Files ported from OpenJDK carry the OpenJDK header instead;
 * see android-awt/LICENSE.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are met:
 *
 * 1. Redistributions of source code must retain the above copyright notice, this
 *    list of conditions and the following disclaimer.
 * 2. Redistributions in binary form must reproduce the above copyright notice,
 *    this list of conditions and the following disclaimer in the documentation
 *    and/or other materials provided with the distribution.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
 * AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
 * IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE
 * DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDER OR CONTRIBUTORS BE LIABLE
 * FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL
 * DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR
 * SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER
 * CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY,
 * OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE
 * OF THIS SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package java.awt.font;

import android.graphics.Paint;
import java.awt.Font;
import java.awt.geom.Point2D;
import java.text.AttributedCharacterIterator;
import java.text.BreakIterator;
import net.runelite.awt.impl.BufferedImageFontMetrics;

/** Measures a paragraph using the single-font backend shared with TextLayout. */
public final class LineBreakMeasurer {
    private final String text;
    private final int start;
    private final int end;
    private final Font font;
    private final FontRenderContext context;
    private final Paint paint;
    private final BreakIterator breaks;
    private int position;

    public LineBreakMeasurer(AttributedCharacterIterator text, FontRenderContext context) {
        this(text, BreakIterator.getLineInstance(), context);
    }

    public LineBreakMeasurer(AttributedCharacterIterator text, BreakIterator breaks, FontRenderContext context) {
        start = text.getBeginIndex();
        end = text.getEndIndex();
        if (start == end) throw new IllegalArgumentException("Paragraph is empty");
        text = (AttributedCharacterIterator) text.clone();
        text.first();
        font = Font.getFont(text.getAttributes());
        this.context = context;
        paint = BufferedImageFontMetrics.paintFor(font);
        paint.setAntiAlias(context.isAntiAliased());
        paint.setSubpixelText(context.usesFractionalMetrics());
        StringBuilder content = new StringBuilder(end - start);
        for (int index = start; index < end; index++) content.append(text.setIndex(index));
        this.text = content.toString();
        this.breaks = (BreakIterator) breaks.clone();
        this.breaks.setText(this.text);
        position = start;
    }

    public int getPosition() { return position; }

    public void setPosition(int position) {
        if (position < start || position > end) throw new IllegalArgumentException("Position outside paragraph");
        this.position = position;
    }

    public int nextOffset(float wrappingWidth) {
        if (position == end) return end;
        int from = position - start;
        float scale = (float) font.getTransform().deltaTransform(new Point2D.Float(1, 0), null).getX();
        int length = paint.breakText(text, from, text.length(), true,
                scale > 0 ? wrappingWidth / scale : wrappingWidth, null);
        int fit = from + length;
        if (fit == text.length()) return end;
        if (fit > from && Character.isLowSurrogate(text.charAt(fit))) fit--;
        if (fit > from && breaks.isBoundary(fit)) return start + fit;
        int boundary = breaks.preceding(fit);
        if (boundary > from) return start + boundary;
        if (fit > from) return start + fit;
        return position + Character.charCount(text.codePointAt(from));
    }

    public TextLayout nextLayout(float wrappingWidth) {
        if (position == end) return null;
        int limit = nextOffset(wrappingWidth);
        TextLayout layout = new TextLayout(text.substring(position - start, limit - start), font, context);
        position = limit;
        return layout;
    }
}
