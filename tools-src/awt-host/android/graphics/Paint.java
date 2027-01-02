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
package android.graphics;

/** Host stand-in: the paint state, and the metrics of the made-up glyphs (Roboto's vertical metrics). */
public class Paint {
    public static final int ANTI_ALIAS_FLAG = 1, HINTING_ON = 1;
    public enum Style { FILL, STROKE }
    public static class FontMetrics { public float top, ascent, descent, bottom, leading; }

    int color; boolean antiAlias, filter, underline, strike;
    float textSize, letterSpacing, strokeWidth;
    Style style; Typeface typeface; Shader shader; Xfermode xfermode;

    public Paint() { reset(); }
    public Paint(int flags) { this(); antiAlias = (flags & ANTI_ALIAS_FLAG) != 0; }
    public Paint(Paint p) {
        color = p.color; antiAlias = p.antiAlias; filter = p.filter; underline = p.underline; strike = p.strike;
        textSize = p.textSize; letterSpacing = p.letterSpacing; strokeWidth = p.strokeWidth;
        style = p.style; typeface = p.typeface; shader = p.shader; xfermode = p.xfermode;
    }
    public void reset() {
        color = 0xff000000; antiAlias = filter = underline = strike = false;
        textSize = 12; letterSpacing = strokeWidth = 0;
        style = Style.FILL; typeface = null; shader = null; xfermode = null;
    }
    public int getAlpha() { return color >>> 24; }
    public void setAlpha(int alpha) { color = alpha << 24 | color & 0xffffff; }
    public void setColor(int argb) { color = argb; }
    public void setAntiAlias(boolean on) { antiAlias = on; }
    public void setFilterBitmap(boolean on) { filter = on; }
    public void setHinting(int mode) {}
    public void setSubpixelText(boolean on) {}
    public void setLetterSpacing(float em) { letterSpacing = em; }
    public void setTextSize(float size) { textSize = size; }
    public void setStrokeWidth(float width) { strokeWidth = width; }
    public void setStyle(Style s) { style = s; }
    public void setUnderlineText(boolean on) { underline = on; }
    public void setStrikeThruText(boolean on) { strike = on; }
    public Shader setShader(Shader s) { return shader = s; }
    public Xfermode setXfermode(Xfermode x) { return xfermode = x; }
    public Typeface getTypeface() { return typeface; }
    public Typeface setTypeface(Typeface t) { return typeface = t; }

    public FontMetrics getFontMetrics() {
        FontMetrics fm = new FontMetrics();
        fm.top = -1.056f * textSize; fm.ascent = -0.928f * textSize;
        fm.descent = 0.244f * textSize; fm.bottom = 0.271f * textSize;
        return fm;
    }

    /** Assigned characters except the private-use areas; control characters have no glyph. */
    public boolean hasGlyph(String text) {
        int cp = text.codePointAt(0);
        int type = Character.getType(cp);
        return type != Character.UNASSIGNED && type != Character.PRIVATE_USE && type != Character.SURROGATE && type != Character.CONTROL;
    }

    private float glyph(int cp) {
        int type = Character.getType(cp);
        if (type == Character.NON_SPACING_MARK || type == Character.ENCLOSING_MARK || type == Character.CONTROL || type == Character.FORMAT) return 0;
        float em = "iljtfI.,:;'|! ()[]".indexOf(cp) >= 0 ? 0.25f : "mwMW@%".indexOf(cp) >= 0 ? 0.85f
            : Character.isIdeographic(cp) || cp > 0xffff ? 1f : Character.isUpperCase(cp) ? 0.65f : 0.55f;
        if (typeface != null && (typeface.style & Typeface.BOLD) != 0) em += 0.03f;
        return (em + letterSpacing) * textSize;
    }

    public int getTextWidths(char[] text, int index, int count, float[] widths) {
        for (int i = 0; i < count; i++) {
            int cp = Character.codePointAt(text, index + i, index + count);
            widths[i] = glyph(cp);
            if (cp > 0xffff) widths[++i] = 0;
        }
        return count;
    }
    public float getTextRunAdvances(char[] text, int start, int count, int contextStart, int contextCount, boolean rtl, float[] out, int at) {
        float[] widths = new float[count];
        getTextWidths(text, start, count, widths);
        float sum = 0;
        for (int i = 0; i < count; i++) { if (out != null) out[at + i] = widths[i]; sum += widths[i]; }
        return sum;
    }
    public float measureText(String text) {
        return getTextRunAdvances(text.toCharArray(), 0, text.length(), 0, text.length(), false, null, 0);
    }

    /** Each visible glyph is a box: x-height for lower case, cap height otherwise. */
    public void getTextPath(String text, int start, int end, float x, float y, Path path) {
        for (int i = start; i < end;) {
            int cp = text.codePointAt(i);
            float advance = glyph(cp), side = 0.05f * textSize;
            if (advance > 2 * side && !Character.isWhitespace(cp)) {
                float top = (Character.isLowerCase(cp) ? 0.53f : 0.71f) * textSize;
                path.addRect(x + side, y - top, x + advance - letterSpacing * textSize - side, y, Path.Direction.CW);
            }
            x += advance;
            i += Character.charCount(cp);
        }
    }
    public void getTextBounds(String text, int start, int end, Rect bounds) {
        Path path = new Path();
        getTextPath(text, start, end, 0, 0, path);
        double l = 0, t = 0, r = 0, b = 0;
        boolean first = true;
        for (double[] run : path.flatten(new Matrix())) for (int i = 0; i < run.length; i += 2) {
            l = first ? run[i] : Math.min(l, run[i]); r = first ? run[i] : Math.max(r, run[i]);
            t = first ? run[i + 1] : Math.min(t, run[i + 1]); b = first ? run[i + 1] : Math.max(b, run[i + 1]);
            first = false;
        }
        bounds.set((int) Math.floor(l), (int) Math.floor(t), (int) Math.ceil(r), (int) Math.ceil(b));
    }
}
