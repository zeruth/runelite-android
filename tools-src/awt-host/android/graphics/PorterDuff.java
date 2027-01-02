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

/** Host stand-in: the twelve Porter-Duff rules on straight-alpha ARGB. */
public class PorterDuff {
    public enum Mode { CLEAR, SRC, DST, SRC_OVER, DST_OVER, SRC_IN, DST_IN, SRC_OUT, DST_OUT, SRC_ATOP, DST_ATOP, XOR }

    /** {@code src} over {@code dst} by the rule, weighted by how much of the pixel is covered. */
    static int blend(Mode mode, int src, int dst, float coverage) {
        float sa = (src >>> 24) / 255f, da = (dst >>> 24) / 255f, fs, fd;
        switch (mode) {
            case CLEAR: fs = 0; fd = 0; break;
            case SRC: fs = 1; fd = 0; break;
            case DST: fs = 0; fd = 1; break;
            case DST_OVER: fs = 1 - da; fd = 1; break;
            case SRC_IN: fs = da; fd = 0; break;
            case DST_IN: fs = 0; fd = sa; break;
            case SRC_OUT: fs = 1 - da; fd = 0; break;
            case DST_OUT: fs = 0; fd = 1 - sa; break;
            case SRC_ATOP: fs = da; fd = 1 - sa; break;
            case DST_ATOP: fs = 1 - da; fd = sa; break;
            case XOR: fs = 1 - da; fd = 1 - sa; break;
            default: fs = 1; fd = 1 - sa; break;
        }
        fs *= coverage;
        fd = fd * coverage + 1 - coverage;
        float a = sa * fs + da * fd;
        if (a <= 0) return 0;
        int out = Math.min(255, Math.round(a * 255)) << 24;
        for (int shift = 0; shift < 24; shift += 8) {
            float c = ((src >>> shift & 255) * sa * fs + (dst >>> shift & 255) * da * fd) / a;
            out |= Math.max(0, Math.min(255, Math.round(c))) << shift;
        }
        return out;
    }
}
