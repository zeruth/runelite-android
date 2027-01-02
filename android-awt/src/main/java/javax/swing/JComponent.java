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

import javax.accessibility.AccessibleComponent;
import javax.accessibility.AccessibleState;
import javax.accessibility.Accessible;
import javax.accessibility.AccessibleContext;
import javax.accessibility.AccessibleRole;
import javax.accessibility.AccessibleKeyBinding;
import javax.accessibility.AccessibleStateSet;
import javax.accessibility.AccessibleExtendedComponent;
import javax.swing.border.TitledBorder;
import javax.swing.border.CompoundBorder;
import java.awt.event.FocusEvent;
import java.awt.event.ContainerListener;
import java.awt.event.FocusListener;
import java.awt.event.KeyEvent;
import java.awt.event.ContainerEvent;
import java.awt.Point;
import java.awt.Component;
import java.awt.Rectangle;
import java.awt.Window;
import java.applet.Applet;

import java.awt.Container;
import java.awt.Dimension;
import java.awt.event.ActionListener;
import java.beans.PropertyChangeListener;
import javax.swing.border.Border;
import javax.swing.event.AncestorListener;

public abstract class JComponent extends Container implements TransferHandler.HasGetTransferHandler {
    /** Set when DebugGraphics loads, so painting only asks for debug options once one is in use. */
    static boolean DEBUG_GRAPHICS_LOADED;
    /** The JDK's packed flags; the shadow keeps only the serialization counter in them. */
    private int flags;
    private static final long serialVersionUID = 8202245103466131933L;

    public static final int WHEN_FOCUSED = 0;
    public static final int WHEN_ANCESTOR_OF_FOCUSED_COMPONENT = 1;
    public static final int WHEN_IN_FOCUSED_WINDOW = 2;
    public static final int UNDEFINED_CONDITION = -1;

    public static final String TOOL_TIP_TEXT_KEY = "ToolTipText";

    protected javax.swing.plaf.ComponentUI ui;
    /** A list of event listeners for this component. */
    protected javax.swing.event.EventListenerList listenerList = new javax.swing.event.EventListenerList();

    /**
     * A JComponent is not {@link javax.accessibility.Accessible} itself (the JDK leaves that to
     * each widget), but RuneLite panels subclass it directly and the Android host asks every
     * component it rasterizes, so a plain subclass answers a generic Swing context here.
     */
    public javax.accessibility.AccessibleContext getAccessibleContext() {
        if (accessibleContext == null) {
            accessibleContext = new AccessibleJComponent() {
                private static final long serialVersionUID = 1L;
            };
        }
        return accessibleContext;
    }

    /**
     * Inner class of JComponent used to provide default support for
     * accessibility.  This class is not meant to be used directly by
     * application developers, but is instead meant only to be
     * subclassed by component developers.
     * <p>
     * <strong>Warning:</strong>
     * Serialized objects of this class will not be compatible with
     * future Swing releases. The current serialization support is
     * appropriate for short term storage or RMI between applications running
     * the same version of Swing.  As of 1.4, support for long term storage
     * of all JavaBeans&trade;
     * has been added to the <code>java.beans</code> package.
     * Please see {@link java.beans.XMLEncoder}.
     */
    public abstract class AccessibleJComponent extends AccessibleAWTContainer
       implements AccessibleExtendedComponent
    {
        /**
         * Though the class is abstract, this should be called by
         * all sub-classes.
         */
        protected AccessibleJComponent() {
            super();
        }

        /**
         * Number of PropertyChangeListener objects registered. It's used
         * to add/remove ContainerListener and FocusListener to track
         * target JComponent's state
         */
        private volatile transient int propertyListenersCount = 0;

        /**
         * This field duplicates the function of the accessibleAWTFocusHandler field
         * in java.awt.Component.AccessibleAWTComponent, so it has been deprecated.
         */
        @Deprecated
        protected FocusListener accessibleFocusHandler = null;

        /**
         * Fire PropertyChange listener, if one is registered,
         * when children added/removed.
         */
        protected class AccessibleContainerHandler
            implements ContainerListener {
            public void componentAdded(ContainerEvent e) {
                Component c = e.getChild();
                if (c != null && c instanceof Accessible) {
                    AccessibleJComponent.this.firePropertyChange(
                        AccessibleContext.ACCESSIBLE_CHILD_PROPERTY,
                        null, c.getAccessibleContext());
                }
            }
            public void componentRemoved(ContainerEvent e) {
                Component c = e.getChild();
                if (c != null && c instanceof Accessible) {
                    AccessibleJComponent.this.firePropertyChange(
                        AccessibleContext.ACCESSIBLE_CHILD_PROPERTY,
                        c.getAccessibleContext(), null);
                }
            }
        }

        /**
         * Fire PropertyChange listener, if one is registered,
         * when focus events happen
         * @since 1.3
         */
        protected class AccessibleFocusHandler implements FocusListener {
           public void focusGained(FocusEvent event) {
               if (accessibleContext != null) {
                    accessibleContext.firePropertyChange(
                        AccessibleContext.ACCESSIBLE_STATE_PROPERTY,
                        null, AccessibleState.FOCUSED);
                }
            }
            public void focusLost(FocusEvent event) {
                if (accessibleContext != null) {
                    accessibleContext.firePropertyChange(
                        AccessibleContext.ACCESSIBLE_STATE_PROPERTY,
                        AccessibleState.FOCUSED, null);
                }
            }
        } // inner class AccessibleFocusHandler


        /**
         * Adds a PropertyChangeListener to the listener list.
         *
         * @param listener  the PropertyChangeListener to be added
         */
        public void addPropertyChangeListener(PropertyChangeListener listener) {
            super.addPropertyChangeListener(listener);
        }

        /**
         * Removes a PropertyChangeListener from the listener list.
         * This removes a PropertyChangeListener that was registered
         * for all properties.
         *
         * @param listener  the PropertyChangeListener to be removed
         */
        public void removePropertyChangeListener(PropertyChangeListener listener) {
            super.removePropertyChangeListener(listener);
        }



        /**
         * Recursively search through the border hierarchy (if it exists)
         * for a TitledBorder with a non-null title.  This does a depth
         * first search on first the inside borders then the outside borders.
         * The assumption is that titles make really pretty inside borders
         * but not very pretty outside borders in compound border situations.
         * It's rather arbitrary, but hopefully decent UI programmers will
         * not create multiple titled borders for the same component.
         */
        protected String getBorderTitle(Border b) {
            String s;
            if (b instanceof TitledBorder) {
                return ((TitledBorder) b).getTitle();
            } else if (b instanceof CompoundBorder) {
                s = getBorderTitle(((CompoundBorder) b).getInsideBorder());
                if (s == null) {
                    s = getBorderTitle(((CompoundBorder) b).getOutsideBorder());
                }
                return s;
            } else {
                return null;
            }
        }

        // AccessibleContext methods
        //
        /**
         * Gets the accessible name of this object.  This should almost never
         * return java.awt.Component.getName(), as that generally isn't
         * a localized name, and doesn't have meaning for the user.  If the
         * object is fundamentally a text object (such as a menu item), the
         * accessible name should be the text of the object (for example,
         * "save").
         * If the object has a tooltip, the tooltip text may also be an
         * appropriate String to return.
         *
         * @return the localized name of the object -- can be null if this
         *         object does not have a name
         * @see AccessibleContext#setAccessibleName
         */
        public String getAccessibleName() {
            String name = accessibleName;

            // fallback to the client name property
            //
            if (name == null) {
                name = (String)getClientProperty(AccessibleContext.ACCESSIBLE_NAME_PROPERTY);
            }

            // fallback to the titled border if it exists
            //
            if (name == null) {
                name = getBorderTitle(getBorder());
            }

            // fallback to the label labeling us if it exists
            //
            if (name == null) {
                Object o = getClientProperty(JLabel.LABELED_BY_PROPERTY);
                if (o instanceof Accessible) {
                    AccessibleContext ac = ((Accessible) o).getAccessibleContext();
                    if (ac != null) {
                        name = ac.getAccessibleName();
                    }
                }
            }
            return name;
        }

        /**
         * Gets the accessible description of this object.  This should be
         * a concise, localized description of what this object is - what
         * is its meaning to the user.  If the object has a tooltip, the
         * tooltip text may be an appropriate string to return, assuming
         * it contains a concise description of the object (instead of just
         * the name of the object - for example a "Save" icon on a toolbar that
         * had "save" as the tooltip text shouldn't return the tooltip
         * text as the description, but something like "Saves the current
         * text document" instead).
         *
         * @return the localized description of the object -- can be null if
         * this object does not have a description
         * @see AccessibleContext#setAccessibleDescription
         */
        public String getAccessibleDescription() {
            String description = accessibleDescription;

            // fallback to the client description property
            //
            if (description == null) {
                description = (String)getClientProperty(AccessibleContext.ACCESSIBLE_DESCRIPTION_PROPERTY);
            }

            // fallback to the tool tip text if it exists
            //
            if (description == null) {
                try {
                    description = getToolTipText();
                } catch (Exception e) {
                    // Just in case the subclass overrode the
                    // getToolTipText method and actually
                    // requires a MouseEvent.
                    // [[[FIXME:  WDW - we probably should require this
                    // method to take a MouseEvent and just pass it on
                    // to getToolTipText.  The swing-feedback traffic
                    // leads me to believe getToolTipText might change,
                    // though, so I was hesitant to make this change at
                    // this time.]]]
                }
            }

            // fallback to the label labeling us if it exists
            //
            if (description == null) {
                Object o = getClientProperty(JLabel.LABELED_BY_PROPERTY);
                if (o instanceof Accessible) {
                    AccessibleContext ac = ((Accessible) o).getAccessibleContext();
                    if (ac != null) {
                        description = ac.getAccessibleDescription();
                    }
                }
            }

            return description;
        }

        /**
         * Gets the role of this object.
         *
         * @return an instance of AccessibleRole describing the role of the
         * object
         * @see AccessibleRole
         */
        public AccessibleRole getAccessibleRole() {
            return AccessibleRole.SWING_COMPONENT;
        }

        /**
         * Gets the state of this object.
         *
         * @return an instance of AccessibleStateSet containing the current
         * state set of the object
         * @see AccessibleState
         */
        public AccessibleStateSet getAccessibleStateSet() {
            AccessibleStateSet states = super.getAccessibleStateSet();
            if (JComponent.this.isOpaque()) {
                states.add(AccessibleState.OPAQUE);
            }
            return states;
        }

        /**
         * Returns the number of accessible children in the object.  If all
         * of the children of this object implement Accessible, than this
         * method should return the number of children of this object.
         *
         * @return the number of accessible children in the object.
         */
        public int getAccessibleChildrenCount() {
            return super.getAccessibleChildrenCount();
        }

        /**
         * Returns the nth Accessible child of the object.
         *
         * @param i zero-based index of child
         * @return the nth Accessible child of the object
         */
        public Accessible getAccessibleChild(int i) {
            return super.getAccessibleChild(i);
        }

        // ----- AccessibleExtendedComponent

        /**
         * Returns the AccessibleExtendedComponent
         *
         * @return the AccessibleExtendedComponent
         */
        AccessibleExtendedComponent getAccessibleExtendedComponent() {
            return this;
        }

        /**
         * Returns the tool tip text
         *
         * @return the tool tip text, if supported, of the object;
         * otherwise, null
         * @since 1.4
         */
        public String getToolTipText() {
            return JComponent.this.getToolTipText();
        }

        /**
         * Returns the titled border text
         *
         * @return the titled border text, if supported, of the object;
         * otherwise, null
         * @since 1.4
         */
        public String getTitledBorderText() {
            Border border = JComponent.this.getBorder();
            if (border instanceof TitledBorder) {
                return ((TitledBorder)border).getTitle();
            } else {
                return null;
            }
        }

        /**
         * Returns key bindings associated with this object
         *
         * @return the key bindings, if supported, of the object;
         * otherwise, null
         * @see AccessibleKeyBinding
         * @since 1.4
         */
        public AccessibleKeyBinding getAccessibleKeyBinding() {
            // Try to get the linked label's mnemonic if it exists
            Object o = getClientProperty(JLabel.LABELED_BY_PROPERTY);
            if (o instanceof Accessible){
                AccessibleContext ac = ((Accessible) o).getAccessibleContext();
                if (ac != null){
                    AccessibleComponent comp = ac.getAccessibleComponent();
                    if (! (comp instanceof AccessibleExtendedComponent))
                        return null;
                    return ((AccessibleExtendedComponent)comp).getAccessibleKeyBinding();
                }
            }
            return null;
        }
    }

