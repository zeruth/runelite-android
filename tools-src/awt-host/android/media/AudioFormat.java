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

/** Host stand-in. */
public final class AudioFormat {
    public static final int ENCODING_PCM_16BIT = 2, ENCODING_PCM_8BIT = 3, ENCODING_PCM_FLOAT = 4, ENCODING_PCM_24BIT_PACKED = 21, ENCODING_PCM_32BIT = 22;
    public static final int CHANNEL_OUT_MONO = 4, CHANNEL_OUT_STEREO = 12, CHANNEL_IN_MONO = 16, CHANNEL_IN_STEREO = 12;
    int rate, mask, encoding;

    /** Bytes of one frame. */
    static int frame(int mask, int encoding) {
        int sample = encoding == ENCODING_PCM_8BIT ? 1 : encoding == ENCODING_PCM_16BIT ? 2 : encoding == ENCODING_PCM_24BIT_PACKED ? 3 : 4;
        return sample * (mask == CHANNEL_OUT_STEREO ? 2 : 1);
    }

    public static class Builder {
        private final AudioFormat format = new AudioFormat();
        public Builder setSampleRate(int rate) { format.rate = rate; return this; }
        public Builder setChannelMask(int mask) { format.mask = mask; return this; }
        public Builder setEncoding(int encoding) { format.encoding = encoding; return this; }
        public AudioFormat build() { return format; }
    }
}
