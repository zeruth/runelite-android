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
package javax.swing;

import javax.accessibility.Accessible;
import javax.accessibility.AccessibleContext;
import javax.accessibility.AccessibleRole;
import javax.accessibility.AccessibleStateSet;
import javax.accessibility.AccessibleIcon;
import java.util.Locale;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.awt.IllegalComponentStateException;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Image;
import java.awt.MediaTracker;
import java.awt.image.BufferedImage;
import java.awt.image.ImageObserver;
import java.io.Serializable;
import java.net.URL;

public class ImageIcon implements Icon, Serializable, javax.accessibility.Accessible {
    private static final long serialVersionUID = 532615968316031762L;

    private Image image;
    private String description;
    private int loadStatus = 0;
    private ImageObserver imageObserver;

    public ImageIcon() {}
    public ImageIcon(Image image) { loadImage(image); }
    public ImageIcon(Image image, String description) { loadImage(image); this.description = description; }
    public ImageIcon(String filename) { loadImage(loadFile(filename)); this.description = filename; }
    public ImageIcon(String filename, String description) { loadImage(loadFile(filename)); this.description = description; }
    public ImageIcon(URL location) { loadImage(loadUrl(location)); this.description = location == null ? null : location.toExternalForm(); }
    public ImageIcon(URL location, String description) { loadImage(loadUrl(location)); this.description = description; }
    public ImageIcon(byte[] imageData) { loadImage(loadBytes(imageData)); }
    public ImageIcon(byte[] imageData, String description) { loadImage(loadBytes(imageData)); this.description = description; }

    /** Loads producer-backed images through the same tracker used by desktop icons. */
    protected void loadImage(Image image) {
        this.image = image;
        if (image == null) {
            loadStatus = MediaTracker.ERRORED;
            return;
        }
        if (image instanceof BufferedImage) {
            loadStatus = MediaTracker.COMPLETE;
            return;
        }
        MediaTracker tracker = new MediaTracker(new Component() {});
        tracker.addImage(image, 0);
        try {
            tracker.waitForID(0);
            loadStatus = tracker.statusID(0, false);
        } catch (InterruptedException interrupted) {
            loadStatus = MediaTracker.ABORTED;
            Thread.currentThread().interrupt();
        } finally {
            tracker.removeImage(image, 0);
        }
    }

    /**
     * Returns the status of the image loading operation.
     * @return the loading status as defined by java.awt.MediaTracker
     */
    public int getImageLoadStatus() {
        return loadStatus;
    }

    /**
     * Sets the image observer for the image, used by {@link #paintIcon} in place of
     * the component it paints on.
     */
    public void setImageObserver(ImageObserver observer) {
        imageObserver = observer;
    }

    /** Returns the image observer for the image. */
    public ImageObserver getImageObserver() {
        return imageObserver;
    }

    /** Path / URL / byte-array decodes go through ImageIO. Real Swing also
     *  tolerates a missing file (returns an Icon whose dims are -1); we keep
     *  the same forgiving behaviour so callers that pass a bad path don't
     *  crash — the symptom is just a missing icon. Without these constructors
     *  actually decoding anything, every {@code new ImageIcon(path)} site (and
     *  RuneLite has plenty) silently produced an empty icon. */
    private static Image loadFile(String filename) {
        if (filename == null) return null;
        try { return javax.imageio.ImageIO.read(new java.io.File(filename)); }
        catch (Throwable ignored) { return null; }
    }

    private static Image loadUrl(URL location) {
        if (location == null) return null;
        try { return javax.imageio.ImageIO.read(location); }
        catch (Throwable ignored) { return null; }
    }