    private Border border;
    private boolean doubleBuffered = true;
    private boolean opaque;
    private float alignmentX = 0.5f;
    private float alignmentY = 0.5f;
    private boolean alignmentXSet, alignmentYSet;

    // The JDK keeps it per AppContext; Android has one application context.
    private static volatile java.util.Locale defaultLocale;

    /**
     * Returns the default locale used to initialize each JComponent's locale
     * property upon creation; {@code Locale.getDefault()} until one is set.
     *
     * @since 1.4
     */
    public static java.util.Locale getDefaultLocale() {
        java.util.Locale l = defaultLocale;
        if (l == null) {
            l = java.util.Locale.getDefault();
            defaultLocale = l;
        }
        return l;
    }

    /**
     * Sets the default locale used to initialize each JComponent's locale
     * property upon creation; {@code null} resets it to the VM's default.
     *
     * @since 1.4
     */
    public static void setDefaultLocale(java.util.Locale l) {
        defaultLocale = l;
    }

    public JComponent() {
        // As the JDK's JComponent(): key events reach processKeyEvent overrides.
        enableEvents(java.awt.AWTEvent.KEY_EVENT_MASK);
        // As the JDK: an unparented Swing component answers a locale instead of throwing
        // IllegalComponentStateException from Component.getLocale.
        super.setLocale(JComponent.getDefaultLocale());
        addHierarchyListener(e -> {
            if ((e.getChangeFlags() & (java.awt.event.HierarchyEvent.PARENT_CHANGED | java.awt.event.HierarchyEvent.SHOWING_CHANGED)) == 0) return;
            boolean attached = getParent() != null && isVisible();
            int id = attached ? javax.swing.event.AncestorEvent.ANCESTOR_ADDED : javax.swing.event.AncestorEvent.ANCESTOR_REMOVED;
            javax.swing.event.AncestorEvent event = new javax.swing.event.AncestorEvent(this, id,
                e.getChanged() instanceof Container ? (Container)e.getChanged() : getParent(), e.getChangedParent());
            for (AncestorListener listener : listenerList.getListeners(AncestorListener.class)) {
                if (attached) listener.ancestorAdded(event); else listener.ancestorRemoved(event);
            }
        });
    }
    private boolean requestFocusEnabled = true;
    /**
     * Whether a mouse press should give this component the focus. As on the JDK it is a hint
     * for the UI delegates' mouse handlers; programmatic requestFocus ignores it.
     */
    public void setRequestFocusEnabled(boolean requestFocusEnabled) { this.requestFocusEnabled = requestFocusEnabled; }
    public boolean isRequestFocusEnabled() { return requestFocusEnabled; }
    public Border getBorder() { return border; }
    // Border drives getInsets(), which every layout manager reads — a border change is a
    // layout change.
    public void setBorder(Border border) { Border old = this.border; this.border = border; firePropertyChange("border", old, border); revalidate(); repaint(); }

    /**
     * Registers the text to display in a tool tip. As in the JDK the text is
     * kept as the {@link #TOOL_TIP_TEXT_KEY} client property, and a component
     * with text is registered with the {@link ToolTipManager}.
     */
    public void setToolTipText(String text) {
        String oldText = getToolTipText();
        putClientProperty(TOOL_TIP_TEXT_KEY, text);
        ToolTipManager toolTipManager = ToolTipManager.sharedInstance();
        if (text != null) {
            if (oldText == null) {
                toolTipManager.registerComponent(this);
            }
        } else {
            toolTipManager.unregisterComponent(this);
        }
    }
    public String getToolTipText() { return (String) getClientProperty(TOOL_TIP_TEXT_KEY); }
    /** The tip for a mouse position; components with per-region tips (tabs, cells) override it. */
    public String getToolTipText(java.awt.event.MouseEvent event) { return getToolTipText(); }
    /** Where the tip goes in this component's coordinates, or {@code null} for under the pointer. */
    public java.awt.Point getToolTipLocation(java.awt.event.MouseEvent event) { return null; }
    /** Where a component popup menu opens, or {@code null} for the look and feel's choice. */
    public java.awt.Point getPopupLocation(java.awt.event.MouseEvent event) { return null; }
    /** The tip ToolTipManager shows for this component; override to customize it. */
    public JToolTip createToolTip() {
        JToolTip tip = new JToolTip();
        tip.setComponent(this);
        return tip;
    }

    // Sizing is inherited from Component — JComponent used to keep parallel `preferred` /
    // `minimum` / `maximum` fields, but that made `isPreferredSizeSet()` (which reads
    // Component.preferredSize) return false even after JComponent.setPreferredSize. That
    // caused AbstractButton / JLabel to skip the explicit override and fall through to
    // their icon-based fallback — e.g. config + toggle in PluginListItem reported 50px
    // wide despite both being set to 25, eating into the plugin name label. Removing the
    // shadows fixes that for every JComponent subclass.

    @Override
    public Dimension getPreferredSize() {
        // A UI delegate may measure the layout too, so it uses the same lock order.
        synchronized (getTreeLock()) {
            if (isPreferredSizeSet()) return super.getPreferredSize();
            if (ui != null) {
                Dimension preferred = ui.getPreferredSize(this);
                if (preferred != null) return preferred;
            }
            return super.getPreferredSize();
        }
    }

    /**
     * Swing's resolution when nothing was set explicitly: a container answers from its
     * layout manager (even 0x0, as the JDK does), and a leaf from its preferred size — the
     * ComponentUI default that the label/list/combo delegates inherit. Component's "current
     * size" fallback made BoxLayout's min-driven shrinking feed on its own output.
     */
    @Override
    public Dimension getMinimumSize() {
        synchronized (getTreeLock()) {
            if (isMinimumSizeSet()) return super.getMinimumSize();
            if (ui != null) {
                Dimension minimum = ui.getMinimumSize(this);
                if (minimum != null) return minimum;
            }
            java.awt.LayoutManager lm = getLayout();
            if (lm != null) {
                Dimension d = lm.minimumLayoutSize(this);
                if (d != null) return d;
            }
            return getPreferredSize();
        }
    }

    /** Container.getMaximumSize: a LayoutManager2 answers, otherwise Component's
     *  Short.MAX_VALUE square. Labels and buttons override this with their preferred size. */
    @Override
    public Dimension getMaximumSize() {
        synchronized (getTreeLock()) {
            if (isMaximumSizeSet()) return super.getMaximumSize();
            if (ui != null) {
                Dimension maximum = ui.getMaximumSize(this);
                if (maximum != null) return maximum;
            }
            java.awt.LayoutManager lm = getLayout();
            if (lm instanceof java.awt.LayoutManager2) {
                Dimension d = ((java.awt.LayoutManager2) lm).maximumLayoutSize(this);
                if (d != null) return d;
            }
            return new Dimension(Short.MAX_VALUE, Short.MAX_VALUE);
        }
    }

    public boolean isDoubleBuffered() { return doubleBuffered; }
    public void setDoubleBuffered(boolean d) { this.doubleBuffered = d; }
    public boolean isOpaque() { return opaque; }
    /** 8u's OPAQUE_SET flag: a client's setOpaque wins over LookAndFeel.installProperty. */
    private boolean opaqueSet;
    public void setOpaque(boolean o) { opaqueSet = true; boolean old = opaque; this.opaque = o; firePropertyChange("opaque", old, o); repaint(); }

    /** The alignment set on the component; without one, the layout manager's or the centre. */
    @Override
    public float getAlignmentX() { return alignmentXSet ? alignmentX : super.getAlignmentX(); }
    public void setAlignmentX(float f) {
        this.alignmentX = f > 1.0f ? 1.0f : f < 0.0f ? 0.0f : f;
        alignmentXSet = true;
    }

