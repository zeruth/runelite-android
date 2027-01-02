/*
 * Copyright (c) 1995, 2013, Oracle and/or its affiliates. All rights reserved.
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

import java.awt.color.ColorSpace;
import java.io.Serializable;

public class Color implements Paint, Serializable {
    private static final long serialVersionUID = 118526816881161077L;

    public static final Color white     = new Color(255, 255, 255);
    public static final Color WHITE     = white;
    public static final Color lightGray = new Color(192, 192, 192);
    public static final Color LIGHT_GRAY = lightGray;
    public static final Color gray      = new Color(128, 128, 128);
    public static final Color GRAY      = gray;
    public static final Color darkGray  = new Color(64, 64, 64);
    public static final Color DARK_GRAY = darkGray;
    public static final Color black     = new Color(0, 0, 0);
    public static final Color BLACK     = black;
    public static final Color red       = new Color(255, 0, 0);
    public static final Color RED       = red;
    public static final Color pink      = new Color(255, 175, 175);
    public static final Color PINK      = pink;
    public static final Color orange    = new Color(255, 200, 0);
    public static final Color ORANGE    = orange;
    public static final Color yellow    = new Color(255, 255, 0);
    public static final Color YELLOW    = yellow;
    public static final Color green     = new Color(0, 255, 0);
    public static final Color GREEN     = green;
    public static final Color magenta   = new Color(255, 0, 255);
    public static final Color MAGENTA   = magenta;
    public static final Color cyan      = new Color(0, 255, 255);
    public static final Color CYAN      = cyan;
    public static final Color blue      = new Color(0, 0, 255);
    public static final Color BLUE      = blue;

    /* Package-private and non-final as in OpenJDK: desktop natives read it by JNI field ID. */
    int value;

    /*
     * OpenJDK 8u keeps the float components a Color was created from, so
     * getComponents/getRGBComponents return them unquantized; all four are
     * null/0 for colours made from ints, exactly as on desktop.
     */
    private float frgbvalue[] = null;
    private float fvalue[] = null;
    private float falpha = 0.0f;
    private ColorSpace cs = null;

    public Color(int r, int g, int b) {
        this(r, g, b, 255);
    }

    public Color(int r, int g, int b, int a) {
        checkRange(r, "Red");
        checkRange(g, "Green");
        checkRange(b, "Blue");
        checkRange(a, "Alpha");
        this.value = ((a & 0xFF) << 24) | ((r & 0xFF) << 16) | ((g & 0xFF) << 8) | (b & 0xFF);
    }

    public Color(int rgb) {
        this.value = 0xFF000000 | rgb;
    }

    public Color(int rgba, boolean hasAlpha) {
        this.value = hasAlpha ? rgba : (0xFF000000 | rgba);
    }

    public Color(float r, float g, float b) {
        this((int) (r * 255f + 0.5f), (int) (g * 255f + 0.5f), (int) (b * 255f + 0.5f));
        frgbvalue = new float[3];
        frgbvalue[0] = r;
        frgbvalue[1] = g;
        frgbvalue[2] = b;
        falpha = 1.0f;
        fvalue = frgbvalue;
    }

    public Color(float r, float g, float b, float a) {
        this((int) (r * 255f + 0.5f), (int) (g * 255f + 0.5f),
             (int) (b * 255f + 0.5f), (int) (a * 255f + 0.5f));
        frgbvalue = new float[3];
        frgbvalue[0] = r;
        frgbvalue[1] = g;
        frgbvalue[2] = b;
        falpha = a;
        fvalue = frgbvalue;
    }

    /**
     * Creates a color in the specified <code>ColorSpace</code>
     * with the color components specified in the <code>float</code>
     * array and the specified alpha.
     */
    public Color(ColorSpace cspace, float components[], float alpha) {
        this(rgbOf(cspace, components, alpha), true);
        int n = cspace.getNumComponents();
        fvalue = new float[n];
        for (int i = 0; i < n; i++) {
            if (components[i] < 0.0 || components[i] > 1.0) {
                throw new IllegalArgumentException("Color parameter outside of expected range: "
                    + "Component " + i);
            }
            fvalue[i] = components[i];
        }
        if (alpha < 0.0 || alpha > 1.0) {
            throw new IllegalArgumentException("Color parameter outside of "
                + "expected range: Alpha");
        }
        falpha = alpha;
        frgbvalue = cspace.toRGB(fvalue);
        cs = cspace;
    }

    /* The packed sRGB value the desktop constructor derives through toRGB. */
    private static int rgbOf(ColorSpace cspace, float[] components, float alpha) {
        int n = cspace.getNumComponents();
        if (components.length < n) {
            throw new IllegalArgumentException("Components array too short");
        }
        float[] comps = new float[n];
        System.arraycopy(components, 0, comps, 0, n);
        float[] rgb = cspace.toRGB(comps);
        return ((int) (alpha * 255 + 0.5) & 0xFF) << 24
            | ((int) (rgb[0] * 255 + 0.5) & 0xFF) << 16
            | ((int) (rgb[1] * 255 + 0.5) & 0xFF) << 8
            | ((int) (rgb[2] * 255 + 0.5) & 0xFF);
    }


    // Through getRGB(), as the JDK: a subclass that derives its colour (Nimbus's DerivedColor,
    // SystemColor) overrides only that.
    public int getRed()   { return (getRGB() >> 16) & 0xFF; }
    public int getGreen() { return (getRGB() >> 8) & 0xFF; }
    public int getBlue()  { return getRGB() & 0xFF; }
    public int getAlpha() { return (getRGB() >> 24) & 0xFF; }
    public int getRGB()   { return value; }

    public static Color decode(String nm) throws NumberFormatException {
        Integer intval = Integer.decode(nm);
        int i = intval.intValue();
        return new Color((i >> 16) & 0xFF, (i >> 8) & 0xFF, i & 0xFF);
    }

    public Color brighter() {
        int r = getRed();
        int g = getGreen();
        int b = getBlue();
        int alpha = getAlpha();
        int i = (int) (1.0 / (1.0 - FACTOR));
        if (r == 0 && g == 0 && b == 0) {
            return new Color(i, i, i, alpha);
        }
        if (r > 0 && r < i) r = i;
        if (g > 0 && g < i) g = i;
        if (b > 0 && b < i) b = i;
        return new Color(Math.min((int) (r / FACTOR), 255),
                         Math.min((int) (g / FACTOR), 255),
                         Math.min((int) (b / FACTOR), 255),
                         alpha);
    }

    public Color darker() {
        return new Color(Math.max((int) (getRed() * FACTOR), 0),
                         Math.max((int) (getGreen() * FACTOR), 0),
                         Math.max((int) (getBlue() * FACTOR), 0),
                         getAlpha());
    }

    public float[] getRGBComponents(float[] compArray) {
        float[] f = (compArray == null) ? new float[4] : compArray;
        if (frgbvalue == null) {
            f[0] = getRed() / 255f;
            f[1] = getGreen() / 255f;
            f[2] = getBlue() / 255f;
            f[3] = getAlpha() / 255f;
        } else {
            f[0] = frgbvalue[0];
            f[1] = frgbvalue[1];
            f[2] = frgbvalue[2];
            f[3] = falpha;
        }
        return f;
    }

    public float[] getRGBColorComponents(float[] compArray) {
        float[] f = (compArray == null) ? new float[3] : compArray;
        if (frgbvalue == null) {
            f[0] = getRed() / 255f;
            f[1] = getGreen() / 255f;
            f[2] = getBlue() / 255f;
        } else {
            f[0] = frgbvalue[0];
            f[1] = frgbvalue[1];
            f[2] = frgbvalue[2];
        }
        return f;
    }

    public float[] getComponents(float[] compArray) {
        if (fvalue == null) {
            return getRGBComponents(compArray);
        }
        int n = fvalue.length;
        float[] f = (compArray == null) ? new float[n + 1] : compArray;
        for (int i = 0; i < n; i++) {
            f[i] = fvalue[i];
        }
        f[n] = falpha;
        return f;
    }

    public float[] getColorComponents(float[] compArray) {
        if (fvalue == null) {
            return getRGBColorComponents(compArray);
        }
        int n = fvalue.length;
        float[] f = (compArray == null) ? new float[n] : compArray;
        for (int i = 0; i < n; i++) {
            f[i] = fvalue[i];
        }
        return f;
    }

    public float[] getComponents(ColorSpace cspace, float[] compArray) {
        if (cs == null) {
            cs = ColorSpace.getInstance(ColorSpace.CS_sRGB);
        }
        float f[];
        if (fvalue == null) {
            f = new float[3];
            f[0] = getRed() / 255f;
            f[1] = getGreen() / 255f;
            f[2] = getBlue() / 255f;
        } else {
            f = fvalue;
        }
        float tmp[] = cs.toCIEXYZ(f);
        float tmpout[] = cspace.fromCIEXYZ(tmp);
        if (compArray == null) {
            compArray = new float[tmpout.length + 1];
        }
        for (int i = 0; i < tmpout.length; i++) {
            compArray[i] = tmpout[i];
        }
        if (fvalue == null) {
            compArray[tmpout.length] = getAlpha() / 255f;
        } else {
            compArray[tmpout.length] = falpha;
        }
        return compArray;
    }

    public float[] getColorComponents(ColorSpace cspace, float[] compArray) {
        if (cs == null) {
            cs = ColorSpace.getInstance(ColorSpace.CS_sRGB);
        }
        float f[];
        if (fvalue == null) {
            f = new float[3];
            f[0] = getRed() / 255f;
            f[1] = getGreen() / 255f;
            f[2] = getBlue() / 255f;
        } else {
            f = fvalue;
        }
        float tmp[] = cs.toCIEXYZ(f);
        float tmpout[] = cspace.fromCIEXYZ(tmp);
        if (compArray == null) {
            return tmpout;
        }
        for (int i = 0; i < tmpout.length; i++) {
            compArray[i] = tmpout[i];
        }
        return compArray;
    }

    public ColorSpace getColorSpace() {
        if (cs == null) {
            cs = ColorSpace.getInstance(ColorSpace.CS_sRGB);
        }
        return cs;
    }

    public int getTransparency() {
        return getAlpha() == 0xFF ? OPAQUE : TRANSLUCENT;
    }

    public static int HSBtoRGB(float hue, float saturation, float brightness) {
        int r = 0, g = 0, b = 0;
        if (saturation == 0) {
            r = g = b = (int) (brightness * 255f + 0.5f);
        } else {
            float h = (hue - (float) Math.floor(hue)) * 6f;
            float f = h - (float) Math.floor(h);
            float p = brightness * (1f - saturation);
            float q = brightness * (1f - saturation * f);
            float t = brightness * (1f - (saturation * (1f - f)));
            switch ((int) h) {
                case 0: r = (int) (brightness * 255f + 0.5f); g = (int) (t * 255f + 0.5f); b = (int) (p * 255f + 0.5f); break;
                case 1: r = (int) (q * 255f + 0.5f); g = (int) (brightness * 255f + 0.5f); b = (int) (p * 255f + 0.5f); break;
                case 2: r = (int) (p * 255f + 0.5f); g = (int) (brightness * 255f + 0.5f); b = (int) (t * 255f + 0.5f); break;
                case 3: r = (int) (p * 255f + 0.5f); g = (int) (q * 255f + 0.5f); b = (int) (brightness * 255f + 0.5f); break;
                case 4: r = (int) (t * 255f + 0.5f); g = (int) (p * 255f + 0.5f); b = (int) (brightness * 255f + 0.5f); break;
                case 5: r = (int) (brightness * 255f + 0.5f); g = (int) (p * 255f + 0.5f); b = (int) (q * 255f + 0.5f); break;
                default:
            }
        }
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    public static Color getHSBColor(float h, float s, float b) {
        return new Color(HSBtoRGB(h, s, b));
    }

    public static float[] RGBtoHSB(int r, int g, int b, float[] hsbvals) {
        float hue, saturation, brightness;
        if (hsbvals == null) hsbvals = new float[3];
        int cmax = Math.max(r, Math.max(g, b));
        int cmin = Math.min(r, Math.min(g, b));
        brightness = cmax / 255f;
        saturation = (cmax != 0) ? ((float) (cmax - cmin)) / cmax : 0f;
        if (saturation == 0f) {
            hue = 0f;
        } else {
            float redc   = (cmax - r) / (float) (cmax - cmin);
            float greenc = (cmax - g) / (float) (cmax - cmin);
            float bluec  = (cmax - b) / (float) (cmax - cmin);
            if (r == cmax)      hue = bluec - greenc;
            else if (g == cmax) hue = 2f + redc - bluec;
            else                hue = 4f + greenc - redc;
            hue /= 6f;
            if (hue < 0f) hue += 1f;
        }
        hsbvals[0] = hue;
        hsbvals[1] = saturation;
        hsbvals[2] = brightness;
        return hsbvals;
    }

    @Override
    public boolean equals(Object obj) {
        return obj instanceof Color && ((Color) obj).getRGB() == this.getRGB();
    }

    @Override
    public int hashCode() {
        return value;
    }

    @Override
    public String toString() {
        return getClass().getName() + "[r=" + getRed() + ",g=" + getGreen() + ",b=" + getBlue() + "]";
    }

    private static void checkRange(int v, String name) {
        if (v < 0 || v > 255) {
            throw new IllegalArgumentException(name + " value " + v + " outside range 0..255");
        }
    }

    private static final double FACTOR = 0.7;


    /**
     * Finds a color in the system properties.
     * <p>
     * The argument is treated as the name of a system property to
     * be obtained. The string value of this property is then interpreted
     * as an integer which is then converted to a <code>Color</code>
     * object.
     * <p>
     * If the specified property is not found or could not be parsed as
     * an integer then <code>null</code> is returned.
     * @param    nm the name of the color property
     * @return   the <code>Color</code> converted from the system
     *          property.
     * @see      java.lang.System#getProperty(java.lang.String)
     * @see      java.lang.Integer#getInteger(java.lang.String)
     * @see      java.awt.Color#Color(int)
     * @since    JDK1.0
     */
    public static Color getColor(String nm) {
        return getColor(nm, null);
    }


    /**
     * Finds a color in the system properties.
     * <p>
     * The first argument is treated as the name of a system property to
     * be obtained. The string value of this property is then interpreted
     * as an integer which is then converted to a <code>Color</code>
     * object.
     * <p>
     * If the specified property is not found or cannot be parsed as
     * an integer then the <code>Color</code> specified by the second
     * argument is returned instead.
     * @param    nm the name of the color property
     * @param    v    the default <code>Color</code>
     * @return   the <code>Color</code> converted from the system
     *          property, or the specified <code>Color</code>.
     * @see      java.lang.System#getProperty(java.lang.String)
     * @see      java.lang.Integer#getInteger(java.lang.String)
     * @see      java.awt.Color#Color(int)
     * @since    JDK1.0
     */
    public static Color getColor(String nm, Color v) {
        Integer intval = Integer.getInteger(nm);
        if (intval == null) {
            return v;
        }
        int i = intval.intValue();
        return new Color((i >> 16) & 0xFF, (i >> 8) & 0xFF, i & 0xFF);
    }


    /**
     * Finds a color in the system properties.
     * <p>
     * The first argument is treated as the name of a system property to
     * be obtained. The string value of this property is then interpreted
     * as an integer which is then converted to a <code>Color</code>
     * object.
     * <p>
     * If the specified property is not found or could not be parsed as
     * an integer then the integer value <code>v</code> is used instead,
     * and is converted to a <code>Color</code> object.
     * @param    nm  the name of the color property
     * @param    v   the default color value, as an integer
     * @return   the <code>Color</code> converted from the system
     *          property or the <code>Color</code> converted from
     *          the specified integer.
     * @see      java.lang.System#getProperty(java.lang.String)
     * @see      java.lang.Integer#getInteger(java.lang.String)
     * @see      java.awt.Color#Color(int)
     * @since    JDK1.0
     */
    public static Color getColor(String nm, int v) {
        Integer intval = Integer.getInteger(nm);
        int i = (intval != null) ? intval.intValue() : v;
        return new Color((i >> 16) & 0xFF, (i >> 8) & 0xFF, (i >> 0) & 0xFF);
    }
}
