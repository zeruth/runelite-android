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

/** Host stand-in: affine only, {a b c; d e f} as Android orders them. */
public class Matrix {
    final double[] m = {1, 0, 0, 0, 1, 0};
    public Matrix() {}
    Matrix(Matrix other) { System.arraycopy(other.m, 0, m, 0, 6); }

    public void setValues(float[] values) { for (int i = 0; i < 6; i++) m[i] = values[i]; }

    public boolean invert(Matrix inverse) {
        double det = m[0] * m[4] - m[1] * m[3];
        if (det == 0) return false;
        double[] r = {m[4] / det, -m[1] / det, (m[1] * m[5] - m[2] * m[4]) / det,
                      -m[3] / det, m[0] / det, (m[2] * m[3] - m[0] * m[5]) / det};
        System.arraycopy(r, 0, inverse.m, 0, 6);
        return true;
    }

    /** this = this x other: other applies first. */
    void concat(double a, double b, double c, double d, double e, double f) {
        double[] r = {m[0] * a + m[1] * d, m[0] * b + m[1] * e, m[0] * c + m[1] * f + m[2],
                      m[3] * a + m[4] * d, m[3] * b + m[4] * e, m[3] * c + m[4] * f + m[5]};
        System.arraycopy(r, 0, m, 0, 6);
    }

    double x(double x, double y) { return m[0] * x + m[1] * y + m[2]; }
    double y(double x, double y) { return m[3] * x + m[4] * y + m[5]; }
}