    /** The alignment set on the component; without one, the layout manager's or the centre. */
    @Override
    public float getAlignmentY() { return alignmentYSet ? alignmentY : super.getAlignmentY(); }
    public void setAlignmentY(float f) {
        this.alignmentY = f > 1.0f ? 1.0f : f < 0.0f ? 0.0f : f;
        alignmentYSet = true;
    }

    private java.beans.VetoableChangeSupport vetoableChangeSupport;

    public synchronized void addVetoableChangeListener(java.beans.VetoableChangeListener listener) {
        if (vetoableChangeSupport == null) vetoableChangeSupport = new java.beans.VetoableChangeSupport(this);
        vetoableChangeSupport.addVetoableChangeListener(listener);
    }

    public synchronized void removeVetoableChangeListener(java.beans.VetoableChangeListener listener) {
        if (vetoableChangeSupport == null) return;
        vetoableChangeSupport.removeVetoableChangeListener(listener);
    }

    public synchronized java.beans.VetoableChangeListener[] getVetoableChangeListeners() {
        if (vetoableChangeSupport == null) return new java.beans.VetoableChangeListener[0];
        return vetoableChangeSupport.getVetoableChangeListeners();
    }

    protected void fireVetoableChange(String propertyName, Object oldValue, Object newValue)
            throws java.beans.PropertyVetoException {
        if (vetoableChangeSupport == null) return;
        vetoableChangeSupport.fireVetoableChange(propertyName, oldValue, newValue);
    }

    public void addAncestorListener(AncestorListener l) { listenerList.add(AncestorListener.class, l); }
    public void removeAncestorListener(AncestorListener l) { listenerList.remove(AncestorListener.class, l); }
    public AncestorListener[] getAncestorListeners() { return listenerList.getListeners(AncestorListener.class); }

    /**
     * The listeners of the given type: AncestorListener, VetoableChangeListener and
     * PropertyChangeListener from their own registries, anything a subclass added to
     * {@link #listenerList}, else Component's.
     */
    @SuppressWarnings("unchecked")
    @Override
    public <T extends java.util.EventListener> T[] getListeners(Class<T> listenerType) {
        T[] result;
        if (listenerType == AncestorListener.class) {
            result = (T[]) getAncestorListeners();
        } else if (listenerType == java.beans.VetoableChangeListener.class) {
            result = (T[]) getVetoableChangeListeners();
        } else if (listenerType == PropertyChangeListener.class) {
            result = (T[]) getPropertyChangeListeners();
        } else {
            result = listenerList.getListeners(listenerType);
        }
        if (result.length == 0) {
            return super.getListeners(listenerType);
        }
        return result;
    }

    /** Delegates to the UI so a round button's corners are not hits, as in the JDK. */
    @Override
    public boolean contains(int x, int y) {
        return (ui != null) ? ui.contains(this, x, y) : super.contains(x, y);
    }

    /** @deprecated As of JDK 5, replaced by {@code Component.setBounds(int, int, int, int)}. */
    @Deprecated
    @Override
    public void reshape(int x, int y, int w, int h) {
        super.reshape(x, y, w, h);
    }

    @Override
    public int getBaseline(int width, int height) {
        // check size.
        super.getBaseline(width, height);
        if (ui != null) {
            return ui.getBaseline(this, width, height);
        }
        return -1;
    }

    @Override
    public java.awt.Component.BaselineResizeBehavior getBaselineResizeBehavior() {
        if (ui != null) {
            return ui.getBaselineResizeBehavior(this);
        }
        return java.awt.Component.BaselineResizeBehavior.OTHER;
    }

    private boolean printing;

    /**
     * Prints this component: paints it with the print hooks (printComponent, printBorder,
     * printChildren) in place of the paint ones, firing "paintingForPrint" around it.
     */
    @Override
    public void print(java.awt.Graphics g) {
        boolean wasPrinting = printing;
        printing = true;
        try {
            if (!wasPrinting) firePropertyChange("paintingForPrint", false, true);
            paint(g);
        } finally {
            printing = wasPrinting;
            if (!wasPrinting) firePropertyChange("paintingForPrint", true, false);
        }
    }

    /** Unlike Component.printAll this prints whether or not the component is showing, as in the JDK. */
    @Override
    public void printAll(java.awt.Graphics g) {
        print(g);
    }

    /** Whether a print operation is in progress on this component. */
    public final boolean isPaintingForPrint() { return printing; }

    protected void printComponent(java.awt.Graphics g) { paintComponent(g); }
    protected void printChildren(java.awt.Graphics g) { paintChildren(g, true); }
    protected void printBorder(java.awt.Graphics g) { paintBorder(g); }

    // JDK 9+ (9): jdk17u src/java.desktop/share/classes/javax/swing/JComponent.java
    public javax.swing.plaf.ComponentUI getUI() { return ui; }
    /** Protected as on the JDK: callers go through each component's typed setUI(FooUI). */
    protected void setUI(javax.swing.plaf.ComponentUI ui) { javax.swing.plaf.ComponentUI old=this.ui;if(old!=null)old.uninstallUI(this);this.ui=ui;if(ui!=null)ui.installUI(this);firePropertyChange("UI",old,ui);revalidate();repaint(); }
    public String getUIClassID() { return "ComponentUI"; }

    public void updateUI() { javax.swing.plaf.ComponentUI delegate=UIManager.getUI(this);if(delegate!=null)setUI(delegate); }

    /**
     * Adds the specified region to the dirty region list if the component is showing. The
     * component will be repainted after all of the currently pending events have been
     * dispatched.
     *
     * @param tm  this parameter is not used
     * @param x  the x value of the dirty region
     * @param y  the y value of the dirty region
     * @param width  the width of the dirty region
     * @param height  the height of the dirty region
     * @see RepaintManager#addDirtyRegion
     */
    @Override
    public void repaint(long tm, int x, int y, int width, int height) {
        RepaintManager.currentManager(this).addDirtyRegion(this, x, y, width, height);
    }

    public void repaint(java.awt.Rectangle r) {
        repaint(0, r.x, r.y, r.width, r.height);
    }

    /** Swing's default: painting of a component does not have to start at it. */
    protected boolean isPaintingOrigin() {
        return false;
    }

    /**
     * Supports deferred automatic layout: invalidates this component and its ancestors, and
     * queues the nearest validate root with the RepaintManager. Unlike the JDK, the
     * invalidation happens on the calling thread too, because the Android hosts validate
     * their trees on their own frame and must see the change on the next one.
     *
     * @see RepaintManager#addInvalidComponent
     */
    @Override
    public void revalidate() {
        invalidate();
        RepaintManager.currentManager(this).addInvalidComponent(this);
    }

    /**
     * If this method returns true, revalidate calls by descendants of this component will
     * cause the entire tree beginning with this root to be validated. Returns false by
     * default; JScrollPane and JRootPane override it to return true.
     *
     * @return whether this component is a validate root
     */
    @Override
    public boolean isValidateRoot() {
        return false;
    }

    /**
     * Paints the specified region in this component and all of its descendants that overlap
     * the region, immediately. There is no screen to paint to: the region, with the dirty
     * region pending for this component, is folded into its root's region right away, which
     * the host that rasterizes the root takes with {@code RepaintManager.hostTakeDirtyRegion}
     * and paints on its next frame. Other components' pending regions are left queued.
     *
     * @param x  the x value of the region to be painted
     * @param y  the y value of the region to be painted
     * @param w  the width of the region to be painted
     * @param h  the height of the region to be painted
     */
    public void paintImmediately(int x, int y, int w, int h) {
        RepaintManager.currentManager(this).paintImmediately(this, x, y, w, h);
    }

    /**
     * Paints the specified region now.
     *
     * @param r a <code>Rectangle</code> containing the region to be painted
     */
    public void paintImmediately(java.awt.Rectangle r) {
        paintImmediately(r.x, r.y, r.width, r.height);
    }

    // --- key bindings (OpenJDK 8u JComponent) -------------------------------

    private ActionMap actionMap;
    private InputMap focusInputMap;
    private InputMap ancestorInputMap;
    private ComponentInputMap windowInputMap;
    /** The WHEN_IN_FOCUSED_WINDOW strokes handed to the KeyboardManager (the JDK keeps them in a client property). */
    private transient java.util.Hashtable<KeyStroke, KeyStroke> registeredWindowStrokes;

    /**
     * Sets the <code>InputMap</code> to use under the condition
     * <code>condition</code> to <code>map</code>. A <code>null</code> value implies you
     * do not want any bindings to be used, even from the UI.
     *
     * @throws IllegalArgumentException if <code>condition</code> is
     *          <code>WHEN_IN_FOCUSED_WINDOW</code> and <code>map</code>
     *          is not an instance of <code>ComponentInputMap</code>; or
     *          if <code>condition</code> is not one of the legal values
     */
    public final void setInputMap(int condition, InputMap map) {
        switch (condition) {
        case WHEN_IN_FOCUSED_WINDOW:
            if (map != null && !(map instanceof ComponentInputMap)) {
                throw new IllegalArgumentException("WHEN_IN_FOCUSED_WINDOW InputMaps must be of type ComponentInputMap");
            }
            windowInputMap = (ComponentInputMap) map;
            windowInputMapSet = true;
            registerWithKeyboardManager(false);
            break;
        case WHEN_ANCESTOR_OF_FOCUSED_COMPONENT:
            ancestorInputMap = map;
            ancestorInputMapSet = true;
            break;
        case WHEN_FOCUSED:
            focusInputMap = map;
            focusInputMapSet = true;
            break;
        default:
            throw new IllegalArgumentException("condition must be one of JComponent.WHEN_IN_FOCUSED_WINDOW, JComponent.WHEN_FOCUSED or JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT");
        }
    }
    // An explicit setInputMap(condition, null) must stick, so "set" is tracked apart from null.
    private boolean focusInputMapSet, ancestorInputMapSet, windowInputMapSet, actionMapSet;

    /** Returns the <code>InputMap</code> that is used during <code>condition</code>, creating it. */
    public final InputMap getInputMap(int condition) {
        return getInputMap(condition, true);
    }

    /** Returns the <code>InputMap</code> that is used when the component has focus. */
    public final InputMap getInputMap() {
        return getInputMap(WHEN_FOCUSED, true);
    }

    /** Sets the <code>ActionMap</code> to <code>am</code>. This does not set the parent of the am. */
    public final void setActionMap(ActionMap am) {
        actionMap = am;
        actionMapSet = true;
    }

