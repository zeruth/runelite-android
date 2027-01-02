/*
 * Copyright (c) 1997, 2013, Oracle and/or its affiliates. All rights reserved.
 * DO NOT ALTER OR REMOVE COPYRIGHT NOTICES OR THIS FILE HEADER.
 *
 * This code is free software; you can redistribute it and/or modify it
 * under the terms of the GNU General Public License version 2 only, as
 * published by the Free Software Foundation.  Oracle designates this
 * particular file as subject to the "Classpath" exception as provided
 * by Oracle in the LICENSE file that accompanied this code.
 *
 * This code is distributed in the hope that it will be useful, but WITHOUT
 * ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or
 * FITNESS FOR A PARTICULAR PURPOSE.  See the GNU General Public License
 * version 2 for more details (a copy is included in the LICENSE file that
 * accompanied this code).
 *
 * You should have received a copy of the GNU General Public License version
 * 2 along with this work; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin St, Fifth Floor, Boston, MA 02110-1301 USA.
 *
 * Please contact Oracle, 500 Oracle Parkway, Redwood Shores, CA 94065 USA
 * or visit www.oracle.com if you need additional information or have any
 * questions.
 */
package java.awt.image;

import java.util.Arrays;
public class SinglePixelPackedSampleModel extends SampleModel {
    private final int[] bitMasks;
    private final int[] bitOffsets;
    private final int[] bitSizes;
    private final int scanlineStride;

    public SinglePixelPackedSampleModel(int dataType, int w, int h, int[] bitMasks) {
        this(dataType, w, h, w, bitMasks);
    }

    public SinglePixelPackedSampleModel(int dataType, int w, int h, int scanlineStride, int[] bitMasks) {
        super(dataType, w, h, bitMasks.length);
        if (dataType != DataBuffer.TYPE_INT && dataType != DataBuffer.TYPE_USHORT && dataType != DataBuffer.TYPE_BYTE) {
            throw new IllegalArgumentException("Unsupported data type for SinglePixelPackedSampleModel: " + dataType);
        }
        this.scanlineStride = scanlineStride;
        this.bitMasks = bitMasks.clone();
        this.bitOffsets = new int[bitMasks.length];
        this.bitSizes = new int[bitMasks.length];
        for (int i = 0; i < bitMasks.length; i++) {
            int mask = bitMasks[i];
            int off = 0;
            while (mask != 0 && (mask & 1) == 0) { mask >>>= 1; off++; }
            int size = 0;
            while (mask != 0) { size++; mask >>>= 1; }
            bitOffsets[i] = off;
            bitSizes[i] = size;
        }
    }

    public int getScanlineStride() { return scanlineStride; }
    public int[] getBitMasks()     { return bitMasks.clone(); }
    public int[] getBitOffsets()   { return bitOffsets.clone(); }

    @Override
    public int getNumDataElements() {
        return 1;
    }

    @Override
    public int getSampleSize(int band) {
        return bitSizes[band];
    }

    @Override
    public int[] getSampleSize() {
        return bitSizes.clone();
    }

    public int getOffset(int x, int y) {
        return y * scanlineStride + x;
    }

    @Override
    public int getSample(int x, int y, int b, DataBuffer data) {
        checkPixel(x, y);
        return (data.getElem(y * scanlineStride + x) & bitMasks[b]) >>> bitOffsets[b];
    }

    private void checkPixel(int x, int y) {
        if (x < 0 || y < 0 || x >= width || y >= height) {
            throw new ArrayIndexOutOfBoundsException("Coordinate out of bounds!");
        }
    }

    @Override
    public void setSample(int x, int y, int b, int s, DataBuffer data) {
        checkPixel(x, y);
        int idx = y * scanlineStride + x;
        int prev = data.getElem(idx);
        data.setElem(idx, (prev & ~bitMasks[b]) | ((s << bitOffsets[b]) & bitMasks[b]));
    }

    @Override
    public SampleModel createCompatibleSampleModel(int w, int h) {
        return new SinglePixelPackedSampleModel(dataType, w, h, bitMasks);
    }

    @Override
    public DataBuffer createDataBuffer() {
        switch (dataType) {
            case DataBuffer.TYPE_INT:
                return new DataBufferInt(scanlineStride * height);
            case DataBuffer.TYPE_BYTE: return new DataBufferByte(scanlineStride * height);
            case DataBuffer.TYPE_USHORT: return new DataBufferUShort(scanlineStride * height);
            default:
                throw new IllegalStateException("Unsupported data type: " + dataType);
        }
    }
    @Override public Object getDataElements(int x, int y, Object out, DataBuffer data) {
        checkPixel(x, y);
        Object result = transferArray(out, 1);
        transferSet(result, 0, data.getElem(y * scanlineStride + x));
        return result;
    }
    @Override public void setDataElements(int x, int y, Object in, DataBuffer data) { checkPixel(x, y); data.setElem(y * scanlineStride + x, transferGet(in, 0)); }
    @Override public SampleModel createSubsetSampleModel(int[] bands) {
        int[] masks = new int[bands.length];
        for (int i = 0; i < masks.length; i++) masks[i] = bitMasks[bands[i]];
        return new SinglePixelPackedSampleModel(dataType, width, height, scanlineStride, masks);
    }


    public boolean equals(Object o) {
        if ((o == null) || !(o instanceof SinglePixelPackedSampleModel)) {
            return false;
        }

        SinglePixelPackedSampleModel that = (SinglePixelPackedSampleModel)o;
        return this.width == that.width &&
            this.height == that.height &&
            this.numBands == that.numBands &&
            this.dataType == that.dataType &&
            Arrays.equals(this.bitMasks, that.bitMasks) &&
            Arrays.equals(this.bitOffsets, that.bitOffsets) &&
            Arrays.equals(this.bitSizes, that.bitSizes) &&
            this.scanlineStride == that.scanlineStride;
    }


    // If we implement equals() we must also implement hashCode
    public int hashCode() {
        int hash = 0;
        hash = width;
        hash <<= 8;
        hash ^= height;
        hash <<= 8;
        hash ^= numBands;
        hash <<= 8;
        hash ^= dataType;
        hash <<= 8;
        for (int i = 0; i < bitMasks.length; i++) {
            hash ^= bitMasks[i];
            hash <<= 8;
        }
        for (int i = 0; i < bitOffsets.length; i++) {
            hash ^= bitOffsets[i];
            hash <<= 8;
        }
        for (int i = 0; i < bitSizes.length; i++) {
            hash ^= bitSizes[i];
            hash <<= 8;
        }
        hash ^= scanlineStride;
        return hash;
    }
}
