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
package androidx.graphics.path;

import android.graphics.Path;

/** Host stand-in over the segments the host {@link Path} keeps. */
public final class PathIterator {
    public enum ConicEvaluation { AsConic, AsQuadratics }
    private static final PathSegment.Type[] TYPES = {PathSegment.Type.Move, PathSegment.Type.Line, PathSegment.Type.Quadratic,
        PathSegment.Type.Cubic, PathSegment.Type.Close};
    private final Path path;
    private int next;
    private float x, y, startX, startY;
    public PathIterator(Path path, ConicEvaluation evaluation, float tolerance) { this.path = path; }
    public boolean hasNext() { return next < path.segments.size(); }

    /** As the library: the points after a move begin with the current one. */
    public PathSegment.Type next(float[] points, int offset) {
        if (!hasNext()) return PathSegment.Type.Done;
        float[] s = path.segments.get(next++);
        int type = (int) s[0], at = offset;
        if (type == 4) { x = startX; y = startY; return PathSegment.Type.Close; }
        if (type != 0) { points[at++] = x; points[at++] = y; }
        System.arraycopy(s, 1, points, at, s.length - 1);
        x = s[s.length - 2]; y = s[s.length - 1];
        if (type == 0) { startX = x; startY = y; }
        return TYPES[type];
    }
}