    /** Returns the <code>ActionMap</code> used to determine what <code>Action</code> to fire for a binding. */
    public final ActionMap getActionMap() {
        return getActionMap(true);
    }

    /** Returns the InputMap for <code>condition</code>, creating it when <code>create</code> and none was set. */
    final InputMap getInputMap(int condition, boolean create) {
        switch (condition) {
        case WHEN_FOCUSED:
            if (focusInputMapSet) return focusInputMap;
            if (create) {
                InputMap km = new InputMap();
                setInputMap(condition, km);
                return km;
            }
            break;
        case WHEN_ANCESTOR_OF_FOCUSED_COMPONENT:
            if (ancestorInputMapSet) return ancestorInputMap;
            if (create) {
                InputMap km = new InputMap();
                setInputMap(condition, km);
                return km;
            }
            break;
        case WHEN_IN_FOCUSED_WINDOW:
            if (windowInputMapSet) return windowInputMap;
            if (create) {
                ComponentInputMap km = new ComponentInputMap(this);
                setInputMap(condition, km);
                return km;
            }
            break;
        default:
            throw new IllegalArgumentException("condition must be one of JComponent.WHEN_IN_FOCUSED_WINDOW, JComponent.WHEN_FOCUSED or JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT");
        }
        return null;
    }

    final ActionMap getActionMap(boolean create) {
        if (actionMapSet) return actionMap;
        if (create) {
            ActionMap am = new ActionMap();
            setActionMap(am);
            return am;
        }
        return null;
    }

    /**
     * This method is now obsolete, please use a combination of
     * <code>getActionMap()</code> and <code>getInputMap()</code> for
     * similar behavior.
     */
    public void registerKeyboardAction(ActionListener anAction, String aCommand, KeyStroke aKeyStroke, int aCondition) {
        InputMap inputMap = getInputMap(aCondition, true);
        if (inputMap != null) {
            ActionMap actionMap = getActionMap(true);
            ActionStandin action = new ActionStandin(anAction, aCommand);
            inputMap.put(aKeyStroke, action);
            if (actionMap != null) {
                actionMap.put(action, action);
            }
        }
    }

    /** This method is now obsolete, please use a combination of getActionMap() and getInputMap(). */
    public void registerKeyboardAction(ActionListener anAction, KeyStroke aKeyStroke, int aCondition) {
        registerKeyboardAction(anAction, null, aKeyStroke, aCondition);
    }

    /**
     * This method is now obsolete. To unregister an existing binding
     * you can either remove the binding from the <code>ActionMap/InputMap</code>,
     * or place a dummy binding the <code>InputMap</code>.
     */
    public void unregisterKeyboardAction(KeyStroke aKeyStroke) {
        ActionMap am = getActionMap(false);
        for (int counter = 0; counter < 3; counter++) {
            InputMap km = getInputMap(counter, false);
            if (km != null) {
                Object actionID = km.get(aKeyStroke);
                if (am != null && actionID != null) {
                    am.remove(actionID);
                }
                km.remove(aKeyStroke);
            }
        }
    }

    /** Returns the <code>KeyStrokes</code> that will initiate registered actions. */
    public KeyStroke[] getRegisteredKeyStrokes() {
        int[] counts = new int[3];
        KeyStroke[][] strokes = new KeyStroke[3][];
        for (int counter = 0; counter < 3; counter++) {
            InputMap km = getInputMap(counter, false);
            strokes[counter] = (km != null) ? km.allKeys() : null;
            counts[counter] = (strokes[counter] != null) ? strokes[counter].length : 0;
        }
        KeyStroke[] retValue = new KeyStroke[counts[0] + counts[1] + counts[2]];
        for (int counter = 0, last = 0; counter < 3; counter++) {
            if (counts[counter] > 0) {
                System.arraycopy(strokes[counter], 0, retValue, last, counts[counter]);
                last += counts[counter];
            }
        }
        return retValue;
    }

    /** Returns the condition that determines whether a registered action occurs in response to the keystroke. */
    public int getConditionForKeyStroke(KeyStroke aKeyStroke) {
        for (int counter = 0; counter < 3; counter++) {
            InputMap inputMap = getInputMap(counter, false);
            if (inputMap != null && inputMap.get(aKeyStroke) != null) {
                return counter;
            }
        }
        return UNDEFINED_CONDITION;
    }

    /** Returns the object that will perform the action registered for a given keystroke. */
    public ActionListener getActionForKeyStroke(KeyStroke aKeyStroke) {
        ActionMap am = getActionMap(false);
        if (am == null) {
            return null;
        }
        for (int counter = 0; counter < 3; counter++) {
            InputMap inputMap = getInputMap(counter, false);
            if (inputMap != null) {
                Object actionBinding = inputMap.get(aKeyStroke);
                if (actionBinding != null) {
                    Action action = am.get(actionBinding);
                    if (action instanceof ActionStandin) {
                        return ((ActionStandin) action).actionListener;
                    }
                    return action;
                }
            }
        }
        return null;
    }

    /**
     * Unregisters all the bindings in the first tier <code>InputMaps</code>
     * and <code>ActionMap</code>. This has the effect of removing any
     * local bindings, and allowing the bindings defined in parent
     * <code>InputMap/ActionMaps</code> (the UI is usually defined in the second tier) to persist.
     */
    public void resetKeyboardActions() {
        // Keys
        for (int counter = 0; counter < 3; counter++) {
            InputMap inputMap = getInputMap(counter, false);
            if (inputMap != null) {
                inputMap.clear();
            }
        }
        // Actions
        ActionMap am = getActionMap(false);
        if (am != null) {
            am.clear();
        }
    }

    /**
     * Invoked to process the key bindings for <code>ks</code> as the result
     * of the <code>KeyEvent</code> <code>e</code>. This obtains
     * the appropriate <code>InputMap</code>,
     * gets the binding, gets the action from the <code>ActionMap</code>,
     * and then (if the action is found and the component
     * is enabled) invokes <code>notifyAction</code> to notify the action.
     *
     * @return true if there was a binding to an action, and the action was enabled
     */
    protected boolean processKeyBinding(KeyStroke ks, java.awt.event.KeyEvent e, int condition, boolean pressed) {
        InputMap map = getInputMap(condition, false);
        ActionMap am = getActionMap(false);

        if (map != null && am != null && isEnabled()) {
            Object binding = map.get(ks);
            Action action = (binding == null) ? null : am.get(binding);
            if (action != null) {
                return SwingUtilities.notifyAction(action, ks, e, this, e.getModifiers());
            }
        }
        return false;
    }

    /**
     * This is invoked as the result of a <code>KeyEvent</code>
     * that was not consumed by the <code>FocusManager</code>,
     * <code>KeyListeners</code>, or the component. It will first try
     * <code>WHEN_FOCUSED</code> bindings,
     * then <code>WHEN_ANCESTOR_OF_FOCUSED_COMPONENT</code> bindings,
     * and finally <code>WHEN_IN_FOCUSED_WINDOW</code> bindings.
     *
     * @return true if there is a key binding for <code>e</code>
     */
    boolean processKeyBindings(java.awt.event.KeyEvent e, boolean pressed) {
        if (!SwingUtilities.isValidKeyEventForKeyBindings(e)) {
            return false;
        }
        // Get the KeyStroke
        // There may be two keystrokes associated with a low-level key event;
        // in this case a keystroke made of an extended key code has a priority.
        KeyStroke ks;
        KeyStroke ksE = null;

        if (e.getID() == java.awt.event.KeyEvent.KEY_TYPED) {
            ks = KeyStroke.getKeyStroke(e.getKeyChar());
        } else {
            ks = KeyStroke.getKeyStroke(e.getKeyCode(), e.getModifiers(), !pressed);
            if (e.getKeyCode() != e.getExtendedKeyCode()) {
                ksE = KeyStroke.getKeyStroke(e.getExtendedKeyCode(), e.getModifiers(), !pressed);
            }
        }

        // Do we have a key binding for e?
        // If we have a binding by an extended code, use it.
        // If not, check for regular code binding.
        if (ksE != null && processKeyBinding(ksE, e, WHEN_FOCUSED, pressed)) {
            return true;
        }
        if (processKeyBinding(ks, e, WHEN_FOCUSED, pressed)) {
            return true;
        }

        // We have no key binding. Let's try the path from our parent to the
        // window excluded. We store the path components so we can avoid
        // asking the same component twice.
        Container parent = this;
        Container top = this;
        while (parent != null && !(parent instanceof java.awt.Window)
                && !KeyboardManager.isInstanceOf(parent, "java.applet.Applet")) {
            if (parent instanceof JComponent) {
                if (ksE != null && ((JComponent) parent).processKeyBinding(ksE, e,
                        WHEN_ANCESTOR_OF_FOCUSED_COMPONENT, pressed)) {
                    return true;
                }
                if (((JComponent) parent).processKeyBinding(ks, e,
                        WHEN_ANCESTOR_OF_FOCUSED_COMPONENT, pressed)) {
                    return true;
                }
            }
            // This is done so that the children of a JInternalFrame are
            // given precedence for WHEN_IN_FOCUSED_WINDOW bindings before
            // other components WHEN_IN_FOCUSED_WINDOW bindings. This also gives
            // more precedence to the WHEN_IN_FOCUSED_WINDOW bindings of the
            // JInternalFrame's children vs the
            // WHEN_ANCESTOR_OF_FOCUSED_COMPONENT bindings of the parents.
            if (KeyboardManager.isInstanceOf(parent, "javax.swing.JInternalFrame")
                    && JComponent.processKeyBindingsForAllComponents(e, parent, pressed)) {
                return true;
            }
            top = parent;
            parent = parent.getParent();
        }

        // No components between the focused component and the window is
        // actually interested by the key event. Let's try the other
        // JComponent in this window.
        if (parent != null) {
            return JComponent.processKeyBindingsForAllComponents(e, parent, pressed);
        }
        // Android: a host-mounted sidebar has no Window above it; its root holds the
        // window's bindings (KeyboardManager registers them there).
        if (KeyboardManager.isInstanceOf(top, "javax.swing.JInternalFrame")) {
            return false;
        }
        return JComponent.processKeyBindingsForAllComponents(e, top, pressed);
    }

