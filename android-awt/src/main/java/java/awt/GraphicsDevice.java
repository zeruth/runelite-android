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
package java.awt;

public abstract class GraphicsDevice {
    public static final int TYPE_RASTER_SCREEN = 0;
    public static final int TYPE_PRINTER = 1;
    public static final int TYPE_IMAGE_BUFFER = 2;

    protected GraphicsDevice() {}

    public abstract int getType();
    public abstract String getIDstring();
    public abstract GraphicsConfiguration[] getConfigurations();
    public abstract GraphicsConfiguration getDefaultConfiguration();

    private Window fullScreenWindow;

    public Window getFullScreenWindow() { return fullScreenWindow; }
    public void setFullScreenWindow(Window w) { this.fullScreenWindow = w; }
    public boolean isFullScreenSupported() { return false; }
    public boolean isDisplayChangeSupported() { return false; }
    public DisplayMode getDisplayMode() { return null; }
    public DisplayMode[] getDisplayModes() { return new DisplayMode[0]; }
    public void setDisplayMode(DisplayMode dm) {}
    public int getAvailableAcceleratedMemory() { return -1; }

    /**
     * Kinds of translucency supported by the underlying system.
     *
     * @see #isWindowTranslucencySupported
     * @since 1.7
     */
    public static enum WindowTranslucency {
        /** Each pixel is either fully opaque or fully transparent (window shapes). */
        PERPIXEL_TRANSPARENT,
        /** All pixels share one alpha value (window opacity). */
        TRANSLUCENT,
        /** Each pixel has its own alpha (non-opaque window backgrounds). */
        PERPIXEL_TRANSLUCENT;
    }

    /**
     * Returns whether the given level of translucency is supported by this graphics device.
     *
     * <p>Every top-level window here is an ARGB backbuffer that the Android host composites,
     * so a raster screen supports shaping and opacity the way the desktop toolkits do;
     * per-pixel translucency additionally needs a translucency-capable configuration, as on
     * the JDK.
     *
     * @since 1.7
     */
    public boolean isWindowTranslucencySupported(WindowTranslucency translucencyKind) {
        switch (translucencyKind) {
            case PERPIXEL_TRANSPARENT:
            case TRANSLUCENT:
                return getType() == TYPE_RASTER_SCREEN;
            case PERPIXEL_TRANSLUCENT:
                return getType() == TYPE_RASTER_SCREEN && getTranslucencyCapableGC() != null;
        }
        return false;
    }

    GraphicsConfiguration getTranslucencyCapableGC() {
        GraphicsConfiguration defaultGC = getDefaultConfiguration();
        if (defaultGC != null && defaultGC.isTranslucencyCapable()) {
            return defaultGC;
        }
        GraphicsConfiguration[] configs = getConfigurations();
        if (configs != null) {
            for (GraphicsConfiguration config : configs) {
                if (config != null && config.isTranslucencyCapable()) {
                    return config;
                }
            }
        }
        return null;
    }

    /**
     * Returns the "best" configuration possible that passes the
     * criteria defined in the {@link GraphicsConfigTemplate}.
     * @param gct the <code>GraphicsConfigTemplate</code> object
     * used to obtain a valid <code>GraphicsConfiguration</code>
     * @return a <code>GraphicsConfiguration</code> that passes
     * the criteria defined in the specified
     * <code>GraphicsConfigTemplate</code>.
     * @see GraphicsConfigTemplate
     */
    public GraphicsConfiguration
           getBestConfiguration(GraphicsConfigTemplate gct) {
        GraphicsConfiguration[] configs = getConfigurations();
        return gct.getBestConfiguration(configs);
    }
}
