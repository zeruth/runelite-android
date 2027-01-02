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

public class MultiPixelPackedSampleModel extends SampleModel {
    private final int bits, elementBits, scanlineStride, dataBitOffset, mask;
    public MultiPixelPackedSampleModel(int type, int w, int h, int bits) {
        this(type, w, h, bits, (w * bits + elementSize(type) - 1) / elementSize(type), 0);
    }
    public MultiPixelPackedSampleModel(int type, int w, int h, int bits, int stride, int offset) {
        super(type, w, h, 1);
        elementBits = elementSize(type);
        if (bits <= 0 || elementBits % bits != 0) throw new IllegalArgumentException("Invalid bit stride");
        this.bits = bits; scanlineStride = stride; dataBitOffset = offset; mask = (int)((1L << bits) - 1);
    }
    private static int elementSize(int type) {
        if (type == DataBuffer.TYPE_BYTE) return 8;
        if (type == DataBuffer.TYPE_USHORT) return 16;
        if (type == DataBuffer.TYPE_INT) return 32;
        throw new IllegalArgumentException("Packed data type");
    }
    public int getNumDataElements() { return 1; }
    public int getPixelBitStride() { return bits; }
    public int getScanlineStride() { return scanlineStride; }
    public int getDataBitOffset() { return dataBitOffset; }
    public int getOffset(int x, int y) { return y * scanlineStride + (x * bits + dataBitOffset) / elementBits; }
    public int getBitOffset(int x) { return (x * bits + dataBitOffset) % elementBits; }
    public int getTransferType() { return bits <= 8 ? DataBuffer.TYPE_BYTE : bits <= 16 ? DataBuffer.TYPE_USHORT : DataBuffer.TYPE_INT; }
    public int getSampleSize(int band) { if (band != 0) throw new ArrayIndexOutOfBoundsException(band); return bits; }
    public int[] getSampleSize() { return new int[]{bits}; }
    private void checkPixel(int x, int y) {
        if (x < 0 || y < 0 || x >= width || y >= height) throw new ArrayIndexOutOfBoundsException("Coordinate out of bounds!");
    }
    public Object getDataElements(int x, int y, Object obj, DataBuffer data) {
        Object result = transferArray(obj, 1);
        transferSet(result, 0, getSample(x, y, 0, data));
        return result;
    }
    public void setDataElements(int x, int y, Object obj, DataBuffer data) { setSample(x, y, 0, transferGet(obj, 0), data); }
    public int getSample(int x, int y, int band, DataBuffer data) { checkPixel(x, y); if (band != 0) throw new ArrayIndexOutOfBoundsException("Invalid band"); return data.getElem(getOffset(x, y)) >>> (elementBits - getBitOffset(x) - bits) & mask; }
    public void setSample(int x, int y, int band, int value, DataBuffer data) {
        checkPixel(x, y);
        if (band != 0) throw new ArrayIndexOutOfBoundsException("Invalid band");
        int offset = getOffset(x, y), shift = elementBits - getBitOffset(x) - bits;
        data.setElem(offset, data.getElem(offset) & ~(mask << shift) | (value & mask) << shift);
    }
    public SampleModel createCompatibleSampleModel(int w, int h) { return new MultiPixelPackedSampleModel(dataType, w, h, bits); }
    public SampleModel createSubsetSampleModel(int[] bands) { if (bands.length != 1 || bands[0] != 0) throw new IllegalArgumentException("Packed band"); return new MultiPixelPackedSampleModel(dataType, width, height, bits, scanlineStride, dataBitOffset); }
    public DataBuffer createDataBuffer() {
        int size = scanlineStride * height + (dataBitOffset + elementBits - 1) / elementBits;
        if (dataType == DataBuffer.TYPE_BYTE) return new DataBufferByte(size);
        if (dataType == DataBuffer.TYPE_USHORT) return new DataBufferUShort(size);
        return new DataBufferInt(size);
    }


    public boolean equals(Object o) {
        if ((o == null) || !(o instanceof MultiPixelPackedSampleModel)) {
            return false;
        }

        MultiPixelPackedSampleModel that = (MultiPixelPackedSampleModel)o;
        return this.width == that.width &&
            this.height == that.height &&
            this.numBands == that.numBands &&
            this.dataType == that.dataType &&
            this.bits == that.bits &&
            this.mask == that.mask &&
            this.elementBits == that.elementBits &&
            this.dataBitOffset == that.dataBitOffset &&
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
        hash ^= bits;
        hash <<= 8;
        hash ^= mask;
        hash <<= 8;
        hash ^= elementBits;
        hash <<= 8;
        hash ^= dataBitOffset;
        hash <<= 8;
        hash ^= scanlineStride;
        return hash;
    }
}
