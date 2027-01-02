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

/** Host stand-in: a silent device whose playback head follows the clock. */
public class AudioTrack {
    public static final int MODE_STATIC = 0, MODE_STREAM = 1, PERFORMANCE_MODE_LOW_LATENCY = 1, WRITE_NON_BLOCKING = 1;
    public interface OnPlaybackPositionUpdateListener {
        void onMarkerReached(AudioTrack track);
        void onPeriodicNotification(AudioTrack track);
    }

    private final int rate, frame, capacity;
    private final boolean fixed;
    private long written, base, startedAt;
    private boolean playing;
    private int loops, loopStart, loopEnd;

    private AudioTrack(AudioFormat format, int bytes, int mode) {
        rate = format.rate; frame = AudioFormat.frame(format.mask, format.encoding); capacity = bytes / frame; fixed = mode == MODE_STATIC;
    }
    public static int getMinBufferSize(int rate, int mask, int encoding) { return Math.max(256, rate / 50) * AudioFormat.frame(mask, encoding); }

    private long head() {
        long played = playing ? base + (System.nanoTime() - startedAt) * rate / 1_000_000_000L : base;
        if (fixed && loops < 0 && loopEnd > loopStart && played >= loopEnd) return loopStart + (played - loopStart) % (loopEnd - loopStart);
        return Math.min(played, written);
    }
    public synchronized void play() { if (!playing) { startedAt = System.nanoTime(); playing = true; } }
    public synchronized void pause() { base = head(); playing = false; }
    public synchronized void stop() { playing = false; base = fixed ? 0 : written; }
    public synchronized void flush() { if (!playing) { base = 0; written = fixed ? written : 0; } }
    public void release() {}
    public synchronized int reloadStaticData() { base = 0; return 0; }
    public int getBufferSizeInFrames() { return capacity; }
    public int setBufferSizeInFrames(int frames) { return Math.min(frames, capacity); }
    public synchronized int getPlaybackHeadPosition() { return (int) head(); }
    public synchronized int setPlaybackHeadPosition(int position) { base = position; startedAt = System.nanoTime(); return 0; }
    public int getUnderrunCount() { return 0; }
    public synchronized int setLoopPoints(int start, int end, int count) { loopStart = start; loopEnd = end; loops = count; return 0; }
    public int setNotificationMarkerPosition(int position) { return 0; }
    public void setPlaybackPositionUpdateListener(OnPlaybackPositionUpdateListener listener, android.os.Handler handler) {}
    public int setStartThresholdInFrames(int frames) { return frames; }
    public int setStereoVolume(float left, float right) { return 0; }

    public int write(byte[] data, int offset, int size) {
        int done = 0;
        while (done < size) {
            int n = write(data, offset + done, size - done, WRITE_NON_BLOCKING);
            done += n;
            if (n == 0) {
                if (!playing) break;
                try { Thread.sleep(1); } catch (InterruptedException e) { Thread.currentThread().interrupt(); break; }
            }
        }
        return done;
    }
    public synchronized int write(byte[] data, int offset, int size, int mode) {
        int room = (int) Math.max(0, capacity - (fixed ? 0 : written - head()));
        int frames = Math.min(size / frame, room);
        written += frames;
        return frames * frame;
    }

    public static class Builder {
        private AudioFormat format;
        private int bytes, mode = MODE_STREAM;
        public Builder setAudioAttributes(AudioAttributes attributes) { return this; }
        public Builder setAudioFormat(AudioFormat f) { format = f; return this; }
        public Builder setBufferSizeInBytes(int size) { bytes = size; return this; }
        public Builder setPerformanceMode(int mode) { return this; }
        public Builder setTransferMode(int m) { mode = m; return this; }
        public AudioTrack build() { return new AudioTrack(format, bytes, mode); }
    }
}