    static boolean processKeyBindingsForAllComponents(java.awt.event.KeyEvent e, Container container, boolean pressed) {
        KeyboardManager manager = KeyboardManager.getCurrentManager();
        if (manager.fireKeyboardAction(e, pressed, container)) {
            return true;
        }
        // Android: a tree whose components never went through addNotify has nothing
        // registered; walk it instead so its window bindings still fire.
        if (!manager.containerMap.containsKey(container) && !e.isConsumed()) {
            // Same stroke order as KeyboardManager.fireKeyboardAction: the extended key code first.
            if (e.getID() == java.awt.event.KeyEvent.KEY_TYPED) {
                return windowBinding(container, KeyStroke.getKeyStroke(e.getKeyChar()), e, pressed);
            }
            if (e.getKeyCode() != e.getExtendedKeyCode()
                    && windowBinding(container, KeyStroke.getKeyStroke(e.getExtendedKeyCode(), e.getModifiers(), !pressed), e, pressed)) {
                return true;
            }
            return windowBinding(container, KeyStroke.getKeyStroke(e.getKeyCode(), e.getModifiers(), !pressed), e, pressed);
        }
        return false;
    }

    private static boolean windowBinding(java.awt.Component component, KeyStroke stroke, java.awt.event.KeyEvent event, boolean pressed) {
        if (!component.isVisible() || !component.isEnabled()) return false;
        if (component instanceof JComponent && ((JComponent) component).processKeyBinding(stroke, event, WHEN_IN_FOCUSED_WINDOW, pressed)) return true;
        if (component instanceof Container) for (java.awt.Component child : ((Container) component).getComponents()) if (windowBinding(child, stroke, event, pressed)) return true;
        return false;
    }

    /**
     * Host entry point after normal KeyListeners and before game-wide fallback: the
     * JDK's processKeyEvent tail, which consumes the event when a binding took it.
     */
    public boolean hostProcessKeyBinding(java.awt.event.KeyEvent event) {
        if (event.isConsumed()) return false;
        // JComponent.processKeyEvent consumes an event a binding took.
        if (processKeyBindings(event, event.getID() == java.awt.event.KeyEvent.KEY_PRESSED)) {
            event.consume();
            return true;
        }
        return false;
    }

    /** Invoked from <code>ComponentInputMap</code> when its bindings change. */
    void componentInputMapChanged(ComponentInputMap inputMap) {
        InputMap km = getInputMap(WHEN_IN_FOCUSED_WINDOW, false);
        while (km != inputMap && km != null) {
            km = km.getParent();
        }
        if (km != null) {
            registerWithKeyboardManager(false);
        }
    }

    /**
     * Registers the WHEN_IN_FOCUSED_WINDOW bindings with the KeyboardManager. If
     * <code>onlyIfNew</code> is true only actions that haven't been registered are pushed;
     * strokes no longer bound are unregistered.
     */
    private void registerWithKeyboardManager(boolean onlyIfNew) {
        InputMap inputMap = getInputMap(WHEN_IN_FOCUSED_WINDOW, false);
        KeyStroke[] strokes;
        java.util.Hashtable<KeyStroke, KeyStroke> registered = registeredWindowStrokes;

        if (inputMap != null) {
            // Push any new KeyStrokes to the KeyboardManager.
            strokes = inputMap.allKeys();
            if (strokes != null) {
                for (int counter = strokes.length - 1; counter >= 0; counter--) {
                    if (!onlyIfNew || registered == null || registered.get(strokes[counter]) == null) {
                        KeyboardManager.getCurrentManager().registerKeyStroke(strokes[counter], this);
                    }
                    if (registered != null) {
                        registered.remove(strokes[counter]);
                    }
                }
            }
        } else {
            strokes = null;
        }
        // Remove any old ones.
        if (registered != null && registered.size() > 0) {
            for (KeyStroke ks : new java.util.ArrayList<KeyStroke>(registered.keySet())) {
                KeyboardManager.getCurrentManager().unregisterKeyStroke(ks, this);
            }
            registered.clear();
        }
        // Updated the registered Hashtable.
        if (strokes != null && strokes.length > 0) {
            if (registered == null) {
                registered = new java.util.Hashtable<KeyStroke, KeyStroke>(strokes.length);
                registeredWindowStrokes = registered;
            }
            for (int counter = strokes.length - 1; counter >= 0; counter--) {
                registered.put(strokes[counter], strokes[counter]);
            }
        } else {
            registeredWindowStrokes = null;
        }
    }

    /** Unregisters all the previously registered WHEN_IN_FOCUSED_WINDOW KeyStroke bindings. */
    private void unregisterWithKeyboardManager() {
        java.util.Hashtable<KeyStroke, KeyStroke> registered = registeredWindowStrokes;
        if (registered != null && registered.size() > 0) {
            for (KeyStroke ks : new java.util.ArrayList<KeyStroke>(registered.keySet())) {
                KeyboardManager.getCurrentManager().unregisterKeyStroke(ks, this);
            }
        }
        registeredWindowStrokes = null;
    }

    /**
     * Notifies this component that it now has a parent component: the JDK re-registers
     * the window bindings with the KeyboardManager under the new top-level ancestor.
     */
    @Override
    public void addNotify() {
        super.addNotify();
        registerWithKeyboardManager(false);
        registerNextFocusableComponent();
    }

    @Override
    public void removeNotify() {
        super.removeNotify();
        unregisterWithKeyboardManager();
        deregisterNextFocusableComponent();
    }

    /**
     * Stands in for an <code>ActionListener</code> passed to
     * <code>registerKeyboardAction</code>; also the action-map key it is bound under.
     */
    final class ActionStandin implements Action {
        final ActionListener actionListener;
        private final String command;
        // This will be non-null if actionListener is an Action.
        private final Action action;

        ActionStandin(ActionListener actionListener, String command) {
            this.actionListener = actionListener;
            if (actionListener instanceof Action) {
                this.action = (Action) actionListener;
            } else {
                this.action = null;
            }
            this.command = command;
        }

        public Object getValue(String key) {
            if (key != null) {
                if (key.equals(Action.ACTION_COMMAND_KEY)) {
                    return command;
                }
                if (action != null) {
                    return action.getValue(key);
                }
                if (key.equals(NAME)) {
                    return "ActionStandin";
                }
            }
            return null;
        }

        public boolean isEnabled() {
            if (actionListener == null) {
                // This keeps the old semantics where
                // registerKeyboardAction(null) would essentialy remove
                // the binding. We don't remove the binding from the
                // InputMap as that would still allow parent InputMaps
                // bindings to be accessed.
                return false;
            }
            if (action == null) {
                return true;
            }
            return action.isEnabled();
        }

        public void actionPerformed(java.awt.event.ActionEvent ae) {
            if (actionListener != null) {
                actionListener.actionPerformed(ae);
            }
        }

        // We don't allow any values to be added.
        public void putValue(String key, Object value) {}

        // Does nothing, our enabledness is determiend from our asociated action.
        public void setEnabled(boolean b) { }

        public void addPropertyChangeListener(PropertyChangeListener listener) {}
        public void removePropertyChangeListener(PropertyChangeListener listener) {}
    }

    // --- focus (OpenJDK 8u JComponent, JDK 9 InputVerifier) ----------------

    static {
        net.runelite.awt.impl.FocusVeto.install(JComponent::acceptRequestFocus);
    }

    /** The component whose InputVerifier is running; EDT-confined, as the JDK's AppContext slot. */
    private static JComponent inputVerifierSource;

    private static boolean acceptRequestFocus(java.awt.Component from, java.awt.Component to, boolean temporary,
                                              boolean focusedWindowChangeAllowed, java.awt.event.FocusEvent.Cause cause) {
        if (!(to instanceof JComponent) || !(from instanceof JComponent)) {
            return true;
        }
        JComponent target = (JComponent) to;
        if (!target.getVerifyInputWhenFocusTarget()) {
            return true;
        }
        JComponent jFocusOwner = (JComponent) from;
        InputVerifier iv = jFocusOwner.getInputVerifier();
        if (iv == null) {
            return true;
        }
        JComponent currentSource = inputVerifierSource;
        if (currentSource == jFocusOwner) {
            // We're currently calling into the InputVerifier
            // for this component, so allow the focus change.
            return true;
        }
        inputVerifierSource = jFocusOwner;
        try {
            return iv.shouldYieldFocus(jFocusOwner, target);
        } finally {
            // Restoring the outer source keeps a nested requestFocus from its verifier
            // from running that verifier again.
            inputVerifierSource = currentSource;
        }
    }

    private InputVerifier inputVerifier;
    private boolean verifyInputWhenFocusTarget = true;

    /** Sets the input verifier for this component; it runs before focus leaves this component. */
    public void setInputVerifier(InputVerifier inputVerifier) {
        InputVerifier oldInputVerifier = this.inputVerifier;
        this.inputVerifier = inputVerifier;
        firePropertyChange("inputVerifier", oldInputVerifier, inputVerifier);
    }

    /** Returns the input verifier for this component. */
    public InputVerifier getInputVerifier() {
        return inputVerifier;
    }

    /**
     * Sets the value to indicate whether input verifier for the
     * current focus owner will be called before this component requests
     * focus. The default is true.
     */
    public void setVerifyInputWhenFocusTarget(boolean verifyInputWhenFocusTarget) {
        boolean oldVerifyInputWhenFocusTarget = this.verifyInputWhenFocusTarget;
        this.verifyInputWhenFocusTarget = verifyInputWhenFocusTarget;
        firePropertyChange("verifyInputWhenFocusTarget", oldVerifyInputWhenFocusTarget, verifyInputWhenFocusTarget);
    }

    /** Returns whether the focus owner's input verifier runs before this component takes focus. */
    public boolean getVerifyInputWhenFocusTarget() {
        return verifyInputWhenFocusTarget;
    }

    private boolean focusTraversalKeysForwardSet;
    private boolean focusTraversalKeysBackwardSet;

