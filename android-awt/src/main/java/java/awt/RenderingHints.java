/*
 * Copyright (c) 1998, 2013, Oracle and/or its affiliates. All rights reserved.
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
package java.awt;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * RenderingHints as a plain map. RuneLite reads/writes the map but our Graphics2D ignores the
 * values — anti-aliasing/interpolation hints are applied at the Rust drawing layer based
 * on built-in heuristics, not these flags. Provided for API compatibility.
 */
@net.runelite.awt.ShadowStub("stored but ignored: the Rust rasterizer chooses anti-aliasing and interpolation itself, and Key.isCompatibleValue accepts anything")
public class RenderingHints implements Map<Object, Object>, Cloneable {
    public abstract static class Key {
        private final int privateKey;
        protected Key(int privateKey) { this.privateKey = privateKey; }
        public int intKey() { return privateKey; }
        public abstract boolean isCompatibleValue(Object val);
        @Override public final int hashCode() { return super.hashCode(); }
        @Override public final boolean equals(Object o) { return this == o; }
    }

    /** One of the keys below: takes the values declared for it, as {@code SunHints.Key} does. */
    private static final class HintKey extends Key {
        private final String values;
        HintKey(int privateKey, String values) { super(privateKey); this.values = values; }
        @Override public boolean isCompatibleValue(Object val) {
            if (values == null) { // the LCD contrast
                return val instanceof Integer && (Integer) val >= 100 && (Integer) val <= 250;
            }
            return val instanceof String && ((String) val).startsWith(values);
        }
    }

    public static final Key KEY_ANTIALIASING = new HintKey(1, "VALUE_ANTIALIAS_");
    public static final Object VALUE_ANTIALIAS_ON = "VALUE_ANTIALIAS_ON";
    public static final Object VALUE_ANTIALIAS_OFF = "VALUE_ANTIALIAS_OFF";
    public static final Object VALUE_ANTIALIAS_DEFAULT = "VALUE_ANTIALIAS_DEFAULT";

    public static final Key KEY_TEXT_ANTIALIASING = new HintKey(2, "VALUE_TEXT_ANTIALIAS_");
    public static final Object VALUE_TEXT_ANTIALIAS_ON = "VALUE_TEXT_ANTIALIAS_ON";
    public static final Object VALUE_TEXT_ANTIALIAS_OFF = "VALUE_TEXT_ANTIALIAS_OFF";
    public static final Object VALUE_TEXT_ANTIALIAS_DEFAULT = "VALUE_TEXT_ANTIALIAS_DEFAULT";

    public static final Key KEY_RENDERING = new HintKey(3, "VALUE_RENDER_");
    public static final Object VALUE_RENDER_SPEED = "VALUE_RENDER_SPEED";
    public static final Object VALUE_RENDER_QUALITY = "VALUE_RENDER_QUALITY";
    public static final Object VALUE_RENDER_DEFAULT = "VALUE_RENDER_DEFAULT";

    public static final Key KEY_INTERPOLATION = new HintKey(4, "VALUE_INTERPOLATION_");
    public static final Object VALUE_INTERPOLATION_NEAREST_NEIGHBOR = "VALUE_INTERPOLATION_NEAREST_NEIGHBOR";
    public static final Object VALUE_INTERPOLATION_BILINEAR = "VALUE_INTERPOLATION_BILINEAR";
    public static final Object VALUE_INTERPOLATION_BICUBIC = "VALUE_INTERPOLATION_BICUBIC";

    public static final Key KEY_ALPHA_INTERPOLATION = new HintKey(5, "VALUE_ALPHA_INTERPOLATION_");
    public static final Object VALUE_ALPHA_INTERPOLATION_SPEED = "VALUE_ALPHA_INTERPOLATION_SPEED";
    public static final Object VALUE_ALPHA_INTERPOLATION_QUALITY = "VALUE_ALPHA_INTERPOLATION_QUALITY";
    public static final Object VALUE_ALPHA_INTERPOLATION_DEFAULT = "VALUE_ALPHA_INTERPOLATION_DEFAULT";

    public static final Key KEY_COLOR_RENDERING = new HintKey(6, "VALUE_COLOR_RENDER_");
    public static final Object VALUE_COLOR_RENDER_SPEED = "VALUE_COLOR_RENDER_SPEED";
    public static final Object VALUE_COLOR_RENDER_QUALITY = "VALUE_COLOR_RENDER_QUALITY";
    public static final Object VALUE_COLOR_RENDER_DEFAULT = "VALUE_COLOR_RENDER_DEFAULT";

    public static final Key KEY_DITHERING = new HintKey(7, "VALUE_DITHER_");
    public static final Object VALUE_DITHER_DISABLE = "VALUE_DITHER_DISABLE";
    public static final Object VALUE_DITHER_ENABLE = "VALUE_DITHER_ENABLE";
    public static final Object VALUE_DITHER_DEFAULT = "VALUE_DITHER_DEFAULT";

    public static final Key KEY_FRACTIONALMETRICS = new HintKey(8, "VALUE_FRACTIONALMETRICS_");
    public static final Object VALUE_FRACTIONALMETRICS_OFF = "VALUE_FRACTIONALMETRICS_OFF";
    public static final Object VALUE_FRACTIONALMETRICS_ON = "VALUE_FRACTIONALMETRICS_ON";
    public static final Object VALUE_FRACTIONALMETRICS_DEFAULT = "VALUE_FRACTIONALMETRICS_DEFAULT";

