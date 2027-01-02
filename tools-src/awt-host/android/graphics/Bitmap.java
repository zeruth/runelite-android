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

/** Host stand-in: straight-alpha ARGB ints. */
public final class Bitmap {
    public enum Config { ARGB_8888 }
    public enum CompressFormat { JPEG, PNG, WEBP, WEBP_LOSSY, WEBP_LOSSLESS }

    int[] pixels;
    int width, height;

    public static Bitmap createBitmap(int width, int height, Config config) {
        Bitmap b = new Bitmap();
        b.pixels = new int[width * height]; b.width = width; b.height = height;
        return b;
    }
    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public int getAllocationByteCount() { return pixels.length * 4; }
    public void reconfigure(int w, int h, Config config) {
        if ((long) w * h > pixels.length) throw new IllegalArgumentException("bitmap too small to reconfigure");
        width = w; height = h;
    }
    public void recycle() { pixels = new int[0]; width = height = 0; }
    public void setPremultiplied(boolean premultiplied) {}
    public void eraseColor(int color) { java.util.Arrays.fill(pixels, 0, width * height, color); }
    public void getPixels(int[] out, int offset, int stride, int x, int y, int w, int h) {
        for (int row = 0; row < h; row++) System.arraycopy(pixels, (y + row) * width + x, out, offset + row * stride, w);
    }
    public void setPixels(int[] in, int offset, int stride, int x, int y, int w, int h) {
        for (int row = 0; row < h; row++) System.arraycopy(in, offset + row * stride, pixels, (y + row) * width + x, w);
    }
    /** PNG is written; the host has no JPEG or WebP encoder, and false is how Android reports a failed one. */
    public boolean compress(CompressFormat format, int quality, java.io.OutputStream stream) {
        if (format != CompressFormat.PNG) return false;
        try {
            java.io.ByteArrayOutputStream packed = new java.io.ByteArrayOutputStream();
            java.util.zip.DeflaterOutputStream rows = new java.util.zip.DeflaterOutputStream(packed);
            for (int y = 0; y < height; y++) {
                rows.write(0);
                for (int x = 0; x < width; x++) {
                    int argb = pixels[y * width + x];
                    rows.write(argb >> 16); rows.write(argb >> 8); rows.write(argb); rows.write(argb >>> 24);
                }
            }
            rows.finish();
            java.io.DataOutputStream out = new java.io.DataOutputStream(stream);
            out.writeLong(0x89504E470D0A1A0AL);
            chunk(out, "IHDR", java.nio.ByteBuffer.allocate(13).putInt(width).putInt(height).put((byte) 8).put((byte) 6).array());
            chunk(out, "IDAT", packed.toByteArray());
            chunk(out, "IEND", new byte[0]);
            return true;
        } catch (java.io.IOException failed) {
            return false;
        }
    }
    private static void chunk(java.io.DataOutputStream out, String type, byte[] data) throws java.io.IOException {
        java.util.zip.CRC32 crc = new java.util.zip.CRC32();
        byte[] name = type.getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        crc.update(name);
        crc.update(data);
        out.writeInt(data.length);
        out.write(name);
        out.write(data);
        out.writeInt((int) crc.getValue());
    }
}