    /**
     * Sets the focus traversal keys for a given traversal operation for this
     * Component. Swing records which sets were given explicitly so a look and feel
     * does not overwrite them.
     */
    @Override
    public void setFocusTraversalKeys(int id, java.util.Set<? extends java.awt.AWTKeyStroke> keystrokes) {
        if (id == java.awt.KeyboardFocusManager.FORWARD_TRAVERSAL_KEYS) {
            focusTraversalKeysForwardSet = true;
        }
        if (id == java.awt.KeyboardFocusManager.BACKWARD_TRAVERSAL_KEYS) {
            focusTraversalKeysBackwardSet = true;
        }
        super.setFocusTraversalKeys(id, keystrokes);
    }

    /** Whether the application, rather than a look and feel, set the keys for <code>id</code>. */
    boolean isFocusTraversalKeysSetByClient(int id) {
        return id == java.awt.KeyboardFocusManager.FORWARD_TRAVERSAL_KEYS ? focusTraversalKeysForwardSet
            : id == java.awt.KeyboardFocusManager.BACKWARD_TRAVERSAL_KEYS && focusTraversalKeysBackwardSet;
    }

    private static java.util.Set<java.awt.AWTKeyStroke> managingFocusForwardTraversalKeys;
    private static java.util.Set<java.awt.AWTKeyStroke> managingFocusBackwardTraversalKeys;

    /**
     * The forward traversal keys of a component that manages focus itself
     * (JTable, JTextArea): ctrl TAB, so a plain TAB stays with the component.
     */
    static synchronized java.util.Set<java.awt.AWTKeyStroke> getManagingFocusForwardTraversalKeys() {
        if (managingFocusForwardTraversalKeys == null) {
            managingFocusForwardTraversalKeys = new java.util.HashSet<java.awt.AWTKeyStroke>(1);
            managingFocusForwardTraversalKeys.add(KeyStroke.getKeyStroke(
                    java.awt.event.KeyEvent.VK_TAB, java.awt.event.InputEvent.CTRL_MASK));
        }
        return managingFocusForwardTraversalKeys;
    }

    /** The backward counterpart of {@link #getManagingFocusForwardTraversalKeys}: ctrl shift TAB. */
    static synchronized java.util.Set<java.awt.AWTKeyStroke> getManagingFocusBackwardTraversalKeys() {
        if (managingFocusBackwardTraversalKeys == null) {
            managingFocusBackwardTraversalKeys = new java.util.HashSet<java.awt.AWTKeyStroke>(1);
            managingFocusBackwardTraversalKeys.add(KeyStroke.getKeyStroke(
                    java.awt.event.KeyEvent.VK_TAB,
                    java.awt.event.InputEvent.SHIFT_MASK | java.awt.event.InputEvent.CTRL_MASK));
        }
        return managingFocusBackwardTraversalKeys;
    }

    /**
     * Sets a property on behalf of a look and feel ({@link LookAndFeel#installProperty}).
     * As in the JDK, focus traversal keys go in only when the application has not set its
     * own, and do not count as set by the client.  The JDK's subclasses override this for
     * their own primitive properties; the shadow's mostly do not, so any other property
     * goes to its public setter, without the JDK's "set by the client" bookkeeping.
     */
    @SuppressWarnings("unchecked")
    void setUIProperty(String propertyName, Object value) {
        if ("opaque".equals(propertyName)) {
            if (!opaqueSet) {
                setOpaque(((Boolean) value).booleanValue());
                opaqueSet = false;
            }
            return;
        }
        int id = "focusTraversalKeysForward".equals(propertyName)
            ? java.awt.KeyboardFocusManager.FORWARD_TRAVERSAL_KEYS
            : "focusTraversalKeysBackward".equals(propertyName)
            ? java.awt.KeyboardFocusManager.BACKWARD_TRAVERSAL_KEYS : -1;
        if (id != -1) {
            if (!isFocusTraversalKeysSetByClient(id)) {
                super.setFocusTraversalKeys(id, (java.util.Set<java.awt.AWTKeyStroke>) value);
            }
            return;
        }
        String setter = "set" + Character.toUpperCase(propertyName.charAt(0)) + propertyName.substring(1);
        try {
            for (java.lang.reflect.Method method : getClass().getMethods()) {
                Class<?>[] parameters = method.getParameterTypes();
                if (method.getName().equals(setter) && parameters.length == 1) {
                    if (parameters[0].isPrimitive() && value == null) {
                        throw new NullPointerException(propertyName);
                    }
                    method.invoke(this, value);
                    return;
                }
            }
        } catch (IllegalAccessException e) {
            throw new IllegalArgumentException("property \"" + propertyName + "\" cannot be set using this method", e);
        } catch (java.lang.reflect.InvocationTargetException e) {
            Throwable cause = e.getCause();
            if (cause instanceof RuntimeException) {
                throw (RuntimeException) cause;
            }
            throw new IllegalArgumentException("property \"" + propertyName + "\" cannot be set using this method", cause);
        } catch (IllegalArgumentException e) {
            // Method.invoke reports a value of the wrong type this way.
            throw new ClassCastException(e.getMessage());
        }
        throw new IllegalArgumentException("property \"" + propertyName + "\" cannot be set using this method");
    }

    /**
     * In release 1.4, the focus subsystem was rearchitected.
     * Changes this <code>JComponent</code>'s focus traversal keys to
     * CTRL+TAB and CTRL+SHIFT+TAB in the JDK; the shadow keeps the answer only.
     *
     * @deprecated As of 1.4, replaced by
     *   <code>Component.setFocusTraversalKeys(int, Set)</code> and
     *   <code>Container.setFocusCycleRoot(boolean)</code>.
     */
    @Deprecated
    public boolean isManagingFocus() {
        return false;
    }

    /**
     * Requests focus on this <code>JComponent</code>'s
     * <code>FocusTraversalPolicy</code>'s default <code>Component</code>.
     *
     * @deprecated As of 1.4, replaced by
     * <code>FocusTraversalPolicy().getDefaultComponent(Container).requestFocus()</code>
     */
    @Deprecated
    public boolean requestDefaultFocus() {
        Container nearestRoot = (isFocusCycleRoot()) ? this : getFocusCycleRootAncestor();
        if (nearestRoot == null) {
            return false;
        }
        java.awt.FocusTraversalPolicy policy = nearestRoot.getFocusTraversalPolicy();
        java.awt.Component comp = policy == null ? null : policy.getDefaultComponent(nearestRoot);
        if (comp != null) {
            comp.requestFocus();
            return true;
        } else {
            return false;
        }
    }

    private java.awt.Component nextFocusableComponent;

    /**
     * Overrides the default <code>FocusTraversalPolicy</code> for this
     * <code>JComponent</code>'s focus traversal cycle by unconditionally
     * setting the specified <code>Component</code> as the next
     * <code>Component</code> in the cycle, and this <code>JComponent</code>
     * as the specified <code>Component</code>'s previous
     * <code>Component</code> in the cycle.
     *
     * @deprecated As of 1.4, replaced by <code>FocusTraversalPolicy</code>
     */
    @Deprecated
    public void setNextFocusableComponent(java.awt.Component aComponent) {
        boolean displayable = isDisplayable();
        if (displayable) {
            deregisterNextFocusableComponent();
        }
        nextFocusableComponent = aComponent;
        if (displayable) {
            registerNextFocusableComponent(aComponent);
        }
    }

    /**
     * Returns the <code>Component</code> set by a prior call to
     * <code>setNextFocusableComponent(Component)</code> on this
     * <code>JComponent</code>.
     *
     * @deprecated As of 1.4, replaced by <code>FocusTraversalPolicy</code>.
     */
    @Deprecated
    public java.awt.Component getNextFocusableComponent() {
        return nextFocusableComponent;
    }

    private void registerNextFocusableComponent() {
        registerNextFocusableComponent(nextFocusableComponent);
    }

    private void registerNextFocusableComponent(java.awt.Component nextFocusableComponent) {
        if (nextFocusableComponent == null) {
            return;
        }
        Container nearestRoot = (isFocusCycleRoot()) ? this : getFocusCycleRootAncestor();
        if (nearestRoot == null) {
            return;
        }
        java.awt.FocusTraversalPolicy policy = nearestRoot.getFocusTraversalPolicy();
        if (!(policy instanceof LegacyGlueFocusTraversalPolicy)) {
            policy = new LegacyGlueFocusTraversalPolicy(policy);
            nearestRoot.setFocusTraversalPolicy(policy);
        }
        ((LegacyGlueFocusTraversalPolicy) policy).setNextFocusableComponent(this, nextFocusableComponent);
    }

    private void deregisterNextFocusableComponent() {
        java.awt.Component nextFocusableComponent = this.nextFocusableComponent;
        if (nextFocusableComponent == null) {
            return;
        }
        Container nearestRoot = (isFocusCycleRoot()) ? this : getFocusCycleRootAncestor();
        if (nearestRoot == null) {
            return;
        }
        java.awt.FocusTraversalPolicy policy = nearestRoot.getFocusTraversalPolicy();
        if (policy instanceof LegacyGlueFocusTraversalPolicy) {
            ((LegacyGlueFocusTraversalPolicy) policy).unsetNextFocusableComponent(this, nextFocusableComponent);
        }
    }

    private transient java.util.Map<Object, Object> clientProperties;
    /** What a look and feel sets under the text rendering hints' keys; the JDK reports no change of these. */
    private transient Object aaHint, lcdRenderingHint;

    /**
     * Returns the value of the property with the specified key.  Only
     * properties added with <code>putClientProperty</code> will return
     * a non-<code>null</code> value.
     *
     * @param key the being queried
     * @return the value of this property or <code>null</code>
     * @see #putClientProperty
     */
    public final Object getClientProperty(Object key) {
        if (key == java.awt.RenderingHints.KEY_TEXT_ANTIALIASING) {
            return aaHint;
        } else if (key == java.awt.RenderingHints.KEY_TEXT_LCD_CONTRAST) {
            return lcdRenderingHint;
        }
        java.util.Map<Object, Object> properties = clientProperties;
        if (properties == null) {
            return null;
        }
        synchronized (properties) {
            return properties.get(key);
        }
    }

