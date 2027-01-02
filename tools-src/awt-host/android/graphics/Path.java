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

import java.util.ArrayList;
import java.util.List;

/** Host stand-in: keeps the segments; {@link #flatten} turns them into polygons. */
public class Path {
    public enum FillType { WINDING, EVEN_ODD }
    public enum Direction { CW, CCW }

    /** {type, coordinates...}: 0 move, 1 line, 2 quad, 3 cubic, 4 close. */
    public final List<float[]> segments = new ArrayList<>();
    private FillType fill = FillType.WINDING;

    public FillType getFillType() { return fill; }
    public void setFillType(FillType type) { fill = type; }
    public void moveTo(float x, float y) { segments.add(new float[] {0, x, y}); }
    public void lineTo(float x, float y) { segments.add(new float[] {1, x, y}); }
    public void quadTo(float a, float b, float x, float y) { segments.add(new float[] {2, a, b, x, y}); }
    public void cubicTo(float a, float b, float c, float d, float x, float y) { segments.add(new float[] {3, a, b, c, d, x, y}); }
    public void close() { segments.add(new float[] {4}); }
    public void addRect(float l, float t, float r, float b, Direction direction) {
        moveTo(l, t); lineTo(r, t); lineTo(r, b); lineTo(l, b); close();
    }

    /** An elliptical arc as short lines, degrees clockwise from three o'clock. */
    void arc(double cx, double cy, double rx, double ry, double start, double sweep, boolean join) {
        int steps = Math.max(4, (int) Math.ceil(Math.abs(sweep) / 3));
        for (int i = 0; i <= steps; i++) {
            double a = Math.toRadians(start + sweep * i / steps);
            float x = (float) (cx + rx * Math.cos(a)), y = (float) (cy + ry * Math.sin(a));
            if (i == 0 && !join) moveTo(x, y); else lineTo(x, y);
        }
    }

    /** Device-space polylines {x0, y0, x1, y1, ...}, closed ones repeating their first point. */
    List<double[]> flatten(Matrix m) {
        List<double[]> out = new ArrayList<>();
        List<Double> run = new ArrayList<>();
        double x = 0, y = 0, sx = 0, sy = 0;
        for (float[] s : segments) {
            switch ((int) s[0]) {
                case 0: flush(run, out); sx = x = s[1]; sy = y = s[2]; add(run, m, x, y); break;
                case 1: if (run.isEmpty()) add(run, m, x, y); x = s[1]; y = s[2]; add(run, m, x, y); break;
                case 2: case 3: {
                    if (run.isEmpty()) add(run, m, x, y);
                    boolean quad = s[0] == 2;
                    double ex = s[s.length - 2], ey = s[s.length - 1];
                    double c1x = quad ? x + 2.0 / 3 * (s[1] - x) : s[1], c1y = quad ? y + 2.0 / 3 * (s[2] - y) : s[2];
                    double c2x = quad ? ex + 2.0 / 3 * (s[1] - ex) : s[3], c2y = quad ? ey + 2.0 / 3 * (s[2] - ey) : s[4];
                    for (int i = 1; i <= 16; i++) {
                        double t = i / 16.0, u = 1 - t;
                        add(run, m, u * u * u * x + 3 * u * u * t * c1x + 3 * u * t * t * c2x + t * t * t * ex,
                            u * u * u * y + 3 * u * u * t * c1y + 3 * u * t * t * c2y + t * t * t * ey);
                    }
                    x = ex; y = ey;
                    break;
                }
                default: if (!run.isEmpty()) add(run, m, sx, sy); flush(run, out); x = sx; y = sy; break;
            }
        }
        flush(run, out);
        return out;
    }
    private static void add(List<Double> run, Matrix m, double x, double y) { run.add(m.x(x, y)); run.add(m.y(x, y)); }
    private static void flush(List<Double> run, List<double[]> out) {
        if (run.size() > 2) out.add(run.stream().mapToDouble(Double::doubleValue).toArray());
        run.clear();
    }
}
