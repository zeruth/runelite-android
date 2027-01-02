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
package sun.awt;

import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.event.InputEvent;
import java.awt.image.BufferedImage;
import java.util.List;

/**
 * The part of the JDK's toolkit base class that Swing calls. The Android toolkit is not one of
 * these, so callers' {@code instanceof SunToolkit} checks take their documented fallback; the
 * static helpers work on any toolkit.
 */
public abstract class SunToolkit extends Toolkit {
    /** Name of the desktop property holding the platform's text rendering hints. */
    public static final String DESKTOPFONTHINTS = "awt.font.desktophints";

    /** The JDK picks LCD text by look and feel here; Android text is always greyscale antialiased. */
    public static void setAAFontSettingsCondition(boolean extraCondition) {
    }

    public int getFocusAcceleratorKeyMask() {
        return InputEvent.ALT_MASK;
    }

    /** Whether typing with these modifiers held inserts a character: neither Alt nor Ctrl alone. */
    public boolean isPrintableCharacterModifiersMask(int mods) {
        return (mods & InputEvent.ALT_MASK) == (mods & InputEvent.CTRL_MASK);
    }

    /**
     * The closest of {@code images} drawn into a {@code width} x {@code height} image, keeping its
     * proportions and centred; null when there is no usable image.
     */
    public static Image getScaledIconImage(List<Image> images, int width, int height) {
        if (width <= 0 || height <= 0 || images == null) {
            return null;
        }
        Image best = null;
        double bestScale = 0;
        for (Image image : images) {
            if (image == null || image.getWidth(null) <= 0 || image.getHeight(null) <= 0) {
                continue;
            }
            double scale = Math.min((double) width / image.getWidth(null), (double) height / image.getHeight(null));
            // Prefer the least scaling, and shrinking over enlarging by the same factor.
            double cost = scale >= 1 ? scale * 1.0001 : 1 / scale;
            double bestCost = bestScale >= 1 ? bestScale * 1.0001 : 1 / bestScale;
            if (best == null || cost < bestCost) {
                best = image;
                bestScale = scale;
            }
        }
        if (best == null) {
            return null;
        }
        int w = Math.max(1, (int) Math.round(best.getWidth(null) * bestScale));
        int h = Math.max(1, (int) Math.round(best.getHeight(null) * bestScale));
        BufferedImage scaled = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = scaled.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(best, (width - w) / 2, (height - h) / 2, w, h, null);
        } finally {
            g.dispose();
        }
        return scaled;
    }
}