    /**
     * Adds an arbitrary key/value "client property" to this component; a
     * <code>null</code> value removes the property. Changes to client
     * properties are reported with <code>PropertyChange</code> events, whose
     * property name is <code>key.toString()</code>: this is how a delegate
     * (FlatLaf's style classes, for one) hears about them.
     *
     * @param key the new client property key
     * @param value the new client property value; if <code>null</code>
     *          this method will remove the property
     * @see #getClientProperty
     * @see #addPropertyChangeListener
     */
    public final void putClientProperty(Object key, Object value) {
        if (key == java.awt.RenderingHints.KEY_TEXT_ANTIALIASING) {
            aaHint = value;
            return;
        } else if (key == java.awt.RenderingHints.KEY_TEXT_LCD_CONTRAST) {
            lcdRenderingHint = value;
            return;
        }
        java.util.Map<Object, Object> properties;
        synchronized (this) {
            if (clientProperties == null) {
                if (value == null) {
                    return;
                }
                clientProperties = new java.util.HashMap<>();
            }
            properties = clientProperties;
        }
        Object oldValue;
        synchronized (properties) {
            oldValue = properties.get(key);
            if (value != null) {
                properties.put(key, value);
            } else if (oldValue != null) {
                properties.remove(key);
            } else {
                // old == new == null
                return;
            }
        }
        clientPropertyChanged(key, oldValue, value);
        firePropertyChange(key.toString(), oldValue, value);
    }

    // Invoked from putClientProperty.  This is provided for subclasses
    // in Swing.
    void clientPropertyChanged(Object key, Object oldValue,
                               Object newValue) {
    }

    /**
     * Swing forwards to the nearest JComponent ancestor in its coordinates; JViewport
     * overrides this to do the actual scrolling.
     */
    public void scrollRectToVisible(java.awt.Rectangle aRect) {
        if (aRect == null) return;
        int dx = getX(), dy = getY();
        Container parent = getParent();
        while (parent != null && !(parent instanceof JComponent)) {
            dx += parent.getX();
            dy += parent.getY();
            parent = parent.getParent();
        }
        if (parent != null) {
            aRect.x += dx;
            aRect.y += dy;
            ((JComponent) parent).scrollRectToVisible(aRect);
            aRect.x -= dx;
            aRect.y -= dy;
        }
    }

    /** Swing's visible rect: our bounds intersected with each ancestor's, in our coordinates. */
    public java.awt.Rectangle getVisibleRect() {
        java.awt.Rectangle r = new java.awt.Rectangle(0, 0, getWidth(), getHeight());
        int ox = 0, oy = 0;
        java.awt.Component c = this;
        Container p = getParent();
        while (p != null && !(p instanceof java.awt.Window)) {
            ox -= c.getX();
            oy -= c.getY();
            r = r.intersection(new java.awt.Rectangle(ox, oy, p.getWidth(), p.getHeight()));
            c = p;
            p = p.getParent();
        }
        if (r.width < 0 || r.height < 0) r.setSize(0, 0);
        return r;
    }

    public boolean requestFocusInWindow() { return super.requestFocusInWindow(); }
    public void grabFocus() { requestFocus(); }

    private boolean inheritsPopupMenu;
    public boolean getInheritsPopupMenu() { return inheritsPopupMenu; }
    public void setInheritsPopupMenu(boolean value) { inheritsPopupMenu = value; }

    public java.awt.Insets getInsets() { return border != null ? border.getBorderInsets(this) : super.getInsets(); }

    /**
     * Returns an <code>Insets</code> object containing this component's inset values,
     * reusing <code>insets</code> when the border is an AbstractBorder.
     */
    public java.awt.Insets getInsets(java.awt.Insets insets) {
        if (insets == null) {
            insets = new java.awt.Insets(0, 0, 0, 0);
        }
        if (border != null) {
            if (border instanceof javax.swing.border.AbstractBorder) {
                return ((javax.swing.border.AbstractBorder) border).getBorderInsets(this, insets);
            } else {
                // Can't reuse border insets because the Border interface
                // can't be enhanced.
                return border.getBorderInsets(this);
            }
        } else {
            insets.left = insets.top = insets.right = insets.bottom = 0;
            return insets;
        }
    }

    private boolean autoscrolls;
    public void setAutoscrolls(boolean autoscrolls) { this.autoscrolls = autoscrolls; }
    public boolean getAutoscrolls() { return autoscrolls; }

    private TransferHandler transferHandler;

    /**
     * Sets the {@code TransferHandler}, which provides support for transfer
     * of data into and out of this component via cut/copy/paste and drag
     * and drop. As on desktop, a drop target is installed unless the
     * application set its own.
     *
     * @since 1.4
     */
    public void setTransferHandler(TransferHandler newHandler) {
        TransferHandler oldHandler = transferHandler;
        transferHandler = newHandler;
        TransferHandler.installSwingDropTargetAsNecessary(this, newHandler);
        firePropertyChange("transferHandler", oldHandler, newHandler);
    }

    public TransferHandler getTransferHandler() { return transferHandler; }

    /**
     * Calculates a custom drop location for this type of component,
     * representing where a drop at the given point should insert data.
     * {@code null} means the plain point-only location.
     */
    TransferHandler.DropLocation dropLocationForPoint(java.awt.Point p) {
        return null;
    }

    /**
     * Called to set or clear the drop location during a DnD operation;
     * returns the state the next call is handed back.
     */
    Object setDropLocation(TransferHandler.DropLocation location, Object state, boolean forDrop) {
        return null;
    }

    /**
     * Called to indicate to this component that DnD is done; JTree cancels
     * its expand-on-hover timer here.
     */
    void dndDone() {
    }

    private JPopupMenu componentPopupMenu;
    public void setComponentPopupMenu(JPopupMenu menu) { this.componentPopupMenu = menu; }
    public JPopupMenu getComponentPopupMenu() { if (componentPopupMenu == null && inheritsPopupMenu && getParent() instanceof JComponent) return ((JComponent)getParent()).getComponentPopupMenu(); return componentPopupMenu; }

    @Override
    public void paint(java.awt.Graphics g) {
        if (getWidth() <= 0 || getHeight() <= 0) return;
        // As the JDK: paint into a copy so the foreground/font set here and anything the
        // component leaves on the graphics never reach the caller's next sibling.
        java.awt.Graphics co = getComponentGraphics(g).create();
        try {
            // ComponentUI.update fills an opaque component; a component nothing paints through
            // gets the same fill here, as the sidebar always had it.
            if (opaque && ui == null) {
                java.awt.Color saved = co.getColor();
                co.setColor(getBackground());
                co.fillRect(0, 0, getWidth(), getHeight());
                if (saved != null) co.setColor(saved);
            }
            if (printing) {
                printComponent(co);
                printBorder(co);
                printChildren(co);
            } else {
                paintComponent(co);
                paintBorder(co);
                paintChildren(co);
            }
        } finally {
            co.dispose();
        }
    }

    /**
     * Returns the graphics object used to paint this component: {@code g}
     * with the component's foreground and font set, as in the JDK.
     *
     * @param g the original {@code Graphics} object
     * @return a {@code Graphics} object configured for this component
     */
    protected java.awt.Graphics getComponentGraphics(java.awt.Graphics g) {
        configureGraphics(g);
        return g;
    }

    protected void paintComponent(java.awt.Graphics g) {
        if (ui != null) {
            // The JDK hands the delegate a scratch copy, so a UI that translates or
            // changes the clip cannot disturb paintBorder/paintChildren.
            java.awt.Graphics scratch = (g == null) ? null : g.create();
            try {
                ui.update(scratch, this);
            } finally {
                if (scratch != null) scratch.dispose();
            }
        }
    }

    protected void paintBorder(java.awt.Graphics g) {
        if (border != null) {
            border.paintBorder(this, g, 0, 0, getWidth(), getHeight());
        }
    }

    /** Host-side bridges so the Compose paint walker can invoke our protected paint hooks. */
    public final void hostPaintComponent(java.awt.Graphics g) {
        java.awt.Graphics co = getComponentGraphics(g.create());
        try {
            paintComponent(co);
        } finally {
            co.dispose();
        }
    }

    /**
     * What the JDK's getComponentGraphics does before painting: the delegates (BasicButtonUI,
     * BasicLabelUI) measure and draw text with the graphics' font, as on desktop.
     */
    private void configureGraphics(java.awt.Graphics g) {
        java.awt.Color fg = getForeground();
        if (fg != null) g.setColor(fg);
        java.awt.Font font = getFont();
        if (font != null) g.setFont(font);
    }
    public final void hostPaintBorder(java.awt.Graphics g) { paintBorder(g); }

    private static final int RESERVED_1                               = 15;

    private static final int RESERVED_2                               = 16;

    private static final int RESERVED_3                               = 17;

    private static final int RESERVED_4                               = 18;

    private static final int RESERVED_5                               = 19;

    private static final int RESERVED_6                               = 20;

    private static final int WRITE_OBJ_COUNTER_LAST                   = 21;

    /* --- Transitional java.awt.Component Support ---
     * The methods and fields in this section will migrate to
     * java.awt.Component in the next JDK release.
     */

    /**
     * Returns true if this component is lightweight, that is, if it doesn't
     * have a native window system peer.
     *
     * @return c instanceof JComponent || !(c instanceof Window || c instanceof Applet || c instanceof java.awt.Canvas);
    }

    /**
     * Returns the <code>Component</code>'s "visible rect rectangle" -  the
     * intersection of the visible rectangles for the component <code>c</code>
     * and all of its ancestors.  The return value is stored in
     * <code>visibleRect</code>.
     *
     * @param c  the component
     * @param visibleRect  a <code>Rectangle</code> computed as the
     *          intersection of all visible rectangles for the component
     *          <code>c</code> and all of its ancestors -- this is the
     *          return value for this method
     * @see #getVisibleRect
     */
    static final void computeVisibleRect(Component c, Rectangle visibleRect) {
        Container p = c.getParent();
        Rectangle bounds = c.getBounds();

        if (p == null || p instanceof Window || p instanceof Applet) {
            visibleRect.setBounds(0, 0, bounds.width, bounds.height);
        } else {
            computeVisibleRect(p, visibleRect);
            visibleRect.x -= bounds.x;
            visibleRect.y -= bounds.y;
            SwingUtilities.computeIntersection(0,0,bounds.width,bounds.height,visibleRect);
        }
    }

