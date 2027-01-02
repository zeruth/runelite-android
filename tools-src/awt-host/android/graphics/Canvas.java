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

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/** Host stand-in: 4x4 supersampled fills (pixel centres without anti-aliasing) on a {@link Bitmap}. */
public class Canvas {
    private static final class State { Matrix matrix = new Matrix(); int x0, y0, x1, y1; boolean[] mask; }
    private final Bitmap bitmap;
    private final Deque<State> saved = new ArrayDeque<>();
    private State now = new State();

    public Canvas(Bitmap bitmap) { this.bitmap = bitmap; now.x1 = bitmap.width; now.y1 = bitmap.height; }

    public int save() {
        State copy = new State();
        copy.matrix = new Matrix(now.matrix);
        copy.x0 = now.x0; copy.y0 = now.y0; copy.x1 = now.x1; copy.y1 = now.y1; copy.mask = now.mask;
        saved.push(copy);
        return saved.size();
    }
    public void restore() { now = saved.pop(); }
    public Matrix getMatrix() { return new Matrix(now.matrix); }
    public void concat(Matrix m) { now.matrix.concat(m.m[0], m.m[1], m.m[2], m.m[3], m.m[4], m.m[5]); }
    public void translate(float x, float y) { now.matrix.concat(1, 0, x, 0, 1, y); }
    public void scale(float x, float y) { now.matrix.concat(x, 0, 0, 0, y, 0); }

    public boolean clipRect(int l, int t, int r, int b) {
        double[] m = now.matrix.m;
        if (m[1] != 0 || m[3] != 0) return clipPath(rect(l, t, r, b));
        double ax = now.matrix.x(l, t), ay = now.matrix.y(l, t), bx = now.matrix.x(r, b), by = now.matrix.y(r, b);
        now.x0 = Math.max(now.x0, (int) Math.round(Math.min(ax, bx))); now.x1 = Math.min(now.x1, (int) Math.round(Math.max(ax, bx)));
        now.y0 = Math.max(now.y0, (int) Math.round(Math.min(ay, by))); now.y1 = Math.min(now.y1, (int) Math.round(Math.max(ay, by)));
        return now.x0 < now.x1 && now.y0 < now.y1;
    }
    public boolean clipPath(Path path) {
        boolean[] mask = new boolean[bitmap.width * bitmap.height];
        List<double[]> runs = path.flatten(now.matrix);
        boolean any = false;
        for (int y = now.y0; y < now.y1; y++) for (int x = now.x0; x < now.x1; x++) {
            int i = y * bitmap.width + x;
            any |= mask[i] = (now.mask == null || now.mask[i]) && inside(runs, x + 0.5, y + 0.5, path.getFillType());
        }
        now.mask = mask;
        return any;
    }

    public void drawColor(int color, PorterDuff.Mode mode) {
        for (int y = now.y0; y < now.y1; y++) for (int x = now.x0; x < now.x1; x++) put(x, y, color, 1, mode);
    }
    public void drawRect(float l, float t, float r, float b, Paint p) { drawPath(rect(l, t, r, b), p); }
    public void drawOval(RectF r, Paint p) { drawArc(r, 0, 360, false, p); }
    public void drawArc(RectF r, float start, float sweep, boolean center, Paint p) {
        Path path = new Path();
        float cx = (r.left + r.right) / 2, cy = (r.top + r.bottom) / 2;
        if (center && Math.abs(sweep) < 360) path.moveTo(cx, cy);
        path.arc(cx, cy, (r.right - r.left) / 2, (r.bottom - r.top) / 2, start, sweep, center && Math.abs(sweep) < 360);
        if (center || Math.abs(sweep) >= 360) path.close();
        drawPath(path, p);
    }
    public void drawRoundRect(RectF r, float rx, float ry, Paint p) {
        rx = Math.min(rx, (r.right - r.left) / 2); ry = Math.min(ry, (r.bottom - r.top) / 2);
        Path path = new Path();
        path.arc(r.right - rx, r.top + ry, rx, ry, -90, 90, false);
        path.arc(r.right - rx, r.bottom - ry, rx, ry, 0, 90, true);
        path.arc(r.left + rx, r.bottom - ry, rx, ry, 90, 90, true);
        path.arc(r.left + rx, r.top + ry, rx, ry, 180, 90, true);
        path.close();
        drawPath(path, p);
    }
    public void drawText(String text, float x, float y, Paint p) {
        Path path = new Path();
        p.getTextPath(text, 0, text.length(), x, y, path);
        float width = p.measureText(text), line = Math.max(1, p.textSize / 18);
        if (p.underline) path.addRect(x, y + p.textSize / 9, x + width, y + p.textSize / 9 + line, Path.Direction.CW);
        if (p.strike) path.addRect(x, y - p.textSize * 0.29f, x + width, y - p.textSize * 0.29f + line, Path.Direction.CW);
        drawPath(path, p);
    }

