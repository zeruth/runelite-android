/*
 * Copyright (c) 1995, 2015, Oracle and/or its affiliates. All rights reserved.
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

import java.io.PrintStream;
import java.io.PrintWriter;

import java.awt.event.ComponentListener;
import java.awt.event.FocusListener;
import java.awt.event.HierarchyListener;
import java.awt.event.InputMethodEvent;
import java.awt.event.InputMethodListener;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.awt.event.MouseMotionListener;
import java.awt.event.MouseWheelEvent;
import java.awt.event.MouseWheelListener;
import java.awt.image.ImageObserver;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.List;

/**
 * Component shadow. Holds size, location, colour, font, listener lists — the data
 * AWT-using callers query. Painting and event dispatch are wired in at the host layer
 * (e.g. an Android View bridge), not here.
 */
public abstract class Component implements ImageObserver, Serializable, MenuContainer {
    private static final long serialVersionUID = -7644114512714619750L;
    /** The AWT tree lock; package-private as on the JDK so MenuComponent.getTreeLock shares it. */
    static final Object LOCK = new Object();
    private boolean ignoreRepaint;
    private final java.util.List<PopupMenu> popupMenus = new java.util.ArrayList<>();
    public void add(PopupMenu popup) {
        if (popup == null) throw new NullPointerException("popup");
        if (popup.parent != null) popup.parent.remove(popup);
        popupMenus.add(popup); popup.parent = this;
    }
    public void remove(MenuComponent menu) { if (popupMenus.remove(menu)) menu.parent = null; }
    private java.beans.PropertyChangeSupport propertyChanges;
    private synchronized java.beans.PropertyChangeSupport properties() {
        if (propertyChanges == null) propertyChanges = new java.beans.PropertyChangeSupport(this);
        return propertyChanges;
    }
    public void addPropertyChangeListener(java.beans.PropertyChangeListener listener) { properties().addPropertyChangeListener(listener); }
    public void removePropertyChangeListener(java.beans.PropertyChangeListener listener) { properties().removePropertyChangeListener(listener); }
    public void addPropertyChangeListener(String name, java.beans.PropertyChangeListener listener) { properties().addPropertyChangeListener(name, listener); }
    public void removePropertyChangeListener(String name, java.beans.PropertyChangeListener listener) { properties().removePropertyChangeListener(name, listener); }
    public java.beans.PropertyChangeListener[] getPropertyChangeListeners() { return properties().getPropertyChangeListeners(); }
    public java.beans.PropertyChangeListener[] getPropertyChangeListeners(String name) { return properties().getPropertyChangeListeners(name); }
    protected void firePropertyChange(String name, Object oldValue, Object newValue) { if (!java.util.Objects.equals(oldValue, newValue)) repaint(); if (propertyChanges != null) propertyChanges.firePropertyChange(name, oldValue, newValue); }
    public void firePropertyChange(String name, boolean oldValue, boolean newValue) { if (oldValue != newValue) firePropertyChange(name, Boolean.valueOf(oldValue), Boolean.valueOf(newValue)); }
    public void firePropertyChange(String name, int oldValue, int newValue) { if (oldValue != newValue) firePropertyChange(name, Integer.valueOf(oldValue), Integer.valueOf(newValue)); }
    public void firePropertyChange(String name, byte oldValue, byte newValue) { if (oldValue != newValue) firePropertyChange(name, Byte.valueOf(oldValue), Byte.valueOf(newValue)); }
    public void firePropertyChange(String name, char oldValue, char newValue) { if (oldValue != newValue) firePropertyChange(name, Character.valueOf(oldValue), Character.valueOf(newValue)); }
    public void firePropertyChange(String name, short oldValue, short newValue) { if (oldValue != newValue) firePropertyChange(name, Short.valueOf(oldValue), Short.valueOf(newValue)); }
    public void firePropertyChange(String name, long oldValue, long newValue) { if (oldValue != newValue) firePropertyChange(name, Long.valueOf(oldValue), Long.valueOf(newValue)); }
    public void firePropertyChange(String name, float oldValue, float newValue) { if (oldValue != newValue) firePropertyChange(name, Float.valueOf(oldValue), Float.valueOf(newValue)); }
    public void firePropertyChange(String name, double oldValue, double newValue) { if (oldValue != newValue) firePropertyChange(name, Double.valueOf(oldValue), Double.valueOf(newValue)); }

    public final Object getTreeLock() { return LOCK; }
    public void setIgnoreRepaint(boolean ignoreRepaint) { this.ignoreRepaint = ignoreRepaint; }
    public boolean getIgnoreRepaint() { return ignoreRepaint; }

    // Package access as in the JDK: Window seeds it without firing a property change.
    java.util.Locale locale;

    /**
     * Gets the locale of this component, or of its parent when none was set.
     *
     * @exception IllegalComponentStateException if the component has neither
     *            its own locale nor a parent to take one from
     */
    public java.util.Locale getLocale() {
        java.util.Locale locale = this.locale;
        if (locale != null) {
            return locale;
        }
        Container parent = this.parent;
        if (parent == null) {
            throw new IllegalComponentStateException("This component must have a parent in order to determine its locale");
        }
        return parent.getLocale();
    }

    /** Sets the locale of this component; a bound property. */
    public void setLocale(java.util.Locale l) {
        java.util.Locale oldValue = locale;
        locale = l;
        firePropertyChange("locale", oldValue, l);
        // As the JDK's invalidateIfValid: JComponent's constructor sets the default locale
        // before subclass fields exist, so an unlaid-out component must not invalidate.
        if (isValid()) invalidate();
    }

    protected int x, y, width, height;
    // Null until set, as on the JDK, so a look and feel can install its own and an unset
    // component inherits its parent's.
    protected Color foreground;
    protected Color background;
    protected Font font;
    // What the native peer gives a mounted root that has none set: here RuneLite's dark theme.
    private static final Color HOST_FOREGROUND = new Color(0xC8, 0xC8, 0xC8);
    private static final Color HOST_BACKGROUND = new Color(0x28, 0x28, 0x28);
    private static final Font HOST_FONT = new Font(Font.DIALOG, Font.PLAIN, 12);
    protected boolean visible = true;
    protected boolean enabled = true;
    private boolean hostShowing;
    /** Visibility of a detached component tree mounted directly by the Android host. */
    public void setHostShowing(boolean showing) {
        boolean previous = isShowing(); hostShowing = showing;
        if (showing != notified) { if (showing) addNotify(); else removeNotify(); }
        if (!showing) KeyboardFocusManager.getCurrentKeyboardFocusManager().clearFocusIn(this);
        if (previous != isShowing()) fireHierarchyChanged(this, parent, java.awt.event.HierarchyEvent.SHOWING_CHANGED);
    }
    protected Container parent;
    /** Mouse cursor — Android can't actually show one but RuneLite plugins
     *  (CustomCursorPlugin, drag handlers) call setCursor/getCursor a lot and
     *  hit NoSuchMethodError if these aren't here. Null until set, so an unset
     *  component inherits its parent's cursor as on the JDK. */
    protected Cursor cursor;

    public Cursor getCursor() {
        Cursor c = cursor;
        for (Component comp = this; c == null; c = comp.cursor) {
            if (comp instanceof Window) return Cursor.getDefaultCursor();
            comp = comp.parent;
            if (comp == null) return Cursor.getDefaultCursor();
        }
        return c;
    }
    public void setCursor(Cursor cursor) { this.cursor = cursor; }
    /** Whether a cursor was set on this component itself. */
    public boolean isCursorSet() { return cursor != null; }

    // CopyOnWriteArrayList, so dispatch can iterate directly instead of taking a
    // defensive `new ArrayList<>(listeners)` snapshot on every event. Pointer moves
    // arrive at touch-sample rate and each one used to allocate a list plus its backing
    // array per listener type, per component in the dispatch chain. Registration is the
    // rare operation here and is the only thing that pays a copy now.
    private final List<ComponentListener> componentListeners = new CopyOnWriteArrayList<>();
    private final List<FocusListener> focusListeners = new CopyOnWriteArrayList<>();
    private final List<HierarchyListener> hierarchyListeners = new CopyOnWriteArrayList<>();
    private final List<KeyListener> keyListeners = new CopyOnWriteArrayList<>();
    private final List<MouseListener> mouseListeners = new CopyOnWriteArrayList<>();
    private final List<MouseMotionListener> mouseMotionListeners = new CopyOnWriteArrayList<>();
    private final List<MouseWheelListener> mouseWheelListeners = new CopyOnWriteArrayList<>();
    private final List<InputMethodListener> inputMethodListeners = new CopyOnWriteArrayList<>();
    private boolean inputMethodsEnabled = true;
    // The JDK gives every Window one input context shared by its tree. Android panel trees are
    // mounted without a Window (setHostShowing), so their root holds the shared context instead.
    private transient java.awt.im.InputContext rootInputContext;

    protected Component() {
    }

    public Container getParent()  { return parent; }
    void setParent(Container p) {
        Container previous = parent;
        if (previous == p) return;
        boolean showing = isShowing();
        this.parent = p;
        if (p == null) KeyboardFocusManager.getCurrentKeyboardFocusManager().clearFocusIn(this);
        fireHierarchyChanged(this, p != null ? p : previous,
            java.awt.event.HierarchyEvent.PARENT_CHANGED
            | (showing != isShowing() ? java.awt.event.HierarchyEvent.SHOWING_CHANGED : 0));
        if (p == null) { if (notified) removeNotify(); }
        else if (p.notified && !notified) addNotify();
    }

    private void fireHierarchyChanged(Component changed, Container changedParent, long flags) {
        dispatchEvent(new java.awt.event.HierarchyEvent(this,
            java.awt.event.HierarchyEvent.HIERARCHY_CHANGED, changed, changedParent, flags));
        if (this instanceof Container) {
            for (Component child : ((Container) this).getComponents())
                child.fireHierarchyChanged(changed, changedParent, flags);
        }
    }

    public int getX()             { return x; }
    public int getY()             { return y; }
    public int getWidth()         { return width; }
    public int getHeight()        { return height; }

    public Point getLocation()    { return new Point(x, y); }
    /**
     * "Screen" is the coordinate space of the topmost ancestor: every origin up the chain
     * is summed, including the root's own location (a Window's bounds are its screen
     * position on desktop). A JViewport scrolls its view via a negative location, so
     * scrolled content comes out right. The JDK throws when not showing; hosts here
     * mount and paint trees that are never "shown", so this always answers.
     */
    public Point getLocationOnScreen() {
        int sx = 0, sy = 0;
        for (Component c = this; c != null; c = c.parent) { sx += c.x; sy += c.y; }
        return new Point(sx, sy);
    }
    public Dimension getSize()    { return new Dimension(width, height); }

    /**
     * Stores the width/height of this component into "return value" <b>rv</b>
     * and returns <b>rv</b>; a new <code>Dimension</code> is allocated when
     * <b>rv</b> is <code>null</code>.
     */
    public Dimension getSize(Dimension rv) {
        if (rv == null) {
            return new Dimension(width, height);
        }
        rv.setSize(width, height);
        return rv;
    }

    private Dimension preferredSize;
    private Dimension minimumSize;
    private Dimension maximumSize;