    /**
     * Returns the <code>Component</code>'s "visible rect rectangle" -  the
     * intersection of the visible rectangles for this component
     * and all of its ancestors.  The return value is stored in
     * <code>visibleRect</code>.
     *
     * @param visibleRect a <code>Rectangle</code> computed as the
     *          intersection of all visible rectangles for this
     *          component and all of its ancestors -- this is the return
     *          value for this method
     * @see #getVisibleRect
     */
    public void computeVisibleRect(Rectangle visibleRect) {
        computeVisibleRect(this, visibleRect);
    }

    /**
     * Returns the top-level ancestor of this component (either the
     * containing <code>Window</code> or <code>Applet</code>),
     * or <code>null</code> if this component has not
     * been added to any container.
     *
     * @return the top-level <code>Container</code> that this component is in,
     *          or <code>null</code> if not in any container
     */
    public Container getTopLevelAncestor() {
        for(Container p = this; p != null; p = p.getParent()) {
            if(p instanceof Window || p instanceof Applet) {
                return p;
            }
        }
        return null;
    }

    // The JDK counts nested writes here: compWriteObjectNotify() uninstalls the UI before a write and
    // writeObject() installs it again once the count is back to 0. The shadow never uninstalls a UI for
    // a write, so there is no write to count and nothing to install again: the count stays 0, and the
    // subclasses' writeObject() methods keep the JDK's text.
    static void setWriteObjCounter(JComponent comp, byte count) {
    }

    static byte getWriteObjCounter(JComponent comp) {
        return 0;
    }

    /**
     *  Returns true if the component is currently painting a tile.
     *  If this method returns true, paint will be called again for another
     *  tile. This method returns false if you are not painting a tile or
     *  if the last tile is painted.
     *  Use this method to keep some state you might need between tiles.
     *
     *  @return  true if the component is currently painting a tile,
     *          false otherwise
     */
    public boolean isPaintingTile() {
        // The host paints a component's whole dirty area in one pass; there are never tiles.
        return false;
    }

    /** Enables or disables diagnostic information about every graphics
      * operation performed within the component or one of its children.
      *
      * @param debugOptions  determines how the component should display
      *         the information;  one of the following options:
      * <ul>
      * <li>DebugGraphics.LOG_OPTION - causes a text message to be printed.
      * <li>DebugGraphics.FLASH_OPTION - causes the drawing to flash several
      * times.
      * <li>DebugGraphics.BUFFERED_OPTION - creates an
      *         <code>ExternalWindow</code> that displays the operations
      *         performed on the View's offscreen buffer.
      * <li>DebugGraphics.NONE_OPTION disables debugging.
      * <li>A value of 0 causes no changes to the debugging options.
      * </ul>
      * <code>debugOptions</code> is bitwise OR'd into the current value
      *
      * @beaninfo
      *   preferred: true
      *        enum: NONE_OPTION DebugGraphics.NONE_OPTION
      *              LOG_OPTION DebugGraphics.LOG_OPTION
      *              FLASH_OPTION DebugGraphics.FLASH_OPTION
      *              BUFFERED_OPTION DebugGraphics.BUFFERED_OPTION
      * description: Diagnostic options for graphics operations.
      */
    public void setDebugGraphicsOptions(int debugOptions) {
        DebugGraphics.setDebugOptions(this, debugOptions);
    }

    /** Returns the state of graphics debugging.
      *
      * @return a bitwise OR'd flag of zero or more of the following options:
      * <ul>
      * <li>DebugGraphics.LOG_OPTION - causes a text message to be printed.
      * <li>DebugGraphics.FLASH_OPTION - causes the drawing to flash several
      * times.
      * <li>DebugGraphics.BUFFERED_OPTION - creates an
      *         <code>ExternalWindow</code> that displays the operations
      *         performed on the View's offscreen buffer.
      * <li>DebugGraphics.NONE_OPTION disables debugging.
      * <li>A value of 0 causes no changes to the debugging options.
      * </ul>
      * @see #setDebugGraphicsOptions
      */
    public int getDebugGraphicsOptions() {
        return DebugGraphics.getDebugOptions(this);
    }

    /**
     * Returns true if debug information is enabled for this
     * <code>JComponent</code> or one of its parents.
     */
    int shouldDebugGraphics() {
        return DebugGraphics.shouldComponentDebug(this);
    }

    /**
     * Returns the <code>JRootPane</code> ancestor for this component.
     *
     * @return the <code>JRootPane</code> that contains this component,
     *          or <code>null</code> if no <code>JRootPane</code> is found
     */
    public JRootPane getRootPane() {
        return SwingUtilities.getRootPane(this);
    }



    /**
     * Processes any key events that the component itself
     * recognizes.  This is called after the focus
     * manager and any interested listeners have been
     * given a chance to steal away the event.  This
     * method is called only if the event has not
     * yet been consumed.  This method is called prior
     * to the keyboard UI logic.
     * <p>
     * This method is implemented to do nothing.  Subclasses would
     * normally override this method if they process some
     * key events themselves.  If the event is processed,
     * it should be consumed.
     */
    protected void processComponentKeyEvent(KeyEvent e) {
    }

    /** Overrides <code>processKeyEvent</code> to process events. **/
    protected void processKeyEvent(KeyEvent e) {
      boolean result;
      boolean shouldProcessKey;

      // This gives the key event listeners a crack at the event
      super.processKeyEvent(e);

      // give the component itself a crack at the event
      if (! e.isConsumed()) {
          processComponentKeyEvent(e);
      }

      shouldProcessKey = KeyboardState.shouldProcess(e);

      if(e.isConsumed()) {
        return;
      }

      if (shouldProcessKey && processKeyBindings(e, e.getID() ==
                                                 KeyEvent.KEY_PRESSED)) {
          e.consume();
      }
    }

    static final class IntVector {
        int array[] = null;
        int count = 0;
        int capacity = 0;

        int size() {
            return count;
        }

        int elementAt(int index) {
            return array[index];
        }

        void addElement(int value) {
            if (count == capacity) {
                capacity = (capacity + 2) * 2;
                int[] newarray = new int[capacity];
                if (count > 0) {
                    System.arraycopy(array, 0, newarray, 0, count);
                }
                array = newarray;
            }
            array[count++] = value;
        }

        void setElementAt(int value, int index) {
            array[index] = value;
        }
    }

    static class KeyboardState implements java.io.Serializable {
        private static final Object keyCodesKey =
            JComponent.KeyboardState.class;

        // Get the array of key codes from the AppContext.
        static IntVector getKeyCodeArray() {
            IntVector iv =
                (IntVector)SwingUtilities.appContextGet(keyCodesKey);
            if (iv == null) {
                iv = new IntVector();
                SwingUtilities.appContextPut(keyCodesKey, iv);
            }
            return iv;
        }

        static void registerKeyPressed(int keyCode) {
            IntVector kca = getKeyCodeArray();
            int count = kca.size();
            int i;
            for(i=0;i<count;i++) {
                if(kca.elementAt(i) == -1){
                    kca.setElementAt(keyCode, i);
                    return;
                }
            }
            kca.addElement(keyCode);
        }

        static void registerKeyReleased(int keyCode) {
            IntVector kca = getKeyCodeArray();
            int count = kca.size();
            int i;
            for(i=0;i<count;i++) {
                if(kca.elementAt(i) == keyCode) {
                    kca.setElementAt(-1, i);
                    return;
                }
            }
        }

        static boolean keyIsPressed(int keyCode) {
            IntVector kca = getKeyCodeArray();
            int count = kca.size();
            int i;
            for(i=0;i<count;i++) {
                if(kca.elementAt(i) == keyCode) {
                    return true;
                }
            }
            return false;
        }

        /**
         * Updates internal state of the KeyboardState and returns true
         * if the event should be processed further.
         */
        static boolean shouldProcess(KeyEvent e) {
            switch (e.getID()) {
            case KeyEvent.KEY_PRESSED:
                if (!keyIsPressed(e.getKeyCode())) {
                    registerKeyPressed(e.getKeyCode());
                }
                return true;
            case KeyEvent.KEY_RELEASED:
                // We are forced to process VK_PRINTSCREEN separately because
                // the Windows doesn't generate the key pressed event for
                // printscreen and it block the processing of key release
                // event for printscreen.
                if (keyIsPressed(e.getKeyCode()) || e.getKeyCode()==KeyEvent.VK_PRINTSCREEN) {
                    registerKeyReleased(e.getKeyCode());
                    return true;
                }
                return false;
            case KeyEvent.KEY_TYPED:
                return true;
            default:
                // Not a known KeyEvent type, bail.
                return false;
            }
      }
    }



    /* --- Transitional java.awt.Component Support ---
     * The methods and fields in this section will migrate to
     * java.awt.Component in the next JDK release.
     */

    /**
     * Returns true if this component is lightweight, that is, if it doesn't
     * have a native window system peer.
     *
     * @return true if this component is lightweight
     */
    public static boolean isLightweightComponent(Component c) {
        return c.isLightweight();
    }



    /**
     * Stores the bounds of this component into "return value"
     * <code>rv</code> and returns <code>rv</code>.
     * If <code>rv</code> is <code>null</code> a new <code>Rectangle</code>
     * is allocated.  This version of <code>getBounds</code> is useful
     * if the caller wants to avoid allocating a new <code>Rectangle</code>
     * object on the heap.
     *
     * @param rv the return value, modified to the component's bounds
     * @return <code>rv</code>; if <code>rv</code> is <code>null</code>
     *          return a newly created <code>Rectangle</code> with this
     *          component's bounds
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
     * Stores the x,y origin of this component into "return value"
     * <code>rv</code> and returns <code>rv</code>.
     * If <code>rv</code> is <code>null</code> a new <code>Point</code>
     * is allocated.  This version of <code>getLocation</code> is useful
     * if the caller wants to avoid allocating a new <code>Point</code>
     * object on the heap.
     *
     * @param rv the return value, modified to the component's location
     * @return <code>rv</code>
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
     * Returns true if this component tiles its children -- that is, if
     * it can guarantee that the children will not overlap.  The
     * repainting system is substantially more efficient in this
     * common case.  <code>JComponent</code> subclasses that can't make this
     * guarantee, such as <code>JLayeredPane</code>,
     * should override this method to return false.
     *
     * @return always returns true
     */
    public boolean isOptimizedDrawingEnabled() {
        return true;
    }

}