    private static Image loadBytes(byte[] data) {
        if (data == null || data.length == 0) return null;
        try { return javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(data)); }
        catch (Throwable ignored) { return null; }
    }

    public Image getImage() { return image; }
    public void setImage(Image image) { loadImage(image); }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    @Override
    public int getIconWidth() {
        return image == null ? -1 : image.getWidth(null);
    }

    @Override
    public int getIconHeight() {
        return image == null ? -1 : image.getHeight(null);
    }

    @Override
    public void paintIcon(Component c, Graphics g, int x, int y) {
        if (image != null) g.drawImage(image, x, y, imageObserver == null ? c : imageObserver);
    }

    @Override
    public String toString() {
        return description != null ? description : super.toString();
    }


    /**
     * This class implements accessibility support for the
     * <code>ImageIcon</code> class.  It provides an implementation of the
     * Java Accessibility API appropriate to image icon user-interface
     * elements.
     * <p>
     * <strong>Warning:</strong>
     * Serialized objects of this class will not be compatible with
     * future Swing releases. The current serialization support is
     * appropriate for short term storage or RMI between applications running
     * the same version of Swing.  As of 1.4, support for long term storage
     * of all JavaBeans&trade;
     * has been added to the <code>java.beans</code> package.
     * Please see {@link java.beans.XMLEncoder}.
     * @since 1.3
     */
    protected class AccessibleImageIcon extends AccessibleContext
        implements AccessibleIcon, Serializable {

        /*
         * AccessibleContest implementation -----------------
         */

        /**
         * Gets the role of this object.
         *
         * @return an instance of AccessibleRole describing the role of the
         * object
         * @see AccessibleRole
         */
        public AccessibleRole getAccessibleRole() {
            return AccessibleRole.ICON;
        }

        /**
         * Gets the state of this object.
         *
         * @return an instance of AccessibleStateSet containing the current
         * state set of the object
         * @see AccessibleState
         */
        public AccessibleStateSet getAccessibleStateSet() {
            return null;
        }

        /**
         * Gets the Accessible parent of this object.  If the parent of this
         * object implements Accessible, this method should simply return
         * getParent().
         *
         * @return the Accessible parent of this object -- can be null if this
         * object does not have an Accessible parent
         */
        public Accessible getAccessibleParent() {
            return null;
        }

        /**
         * Gets the index of this object in its accessible parent.
         *
         * @return the index of this object in its parent; -1 if this
         * object does not have an accessible parent.
         * @see #getAccessibleParent
         */
        public int getAccessibleIndexInParent() {
            return -1;
        }

        /**
         * Returns the number of accessible children in the object.  If all
         * of the children of this object implement Accessible, than this
         * method should return the number of children of this object.
         *
         * @return the number of accessible children in the object.
         */
        public int getAccessibleChildrenCount() {
            return 0;
        }

        /**
         * Returns the nth Accessible child of the object.
         *
         * @param i zero-based index of child
         * @return the nth Accessible child of the object
         */
        public Accessible getAccessibleChild(int i) {
            return null;
        }

        /**
         * Returns the locale of this object.
         *
         * @return the locale of this object
         */
        public Locale getLocale() throws IllegalComponentStateException {
            return null;
        }

        /*
         * AccessibleIcon implementation -----------------
         */

        /**
         * Gets the description of the icon.  This is meant to be a brief
         * textual description of the object.  For example, it might be
         * presented to a blind user to give an indication of the purpose
         * of the icon.
         *
         * @return the description of the icon
         */
        public String getAccessibleIconDescription() {
            return ImageIcon.this.getDescription();
        }

        /**
         * Sets the description of the icon.  This is meant to be a brief
         * textual description of the object.  For example, it might be
         * presented to a blind user to give an indication of the purpose
         * of the icon.
         *
         * @param description the description of the icon
         */
        public void setAccessibleIconDescription(String description) {
            ImageIcon.this.setDescription(description);
        }

        /**
         * Gets the height of the icon.
         *
         * @return the height of the icon
         */
        public int getAccessibleIconHeight() {
            return getIconHeight();
        }

        /**
         * Gets the width of the icon.
         *
         * @return the width of the icon
         */
        public int getAccessibleIconWidth() {
            return getIconWidth();
        }

        private void readObject(ObjectInputStream s)
            throws ClassNotFoundException, IOException
        {
            s.defaultReadObject();
        }

        private void writeObject(ObjectOutputStream s)
            throws IOException
        {
            s.defaultWriteObject();
        }
    }


    /**
     * Do not use this shared component, which is used to track image loading.
     * It is left for backward compatibility only.
     * @deprecated since 1.8
     */
    @Deprecated
    protected final static Component component = new Component() {};


    /**
     * Do not use this shared media tracker, which is used to load images.
     * It is left for backward compatibility only.
     * @deprecated since 1.8
     */
    @Deprecated
    protected final static MediaTracker tracker = new MediaTracker(component);

    private AccessibleImageIcon accessibleContext = null;


    /**
     * Gets the AccessibleContext associated with this ImageIcon.
     * For image icons, the AccessibleContext takes the form of an
     * AccessibleImageIcon.
     * A new AccessibleImageIcon instance is created if necessary.
     *
     * @return an AccessibleImageIcon that serves as the
     *         AccessibleContext of this ImageIcon
     * @beaninfo
     *       expert: true
     *  description: The AccessibleContext associated with this ImageIcon.
     * @since 1.3
     */
    public AccessibleContext getAccessibleContext() {
        if (accessibleContext == null) {
            accessibleContext = new AccessibleImageIcon();
        }
        return accessibleContext;
    }
}