    public void drawPath(Path path, Paint p) {
        List<double[]> runs = path.flatten(now.matrix);
        boolean stroke = p.style == Paint.Style.STROKE;
        double[] m = now.matrix.m;
        double half = stroke ? Math.max(1, p.strokeWidth * Math.sqrt(Math.abs(m[0] * m[4] - m[1] * m[3]))) / 2 : 0;
        double l = Double.MAX_VALUE, t = l, r = -l, b = -l;
        for (double[] run : runs) for (int i = 0; i < run.length; i += 2) {
            l = Math.min(l, run[i]); r = Math.max(r, run[i]); t = Math.min(t, run[i + 1]); b = Math.max(b, run[i + 1]);
        }
        int x0 = (int) Math.max(now.x0, Math.floor(l - half)), x1 = (int) Math.min(now.x1, Math.ceil(r + half));
        int y0 = (int) Math.max(now.y0, Math.floor(t - half)), y1 = (int) Math.min(now.y1, Math.ceil(b + half));
        int grid = p.antiAlias ? 4 : 1;
        for (int y = y0; y < y1; y++) for (int x = x0; x < x1; x++) {
            int hits = 0;
            for (int j = 0; j < grid; j++) for (int i = 0; i < grid; i++) {
                double sx = x + (i + 0.5) / grid, sy = y + (j + 0.5) / grid;
                if (stroke ? near(runs, sx, sy, half) : inside(runs, sx, sy, path.getFillType())) hits++;
            }
            if (hits > 0) put(x, y, color(p, x, y), hits / (float) (grid * grid), mode(p));
        }
    }

    public void drawBitmap(Bitmap source, float left, float top, Paint p) {
        Matrix inverse = new Matrix();
        if (!now.matrix.invert(inverse)) return;
        for (int y = now.y0; y < now.y1; y++) for (int x = now.x0; x < now.x1; x++) {
            double u = inverse.x(x + 0.5, y + 0.5) - left, v = inverse.y(x + 0.5, y + 0.5) - top;
            if (u < 0 || v < 0 || u >= source.width || v >= source.height) continue;
            int argb = p.filter ? bilinear(source, u - 0.5, v - 0.5) : source.pixels[(int) v * source.width + (int) u];
            put(x, y, Math.round((argb >>> 24) * p.getAlpha() / 255f) << 24 | argb & 0xffffff, 1, mode(p));
        }
    }

    private static Path rect(float l, float t, float r, float b) { Path p = new Path(); p.addRect(l, t, r, b, Path.Direction.CW); return p; }
    private static PorterDuff.Mode mode(Paint p) {
        return p.xfermode instanceof PorterDuffXfermode ? ((PorterDuffXfermode) p.xfermode).mode : PorterDuff.Mode.SRC_OVER;
    }
    private void put(int x, int y, int color, float coverage, PorterDuff.Mode mode) {
        int i = y * bitmap.width + x;
        if (now.mask == null || now.mask[i]) bitmap.pixels[i] = PorterDuff.blend(mode, color, bitmap.pixels[i], coverage);
    }
    private int color(Paint p, int x, int y) {
        if (!(p.shader instanceof BitmapShader)) return p.color;
        Bitmap source = ((BitmapShader) p.shader).bitmap;
        Matrix total = new Matrix(now.matrix), inverse = new Matrix();
        double[] l = p.shader.local.m;
        total.concat(l[0], l[1], l[2], l[3], l[4], l[5]);
        total.invert(inverse);
        int u = clamp(Math.floor(inverse.x(x + 0.5, y + 0.5)), source.width), v = clamp(Math.floor(inverse.y(x + 0.5, y + 0.5)), source.height);
        int argb = source.pixels[v * source.width + u];
        return Math.round((argb >>> 24) * p.getAlpha() / 255f) << 24 | argb & 0xffffff;
    }
    private static int clamp(double value, int size) { return (int) Math.max(0, Math.min(size - 1, value)); }

    private static int bilinear(Bitmap b, double u, double v) {
        double fu = u - Math.floor(u), fv = v - Math.floor(v), a = 0;
        double[] c = new double[3];
        for (int k = 0; k < 4; k++) {
            int argb = b.pixels[clamp(Math.floor(v) + (k >> 1), b.height) * b.width + clamp(Math.floor(u) + (k & 1), b.width)];
            double weight = ((k & 1) == 0 ? 1 - fu : fu) * ((k >> 1) == 0 ? 1 - fv : fv) * (argb >>> 24);
            a += weight;
            for (int s = 0; s < 3; s++) c[s] += weight * (argb >>> 8 * s & 255);
        }
        if (a <= 0) return 0;
        int out = (int) Math.round(a) << 24;
        for (int s = 0; s < 3; s++) out |= (int) Math.round(c[s] / a) << 8 * s;
        return out;
    }

    private static boolean inside(List<double[]> runs, double x, double y, Path.FillType fill) {
        int winding = 0, crossings = 0;
        for (double[] r : runs) {
            int n = r.length;
            for (int i = 0; i < n; i += 2) {
                double ax = r[i], ay = r[i + 1], bx = r[(i + 2) % n], by = r[(i + 3) % n];
                if (ay <= y == by <= y) continue;
                if (ax + (y - ay) * (bx - ax) / (by - ay) > x) { crossings++; winding += by > ay ? 1 : -1; }
            }
        }
        return fill == Path.FillType.EVEN_ODD ? (crossings & 1) != 0 : winding != 0;
    }
    private static boolean near(List<double[]> runs, double x, double y, double reach) {
        for (double[] r : runs) for (int i = 0; i + 3 < r.length; i += 2) {
            double dx = r[i + 2] - r[i], dy = r[i + 3] - r[i + 1], length = dx * dx + dy * dy;
            double t = length == 0 ? 0 : Math.max(0, Math.min(1, ((x - r[i]) * dx + (y - r[i + 1]) * dy) / length));
            if (Math.hypot(r[i] + t * dx - x, r[i + 1] + t * dy - y) <= reach) return true;
        }
        return false;
    }
}
