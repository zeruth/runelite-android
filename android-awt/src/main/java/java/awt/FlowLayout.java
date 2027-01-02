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

import java.io.Serializable;

/**
 * Real FlowLayout. Lays children left-to-right in a row, wraps to the next row when the
 * remaining width can't fit a child. Alignment shifts each row's children inside the row
 * width.
 */
public class FlowLayout implements LayoutManager, Serializable {
    private static final long serialVersionUID = -7262534655255619500L;

    public static final int LEFT = 0;
    public static final int CENTER = 1;
    public static final int RIGHT = 2;
    public static final int LEADING = 3;
    public static final int TRAILING = 4;

    private int align;
    private int hgap;
    private int vgap;
    private boolean alignOnBaseline;

    public void setAlignOnBaseline(boolean alignOnBaseline) {
        this.alignOnBaseline = alignOnBaseline;
    }

    public boolean getAlignOnBaseline() { return alignOnBaseline; }

    public FlowLayout() { this(CENTER, 5, 5); }
    public FlowLayout(int align) { this(align, 5, 5); }
    public FlowLayout(int align, int hgap, int vgap) {
        this.align = align; this.hgap = hgap; this.vgap = vgap;
    }

    public int getAlignment() { return align; }
    public void setAlignment(int align) { this.align = align; }
    public int getHgap() { return hgap; }
    public void setHgap(int hgap) { this.hgap = hgap; }
    public int getVgap() { return vgap; }
    public void setVgap(int vgap) { this.vgap = vgap; }

    @Override public void addLayoutComponent(String name, Component comp) {}
    @Override public void removeLayoutComponent(Component comp) {}

    @Override
    public Dimension preferredLayoutSize(Container target) {
        Insets ins = target.getInsets();
        int n = target.getComponentCount();
        int w = 0, h = 0;
        int ascent = 0, descent = 0;
        boolean firstVisible = true;
        for (int i = 0; i < n; i++) {
            Component c = target.getComponent(i);
            if (!c.isVisible()) continue;
            Dimension d = c.getPreferredSize();
            // The gap goes between visible components only, as in the JDK.
            w += d.width + (firstVisible ? 0 : hgap);
            firstVisible = false;
            h = Math.max(h, d.height);
            if (alignOnBaseline) {
                int baseline = c.getBaseline(d.width, d.height);
                if (baseline >= 0) {
                    ascent = Math.max(ascent, baseline);
                    descent = Math.max(descent, d.height - baseline);
                }
            }
        }
        return new Dimension(ins.left + ins.right + w + 2 * hgap, ins.top + ins.bottom + Math.max(h, ascent + descent) + 2 * vgap);
    }

    @Override
    public Dimension minimumLayoutSize(Container target) { return preferredLayoutSize(target); }

    /**
     * The JDK's algorithm: rows fill {@code width - insets - 2 * hgap} starting {@code hgap}
     * inside the left inset, a row's slack goes where the alignment says, and a
     * right-to-left container mirrors every row (LEFT and RIGHT swap, LEADING and
     * TRAILING follow the orientation).
     */
    @Override
    public void layoutContainer(Container target) {
        synchronized (target.getTreeLock()) {
            Insets insets = target.getInsets();
            int maxwidth = target.getWidth() - (insets.left + insets.right + hgap * 2);
            int nmembers = target.getComponentCount();
            int x = 0, y = insets.top + vgap;
            int rowh = 0, start = 0;
            boolean ltr = target.getComponentOrientation().isLeftToRight();

            for (int i = 0; i < nmembers; i++) {
                Component m = target.getComponent(i);
                if (m.isVisible()) {
                    Dimension d = m.getPreferredSize();
                    m.setSize(d.width, d.height);
                    if ((x == 0) || ((x + d.width) <= maxwidth)) {
                        if (x > 0) {
                            x += hgap;
                        }
                        x += d.width;
                        rowh = Math.max(rowh, d.height);
                    } else {
                        rowh = moveComponents(target, insets.left + hgap, y, maxwidth - x, rowh, start, i, ltr);
                        x = d.width;
                        y += vgap + rowh;
                        rowh = d.height;
                        start = i;
                    }
                }
            }
            moveComponents(target, insets.left + hgap, y, maxwidth - x, rowh, start, nmembers, ltr);
        }
    }

    private int moveComponents(Container target, int x, int y, int width, int height,
                               int rowStart, int rowEnd, boolean ltr) {
        switch (align) {
            case LEFT:
                x += ltr ? 0 : width;
                break;
            case CENTER:
                x += width / 2;
                break;
            case RIGHT:
                x += ltr ? width : 0;
                break;
            case LEADING:
                break;
            case TRAILING:
                x += width;
                break;
        }
        int ascent = 0, descent = 0, nonBaselineHeight = 0;
        if (alignOnBaseline) {
            for (int i = rowStart; i < rowEnd; i++) {
                Component child = target.getComponent(i);
                if (!child.isVisible()) continue;
                int baseline = child.getBaseline(child.getWidth(), child.getHeight());
                if (baseline >= 0) {
                    ascent = Math.max(ascent, baseline);
                    descent = Math.max(descent, child.getHeight() - baseline);
                } else {
                    nonBaselineHeight = Math.max(nonBaselineHeight, child.getHeight());
                }
            }
            height = Math.max(nonBaselineHeight, ascent + descent);
        }
        int rowBaseline = y + (height - ascent - descent) / 2 + ascent;
        for (int i = rowStart; i < rowEnd; i++) {
            Component m = target.getComponent(i);
            if (m.isVisible()) {
                int cy = y + (height - m.getHeight()) / 2;
                if (alignOnBaseline) {
                    int baseline = m.getBaseline(m.getWidth(), m.getHeight());
                    if (baseline >= 0) cy = rowBaseline - baseline;
                }
                if (ltr) {
                    m.setLocation(x, cy);
                } else {
                    m.setLocation(target.getWidth() - x - m.getWidth(), cy);
                }
                x += m.getWidth() + hgap;
            }
        }
        return height;
    }


    /**
     * Returns a string representation of this <code>FlowLayout</code>
     * object and its values.
     * @return     a string representation of this layout
     */
    public String toString() {
        String str = "";
        switch (align) {
          case LEFT:        str = ",align=left"; break;
          case CENTER:      str = ",align=center"; break;
          case RIGHT:       str = ",align=right"; break;
          case LEADING:     str = ",align=leading"; break;
          case TRAILING:    str = ",align=trailing"; break;
        }
        return getClass().getName() + "[hgap=" + hgap + ",vgap=" + vgap + str + "]";
    }
}
