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

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;

/** Host stand-in: PNG only, 8 bits a sample and not interlaced; null for anything else, as Android for an unknown format. */
public class BitmapFactory {
    public static class Options {
        public boolean inJustDecodeBounds, inPremultiplied = true;
        public Bitmap.Config inPreferredConfig;
        public int outWidth = -1, outHeight = -1;
    }
    public static Bitmap decodeByteArray(byte[] data, int offset, int length, Options options) {
        return decodeStream(new java.io.ByteArrayInputStream(data, offset, length), null, options);
    }
    public static Bitmap decodeFile(String path, Options options) {
        try (InputStream in = new java.io.FileInputStream(path)) { return decodeStream(in, null, options); } catch (IOException e) { return null; }
    }
    public static Bitmap decodeStream(InputStream stream, Rect pad, Options options) {
        try { return png(new DataInputStream(stream), options); } catch (IOException | java.util.zip.DataFormatException e) { return null; }
    }

    private static Bitmap png(DataInputStream in, Options options) throws IOException, java.util.zip.DataFormatException {
        if (in.readLong() != 0x89504E470D0A1A0AL) return null;
        ByteArrayOutputStream packed = new ByteArrayOutputStream();
        byte[] palette = null, transparency = null;
        int width = 0, height = 0, type = 0;
        while (true) {
            int length = in.readInt(), chunk = in.readInt();
            byte[] data = new byte[length];
            in.readFully(data);
            in.readInt();
            if (chunk == 0x49484452) {
                DataInputStream header = new DataInputStream(new java.io.ByteArrayInputStream(data));
                width = header.readInt(); height = header.readInt();
                int depth = header.readByte();
                type = header.readByte();
                header.readShort();
                if (options != null) { options.outWidth = width; options.outHeight = height; }
                if (options != null && options.inJustDecodeBounds || depth != 8 || header.readByte() != 0) return null;
            } else if (chunk == 0x504C5445) palette = data;
            else if (chunk == 0x74524E53) transparency = data;
            else if (chunk == 0x49444154) packed.write(data);
            else if (chunk == 0x49454E44) break;
        }
        int samples = type == 6 ? 4 : type == 2 ? 3 : type == 4 ? 2 : 1, stride = width * samples;
        byte[] raw = new byte[(stride + 1) * height];
        java.util.zip.Inflater inflater = new java.util.zip.Inflater();
        inflater.setInput(packed.toByteArray());
        for (int at = 0, n; at < raw.length; at += n) if ((n = inflater.inflate(raw, at, raw.length - at)) == 0) return null;
        inflater.end();
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        for (int y = 0; y < height; y++) {
            int row = y * (stride + 1) + 1, up = row - stride - 1;
            for (int i = 0; i < stride; i++) {
                int a = i < samples ? 0 : raw[row + i - samples] & 255, b = y == 0 ? 0 : raw[up + i] & 255, c = y == 0 || i < samples ? 0 : raw[up + i - samples] & 255;
                int p = a + b - c, pa = Math.abs(p - a), pb = Math.abs(p - b), pc = Math.abs(p - c);
                int[] predicted = {0, a, b, (a + b) / 2, pa <= pb && pa <= pc ? a : pb <= pc ? b : c};
                raw[row + i] += predicted[raw[row - 1]];
            }
            for (int x = 0; x < width; x++) {
                int i = row + x * samples, s = raw[i] & 255, argb;
                if (type == 3) {
                    argb = (transparency != null && s < transparency.length ? transparency[s] & 255 : 255) << 24
                        | (palette[s * 3] & 255) << 16 | (palette[s * 3 + 1] & 255) << 8 | palette[s * 3 + 2] & 255;
                } else if (type == 0 || type == 4) {
                    argb = (type == 4 ? raw[i + 1] & 255 : 255) << 24 | s * 0x010101;
                } else {
                    argb = (type == 6 ? raw[i + 3] & 255 : 255) << 24 | s << 16 | (raw[i + 1] & 255) << 8 | raw[i + 2] & 255;
                }
                bitmap.pixels[y * width + x] = argb;
            }
        }
        return bitmap;
    }
}
