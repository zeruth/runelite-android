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
package android.media;

/** Host stand-in: there is no decoder to create. */
public final class MediaCodec {
    public static final int BUFFER_FLAG_END_OF_STREAM = 4, INFO_TRY_AGAIN_LATER = -1, INFO_OUTPUT_FORMAT_CHANGED = -2;
    public static final class BufferInfo { public int flags, offset, size; public long presentationTimeUs; }
    private MediaCodec() {}
    public static MediaCodec createDecoderByType(String mime) throws java.io.IOException { throw new java.io.IOException("no " + mime + " decoder on the host"); }
    public void configure(MediaFormat format, android.view.Surface surface, MediaCrypto crypto, int flags) {}
    public void start() {}
    public void stop() {}
    public void release() {}
    public int dequeueInputBuffer(long micros) { return INFO_TRY_AGAIN_LATER; }
    public int dequeueOutputBuffer(BufferInfo info, long micros) { return INFO_TRY_AGAIN_LATER; }
    public java.nio.ByteBuffer getInputBuffer(int index) { return null; }
    public java.nio.ByteBuffer getOutputBuffer(int index) { return null; }
    public MediaFormat getOutputFormat() { return new MediaFormat(); }
    public void queueInputBuffer(int index, int offset, int size, long micros, int flags) {}
    public void releaseOutputBuffer(int index, boolean render) {}
}