    public Dimension getPreferredSize() { return preferredSize != null ? new Dimension(preferredSize) : getSize(); }
    public void setPreferredSize(Dimension d) { this.preferredSize = d == null ? null : new Dimension(d); invalidate(); }
    public Dimension getMinimumSize()   { return minimumSize != null ? new Dimension(minimumSize) : getSize(); }
    public void setMinimumSize(Dimension d) { this.minimumSize = d == null ? null : new Dimension(d); invalidate(); }
    public Dimension getMaximumSize()   { return maximumSize != null ? new Dimension(maximumSize) : new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE); }
    public void setMaximumSize(Dimension d) { this.maximumSize = d == null ? null : new Dimension(d); invalidate(); }
    public boolean isPreferredSizeSet() { return preferredSize != null; }
    public boolean isMinimumSizeSet() { return minimumSize != null; }
    public boolean isMaximumSizeSet() { return maximumSize != null; }
    public Rectangle getBounds()  { return new Rectangle(x, y, width, height); }

    // As in the JDK, moving and resizing are setBounds, so a subclass overriding setBounds
    // or reshape sees them; reshape fires the moved/resized and ancestor events. Not through
    // move/resize: Applet.resize calls setSize.
    public void setLocation(int x, int y)       { setBounds(x, y, width, height); }
    public void setLocation(Point p)            { setLocation(p.x, p.y); }
    public void setSize(int w, int h)           { setBounds(x, y, w, h); }
    public void setSize(Dimension d)            { setSize(d.width, d.height); }
    /** @deprecated As of JDK version 1.1, replaced by {@code setLocation(int, int)}. */
    @Deprecated
    public void move(int x, int y) { setLocation(x, y); }
    /** @deprecated As of JDK version 1.1, replaced by {@code setSize(int, int)}. */
    @Deprecated
    public void resize(int width, int height) { setSize(width, height); }
    /** @deprecated As of JDK version 1.1, replaced by {@code setSize(Dimension)}. */
    @Deprecated
    public void resize(Dimension d) { setSize(d.width, d.height); }

    /** The JDK's setBounds is reshape, so a subclass overriding reshape (JViewport-style) sees every setBounds. */
    public void setBounds(int x, int y, int w, int h) { reshape(x, y, w, h); }

    /** @deprecated As of JDK version 1.1, replaced by {@code setBounds(int, int, int, int)}. */
    @Deprecated
    public void reshape(int x, int y, int w, int h) {
        boolean moved = this.x != x || this.y != y;
        boolean resized = this.width != w || this.height != h;
        this.x = x; this.y = y; this.width = w; this.height = h;
        // Only a resize invalidates. Position is not an input to any layout manager in this
        // shim (they all read child preferred/min/max sizes, visibility, and the container's
        // own bounds + insets — never a child's origin), whereas size is: an unset preferred
        // size falls back to getSize(). The JDK invalidates on move too; doing that here
        // would just make every layout pass re-dirty the tree it had just laid out.
        if (resized) invalidate();
        if (moved) { repaint(); fireComponentMoved(); fireAncestorBounds(java.awt.event.HierarchyEvent.ANCESTOR_MOVED); }
        if (resized) { fireComponentResized(); fireAncestorBounds(java.awt.event.HierarchyEvent.ANCESTOR_RESIZED); }
    }
    public void setBounds(Rectangle r)          { setBounds(r.x, r.y, r.width, r.height); }

    /**
     * Notify registered {@link ComponentListener}s that this component just got bigger.
     * Real AWT fires this from its native peer when the OS reports a window resize; we
     * have no peer, so {@link #setSize}/{@link #setBounds} fire it manually. The OSRS
     * engine subscribes to this event on its Canvas to refresh its internal canvas-
     * dimension cache (`sd_fld`) — without the dispatch, `client.getRealDimensions()`
     * keeps returning the construction-time size, which clamps overlay-drag regions to
     * the left part of a wider mobile viewport.
     */
    private void fireComponentResized() {
        if (componentListeners.isEmpty()) return;
        java.awt.event.ComponentEvent e = new java.awt.event.ComponentEvent(
            this, java.awt.event.ComponentEvent.COMPONENT_RESIZED);
        for (java.awt.event.ComponentListener l : componentListeners) {
            try { l.componentResized(e); } catch (Throwable ignored) {}
        }
    }

    /** Companion to {@link #fireComponentResized} for setLocation/setBounds calls
     *  that change the (x, y) origin. The engine's resize listener doesn't act on
     *  this, but a few RL plugins do. */
    private void fireComponentMoved() {
        if (componentListeners.isEmpty()) return;
        java.awt.event.ComponentEvent e = new java.awt.event.ComponentEvent(
            this, java.awt.event.ComponentEvent.COMPONENT_MOVED);
        for (java.awt.event.ComponentListener l : componentListeners) {
            try { l.componentMoved(e); } catch (Throwable ignored) {}
        }
    }

    public Color getForeground() {
        Color own = foreground;
        if (own != null) return own;
        Container above = parent;
        return above != null ? above.getForeground() : notified ? HOST_FOREGROUND : null;
    }
    private boolean foregroundSet;
    private boolean backgroundSet;

    public boolean isForegroundSet() { return foregroundSet; }
    public boolean isBackgroundSet() { return backgroundSet; }

    public void setForeground(Color c) {
        Color old = foreground;
        foreground = c;
        foregroundSet = c != null;
        firePropertyChange("foreground", old, c);
    }
    public Color getBackground() {
        Color own = background;
        if (own != null) return own;
        Container above = parent;
        return above != null ? above.getBackground() : notified ? HOST_BACKGROUND : null;
    }
    public void setBackground(Color c) {
        Color old = background;
        background = c;
        backgroundSet = c != null;
        firePropertyChange("background", old, c);
    }

    public Font getFont() {
        Font own = font;
        if (own != null) return own;
        Container above = parent;
        return above != null ? above.getFont() : notified ? HOST_FONT : null;
    }
    public void setFont(Font f) {
        Font old = font;
        font = f;
        firePropertyChange("font", old, f);
        if (f != old && (old == null || !old.equals(f))) invalidate();
    }

    public boolean isVisible()    { return visible; }
    public void setVisible(boolean v) { show(v); }

    /** The work of {@link #show()} and {@link #hide()}; windows add theirs by overriding it. */
    void changeVisible(boolean v) {
        if (visible == v) return;
        boolean showing = isShowing();
        visible = v;
        if (!v) KeyboardFocusManager.getCurrentKeyboardFocusManager().clearFocusIn(this);
        dispatchEvent(new java.awt.event.ComponentEvent(this, v
            ? java.awt.event.ComponentEvent.COMPONENT_SHOWN : java.awt.event.ComponentEvent.COMPONENT_HIDDEN));
        if (showing != isShowing()) fireHierarchyChanged(this, parent,
            java.awt.event.HierarchyEvent.SHOWING_CHANGED);
        // Layout managers skip invisible children, so this changes the parent's layout.
        invalidate();
    }
    public boolean isEnabled()    { return enabled; }
    public void setEnabled(boolean e) { boolean old = enabled; enabled = e; if (!e) KeyboardFocusManager.getCurrentKeyboardFocusManager().clearFocusIn(this); firePropertyChange("enabled", old, e); }
    public boolean isShowing()    { return visible && (hostShowing || parent != null && parent.isShowing()); }
    public boolean isDisplayable() { return true; }
    /** Set while this tree is mounted, so subclasses get the same addNotify/removeNotify calls as on the JDK. */
    boolean notified;
    /** Android components have no native AWT peer to create; discard layout validity. */
    public void addNotify() {
        notified = true;
        if (dropTarget != null) dropTarget.addNotify();
        invalidate();
    }
    /** Android components have no native AWT peer to dispose; discard layout validity. */
    public void removeNotify() {
        net.runelite.awt.impl.DragDropHost.Session drag = net.runelite.awt.impl.DragDropHost.current();
        try {
            if (drag != null && drag.getSourceComponent() == this) drag.cancel();
        } finally {
            if (dropTarget != null) dropTarget.removeNotify();
            notified = false;
            invalidate();
        }
    }

    public Graphics getGraphics() {
        // Host-provided rendering target; none in the headless shadow.
        return null;
    }

    public Toolkit getToolkit() { return Toolkit.getDefaultToolkit(); }

    public GraphicsConfiguration getGraphicsConfiguration() {
        return net.runelite.awt.impl.HeadlessGraphicsConfiguration.INSTANCE;
    }

    /** Process-wide FontMetrics cache keyed by Font. Creating a FontMetrics constructs an
     * android.graphics.Paint+Typeface and measures the ASCII width table; measureText then
     * crosses JNI into Minikin. With one cache miss per JLabel.getPreferredSize per frame
     * this was a ~40% hotspot.
     *
     * Deliberately the *same* cache BufferedImageGraphics2D.getFontMetrics uses. This class
     * used to keep its own parallel map, so every font in play was measured twice and held
     * two Paint + Typeface + width-table sets alive for the life of the process. */
    public FontMetrics getFontMetrics(Font f) {
        if (f == null) f = getFont();
        if (f == null) f = HOST_FONT;
        return net.runelite.awt.impl.BufferedImageFontMetrics.forFont(f);
    }

    public void repaint() { repaint(0, 0, 0, width, height); }
    public void repaint(long tm) { repaint(tm, 0, 0, width, height); }
    public void repaint(int x, int y, int width, int height) { repaint(0, x, y, width, height); }
    /**
     * A lightweight's repaint reaches its root's host through the RepaintManager, as a
     * JComponent's does: there is no heavyweight peer to post a paint event to, and the hosts
     * (the game Window walker, the sidebar panel host) read their dirty regions from there.
     */
    public void repaint(long tm, int x, int y, int width, int height) {
        javax.swing.RepaintManager.currentManager(this).hostAddDirtyRegion(this, x, y, width, height);
    }

    public void paint(Graphics g) {
        // Default: fill with background if we have one. Subclasses extend.
        if (background != null && width > 0 && height > 0) {
            Color saved = g.getColor();
            g.setColor(background);
            g.fillRect(0, 0, width, height);
            if (saved != null) g.setColor(saved);
        }
    }
    public void update(Graphics g) { paint(g); }
    /** Paints this component and its subcomponents, when showing. */
    public void paintAll(Graphics g) {
        if (isShowing()) {
            paint(g);
        }
    }
    /**
     * Layout validity.
     *
     * {@link Window#renderToBackbuffer} used to call {@code validate()} every Compose frame,
     * which ran {@code doLayout()} over the whole component tree — every LayoutManager, every
     * frame, allocating an Insets plus a Dimension per child as it went. It did that because
     * {@code invalidate()} was a no-op stub and nothing tracked validity, so a brute-force
     * pass was the only way to be sure a mutation got picked up.
     *
     * Now the tree tracks validity the way the JDK does: a mutation marks the component and
     * every ancestor invalid, and {@code validate()} short-circuits on an already-valid
     * subtree. A steady-state frame does no layout work at all.
     *
     * Starts false so the very first pass always lays out.
     */
    private boolean valid;

    public boolean isValid() { return valid; }

    /** Package-private: {@link Container#validate()} marks the subtree valid at the end of
     *  a successful pass. */
    void setValid(boolean v) { valid = v; }

    /**
     * Mark this component — and, transitively, its ancestors — as needing layout.
     *
     * Propagate measurement changes even through already-invalid ancestors: their
     * layout managers may have cached sizes since the previous change.
     */
    public void invalidate() {
        repaint();
        // Bumped even when already invalid: a second change (new text on a label that is
        // still pending layout) must still discard measurements layouts have cached.
        layoutGeneration++;
        for (Component c = this; c != null; c = c.parent) {
            c.subtreeLayoutGeneration++;
            c.valid = false;
            if (c instanceof Container) ((Container) c).invalidateLayoutManager();
        }
    }

    /** Global invalidation counter retained for existing callers. */
    private static int layoutGeneration;
    private long subtreeLayoutGeneration;

    /** Changes confined to this component and its descendants, excluding detached renderers. */
    public final long subtreeLayoutGeneration() { return subtreeLayoutGeneration; }

    public static int layoutGeneration() { return layoutGeneration; }

    /** Walk up marking ancestors invalid, stopping at the first already-invalid one — by the
     *  invariant above, everything above it is invalid too. */
    final void invalidateParent() {
        Container p = parent;
        while (p != null && p.isValid()) {
            p.setValid(false);
            p = p.getParent();
        }
    }

    /**
     * Swing's "please lay me out again". Real Swing hands this to the RepaintManager to run
     * on the EDT; here the host's per-frame {@link Container#validate()} is the pump, so all
     * this has to do is mark the tree dirty. RuneLite panels call it constantly after
     * mutating their contents — before validity tracking existed it was a no-op that happened
     * to work because every frame relaid everything.
     */
    public void revalidate() { invalidate(); }

    public void validate() { valid = true; }

    public void doLayout() { layout(); }

    /** @deprecated As of JDK 1.1, replaced by {@link #doLayout()}. */
    @Deprecated
    public void layout() {}

    public Image createImage(int w, int h) {
        // JDK Component.createImage returns an opaque image (TYPE_INT_RGB on most
        // platforms). The OSRS client allocates its main offscreen buffer this way
        // and writes raw RGB into it; if we returned TYPE_INT_ARGB the alpha bits
        // would be 0 and our SRC_OVER blits back to the canvas would skip every
        // pixel — invisible 3D scene + sprite atlases.
        return new java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_RGB);
    }

    public Image createImage(java.awt.image.ImageProducer producer) {
        return new java.awt.image.ProducerImage(producer);
    }

    // Unscaled images only: the JDK's -1/-1 request is the image's own size, which is the only
    // size a produced image has here. MediaTracker goes through these.
    public boolean prepareImage(Image image, java.awt.image.ImageObserver observer) {
        return prepareImage(image, -1, -1, observer);
    }

    public boolean prepareImage(Image image, int width, int height, java.awt.image.ImageObserver observer) {
        return Toolkit.getDefaultToolkit().prepareImage(image, width, height, observer);
    }

    public int checkImage(Image image, java.awt.image.ImageObserver observer) {
        return checkImage(image, -1, -1, observer);
    }

    public int checkImage(Image image, int width, int height, java.awt.image.ImageObserver observer) {
        return Toolkit.getDefaultToolkit().checkImage(image, width, height, observer);
    }

    public boolean imageUpdate(Image img, int infoflags, int x, int y, int w, int h) {
        if ((infoflags & (SOMEBITS | FRAMEBITS | ALLBITS)) != 0) repaint();
        return (infoflags & (ALLBITS | ABORT)) == 0;
    }

    /**
     * Checks whether this component "contains" the specified point, where {@code x} and
     * {@code y} are relative to this component's coordinate system.
     */
    public boolean contains(int x, int y) {
        return inside(x, y);
    }

    /** @deprecated As of JDK version 1.1, replaced by contains(int, int). */
    @Deprecated
    public boolean inside(int x, int y) {
        return x >= 0 && x < width && y >= 0 && y < height;
    }

    public boolean contains(Point p) {
        return contains(p.x, p.y);
    }

    /** Returns this component when it contains the point, otherwise {@code null}. */
    public Component getComponentAt(int x, int y) {
        return locate(x, y);
    }

    /** @deprecated As of JDK version 1.1, replaced by getComponentAt(int, int). */
    @Deprecated
    public Component locate(int x, int y) {
        return contains(x, y) ? this : null;
    }

    public Component getComponentAt(Point p) {
        return getComponentAt(p.x, p.y);
    }

    /**
     * Opaque means "paints every pixel of its bounds": true for a native widget once it has
     * its (here notional) peer, i.e. after addNotify, false before that and for lightweight
     * components, which JComponent refines with setOpaque.
     */
    public boolean isOpaque() {
        return notified && !isLightweight();
    }

    boolean isRecursivelyVisible() {
        return visible && (parent == null || parent.isRecursivelyVisible());
    }

    /** Component's version ignores children: only the component itself counts. */
    boolean isSameOrAncestorOf(Component comp, boolean allowChildren) {
        return comp == this;
    }

    /** The topmost ancestor: a Window on desktop, a host-mounted panel root on Android. */
    final Component getRoot() {
        Component root = this;
        while (root.parent != null) root = root.parent;
        return root;
    }

    /**
     * The JDK asks the native pointer peer whether this component's window is under the
     * mouse, then searches that window. Here the "window" is the tree the last host pointer
     * event was dispatched into ({@link MouseInfo}): another tree, or no pointer yet, means
     * the pointer is somewhere else.
     */
    final Component findUnderMouseInWindow(PointerInfo pi) {
        if (!isShowing()) {
            return null;
        }
        Component root = getRoot();
        if (!MouseInfo.isUnderPointer(root)) {
            return null;
        }
        Point p = root.pointRelativeToComponent(pi.getLocation());
        if (root instanceof Container) {
            return ((Container) root).findComponentAt(p.x, p.y, true);
        }
        return root.contains(p.x, p.y) ? root : null;
    }

    final Point pointRelativeToComponent(Point point) {
        Point compCoords = getLocationOnScreen();
        return new Point(point.x - compCoords.x, point.y - compCoords.y);
    }

    /**
     * Returns the position of the pointer in this component's coordinates when the
     * component is directly under it (not obscured by a child or sibling), else
     * {@code null}. The JDK throws HeadlessException in a headless toolkit; the Android
     * host always has a pointer, so this answers from the last host pointer event.
     */
    public Point getMousePosition() throws HeadlessException {
        PointerInfo pi = MouseInfo.getPointerInfo();
        synchronized (getTreeLock()) {
            Component inTheSameWindow = findUnderMouseInWindow(pi);
            if (!isSameOrAncestorOf(inTheSameWindow, true)) {
                return null;
            }
            return pointRelativeToComponent(pi.getLocation());
        }
    }

    private ComponentOrientation componentOrientation = ComponentOrientation.UNKNOWN;

    /**
     * Sets the language-sensitive orientation used to order elements or text within this
     * component; layout managers such as FlowLayout read it. Fires a
     * "componentOrientation" property change.
     */
    public void setComponentOrientation(ComponentOrientation o) {
        ComponentOrientation oldValue = componentOrientation;
        componentOrientation = o;
        firePropertyChange("componentOrientation", oldValue, o);
        invalidate();
    }

    public ComponentOrientation getComponentOrientation() {
        return componentOrientation;
    }

    /** Sets the orientation of this component and, for a container, of every descendant. */
    public void applyComponentOrientation(ComponentOrientation orientation) {
        if (orientation == null) {
            throw new NullPointerException();
        }
        setComponentOrientation(orientation);
    }

    /** Enumeration of the common ways the baseline of a component can change as the size changes. */
    public enum BaselineResizeBehavior {
        CONSTANT_ASCENT,
        CONSTANT_DESCENT,
        CENTER_OFFSET,
        OTHER
    }

    /**
     * Returns the baseline, measured from the top, or a value &lt; 0 if this component has
     * none; the default has none.
     *
     * @throws IllegalArgumentException if width or height is &lt; 0
     */
    public int getBaseline(int width, int height) {
        if (width < 0 || height < 0) {
            throw new IllegalArgumentException("Width and height must be >= 0");
        }
        return -1;
    }

    public BaselineResizeBehavior getBaselineResizeBehavior() {
        return BaselineResizeBehavior.OTHER;
    }

    /** Prints this component; by default it paints. */
    public void print(Graphics g) {
        paint(g);
    }

    /** Prints this component and its subcomponents, when showing. */
    public void printAll(Graphics g) {
        if (isShowing()) {
            print(g);
        }
    }

    /**
     * Returns the listeners of the given type registered on this component, an empty array
     * of that type when there are none.
     *
     * @throws ClassCastException if listenerType is not a java.util.EventListener
     */
    @SuppressWarnings("unchecked")
    public <T extends java.util.EventListener> T[] getListeners(Class<T> listenerType) {
        List<? extends java.util.EventListener> l = null;
        if (listenerType == ComponentListener.class) {
            l = componentListeners;
        } else if (listenerType == FocusListener.class) {
            l = focusListeners;
        } else if (listenerType == HierarchyListener.class) {
            l = hierarchyListeners;
        } else if (listenerType == java.awt.event.HierarchyBoundsListener.class) {
            l = hierarchyBoundsListeners;
        } else if (listenerType == KeyListener.class) {
            l = keyListeners;
        } else if (listenerType == MouseListener.class) {
            l = mouseListeners;
        } else if (listenerType == MouseMotionListener.class) {
            l = mouseMotionListeners;
        } else if (listenerType == MouseWheelListener.class) {
            l = mouseWheelListeners;
        } else if (listenerType == InputMethodListener.class) {
            l = inputMethodListeners;
        } else if (listenerType == java.beans.PropertyChangeListener.class) {
            return (T[]) getPropertyChangeListeners();
        }
        if (!java.util.EventListener.class.isAssignableFrom(listenerType)) {
            throw new ClassCastException(listenerType.getName());
        }
        T[] result = (T[]) java.lang.reflect.Array.newInstance(listenerType, 0);
        return l == null ? result : l.toArray(result);
    }

    // --- focus (after OpenJDK 8u Component; requests complete synchronously, see KeyboardFocusManager) ---

    public void requestFocus() { requestFocusHelper(false, java.awt.event.FocusEvent.Cause.UNKNOWN); }
    // JDK 9+ (9)
    public void requestFocus(java.awt.event.FocusEvent.Cause cause) { requestFocusHelper(false, cause); }
    /** Protected on the JDK; public here because host code calls it on plain Components. */
    public boolean requestFocus(boolean temporary) { return requestFocusHelper(temporary, java.awt.event.FocusEvent.Cause.UNKNOWN); }
    // JDK 9+ (9)
    protected boolean requestFocus(boolean temporary, java.awt.event.FocusEvent.Cause cause) { return requestFocusHelper(temporary, cause); }
    public boolean requestFocusInWindow() { return requestFocusHelper(false, java.awt.event.FocusEvent.Cause.UNKNOWN); }
    // JDK 9+ (9)
    public boolean requestFocusInWindow(java.awt.event.FocusEvent.Cause cause) { return requestFocusHelper(false, cause); }
    protected boolean requestFocusInWindow(boolean temporary) { return requestFocusHelper(temporary, java.awt.event.FocusEvent.Cause.UNKNOWN); }
    // There is one native window on Android, so a request may always change the focused Window:
    // requestFocus and requestFocusInWindow behave alike.
    private boolean requestFocusHelper(boolean temporary, java.awt.event.FocusEvent.Cause cause) {
        return KeyboardFocusManager.getCurrentKeyboardFocusManager().requestFocus(this, cause, temporary);
    }
    public boolean isFocusOwner() { return KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner() == this; }
    public float getAlignmentX() { return 0.5f; }
    public float getAlignmentY() { return 0.5f; }
    public boolean hasFocus() { return isFocusOwner(); }

    private static final int FOCUS_TRAVERSABLE_UNKNOWN = 0, FOCUS_TRAVERSABLE_DEFAULT = 1, FOCUS_TRAVERSABLE_SET = 2;
    private static final String[] FOCUS_TRAVERSAL_KEY_PROPERTY_NAMES = {
        "forwardFocusTraversalKeys", "backwardFocusTraversalKeys", "upCycleFocusTraversalKeys", "downCycleFocusTraversalKeys"
    };
    private boolean focusable = true, focusTraversalKeysEnabled = true;
    // UNKNOWN until isFocusTraversable runs un-overridden: a subclass overriding the deprecated
    // isFocusTraversable keeps it UNKNOWN, which DefaultFocusTraversalPolicy reads as explicit.
    private int isFocusTraversableOverridden = FOCUS_TRAVERSABLE_UNKNOWN;
    @SuppressWarnings("unchecked")
    private final java.util.Set<AWTKeyStroke>[] focusTraversalKeys = new java.util.Set[KeyboardFocusManager.TRAVERSAL_KEY_LENGTH];

    public void setFocusTraversalKeysEnabled(boolean focusTraversalKeysEnabled) {
        boolean old = this.focusTraversalKeysEnabled;
        this.focusTraversalKeysEnabled = focusTraversalKeysEnabled;
        firePropertyChange("focusTraversalKeysEnabled", old, focusTraversalKeysEnabled);
    }
    public boolean getFocusTraversalKeysEnabled() { return focusTraversalKeysEnabled; }
    public void setFocusable(boolean focusable) {
        boolean old;
        synchronized (this) {
            old = this.focusable;
            this.focusable = focusable;
        }
        isFocusTraversableOverridden = FOCUS_TRAVERSABLE_SET;
        firePropertyChange("focusable", old, focusable);
        if (old && !focusable) {
            if (isFocusOwner()) transferFocus(true);
            KeyboardFocusManager.clearMostRecentFocusOwner(this);
        }
    }
    /** @deprecated As of 1.4, replaced by {@link #isFocusable()}. */
    @Deprecated
    public boolean isFocusTraversable() {
        if (isFocusTraversableOverridden == FOCUS_TRAVERSABLE_UNKNOWN) isFocusTraversableOverridden = FOCUS_TRAVERSABLE_DEFAULT;
        return focusable;
    }
    public boolean isFocusable() { return isFocusTraversable(); }
    final boolean isFocusTraversableOverridden() { return isFocusTraversableOverridden != FOCUS_TRAVERSABLE_DEFAULT; }

    /**
     * Without peers this answers by class, as the desktop peers would: the heavyweight
     * java.awt components and their subclasses are not lightweight, everything else is.
     */
    public boolean isLightweight() {
        if (this instanceof Window || this instanceof Canvas || this instanceof Panel) return false;
        // By name: the remaining heavyweights are not all in the shadow.
        for (Class<?> type = getClass(); type != Component.class; type = type.getSuperclass()) {
            String name = type.getName();
            if (name.equals("java.awt.Button") || name.equals("java.awt.Label") || name.equals("java.awt.Checkbox")
                || name.equals("java.awt.Choice") || name.equals("java.awt.List") || name.equals("java.awt.Scrollbar")
                || name.equals("java.awt.ScrollPane") || name.equals("java.awt.TextComponent")) return false;
        }
        return true;
    }
    final boolean canBeFocusOwner() { return isEnabled() && isDisplayable() && isVisible() && isFocusable(); }

    /** Number of traversal key ids this component takes: a Component has no down-cycle keys. */
    int focusTraversalKeyLength() { return KeyboardFocusManager.TRAVERSAL_KEY_LENGTH - 1; }

    public void setFocusTraversalKeys(int id, java.util.Set<? extends AWTKeyStroke> keystrokes) {
        if (id < 0 || id >= focusTraversalKeyLength()) throw new IllegalArgumentException("invalid focus traversal key identifier");
        setFocusTraversalKeys_NoIDCheck(id, keystrokes);
    }
    public java.util.Set<AWTKeyStroke> getFocusTraversalKeys(int id) {
        if (id < 0 || id >= focusTraversalKeyLength()) throw new IllegalArgumentException("invalid focus traversal key identifier");
        return getFocusTraversalKeys_NoIDCheck(id);
    }
    public boolean areFocusTraversalKeysSet(int id) {
        if (id < 0 || id >= focusTraversalKeyLength()) throw new IllegalArgumentException("invalid focus traversal key identifier");
        return focusTraversalKeys[id] != null;
    }
    final void setFocusTraversalKeys_NoIDCheck(int id, java.util.Set<? extends AWTKeyStroke> keystrokes) {
        java.util.Set<AWTKeyStroke> oldKeys;
        synchronized (this) {
            if (keystrokes != null) {
                for (AWTKeyStroke keystroke : keystrokes) {
                    if (keystroke == null) throw new IllegalArgumentException("cannot set null focus traversal key");
                    if (keystroke.getKeyEventType() == KeyEvent.KEY_TYPED)
                        throw new IllegalArgumentException("focus traversal keys cannot map to KEY_TYPED events");
                    for (int i = 0; i < focusTraversalKeyLength(); i++) {
                        if (i == id) continue;
                        if (getFocusTraversalKeys_NoIDCheck(i).contains(keystroke))
                            throw new IllegalArgumentException("focus traversal keys must be unique for a Component");
                    }
                }
            }
            oldKeys = focusTraversalKeys[id];
            focusTraversalKeys[id] = keystrokes != null
                ? java.util.Collections.unmodifiableSet(new java.util.HashSet<AWTKeyStroke>(keystrokes)) : null;
        }
        firePropertyChange(FOCUS_TRAVERSAL_KEY_PROPERTY_NAMES[id], oldKeys, keystrokes);
    }
    final java.util.Set<AWTKeyStroke> getFocusTraversalKeys_NoIDCheck(int id) {
        java.util.Set<AWTKeyStroke> keystrokes = focusTraversalKeys[id];
        if (keystrokes != null) return keystrokes;
        Container parent = this.parent;
        return parent != null ? parent.getFocusTraversalKeys(id)
            : KeyboardFocusManager.getCurrentKeyboardFocusManager().getDefaultFocusTraversalKeys(id);
    }

    public void transferFocus() { transferFocus(false); }
    boolean transferFocus(boolean clearOnFailure) {
        Component toFocus = getNextFocusCandidate();
        boolean res = false;
        if (toFocus != null && !toFocus.isFocusOwner() && toFocus != this) {
            res = toFocus.requestFocusInWindow(java.awt.event.FocusEvent.Cause.TRAVERSAL_FORWARD);
        }
        if (clearOnFailure && !res) KeyboardFocusManager.getCurrentKeyboardFocusManager().clearGlobalFocusOwner();
        return res;
    }
    final Component getNextFocusCandidate() {
        Component[] comp = {this};
        Container rootAncestor = traversalRoot(comp);
        Component toFocus = null;
        if (rootAncestor != null) {
            FocusTraversalPolicy policy = rootAncestor.getFocusTraversalPolicy();
            toFocus = policy.getComponentAfter(rootAncestor, comp[0]);
            if (toFocus == null) toFocus = policy.getDefaultComponent(rootAncestor);
        }
        return toFocus;
    }
    public void transferFocusBackward() { transferFocusBackward(false); }
    boolean transferFocusBackward(boolean clearOnFailure) {
        Component[] comp = {this};
        Container rootAncestor = traversalRoot(comp);
        boolean res = false;
        if (rootAncestor != null) {
            FocusTraversalPolicy policy = rootAncestor.getFocusTraversalPolicy();
            Component toFocus = policy.getComponentBefore(rootAncestor, comp[0]);
            if (toFocus == null) toFocus = policy.getDefaultComponent(rootAncestor);
            if (toFocus != null) res = toFocus.requestFocusInWindow(java.awt.event.FocusEvent.Cause.TRAVERSAL_BACKWARD);
        }
        if (clearOnFailure && !res) KeyboardFocusManager.getCurrentKeyboardFocusManager().clearGlobalFocusOwner();
        return res;
    }
    /** The first showing, focusable traversal root above comp[0]; comp[0] becomes the component below it. */
    private Container traversalRoot(Component[] comp) {
        Container rootAncestor = getTraversalRoot();
        while (rootAncestor != null && !(rootAncestor.isShowing() && rootAncestor.canBeFocusOwner())) {
            comp[0] = rootAncestor;
            rootAncestor = rootAncestor.getFocusCycleRootAncestor();
        }
        return rootAncestor;
    }
    Container getTraversalRoot() { return getFocusCycleRootAncestor(); }
    /**
     * A tree the Android host mounts directly (the sidebar panels) stands in for the client
     * frame it sits in on the desktop, so its root is a focus cycle root like that Window.
     */
    final boolean isHostMountedRoot() { return parent == null && hostShowing; }
    public void transferFocusUpCycle() {
        Container rootAncestor = getFocusCycleRootAncestor();
        while (rootAncestor != null && !(rootAncestor.isShowing() && rootAncestor.isFocusable() && rootAncestor.isEnabled())) {
            rootAncestor = rootAncestor.getFocusCycleRootAncestor();
        }
        KeyboardFocusManager manager = KeyboardFocusManager.getCurrentKeyboardFocusManager();
        if (rootAncestor != null) {
            Container rootAncestorRootAncestor = rootAncestor.getFocusCycleRootAncestor();
            manager.setGlobalCurrentFocusCycleRootPriv(rootAncestorRootAncestor != null ? rootAncestorRootAncestor : rootAncestor);
            rootAncestor.requestFocus(java.awt.event.FocusEvent.Cause.TRAVERSAL_UP);
        } else {
            Window window = KeyboardFocusManager.windowOf(this);
            if (window != null) {
                Component toFocus = window.getFocusTraversalPolicy().getDefaultComponent(window);
                if (toFocus != null) {
                    manager.setGlobalCurrentFocusCycleRootPriv(window);
                    toFocus.requestFocus(java.awt.event.FocusEvent.Cause.TRAVERSAL_UP);
                }
            }
        }
    }
    public Container getFocusCycleRootAncestor() {
        Container rootAncestor = this.parent;
        while (rootAncestor != null && !rootAncestor.isFocusCycleRoot()) rootAncestor = rootAncestor.parent;
        return rootAncestor;
    }
    public boolean isFocusCycleRoot(Container container) { return getFocusCycleRootAncestor() == container; }

    public void addComponentListener(ComponentListener l)       { if (l != null) { newEventsOnly = true; componentListeners.add(l); } }
    public void removeComponentListener(ComponentListener l)    { componentListeners.remove(l); }
    public void addFocusListener(FocusListener l)               { if (l != null) { newEventsOnly = true; focusListeners.add(l); } }
    public void removeFocusListener(FocusListener l)            { focusListeners.remove(l); }
    public void addHierarchyListener(HierarchyListener l)       { if (l != null) { newEventsOnly = true; hierarchyListeners.add(l); } }
    public void removeHierarchyListener(HierarchyListener l)    { hierarchyListeners.remove(l); }
    public void addKeyListener(KeyListener l)                   { if (l != null) { newEventsOnly = true; keyListeners.add(l); } }
    public void removeKeyListener(KeyListener l)                { keyListeners.remove(l); }
    public void addMouseListener(MouseListener l)               { if (l != null) { newEventsOnly = true; mouseListeners.add(l); } }
    public void removeMouseListener(MouseListener l)            { mouseListeners.remove(l); }
    public void addMouseMotionListener(MouseMotionListener l)   { if (l != null) { newEventsOnly = true; mouseMotionListeners.add(l); } }
    public void removeMouseMotionListener(MouseMotionListener l) { mouseMotionListeners.remove(l); }
    public void addMouseWheelListener(MouseWheelListener l)     { if (l != null) { newEventsOnly = true; mouseWheelListeners.add(l); } }
    public void removeMouseWheelListener(MouseWheelListener l)  { mouseWheelListeners.remove(l); }
    public void addInputMethodListener(InputMethodListener l)   { if (l != null) { newEventsOnly = true; inputMethodListeners.add(l); } }
    public void removeInputMethodListener(InputMethodListener l) { inputMethodListeners.remove(l); }
    public InputMethodListener[] getInputMethodListeners() { return inputMethodListeners.toArray(new InputMethodListener[0]); }

    /**
     * Gets the input method request handler which supports requests from input methods
     * for this component. A component that supports on-the-spot text input must override
     * this method to return an {@code InputMethodRequests} instance. By default this
     * method returns {@code null}.
     *
     * @since 1.2
     */
    public java.awt.im.InputMethodRequests getInputMethodRequests() { return null; }

    /**
     * Gets the input context used by this component for handling the communication with
     * input methods when text is entered in this component. By default, the input context
     * used for the parent component is returned; the root of the tree (a Window, or the root
     * of a host-mounted Android panel) owns one context shared by the tree.
     *
     * @since 1.2
     */
    public java.awt.im.InputContext getInputContext() {
        Container p = parent;
        if (p != null) return p.getInputContext();
        if (!(this instanceof Window) && !hostShowing) return null;
        synchronized (getTreeLock()) {
            if (rootInputContext == null) rootInputContext = java.awt.im.InputContext.getInstance();
            return rootInputContext;
        }
    }

    /**
     * Enables or disables input method support for this component. If input method support
     * is enabled and the component also processes key events, incoming events are offered
     * to the current input method. Disabling it ends any composition in progress.
     *
     * @since 1.2
     */
    public void enableInputMethods(boolean enable) {
        if (!enable && inputMethodsEnabled) {
            java.awt.im.InputContext context = getInputContext();
            if (context != null) {
                context.endComposition();
                context.removeNotify(this);
            }
        }
        inputMethodsEnabled = enable;
    }

    /**
     * Not in the JDK: whether this component is an active input method client, which the
     * desktop input context decides from {@link #enableInputMethods} and
     * {@link #getInputMethodRequests}. The Android keyboard bridge sends its composition to
     * such a component as {@link InputMethodEvent}s and types into any other one with keys.
     */
    public boolean isInputMethodClient() {
        return inputMethodsEnabled && getInputMethodRequests() != null;
    }

    private java.awt.dnd.DropTarget dropTarget;

    /**
     * Associate a {@code DropTarget} with this component, as the JDK does: the old
     * target is detached and the new one is made reachable by the in-process drag.
     */
    public synchronized void setDropTarget(java.awt.dnd.DropTarget dt) {
        if (dt == dropTarget || (dropTarget != null && dropTarget.equals(dt))) return;
        java.awt.dnd.DropTarget old;
        if ((old = dropTarget) != null) {
            dropTarget.removeNotify();
            java.awt.dnd.DropTarget t = dropTarget;
            dropTarget = null;
            try { t.setComponent(null); } catch (IllegalArgumentException iae) { /* the JDK ignores it too */ }
        }
        if ((dropTarget = dt) != null) {
            try {
                dropTarget.setComponent(this);
                dropTarget.addNotify();
            } catch (IllegalArgumentException iae) {
                if (old != null) {
                    try { old.setComponent(this); old.addNotify(); } catch (IllegalArgumentException iae1) { /* as the JDK */ }
                }
            }
        }
    }

    public synchronized java.awt.dnd.DropTarget getDropTarget() { return dropTarget; }

    private String name = "";
    private boolean nameExplicitlySet, nameConstructed;
    /**
     * The heavyweight widgets answer a generated name ({@code button0}, {@code label3}) until one is
     * set, as on the JDK; every other component keeps this shadow's historical empty default.
     */
    public String getName() {
        if (!nameExplicitlySet && !nameConstructed) {
            synchronized (this) {
                if (!nameExplicitlySet && !nameConstructed) {
                    String constructed = constructComponentName();
                    if (constructed != null) name = constructed;
                    nameConstructed = true;
                }
            }
        }
        return name;
    }
    public void setName(String name) { String old = getName(); this.name = name; nameExplicitlySet = true; firePropertyChange("name", old, name); }
    /** The generated name of an unnamed component, or null for none; the widgets override it. */
    String constructComponentName() { return null; }

    /** The state string the JDK's subclasses extend in their own paramString. */
    protected String paramString() {
        String thisName = getName() == null ? "" : getName();
        return thisName + ',' + x + ',' + y + ',' + width + 'x' + height
            + (isValid() ? "" : ",invalid") + (visible ? "" : ",hidden") + (enabled ? "" : ",disabled");
    }

    public ComponentListener[] getComponentListeners() { return componentListeners.toArray(new ComponentListener[0]); }
    public FocusListener[] getFocusListeners() { return focusListeners.toArray(new FocusListener[0]); }
    public HierarchyListener[] getHierarchyListeners() { return hierarchyListeners.toArray(new HierarchyListener[0]); }
    public KeyListener[] getKeyListeners() { return keyListeners.toArray(new KeyListener[0]); }
    public MouseListener[] getMouseListeners() { return mouseListeners.toArray(new MouseListener[0]); }
    public MouseMotionListener[] getMouseMotionListeners() { return mouseMotionListeners.toArray(new MouseMotionListener[0]); }
    public MouseWheelListener[] getMouseWheelListeners() { return mouseWheelListeners.toArray(new MouseWheelListener[0]); }

    /** True iff this component has at least one MouseListener/MotionListener/WheelListener
     *  registered. The Compose host uses this to walk up the parent chain from a tap target
     *  to find whichever component actually subscribes — the patched RS Applet registers
     *  its MouseListener on itself, but the deepest visible component at a click point is
     *  usually the inner Canvas which has no listeners of its own. */
    public boolean hasMouseListeners() {
        return !mouseListeners.isEmpty()
            || !mouseMotionListeners.isEmpty()
            || !mouseWheelListeners.isEmpty();
    }

    /**
     * Dispatches a {@link MouseEvent} to whichever listener list matches the event id.
     * Used by the Android host (Compose pointer-input bridge) to inject synthetic mouse
     * events into the obfuscated client, which subscribes to these via the standard
     * {@link #addMouseListener} / {@link #addMouseMotionListener} APIs.
     */
    public void dispatchMouseEvent(MouseEvent e) {
        if (e == null) return;
        // Every host pointer event passes through here; it is where the pointer "is" for
        // MouseInfo and getMousePosition.
        MouseInfo.pointerAt(getRoot(), e.getXOnScreen(), e.getYOnScreen());
        // Through the JDK's per-kind hooks, so AWT widgets and plugin subclasses that override
        // processMouseEvent see host-injected input as they would on desktop.
        switch (e.getID()) {
            case MouseEvent.MOUSE_MOVED:
            case MouseEvent.MOUSE_DRAGGED:
                processMouseMotionEvent(e);
                break;
            case MouseEvent.MOUSE_WHEEL:
                if (e instanceof MouseWheelEvent) processMouseWheelEvent((MouseWheelEvent) e);
                break;
            default:
                processMouseEvent(e);
                break;
        }
    }

    /**
     * The JDK pipeline: the Toolkit's AWTEventListeners see the event first, a key event then
     * goes to the KeyboardFocusManager's dispatchers, and what is left reaches
     * {@link #processEvent} only when {@link #eventEnabled} says a listener or an
     * {@link #enableEvents} mask wants it, so subclasses overriding processMouseEvent and
     * friends see exactly what they would on the desktop.
     */
    public final void dispatchEvent(AWTEvent event) {
        if (event == null) throw new NullPointerException("event");
        AWTEvent previous = EventQueue.beginDispatch(event);
        try { dispatchEventImpl(event); } finally { EventQueue.endDispatch(previous); }
    }

    void dispatchEventImpl(AWTEvent event) {
        // Pointer position exists independently of whether a listener requests delivery.
        if (event instanceof MouseEvent) {
            MouseEvent mouse = (MouseEvent)event;
            MouseInfo.pointerAt(getRoot(), mouse.getXOnScreen(), mouse.getYOnScreen());
        }
        if (event instanceof KeyEvent) {
            // As Component.dispatchEventImpl: a KeyEvent first goes to the focus manager (dispatcher
            // chain, then redispatchEvent back here); on the way back traversal keys are handled
            // before the listeners see it. The AWTEventListeners see it on that second pass, once.
            KeyboardFocusManager manager = KeyboardFocusManager.getCurrentKeyboardFocusManager();
            if (!KeyboardFocusManager.isRedispatching(event)) {
                if (manager.dispatchEvent(event)) return;
            } else {
                Toolkit.getDefaultToolkit().notifyAWTEventListeners(event);
                manager.processKeyEvent(this, (KeyEvent) event);
                if (((KeyEvent) event).isConsumed()) return;
                deliver(event);
                return;
            }
        }
        Toolkit.getDefaultToolkit().notifyAWTEventListeners(event);
        deliver(event);
    }

    /**
     * Set once a listener or an {@link #enableEvents} mask asks for 1.1 events. Until then the
     * component gets them the 1.0 way, as an {@link Event} handed up through postEvent.
     */
    boolean newEventsOnly;

    private void deliver(AWTEvent event) {
        if (eventEnabled(event)) processEvent(event);
        if (newEventsOnly || event instanceof MouseEvent && !postsOldMouseEvents()) return;
        Event old = event.convertToOld();
        if (old == null) return;
        int key = old.key, modifiers = old.modifiers;
        postEvent(old);
        if (old.isConsumed()) event.consume();
        // A handler may have changed the key or the modifiers; copy them back.
        switch (old.id) {
            case Event.KEY_PRESS:
            case Event.KEY_RELEASE:
            case Event.KEY_ACTION:
            case Event.KEY_ACTION_RELEASE:
                if (old.key != key) ((KeyEvent) event).setKeyChar(old.getKeyEventChar());
                if (old.modifiers != modifiers) ((KeyEvent) event).setModifiers(old.modifiers);
                break;
            default:
                break;
        }
    }

    /** Lightweights get no 1.0 mouse events unless they are containers, as on the JDK. */
    boolean postsOldMouseEvents() { return false; }

    /** Event types {@link #enableEvents} turned on, independent of registered listeners. */
    long eventMask;

    protected final void enableEvents(long eventsToEnable) {
        synchronized (this) { eventMask |= eventsToEnable; newEventsOnly = true; }
    }

    protected final void disableEvents(long eventsToDisable) {
        synchronized (this) { eventMask &= ~eventsToDisable; }
    }

    /**
     * Whether processEvent should see the event, as in the JDK. Ids outside the component,
     * focus, key, mouse, input method and hierarchy ranges (an ActionEvent sent to a
     * Button, an id above {@link AWTEvent#RESERVED_ID_MAX}) are passed on: the shadow's
     * Button, TextField and friends do not override this the way the JDK's do.
     */
    boolean eventEnabled(AWTEvent event) { return eventTypeEnabled(event.getID()); }

    boolean eventTypeEnabled(int id) {
        switch (id) {
            case java.awt.event.ComponentEvent.COMPONENT_MOVED:
            case java.awt.event.ComponentEvent.COMPONENT_RESIZED:
            case java.awt.event.ComponentEvent.COMPONENT_SHOWN:
            case java.awt.event.ComponentEvent.COMPONENT_HIDDEN:
                return (eventMask & AWTEvent.COMPONENT_EVENT_MASK) != 0 || !componentListeners.isEmpty();
            case java.awt.event.FocusEvent.FOCUS_GAINED:
            case java.awt.event.FocusEvent.FOCUS_LOST:
                return (eventMask & AWTEvent.FOCUS_EVENT_MASK) != 0 || !focusListeners.isEmpty();
            case KeyEvent.KEY_PRESSED:
            case KeyEvent.KEY_RELEASED:
            case KeyEvent.KEY_TYPED:
                return (eventMask & AWTEvent.KEY_EVENT_MASK) != 0 || !keyListeners.isEmpty();
            case MouseEvent.MOUSE_PRESSED:
            case MouseEvent.MOUSE_RELEASED:
            case MouseEvent.MOUSE_ENTERED:
            case MouseEvent.MOUSE_EXITED:
            case MouseEvent.MOUSE_CLICKED:
                return (eventMask & AWTEvent.MOUSE_EVENT_MASK) != 0 || !mouseListeners.isEmpty();
            case MouseEvent.MOUSE_MOVED:
            case MouseEvent.MOUSE_DRAGGED:
                return (eventMask & AWTEvent.MOUSE_MOTION_EVENT_MASK) != 0 || !mouseMotionListeners.isEmpty();
            case MouseEvent.MOUSE_WHEEL:
                return (eventMask & AWTEvent.MOUSE_WHEEL_EVENT_MASK) != 0 || !mouseWheelListeners.isEmpty();
            case java.awt.event.InputMethodEvent.INPUT_METHOD_TEXT_CHANGED:
            case java.awt.event.InputMethodEvent.CARET_POSITION_CHANGED:
                return (eventMask & AWTEvent.INPUT_METHOD_EVENT_MASK) != 0 || !inputMethodListeners.isEmpty();
            case java.awt.event.HierarchyEvent.HIERARCHY_CHANGED:
                return (eventMask & AWTEvent.HIERARCHY_EVENT_MASK) != 0 || !hierarchyListeners.isEmpty();
            case java.awt.event.HierarchyEvent.ANCESTOR_MOVED:
            case java.awt.event.HierarchyEvent.ANCESTOR_RESIZED:
                return (eventMask & AWTEvent.HIERARCHY_BOUNDS_EVENT_MASK) != 0 || !hierarchyBoundsListeners.isEmpty();
            default:
                return true;
        }
    }

    protected void processEvent(AWTEvent event) {
        if (event instanceof java.awt.event.FocusEvent) {
            processFocusEvent((java.awt.event.FocusEvent) event);
        } else if (event instanceof MouseEvent) {
            switch (event.getID()) {
                case MouseEvent.MOUSE_PRESSED:
                case MouseEvent.MOUSE_RELEASED:
                case MouseEvent.MOUSE_CLICKED:
                case MouseEvent.MOUSE_ENTERED:
                case MouseEvent.MOUSE_EXITED:
                    processMouseEvent((MouseEvent) event);
                    break;
                case MouseEvent.MOUSE_MOVED:
                case MouseEvent.MOUSE_DRAGGED:
                    processMouseMotionEvent((MouseEvent) event);
                    break;
                case MouseEvent.MOUSE_WHEEL:
                    if (event instanceof MouseWheelEvent) processMouseWheelEvent((MouseWheelEvent) event);
                    break;
            }
        } else if (event instanceof KeyEvent) {
            processKeyEvent((KeyEvent) event);
        } else if (event instanceof java.awt.event.ComponentEvent
                && !(event instanceof java.awt.event.ContainerEvent)
                && !(event instanceof java.awt.event.WindowEvent)
                && !(event instanceof java.awt.event.InputEvent)
                && !(event instanceof java.awt.event.PaintEvent)) {
            processComponentEvent((java.awt.event.ComponentEvent) event);
        } else if (event instanceof java.awt.event.InputMethodEvent) {
            processInputMethodEvent((java.awt.event.InputMethodEvent) event);
        } else if (event instanceof java.awt.event.HierarchyEvent) {
            switch (event.getID()) {
                case java.awt.event.HierarchyEvent.HIERARCHY_CHANGED:
                    processHierarchyEvent((java.awt.event.HierarchyEvent) event);
                    break;
                case java.awt.event.HierarchyEvent.ANCESTOR_MOVED:
                case java.awt.event.HierarchyEvent.ANCESTOR_RESIZED:
                    processHierarchyBoundsEvent((java.awt.event.HierarchyEvent) event);
                    break;
            }
        }
    }

    protected void processMouseEvent(MouseEvent e) {
        switch (e.getID()) {
            case MouseEvent.MOUSE_PRESSED: for (MouseListener l : mouseListeners) l.mousePressed(e); break;
            case MouseEvent.MOUSE_RELEASED: for (MouseListener l : mouseListeners) l.mouseReleased(e); break;
            case MouseEvent.MOUSE_CLICKED: for (MouseListener l : mouseListeners) l.mouseClicked(e); break;
            case MouseEvent.MOUSE_ENTERED: for (MouseListener l : mouseListeners) l.mouseEntered(e); break;
            case MouseEvent.MOUSE_EXITED: for (MouseListener l : mouseListeners) l.mouseExited(e); break;
        }
    }

    protected void processMouseMotionEvent(MouseEvent e) {
        switch (e.getID()) {
            case MouseEvent.MOUSE_MOVED: for (MouseMotionListener l : mouseMotionListeners) l.mouseMoved(e); break;
            case MouseEvent.MOUSE_DRAGGED: for (MouseMotionListener l : mouseMotionListeners) l.mouseDragged(e); break;
        }
    }

    protected void processMouseWheelEvent(MouseWheelEvent e) {
        for (MouseWheelListener l : mouseWheelListeners) l.mouseWheelMoved(e);
    }

    protected void processHierarchyBoundsEvent(java.awt.event.HierarchyEvent e) {
        for (java.awt.event.HierarchyBoundsListener l : hierarchyBoundsListeners) {
            switch (e.getID()) {
                case java.awt.event.HierarchyEvent.ANCESTOR_MOVED: l.ancestorMoved(e); break;
                case java.awt.event.HierarchyEvent.ANCESTOR_RESIZED: l.ancestorResized(e); break;
            }
        }
    }

    private final List<java.awt.event.HierarchyBoundsListener> hierarchyBoundsListeners = new CopyOnWriteArrayList<>();
    /** Components with a HierarchyBoundsListener, so a move or resize skips the subtree walk when none exist. */
    private static final java.util.concurrent.atomic.AtomicInteger boundsListenerCount = new java.util.concurrent.atomic.AtomicInteger();

    public void addHierarchyBoundsListener(java.awt.event.HierarchyBoundsListener l) {
        if (l != null) { hierarchyBoundsListeners.add(l); boundsListenerCount.incrementAndGet(); }
    }
    public void removeHierarchyBoundsListener(java.awt.event.HierarchyBoundsListener l) {
        if (hierarchyBoundsListeners.remove(l)) boundsListenerCount.decrementAndGet();
    }
    public java.awt.event.HierarchyBoundsListener[] getHierarchyBoundsListeners() { return hierarchyBoundsListeners.toArray(new java.awt.event.HierarchyBoundsListener[0]); }

    /** ANCESTOR_MOVED/ANCESTOR_RESIZED to every descendant that wants it, after this one moved or resized. */
    private void fireAncestorBounds(int id) {
        if (!(this instanceof Container)) return;
        if (boundsListenerCount.get() == 0 && !Toolkit.enabledOnToolkit(AWTEvent.HIERARCHY_BOUNDS_EVENT_MASK)) return;
        for (Component child : ((Container) this).getComponents()) child.ancestorBoundsChanged(this, id);
    }
    private void ancestorBoundsChanged(Component changed, int id) {
        dispatchEvent(new java.awt.event.HierarchyEvent(this, id, changed, changed.getParent()));
        if (this instanceof Container) {
            for (Component child : ((Container) this).getComponents()) child.ancestorBoundsChanged(changed, id);
        }
    }

    protected void processFocusEvent(java.awt.event.FocusEvent event) {
        for (FocusListener listener : focusListeners) {
            if (event.getID() == java.awt.event.FocusEvent.FOCUS_GAINED) listener.focusGained(event);
            else if (event.getID() == java.awt.event.FocusEvent.FOCUS_LOST) listener.focusLost(event);
        }
    }
    /**
     * Processes input method events occurring on this component by dispatching them to
     * any registered {@code InputMethodListener} objects.
     *
     * @since 1.2
     */
    protected void processInputMethodEvent(InputMethodEvent event) {
        for (InputMethodListener listener : inputMethodListeners) {
            if (event.getID() == InputMethodEvent.INPUT_METHOD_TEXT_CHANGED) listener.inputMethodTextChanged(event);
            else if (event.getID() == InputMethodEvent.CARET_POSITION_CHANGED) listener.caretPositionChanged(event);
        }
    }
    protected void processHierarchyEvent(java.awt.event.HierarchyEvent event) {
        for (HierarchyListener listener : hierarchyListeners) listener.hierarchyChanged(event);
    }
    protected void processComponentEvent(java.awt.event.ComponentEvent event) {
        for (ComponentListener listener : componentListeners) switch (event.getID()) {
            case java.awt.event.ComponentEvent.COMPONENT_SHOWN: listener.componentShown(event); break;
            case java.awt.event.ComponentEvent.COMPONENT_HIDDEN: listener.componentHidden(event); break;
            case java.awt.event.ComponentEvent.COMPONENT_MOVED: listener.componentMoved(event); break;
            case java.awt.event.ComponentEvent.COMPONENT_RESIZED: listener.componentResized(event); break;
        }
    }

    /**
     * Dispatches a {@link KeyEvent} to the registered {@link KeyListener}s, through
     * {@link #processKeyEvent} so the AWT widgets and plugin subclasses that override it see
     * host-injected keys as they would on desktop.
     */
    public void dispatchKeyEvent(KeyEvent e) {
        if (e != null) processKeyEvent(e);
    }

    protected void processKeyEvent(KeyEvent e) {
        switch (e.getID()) {
            case KeyEvent.KEY_PRESSED:
                for (KeyListener l : keyListeners) l.keyPressed(e);
                break;
            case KeyEvent.KEY_RELEASED:
                for (KeyListener l : keyListeners) l.keyReleased(e);
                break;
            case KeyEvent.KEY_TYPED:
                for (KeyListener l : keyListeners) l.keyTyped(e);
                break;
        }
    }

    // --- Accessibility support ---

    /**
     * The {@code AccessibleContext} associated with this {@code Component}, created lazily by
     * the subclasses that implement {@link javax.accessibility.Accessible}.
     */
    protected javax.accessibility.AccessibleContext accessibleContext = null;

    /** Null here; each accessible subclass creates its own context on first use. */
    public javax.accessibility.AccessibleContext getAccessibleContext() {
        return accessibleContext;
    }

    /** Index among the parent's {@link javax.accessibility.Accessible} children, or -1. */
    int getAccessibleIndexInParent() {
        synchronized (getTreeLock()) {
            int index = -1;
            Container parent = this.getParent();
            if (parent != null && parent instanceof javax.accessibility.Accessible) {
                Component[] ca = parent.getComponents();
                for (int i = 0; i < ca.length; i++) {
                    if (ca[i] instanceof javax.accessibility.Accessible) index++;
                    if (this.equals(ca[i])) return index;
                }
            }
            return -1;
        }
    }

    /** The state set every AWT and Swing context starts from. */
    javax.accessibility.AccessibleStateSet getAccessibleStateSet() {
        synchronized (getTreeLock()) {
            javax.accessibility.AccessibleStateSet states = new javax.accessibility.AccessibleStateSet();
            if (this.isEnabled()) states.add(javax.accessibility.AccessibleState.ENABLED);
            if (this.isFocusTraversable()) states.add(javax.accessibility.AccessibleState.FOCUSABLE);
            if (this.isVisible()) states.add(javax.accessibility.AccessibleState.VISIBLE);
            if (this.isShowing()) states.add(javax.accessibility.AccessibleState.SHOWING);
            if (this.isFocusOwner()) states.add(javax.accessibility.AccessibleState.FOCUSED);
            if (this instanceof javax.accessibility.Accessible) {
                javax.accessibility.AccessibleContext ac = ((javax.accessibility.Accessible) this).getAccessibleContext();
                if (ac != null) {
                    javax.accessibility.Accessible ap = ac.getAccessibleParent();
                    if (ap != null) {
                        javax.accessibility.AccessibleContext pac = ap.getAccessibleContext();
                        if (pac != null) {
                            javax.accessibility.AccessibleSelection as = pac.getAccessibleSelection();
                            if (as != null) {
                                states.add(javax.accessibility.AccessibleState.SELECTABLE);
                                int i = ac.getAccessibleIndexInParent();
                                if (i >= 0 && as.isAccessibleChildSelected(i)) {
                                    states.add(javax.accessibility.AccessibleState.SELECTED);
                                }
                            }
                        }
                    }
                }
            }
            if (this instanceof javax.swing.JComponent && ((javax.swing.JComponent) this).isOpaque()) {
                states.add(javax.accessibility.AccessibleState.OPAQUE);
            }
            return states;
        }
    }

    /**
     * Accessibility support shared by every component: geometry, colours, font and focus
     * come straight from the component; visibility and focus changes are reported as
     * {@link javax.accessibility.AccessibleContext#ACCESSIBLE_STATE_PROPERTY} changes while
     * anyone listens.
     */
    protected abstract class AccessibleAWTComponent extends javax.accessibility.AccessibleContext
            implements Serializable, javax.accessibility.AccessibleComponent {

        private static final long serialVersionUID = 642321655757800191L;

        protected AccessibleAWTComponent() {
        }

        private volatile transient int propertyListenersCount = 0;

        protected ComponentListener accessibleAWTComponentHandler = null;
        protected FocusListener accessibleAWTFocusHandler = null;

        /** Fires visibility property changes for the component's show and hide. */
        protected class AccessibleAWTComponentHandler implements ComponentListener, java.io.Serializable {
            public void componentHidden(java.awt.event.ComponentEvent e) {
                if (accessibleContext != null) {
                    accessibleContext.firePropertyChange(
                        javax.accessibility.AccessibleContext.ACCESSIBLE_STATE_PROPERTY,
                        javax.accessibility.AccessibleState.VISIBLE, null);
                }
            }
            public void componentShown(java.awt.event.ComponentEvent e) {
                if (accessibleContext != null) {
                    accessibleContext.firePropertyChange(
                        javax.accessibility.AccessibleContext.ACCESSIBLE_STATE_PROPERTY,
                        null, javax.accessibility.AccessibleState.VISIBLE);
                }
            }
            public void componentMoved(java.awt.event.ComponentEvent e) {
            }
            public void componentResized(java.awt.event.ComponentEvent e) {
            }
        }

        /** Fires focus property changes for the component's focus gain and loss. */
        protected class AccessibleAWTFocusHandler implements FocusListener, java.io.Serializable {
            public void focusGained(java.awt.event.FocusEvent event) {
                if (accessibleContext != null) {
                    accessibleContext.firePropertyChange(
                        javax.accessibility.AccessibleContext.ACCESSIBLE_STATE_PROPERTY,
                        null, javax.accessibility.AccessibleState.FOCUSED);
                }
            }
            public void focusLost(java.awt.event.FocusEvent event) {
                if (accessibleContext != null) {
                    accessibleContext.firePropertyChange(
                        javax.accessibility.AccessibleContext.ACCESSIBLE_STATE_PROPERTY,
                        javax.accessibility.AccessibleState.FOCUSED, null);
                }
            }
        }

        public void addPropertyChangeListener(java.beans.PropertyChangeListener listener) {
            if (accessibleAWTComponentHandler == null) {
                accessibleAWTComponentHandler = new AccessibleAWTComponentHandler();
            }
            if (accessibleAWTFocusHandler == null) {
                accessibleAWTFocusHandler = new AccessibleAWTFocusHandler();
            }
            if (propertyListenersCount++ == 0) {
                Component.this.addComponentListener(accessibleAWTComponentHandler);
                Component.this.addFocusListener(accessibleAWTFocusHandler);
            }
            super.addPropertyChangeListener(listener);
        }

        public void removePropertyChangeListener(java.beans.PropertyChangeListener listener) {
            if (--propertyListenersCount == 0) {
                Component.this.removeComponentListener(accessibleAWTComponentHandler);
                Component.this.removeFocusListener(accessibleAWTFocusHandler);
            }
            super.removePropertyChangeListener(listener);
        }

        public String getAccessibleName() {
            return accessibleName;
        }

        public String getAccessibleDescription() {
            return accessibleDescription;
        }

        public javax.accessibility.AccessibleRole getAccessibleRole() {
            return javax.accessibility.AccessibleRole.AWT_COMPONENT;
        }

        public javax.accessibility.AccessibleStateSet getAccessibleStateSet() {
            return Component.this.getAccessibleStateSet();
        }

        public javax.accessibility.Accessible getAccessibleParent() {
            if (accessibleParent != null) {
                return accessibleParent;
            }
            Container parent = getParent();
            if (parent instanceof javax.accessibility.Accessible) {
                return (javax.accessibility.Accessible) parent;
            }
            return null;
        }

        public int getAccessibleIndexInParent() {
            return Component.this.getAccessibleIndexInParent();
        }

        public int getAccessibleChildrenCount() {
            return 0;
        }

        public javax.accessibility.Accessible getAccessibleChild(int i) {
            return null;
        }

        public java.util.Locale getLocale() {
            return Component.this.getLocale();
        }

        public javax.accessibility.AccessibleComponent getAccessibleComponent() {
            return this;
        }

        // AccessibleComponent

        public Color getBackground() {
            return Component.this.getBackground();
        }

        public void setBackground(Color c) {
            Component.this.setBackground(c);
        }

        public Color getForeground() {
            return Component.this.getForeground();
        }

        public void setForeground(Color c) {
            Component.this.setForeground(c);
        }

        public Cursor getCursor() {
            return Component.this.getCursor();
        }

        public void setCursor(Cursor cursor) {
            Component.this.setCursor(cursor);
        }

        public Font getFont() {
            return Component.this.getFont();
        }

        public void setFont(Font f) {
            Component.this.setFont(f);
        }

        public FontMetrics getFontMetrics(Font f) {
            return f == null ? null : Component.this.getFontMetrics(f);
        }

        public boolean isEnabled() {
            return Component.this.isEnabled();
        }

        public void setEnabled(boolean b) {
            boolean old = Component.this.isEnabled();
            Component.this.setEnabled(b);
            if (b != old && accessibleContext != null) {
                if (b) {
                    accessibleContext.firePropertyChange(
                        javax.accessibility.AccessibleContext.ACCESSIBLE_STATE_PROPERTY,
                        null, javax.accessibility.AccessibleState.ENABLED);
                } else {
                    accessibleContext.firePropertyChange(
                        javax.accessibility.AccessibleContext.ACCESSIBLE_STATE_PROPERTY,
                        javax.accessibility.AccessibleState.ENABLED, null);
                }
            }
        }

        public boolean isVisible() {
            return Component.this.isVisible();
        }

        public void setVisible(boolean b) {
            boolean old = Component.this.isVisible();
            Component.this.setVisible(b);
            if (b != old && accessibleContext != null) {
                if (b) {
                    accessibleContext.firePropertyChange(
                        javax.accessibility.AccessibleContext.ACCESSIBLE_STATE_PROPERTY,
                        null, javax.accessibility.AccessibleState.VISIBLE);
                } else {
                    accessibleContext.firePropertyChange(
                        javax.accessibility.AccessibleContext.ACCESSIBLE_STATE_PROPERTY,
                        javax.accessibility.AccessibleState.VISIBLE, null);
                }
            }
        }

        public boolean isShowing() {
            return Component.this.isShowing();
        }

        public boolean contains(Point p) {
            return Component.this.contains(p);
        }

        /** Null while the component is not showing, as on the JDK. */
        public Point getLocationOnScreen() {
            synchronized (Component.this.getTreeLock()) {
                return Component.this.isShowing() ? Component.this.getLocationOnScreen() : null;
            }
        }

        public Point getLocation() {
            return Component.this.getLocation();
        }

        public void setLocation(Point p) {
            Component.this.setLocation(p);
        }

        public Rectangle getBounds() {
            return Component.this.getBounds();
        }

        public void setBounds(Rectangle r) {
            Component.this.setBounds(r);
        }

        public Dimension getSize() {
            return Component.this.getSize();
        }

        public void setSize(Dimension d) {
            Component.this.setSize(d);
        }

        public javax.accessibility.Accessible getAccessibleAt(Point p) {
            return null;
        }

        @SuppressWarnings("deprecation")
        public boolean isFocusTraversable() {
            return Component.this.isFocusTraversable();
        }

        public void requestFocus() {
            Component.this.requestFocus();
        }

        public void addFocusListener(FocusListener l) {
            Component.this.addFocusListener(l);
        }

        public void removeFocusListener(FocusListener l) {
            Component.this.removeFocusListener(l);
        }
    }

    /**
     * Ease-of-use constant for <code>getAlignmentY()</code>.
     * Specifies an alignment to the top of the component.
     * @see     #getAlignmentY
     */
    public static final float TOP_ALIGNMENT = 0.0f;

    /**
     * Ease-of-use constant for <code>getAlignmentY</code> and
     * <code>getAlignmentX</code>. Specifies an alignment to
     * the center of the component
     * @see     #getAlignmentX
     * @see     #getAlignmentY
     */
    public static final float CENTER_ALIGNMENT = 0.5f;

    /**
     * Ease-of-use constant for <code>getAlignmentY</code>.
     * Specifies an alignment to the bottom of the component.
     * @see     #getAlignmentY
     */
    public static final float BOTTOM_ALIGNMENT = 1.0f;

    /**
     * Ease-of-use constant for <code>getAlignmentX</code>.
     * Specifies an alignment to the left side of the component.
     * @see     #getAlignmentX
     */
    public static final float LEFT_ALIGNMENT = 0.0f;

    /**
     * Ease-of-use constant for <code>getAlignmentX</code>.
     * Specifies an alignment to the right side of the component.
     * @see     #getAlignmentX
     */
    public static final float RIGHT_ALIGNMENT = 1.0f;

    /**
     * @deprecated As of JDK version 1.1,
     * replaced by <code>setEnabled(boolean)</code>.
     */
    @Deprecated
    public void enable(boolean b) {
        if (b) {
            enable();
        } else {
            disable();
        }
    }

    /**
     * Returns true if this component is painted to an offscreen image
     * ("buffer") that's copied to the screen later.  Component
     * subclasses that support double buffering should override this
     * method to return true if double buffering is enabled.
     *
     * @return false by default
     */
    public boolean isDoubleBuffered() {
        return false;
    }

    /**
     * @deprecated As of JDK version 1.1,
     * replaced by <code>setVisible(boolean)</code>.
     */
    @Deprecated
    public void show(boolean b) {
        if (b) {
            show();
        } else {
            hide();
        }
    }

    /**
     * Returns whether the font has been explicitly set for this Component. If
     * this method returns <code>false</code>, this Component is inheriting its
     * font from an ancestor.
     *
     * @return <code>true</code> if the font has been explicitly set for this
     *         Component; <code>false</code> otherwise.
     * @since 1.4
     */
    public boolean isFontSet() {
        return (font != null);
    }

    /**
     * @deprecated As of JDK version 1.1,
     * replaced by <code>getSize()</code>.
     */
    @Deprecated
    public Dimension size() {
        return new Dimension(width, height);
    }

    /**
     * @deprecated As of JDK version 1.1,
     * replaced by <code>getBounds()</code>.
     */
    @Deprecated
    public Rectangle bounds() {
        return new Rectangle(x, y, width, height);
    }

    /**
     * Stores the bounds of this component into "return value" <b>rv</b> and
     * return <b>rv</b>.  If rv is <code>null</code> a new
     * <code>Rectangle</code> is allocated.
     * This version of <code>getBounds</code> is useful if the caller
     * wants to avoid allocating a new <code>Rectangle</code> object
     * on the heap.
     *
     * @param rv the return value, modified to the components bounds
     * @return rv
     */
    public Rectangle getBounds(Rectangle rv) {
        if (rv == null) {
            return new Rectangle(getX(), getY(), getWidth(), getHeight());
        }
        else {
            rv.setBounds(getX(), getY(), getWidth(), getHeight());
            return rv;
        }
    }

    /**
     * Stores the x,y origin of this component into "return value" <b>rv</b>
     * and return <b>rv</b>.   If rv is <code>null</code> a new
     * <code>Point</code> is allocated.
     * This version of <code>getLocation</code> is useful if the
     * caller wants to avoid allocating a new <code>Point</code>
     * object on the heap.
     *
     * @param rv the return value, modified to the components location
     * @return rv
     */
    public Point getLocation(Point rv) {
        if (rv == null) {
            return new Point(getX(), getY());
        }
        else {
            rv.setLocation(getX(), getY());
            return rv;
        }
    }

    /**
     * @deprecated As of JDK version 1.1,
     * replaced by <code>dispatchEvent(AWTEvent e)</code>.
     */
    @Deprecated
    public void deliverEvent(Event e) {
        postEvent(e);
    }

    /**
     * @deprecated As of JDK version 1.1,
     * replaced by dispatchEvent(AWTEvent).
     */
    @Deprecated
    public boolean postEvent(Event e) {
        if (handleEvent(e)) {
            e.consume();
            return true;
        }

        Component parent = this.parent;
        int eventx = e.x;
        int eventy = e.y;
        if (parent != null) {
            e.translate(x, y);
            if (parent.postEvent(e)) {
                e.consume();
                return true;
            }
            // restore coords
            e.x = eventx;
            e.y = eventy;
        }
        return false;
    }

    /**
     * Potentially coalesce an event being posted with an existing
     * event.  This method is called by <code>EventQueue.postEvent</code>
     * if an event with the same ID as the event to be posted is found in
     * the queue (both events must have this component as their source).
     * This method either returns a coalesced event which replaces
     * the existing event (and the new event is then discarded), or
     * <code>null</code> to indicate that no combining should be done
     * (add the second event to the end of the queue).  Either event
     * parameter may be modified and returned, as the other one is discarded
     * unless <code>null</code> is returned.
     * <p>
     * This implementation of <code>coalesceEvents</code> coalesces
     * two event types: mouse move (and drag) events,
     * and paint (and update) events.
     * For mouse move events the last event is always returned, causing
     * intermediate moves to be discarded.  For paint events, the new
     * event is coalesced into a complex <code>RepaintArea</code> in the peer.
     * The new <code>AWTEvent</code> is always returned.
     *
     * @param  existingEvent  the event already on the <code>EventQueue</code>
     * @param  newEvent       the event being posted to the
     *          <code>EventQueue</code>
     * @return a coalesced event, or <code>null</code> indicating that no
     *          coalescing was done
     */
    protected AWTEvent coalesceEvents(AWTEvent existingEvent,
                                      AWTEvent newEvent) {
        return null;
    }

    /**
     * @deprecated As of JDK version 1.1
     * replaced by processEvent(AWTEvent).
     */
    @Deprecated
    public boolean handleEvent(Event evt) {
        switch (evt.id) {
          case Event.MOUSE_ENTER:
              return mouseEnter(evt, evt.x, evt.y);

          case Event.MOUSE_EXIT:
              return mouseExit(evt, evt.x, evt.y);

          case Event.MOUSE_MOVE:
              return mouseMove(evt, evt.x, evt.y);

          case Event.MOUSE_DOWN:
              return mouseDown(evt, evt.x, evt.y);

          case Event.MOUSE_DRAG:
              return mouseDrag(evt, evt.x, evt.y);

          case Event.MOUSE_UP:
              return mouseUp(evt, evt.x, evt.y);

          case Event.KEY_PRESS:
          case Event.KEY_ACTION:
              return keyDown(evt, evt.key);

          case Event.KEY_RELEASE:
          case Event.KEY_ACTION_RELEASE:
              return keyUp(evt, evt.key);

          case Event.ACTION_EVENT:
              return action(evt, evt.arg);
          case Event.GOT_FOCUS:
              return gotFocus(evt, evt.arg);
          case Event.LOST_FOCUS:
              return lostFocus(evt, evt.arg);
        }
        return false;
    }

    /**
     * @deprecated As of JDK version 1.1,
     * replaced by processMouseEvent(MouseEvent).
     */
    @Deprecated
    public boolean mouseDown(Event evt, int x, int y) {
        return false;
    }

    /**
     * @deprecated As of JDK version 1.1,
     * replaced by processMouseMotionEvent(MouseEvent).
     */
    @Deprecated
    public boolean mouseDrag(Event evt, int x, int y) {
        return false;
    }

    /**
     * @deprecated As of JDK version 1.1,
     * replaced by processMouseEvent(MouseEvent).
     */
    @Deprecated
    public boolean mouseUp(Event evt, int x, int y) {
        return false;
    }

    /**
     * @deprecated As of JDK version 1.1,
     * replaced by processMouseMotionEvent(MouseEvent).
     */
    @Deprecated
    public boolean mouseMove(Event evt, int x, int y) {
        return false;
    }

    /**
     * @deprecated As of JDK version 1.1,
     * replaced by processMouseEvent(MouseEvent).
     */
    @Deprecated
    public boolean mouseEnter(Event evt, int x, int y) {
        return false;
    }

    /**
     * @deprecated As of JDK version 1.1,
     * replaced by processMouseEvent(MouseEvent).
     */
    @Deprecated
    public boolean mouseExit(Event evt, int x, int y) {
        return false;
    }

    /**
     * @deprecated As of JDK version 1.1,
     * replaced by processKeyEvent(KeyEvent).
     */
    @Deprecated
    public boolean keyDown(Event evt, int key) {
        return false;
    }

    /**
     * @deprecated As of JDK version 1.1,
     * replaced by processKeyEvent(KeyEvent).
     */
    @Deprecated
    public boolean keyUp(Event evt, int key) {
        return false;
    }

    /**
     * @deprecated As of JDK version 1.1,
     * should register this component as ActionListener on component
     * which fires action events.
     */
    @Deprecated
    public boolean action(Event evt, Object what) {
        return false;
    }

    /**
     * @deprecated As of JDK version 1.1,
     * replaced by processFocusEvent(FocusEvent).
     */
    @Deprecated
    public boolean gotFocus(Event evt, Object what) {
        return false;
    }

    /**
     * @deprecated As of JDK version 1.1,
     * replaced by processFocusEvent(FocusEvent).
     */
    @Deprecated
    public boolean lostFocus(Event evt, Object what) {
        return false;
    }

    /**
     * @deprecated As of JDK version 1.1,
     * replaced by transferFocus().
     */
    @Deprecated
    public void nextFocus() {
        transferFocus(false);
    }

    /**
     * Returns a string representation of this component and its values.
     * @return    a string representation of this component
     * @since     JDK1.0
     */
    public String toString() {
        return getClass().getName() + '[' + paramString() + ']';
    }

    /**
     * Prints a listing of this component to the standard system output
     * stream <code>System.out</code>.
     * @see       java.lang.System#out
     * @since     JDK1.0
     */
    public void list() {
        list(System.out, 0);
    }

    /**
     * Prints a listing of this component to the specified output
     * stream.
     * @param    out   a print stream
     * @throws   NullPointerException if {@code out} is {@code null}
     * @since    JDK1.0
     */
    public void list(PrintStream out) {
        list(out, 0);
    }

    /**
     * Prints out a list, starting at the specified indentation, to the
     * specified print stream.
     * @param     out      a print stream
     * @param     indent   number of spaces to indent
     * @see       java.io.PrintStream#println(java.lang.Object)
     * @throws    NullPointerException if {@code out} is {@code null}
     * @since     JDK1.0
     */
    public void list(PrintStream out, int indent) {
        for (int i = 0 ; i < indent ; i++) {
            out.print(" ");
        }
        out.println(this);
    }

    /**
     * Prints a listing to the specified print writer.
     * @param  out  the print writer to print to
     * @throws NullPointerException if {@code out} is {@code null}
     * @since JDK1.1
     */
    public void list(PrintWriter out) {
        list(out, 0);
    }

    /**
     * Prints out a list, starting at the specified indentation, to
     * the specified print writer.
     * @param out the print writer to print to
     * @param indent the number of spaces to indent
     * @throws NullPointerException if {@code out} is {@code null}
     * @see       java.io.PrintStream#println(java.lang.Object)
     * @since JDK1.1
     */
    public void list(PrintWriter out, int indent) {
        for (int i = 0 ; i < indent ; i++) {
            out.print(" ");
        }
        out.println(this);
    }

    /** @deprecated As of JDK version 1.1, replaced by <code>setEnabled(boolean)</code>. */
    @Deprecated
    public void enable() { setEnabled(true); }

    /** @deprecated As of JDK version 1.1, replaced by <code>setEnabled(boolean)</code>. */
    @Deprecated
    public void disable() { setEnabled(false); }

    /** @deprecated As of JDK version 1.1, replaced by <code>setVisible(boolean)</code>. */
    @Deprecated
    public void show() { changeVisible(true); }

    /** @deprecated As of JDK version 1.1, replaced by <code>setVisible(boolean)</code>. */
    @Deprecated
    public void hide() { changeVisible(false); }

    /** @deprecated As of JDK version 1.1, replaced by <code>getLocation()</code>. */
    @Deprecated
    public Point location() { return getLocation(); }

    /** @deprecated As of JDK version 1.1, replaced by <code>getPreferredSize()</code>. */
    @Deprecated
    public Dimension preferredSize() { return getPreferredSize(); }

    /** @deprecated As of JDK version 1.1, replaced by <code>getMinimumSize()</code>. */
    @Deprecated
    public Dimension minimumSize() { return getMinimumSize(); }

    /** The color model a native window of this component would use: the toolkit's. */
    public java.awt.image.ColorModel getColorModel() { return getToolkit().getColorModel(); }

    public java.awt.image.VolatileImage createVolatileImage(int width, int height) {
        return new net.runelite.awt.impl.BufferedBackedVolatileImage(width, height, Transparency.OPAQUE);
    }

    public java.awt.image.VolatileImage createVolatileImage(int width, int height, ImageCapabilities caps) throws AWTException {
        // REMIND : check caps
        return createVolatileImage(width, height);
    }

    /**
     * JDK 9+ (9): jdk17u java.desktop/share/classes/java/awt/Component.java. The shape cut out of
     * the heavyweight components below this one. Every component here is composited in paint order,
     * so nothing is ever below it that could cover it: accepted, with nothing to apply it to.
     */
    public void setMixingCutoutShape(Shape shape) {}

    /** The strategy made by {@link Window#createBufferStrategy}, if any. */
    transient java.awt.image.BufferStrategy bufferStrategy;

    /**
     * Page flipping hands the screen's own buffers to the application. Android's compositor owns
     * those, so, as on a desktop whose screen cannot flip, creating this strategy always fails and
     * callers fall back to {@link BltBufferStrategy}.
     */
    protected class FlipBufferStrategy extends java.awt.image.BufferStrategy {
        /** The number of buffers */
        protected int numBuffers; // = 0
        /** The buffering capabilities */
        protected BufferCapabilities caps; // = null
        /** The drawing buffer */
        protected Image drawBuffer; // = null
        /** The drawing buffer as a volatile image */
        protected java.awt.image.VolatileImage drawVBuffer; // = null
        /** Whether or not the drawing buffer has been recently restored from a lost state. */
        protected boolean validatedContents; // = false

        protected FlipBufferStrategy(int numBuffers, BufferCapabilities caps) throws AWTException {
            if (!(Component.this instanceof Window) && !(Component.this instanceof Canvas)) {
                throw new ClassCastException("Component must be a Canvas or Window");
            }
            this.numBuffers = numBuffers;
            this.caps = caps;
            createBuffers(numBuffers, caps);
        }

        protected void createBuffers(int numBuffers, BufferCapabilities caps) throws AWTException {
            if (numBuffers < 2) throw new IllegalArgumentException("Number of buffers cannot be less than two");
            if (!caps.isPageFlipping()) throw new IllegalArgumentException("Page flipping capabilities must be specified");
            throw new AWTException("Page flipping is not supported");
        }

        protected Image getBackBuffer() {
            if (drawBuffer == null) throw new IllegalStateException("No back buffer: page flipping is not supported");
            return drawBuffer;
        }

        protected void flip(BufferCapabilities.FlipContents flipAction) {
            throw new IllegalStateException("Page flipping is not supported");
        }

        protected void destroyBuffers() {
            drawBuffer = null;
            drawVBuffer = null;
        }

        public BufferCapabilities getCapabilities() { return caps; }

        public Graphics getDrawGraphics() {
            revalidate();
            return getBackBuffer().getGraphics();
        }

        protected void revalidate() { validatedContents = false; }
        public boolean contentsLost() { return drawVBuffer != null && drawVBuffer.contentsLost(); }
        public boolean contentsRestored() { return validatedContents; }
        public void show() { flip(caps.getFlipContents()); }

        public void dispose() {
            destroyBuffers();
            if (Component.this.bufferStrategy == this) Component.this.bufferStrategy = null;
        }
    }

    /** Blits offscreen surfaces to this component, as the JDK's class of the same name. */
    protected class BltBufferStrategy extends java.awt.image.BufferStrategy {
        /** The buffering capabilities */
        protected BufferCapabilities caps; // = null
        /** The back buffers */
        protected java.awt.image.VolatileImage[] backBuffers; // = null
        /** Whether or not the drawing buffer has been recently restored from a lost state. */
        protected boolean validatedContents; // = false
        /** Size of the back buffers */
        protected int width;
        protected int height;
        /** Insets for the hosting Component. */
        private Insets insets = new Insets(0, 0, 0, 0);
        /** The last shown frame, for a component the host paints instead of handing out its Graphics. */
        private Image front;

        protected BltBufferStrategy(int numBuffers, BufferCapabilities caps) {
            this.caps = caps;
            createBackBuffers(numBuffers - 1);
        }

        public void dispose() {
            if (backBuffers != null) {
                for (int i = backBuffers.length - 1; i >= 0; i--) {
                    if (backBuffers[i] != null) {
                        backBuffers[i].flush();
                        backBuffers[i] = null;
                    }
                }
                backBuffers = null;
            }
            front = null;
            if (Component.this.bufferStrategy == this) Component.this.bufferStrategy = null;
        }

        private Insets currentInsets() {
            return Component.this instanceof Container ? ((Container) Component.this).getInsets() : new Insets(0, 0, 0, 0);
        }

        protected void createBackBuffers(int numBuffers) {
            if (numBuffers == 0) {
                backBuffers = null;
                return;
            }
            width = getWidth();
            height = getHeight();
            insets = currentInsets();
            int w = Math.max(1, width - insets.left - insets.right), h = Math.max(1, height - insets.top - insets.bottom);
            if (backBuffers == null) backBuffers = new java.awt.image.VolatileImage[numBuffers];
            for (int i = 0; i < numBuffers; i++) {
                if (backBuffers[i] != null) backBuffers[i].flush();
                backBuffers[i] = createVolatileImage(w, h);
            }
        }

        public BufferCapabilities getCapabilities() { return caps; }

        public Graphics getDrawGraphics() {
            revalidate();
            if (backBuffers == null) return getGraphics();
            Graphics g = backBuffers[backBuffers.length - 1].getGraphics();
            g.translate(-insets.left, -insets.top);
            return g;
        }

        public void show() {
            if (backBuffers == null) return;
            // Towards the front, as the JDK: the last buffer was drawn, buffer 0 reaches the screen.
            for (int i = backBuffers.length - 1; i > 0; i--) copy(backBuffers[i], backBuffers[i - 1].getGraphics(), 0, 0);
            Graphics g = getGraphics();
            if (g != null) {
                copy(backBuffers[0], g, insets.left, insets.top);
                return;
            }
            Image frame = createImage(backBuffers[0].getWidth(), backBuffers[0].getHeight());
            copy(backBuffers[0], frame.getGraphics(), 0, 0);
            front = frame;
            repaint();
        }

        private void copy(Image from, Graphics to, int x, int y) {
            try { to.drawImage(from, x, y, null); } finally { to.dispose(); }
        }

        void paintFront(Graphics g) {
            Image frame = front;
            if (frame != null) g.drawImage(frame, insets.left, insets.top, null);
        }

        protected void revalidate() {
            validatedContents = false;
            if (backBuffers == null) return;
            if (getWidth() != width || getHeight() != height || !currentInsets().equals(insets)) {
                createBackBuffers(backBuffers.length);
                validatedContents = true;
            }
            int state = backBuffers[backBuffers.length - 1].validate(getGraphicsConfiguration());
            if (state == java.awt.image.VolatileImage.IMAGE_INCOMPATIBLE) createBackBuffers(backBuffers.length);
            if (state != java.awt.image.VolatileImage.IMAGE_OK) validatedContents = true;
        }

        public boolean contentsLost() { return backBuffers != null && backBuffers[backBuffers.length - 1].contentsLost(); }
        public boolean contentsRestored() { return validatedContents; }
    }

    private static final java.util.Map<Class<?>, Boolean> COALESCING = new java.util.WeakHashMap<>();

    /** Whether the class overrides {@link #coalesceEvents}; only then is it worth asking. */
    static boolean coalescingEnabled(Class<?> type) {
        synchronized (COALESCING) {
            Boolean known = COALESCING.get(type);
            if (known != null) return known;
            boolean overrides = false;
            for (Class<?> c = type; c != null && c != Component.class && !overrides; c = c.getSuperclass()) {
                try {
                    c.getDeclaredMethod("coalesceEvents", AWTEvent.class, AWTEvent.class);
                    overrides = true;
                } catch (NoSuchMethodException inherited) {
                    // look further up
                }
            }
            COALESCING.put(type, overrides);
            return overrides;
        }
    }
}