    public static final Key KEY_STROKE_CONTROL = new HintKey(9, "VALUE_STROKE_");
    // VALUE_STROKE_PURE is read by RuneLite's RegenMeterOverlay (and other overlays);
    // a missing constant here crashes the very first render after login.
    public static final Object VALUE_STROKE_NORMALIZE = "VALUE_STROKE_NORMALIZE";
    public static final Object VALUE_STROKE_PURE = "VALUE_STROKE_PURE";
    public static final Object VALUE_STROKE_DEFAULT = "VALUE_STROKE_DEFAULT";

    public static final Key KEY_TEXT_LCD_CONTRAST = new HintKey(10, null);

    public static final Object VALUE_TEXT_ANTIALIAS_GASP = "VALUE_TEXT_ANTIALIAS_GASP";
    public static final Object VALUE_TEXT_ANTIALIAS_LCD_HRGB = "VALUE_TEXT_ANTIALIAS_LCD_HRGB";
    public static final Object VALUE_TEXT_ANTIALIAS_LCD_HBGR = "VALUE_TEXT_ANTIALIAS_LCD_HBGR";
    public static final Object VALUE_TEXT_ANTIALIAS_LCD_VRGB = "VALUE_TEXT_ANTIALIAS_LCD_VRGB";
    public static final Object VALUE_TEXT_ANTIALIAS_LCD_VBGR = "VALUE_TEXT_ANTIALIAS_LCD_VBGR";

    /** Selects the resolution variant of a {@link java.awt.image.MultiResolutionImage}. */
    // JDK 9+ (9): jdk17u src/java.desktop/share/classes/java/awt/RenderingHints.java
    public static final Key KEY_RESOLUTION_VARIANT = new HintKey(11, "VALUE_RESOLUTION_VARIANT_");
    public static final Object VALUE_RESOLUTION_VARIANT_DEFAULT = "VALUE_RESOLUTION_VARIANT_DEFAULT";
    public static final Object VALUE_RESOLUTION_VARIANT_BASE = "VALUE_RESOLUTION_VARIANT_BASE";
    public static final Object VALUE_RESOLUTION_VARIANT_SIZE_FIT = "VALUE_RESOLUTION_VARIANT_SIZE_FIT";
    public static final Object VALUE_RESOLUTION_VARIANT_DPI_FIT = "VALUE_RESOLUTION_VARIANT_DPI_FIT";

    private final HashMap<Object, Object> map = new HashMap<>();

    public RenderingHints(Map<Key, ?> init) {
        if (init != null) map.putAll(init);
    }

    public RenderingHints(Key key, Object value) {
        map.put(key, value);
    }

    public void add(RenderingHints hints) { map.putAll(hints.map); }
    @Override public int size() { return map.size(); }
    @Override public boolean isEmpty() { return map.isEmpty(); }
    @Override public boolean containsKey(Object key) { return map.containsKey(key); }
    @Override public boolean containsValue(Object value) { return map.containsValue(value); }
    @Override public Object get(Object key) { return map.get(key); }
    @Override public Object put(Object key, Object value) {
        if (!((Key) key).isCompatibleValue(value)) {
            throw new IllegalArgumentException(value + " incompatible with " + key);
        }
        return map.put(key, value);
    }
    @Override public Object remove(Object key) { return map.remove(key); }
    @Override @SuppressWarnings("unchecked")
    public void putAll(Map<?, ?> m) { map.putAll((Map<? extends Object, ? extends Object>) m); }
    @Override public void clear() { map.clear(); }
    @Override public Set<Object> keySet() { return map.keySet(); }
    @Override public Collection<Object> values() { return map.values(); }
    @Override public Set<Entry<Object, Object>> entrySet() { return map.entrySet(); }

    @Override
    public Object clone() {
        RenderingHints copy = new RenderingHints(null);
        copy.map.putAll(this.map);
        return copy;
    }

    @Override public String toString() { return map.toString(); }

    /**
     * Compares the specified <code>Object</code> with this
     * <code>RenderingHints</code> for equality.
     * Returns <code>true</code> if the specified object is also a
     * <code>Map</code> and the two <code>Map</code> objects represent
     * the same mappings.  More formally, two <code>Map</code> objects
     * <code>t1</code> and <code>t2</code> represent the same mappings
     * if <code>t1.keySet().equals(t2.keySet())</code> and for every
     * key <code>k</code> in <code>t1.keySet()</code>,
     * <pre>
     * (t1.get(k)==null ? t2.get(k)==null : t1.get(k).equals(t2.get(k)))
     * </pre>.
     * This ensures that the <code>equals</code> method works properly across
     * different implementations of the <code>Map</code> interface.
     *
     * @param o <code>Object</code> to be compared for equality with
     * this <code>RenderingHints</code>.
     * @return <code>true</code> if the specified <code>Object</code>
     * is equal to this <code>RenderingHints</code>.
     */
    public boolean equals(Object o) {
        if (o instanceof RenderingHints) {
            return map.equals(((RenderingHints) o).map);
        } else if (o instanceof Map) {
            return map.equals(o);
        }
        return false;
    }

    /**
     * Returns the hash code value for this <code>RenderingHints</code>.
     * The hash code of a <code>RenderingHints</code> is defined to be
     * the sum of the hashCodes of each <code>Entry</code> in the
     * <code>RenderingHints</code> object's entrySet view.  This ensures that
     * <code>t1.equals(t2)</code> implies that
     * <code>t1.hashCode()==t2.hashCode()</code> for any two <code>Map</code>
     * objects <code>t1</code> and <code>t2</code>, as required by the general
     * contract of <code>Object.hashCode</code>.
     *
     * @return the hash code value for this <code>RenderingHints</code>.
     * @see java.util.Map.Entry#hashCode()
     * @see Object#hashCode()
     * @see Object#equals(Object)
     * @see #equals(Object)
     */
    public int hashCode() {
        return map.hashCode();
    }
}
