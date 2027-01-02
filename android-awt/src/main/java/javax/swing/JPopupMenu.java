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

import javax.swing.plaf.basic.BasicComboPopup;
import javax.accessibility.AccessibleState;
import javax.accessibility.AccessibleSelection;
import javax.accessibility.Accessible;
import javax.accessibility.AccessibleContext;
import javax.accessibility.AccessibleRole;
import java.beans.PropertyChangeListener;
import java.beans.PropertyChangeEvent;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GraphicsConfiguration;
import java.awt.GraphicsEnvironment;
import java.awt.Insets;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Toolkit;
import javax.swing.event.PopupMenuListener;

public class JPopupMenu extends JComponent implements javax.accessibility.Accessible, MenuElement {
    private static final String uiClassID = "PopupMenuUI";
    public javax.swing.plaf.PopupMenuUI getUI() { return (javax.swing.plaf.PopupMenuUI) ui; }
    public void setUI(javax.swing.plaf.PopupMenuUI ui) { super.setUI(ui); }
    public String getUIClassID() { return uiClassID; }

    public javax.accessibility.AccessibleContext getAccessibleContext() {
        if (accessibleContext == null) {
            accessibleContext = new AccessibleJPopupMenu();
        }
        return accessibleContext;
    }

    /**
     * This class implements accessibility support for the
     * <code>JPopupMenu</code> class.  It provides an implementation of the
     * Java Accessibility API appropriate to popup menu user-interface
     * elements.
     */
    @SuppressWarnings("serial")
    protected class AccessibleJPopupMenu extends AccessibleJComponent
        implements PropertyChangeListener {

        /**
         * AccessibleJPopupMenu constructor
         *
         * @since 1.5
         */
        protected AccessibleJPopupMenu() {
            JPopupMenu.this.addPropertyChangeListener(this);
        }

        /**
         * Get the role of this object.
         *
         * @return an instance of AccessibleRole describing the role of
         * the object
         */
        public AccessibleRole getAccessibleRole() {
            return AccessibleRole.POPUP_MENU;
        }

        /**
         * This method gets called when a bound property is changed.
         * @param e A <code>PropertyChangeEvent</code> object describing
         * the event source and the property that has changed. Must not be null.
         *
         * @throws NullPointerException if the parameter is null.
         * @since 1.5
         */
        public void propertyChange(PropertyChangeEvent e) {
            String propertyName = e.getPropertyName();
            if (propertyName == "visible") {
                if (e.getOldValue() == Boolean.FALSE &&
                    e.getNewValue() == Boolean.TRUE) {
                    handlePopupIsVisibleEvent(true);

                } else if (e.getOldValue() == Boolean.TRUE &&
                           e.getNewValue() == Boolean.FALSE) {
                    handlePopupIsVisibleEvent(false);
                }
            }
        }

        /*
         * Handles popup "visible" PropertyChangeEvent
         */
        private void handlePopupIsVisibleEvent(boolean visible) {
            if (visible) {
                // notify listeners that the popup became visible
                firePropertyChange(ACCESSIBLE_STATE_PROPERTY,
                                   null, AccessibleState.VISIBLE);
                // notify listeners that a popup list item is selected
                fireActiveDescendant();
            } else {
                // notify listeners that the popup became hidden
                firePropertyChange(ACCESSIBLE_STATE_PROPERTY,
                                   AccessibleState.VISIBLE, null);
            }
        }

        /*
         * Fires AccessibleActiveDescendant PropertyChangeEvent to notify listeners
         * on the popup menu invoker that a popup list item has been selected
         */
        private void fireActiveDescendant() {
            if (JPopupMenu.this instanceof BasicComboPopup) {
                // get the popup list
                JList<?> popupList = ((BasicComboPopup)JPopupMenu.this).getList();
                if (popupList == null) {
                    return;
                }

                // get the first selected item
                AccessibleContext ac = popupList.getAccessibleContext();
                AccessibleSelection selection = ac.getAccessibleSelection();
                if (selection == null) {
                    return;
                }
                Accessible a = selection.getAccessibleSelection(0);
                if (a == null) {
                    return;
                }
                AccessibleContext selectedItem = a.getAccessibleContext();

                // fire the event with the popup invoker as the source.
                if (selectedItem != null && invoker != null) {
                    AccessibleContext invokerContext = invoker.getAccessibleContext();
                    if (invokerContext != null) {
                        // Check invokerContext because Component.getAccessibleContext
                        // returns null. Classes that extend Component are responsible
                        // for returning a non-null AccessibleContext.
                        invokerContext.firePropertyChange(
                            ACCESSIBLE_ACTIVE_DESCENDANT_PROPERTY,
                            null, selectedItem);
                    }
                }
            }
        }
    }
    private static final long serialVersionUID = 1L;

    public static class Separator extends JSeparator {
        private static final long serialVersionUID = 1L;
        public Separator() { super(SwingConstants.HORIZONTAL); }
        public String getUIClassID() { return "PopupMenuSeparatorUI"; }
    }

    private Component invoker;
    private final java.util.List<PopupMenuListener> popupListeners = new java.util.ArrayList<>();
    private static final ThreadLocal<JPopupMenu> shownPopup = new ThreadLocal<>();

    /** Android panel host consumes menus opened by plugin mouse listeners. */
    public static JPopupMenu takeShownPopupMenu() {
        JPopupMenu menu = shownPopup.get();
        shownPopup.remove();
        return menu;
    }

    public JPopupMenu() {
        setFocusTraversalKeysEnabled(false);
        updateUI();
        // Hidden without our setVisible: it fires popup events and walks the selected path,
        // which a subclass (BasicComboPopup) cannot take before its own constructor has run.
        super.hide();
    }

    /** Resets the UI property to a value from the current look and feel. */
    public void updateUI() {
        setUI((javax.swing.plaf.PopupMenuUI) UIManager.getUI(this));
    }

    public JPopupMenu(String label) { this();setLabel(label); }

    public JMenuItem add(JMenuItem item) { if (item != null) super.add(item); return item; }
    public JMenuItem add(String s) { JMenuItem it = new JMenuItem(s); super.add(it); return it; }
    public JMenuItem add(Action a) { JMenuItem it = createActionComponent(a); it.setAction(a); super.add(it); return it; }
    public void addSeparator() { super.add(new Separator()); }
    public void insert(Action a, int index) { JMenuItem it = createActionComponent(a); it.setAction(a); insert(it, index); }
    public void insert(Component c, int index) { super.add(c, index); }
    @Override public void removeAll() { super.removeAll(); }

    /**
     * As in 8u: the popup's screen location is the invoker's screen origin plus (x, y), moved
     * back inside the host screen bounds. The panel host takes the shown menu through
     * {@link #takeShownPopupMenu} and presents its items itself.
     */
    public void show(Component invoker, int x, int y) {
        setInvoker(invoker);
        long lx = x;
        long ly = y;
        if (invoker != null) {
            Point origin = invoker.getLocationOnScreen();
            lx += origin.x;
            ly += origin.y;
        }
        desiredLocationX = (int) Math.max(Integer.MIN_VALUE, Math.min(Integer.MAX_VALUE, lx));
        desiredLocationY = (int) Math.max(Integer.MIN_VALUE, Math.min(Integer.MAX_VALUE, ly));
        setVisible(true);
        shownPopup.set(this);
        placeOnScreen();
    }

    private int desiredLocationX, desiredLocationY;

    /** Screen coordinates, as in 8u: moves an open popup at once. */
    @Override
    public void setLocation(int x, int y) {
        desiredLocationX = x;
        desiredLocationY = y;
        if (isVisible()) placeOnScreen();
    }

    private void placeOnScreen() {
        Dimension d = getPreferredSize();
        Dimension size = new Dimension(Math.max(80, d.width), Math.max(20, d.height));
        Point p = adjustPopupLocationToFitScreen(desiredLocationX, desiredLocationY, size);
        setBounds(p.x, p.y, size.width, size.height);
        doLayout();
        repaint();
    }

    private static final boolean popupPositionFixDisabled =
        "false".equals(System.getProperty("javax.swing.adjustPopupLocationToFit", ""));

    /** 8u adjustPopupLocationToFitScreen, against the host screen and its insets. */
    Point adjustPopupLocationToFitScreen(int xPosition, int yPosition, Dimension popupSize) {
        Point popupLocation = new Point(xPosition, yPosition);
        if (popupPositionFixDisabled) return popupLocation;
        GraphicsConfiguration gc = invoker != null ? invoker.getGraphicsConfiguration() : getGraphicsConfiguration();
        Rectangle scrBounds = gc != null ? gc.getBounds() : new Rectangle(Toolkit.getDefaultToolkit().getScreenSize());
        if (gc != null) {
            Insets insets = screenInsets(gc);
            scrBounds.x += insets.left;
            scrBounds.y += insets.top;
            scrBounds.width -= insets.left + insets.right;
            scrBounds.height -= insets.top + insets.bottom;
        }
        long popupRightX = (long) popupLocation.x + (long) popupSize.width;
        long popupBottomY = (long) popupLocation.y + (long) popupSize.height;
        int scrRightX = scrBounds.x + scrBounds.width;
        int scrBottomY = scrBounds.y + scrBounds.height;
        if (popupRightX > (long) scrRightX) popupLocation.x = scrRightX - popupSize.width;
        if (popupBottomY > (long) scrBottomY) popupLocation.y = scrBottomY - popupSize.height;
        if (popupLocation.x < scrBounds.x) popupLocation.x = scrBounds.x;
        if (popupLocation.y < scrBounds.y) popupLocation.y = scrBounds.y;
        return popupLocation;
    }

    /**
     * The screen insets of {@code gc}. A headless environment has none: the shadow's toolkit
     * reports zero there, and a headless JDK toolkit would throw HeadlessException instead.
     */
    static Insets screenInsets(GraphicsConfiguration gc) {
        if (GraphicsEnvironment.isHeadless()) return new Insets(0, 0, 0, 0);
        return Toolkit.getDefaultToolkit().getScreenInsets(gc);
    }

    /** 8u's two-argument form, sized by the popup's preferred size. */
    Point adjustPopupLocationToFitScreen(int xPosition, int yPosition) {
        return adjustPopupLocationToFitScreen(xPosition, yPosition, getPreferredSize());
    }

    /** 8u: the popup at the root of a cascade of submenu popups. */
    JPopupMenu getRootPopupMenu() {
        JPopupMenu mp = this;
        while (mp != null && !mp.isPopupMenu() && mp.getInvoker() != null
                && mp.getInvoker().getParent() instanceof JPopupMenu) {
            mp = (JPopupMenu) mp.getInvoker().getParent();
        }
        return mp;
    }

    /** 8u: whether {@code popup} opens, directly or deeper, from a menu in this popup. */
    boolean isSubPopupMenu(JPopupMenu popup) {
        for (Component comp : getComponents()) {
            if (comp instanceof JMenu) {
                JPopupMenu subPopup = ((JMenu) comp).getPopupMenu();
                if (subPopup == popup || subPopup.isSubPopupMenu(popup)) return true;
            }
        }
        return false;
    }

    /** As in 8u, a popup has no settable margin: the space between its border and its items is zero. */
    public Insets getMargin() { return new Insets(0, 0, 0, 0); }

    /** Lays the open popup out again at its preferred size. */
    public void pack() {
        if (isVisible()) {
            placeOnScreen();
            firePropertyChange("popupSize", null, new Dimension(getSize()));
        }
    }

    public void setPopupSize(Dimension d) {
        Dimension old = getPreferredSize();
        setPreferredSize(d);
        if (isVisible() && !old.equals(getPreferredSize())) placeOnScreen();
    }

    public void setPopupSize(int width, int height) { setPopupSize(new Dimension(width, height)); }

    public int getComponentIndex(Component c) {
        int n = getComponentCount();
        for (int i = 0; i < n; i++) {
            if (getComponent(i) == c) return i;
        }
        return -1;
    }

    /** @deprecated replaced by {@link java.awt.Container#getComponent(int)} */
    @Deprecated
    public Component getComponentAtIndex(int i) { return getComponent(i); }

    private SingleSelectionModel selectionModel = new DefaultSingleSelectionModel();
    public SingleSelectionModel getSelectionModel() { return selectionModel; }
    public void setSelectionModel(SingleSelectionModel model) {
        SingleSelectionModel old = selectionModel;
        selectionModel = model;
        firePropertyChange("selectionModel", old, model);
    }
    public void setSelected(Component sel) { selectionModel.setSelectedIndex(getComponentIndex(sel)); }

    /** BasicPopupMenuUI.isPopupTrigger: a right-button release. */
    public boolean isPopupTrigger(java.awt.event.MouseEvent e) {
        return getUI().isPopupTrigger(e);
    }

    public Component getInvoker() { return invoker; }
    public void setInvoker(Component invoker) {
        Component old = this.invoker;
        this.invoker = invoker;
        firePropertyChange("invoker", old, invoker);
    }
    private String label;
    public void setLabel(String label) { String old=this.label;this.label=label;firePropertyChange("label",old,label); }
    public String getLabel() { return label; }
    public java.awt.Component getComponent() { return this; }

    /** As in 8u: a menu's popup opens and closes with the selected path; a context popup closes. */
    public void menuSelectionChanged(boolean included) {
        if (invoker instanceof JMenu) ((JMenu) invoker).setPopupMenuVisible(included);
        if (isPopupMenu() && !included) setVisible(false);
    }

    private boolean isPopupMenu() { return invoker != null && !(invoker instanceof JMenu); }

    /** As in 8u, a popup takes no mouse action of its own; the manager routes to its items. */
    public void processMouseEvent(java.awt.event.MouseEvent event, MenuElement path[], MenuSelectionManager manager) {}

    public void processKeyEvent(java.awt.event.KeyEvent e, MenuElement path[], MenuSelectionManager manager) {
        javax.swing.event.MenuKeyEvent mke = new javax.swing.event.MenuKeyEvent(e.getComponent(), e.getID(),
                e.getWhen(), e.getModifiers(), e.getKeyCode(), e.getKeyChar(), path, manager);
        processMenuKeyEvent(mke);
        if (mke.isConsumed()) {
            e.consume();
        }
    }

    private void processMenuKeyEvent(javax.swing.event.MenuKeyEvent e) {
        Object[] listeners = listenerList.getListenerList();
        for (int i = listeners.length - 2; i >= 0; i -= 2) {
            if (listeners[i] == javax.swing.event.MenuKeyListener.class) {
                javax.swing.event.MenuKeyListener l = (javax.swing.event.MenuKeyListener) listeners[i + 1];
                switch (e.getID()) {
                case java.awt.event.KeyEvent.KEY_PRESSED: l.menuKeyPressed(e); break;
                case java.awt.event.KeyEvent.KEY_RELEASED: l.menuKeyReleased(e); break;
                case java.awt.event.KeyEvent.KEY_TYPED: l.menuKeyTyped(e); break;
                default: break;
                }
            }
        }
    }

    public void addMenuKeyListener(javax.swing.event.MenuKeyListener l) {
        listenerList.add(javax.swing.event.MenuKeyListener.class, l);
    }

    public void removeMenuKeyListener(javax.swing.event.MenuKeyListener l) {
        listenerList.remove(javax.swing.event.MenuKeyListener.class, l);
    }

    public javax.swing.event.MenuKeyListener[] getMenuKeyListeners() {
        return listenerList.getListeners(javax.swing.event.MenuKeyListener.class);
    }
    public void addPopupMenuListener(PopupMenuListener l) { if (l != null) popupListeners.add(l); }
    public void removePopupMenuListener(PopupMenuListener l) { popupListeners.remove(l); }
    public PopupMenuListener[] getPopupMenuListeners() { return popupListeners.toArray(new PopupMenuListener[0]); }

    // Listeners are notified last-added first, as EventListenerList dispatch is in 8u.
    protected void firePopupMenuWillBecomeVisible() {
        javax.swing.event.PopupMenuEvent event = new javax.swing.event.PopupMenuEvent(this);
        PopupMenuListener[] listeners = getPopupMenuListeners();
        for (int i = listeners.length - 1; i >= 0; i--) listeners[i].popupMenuWillBecomeVisible(event);
    }

    protected void firePopupMenuWillBecomeInvisible() {
        javax.swing.event.PopupMenuEvent event = new javax.swing.event.PopupMenuEvent(this);
        PopupMenuListener[] listeners = getPopupMenuListeners();
        for (int i = listeners.length - 1; i >= 0; i--) listeners[i].popupMenuWillBecomeInvisible(event);
    }

    protected void firePopupMenuCanceled() {
        javax.swing.event.PopupMenuEvent event = new javax.swing.event.PopupMenuEvent(this);
        PopupMenuListener[] listeners = getPopupMenuListeners();
        for (int i = listeners.length - 1; i >= 0; i--) listeners[i].popupMenuCanceled(event);
    }

    @Override public void setVisible(boolean visible) {
        if (visible == isVisible()) return;
        MenuSelectionManager manager = MenuSelectionManager.defaultManager();
        if (!visible) {
            getSelectionModel().clearSelection();
        } else if (isPopupMenu()) {
            // 8u: a context popup roots its own selected path before it shows, which is what
            // routes key events to its items and lets hiding it clear the path below.
            manager.setSelectedPath(new MenuElement[] {this});
        }
        if (visible) firePopupMenuWillBecomeVisible();
        else firePopupMenuWillBecomeInvisible();
        // Not super.setVisible: that comes back through a hide() a subclass (BasicComboPopup) overrides.
        if (visible) super.show(); else super.hide();
        if (visible) return;
        // 8u: a context popup going away ends the menu selection it was part of.
        if (isPopupMenu() && manager.isComponentPartOfCurrentMenu(this)) {
            manager.clearSelectedPath();
        } else if (invoker instanceof JMenu) {
            closeMenuPath(manager);
        }
    }

    /**
     * A menu's popup hidden outside the manager (the host dismissing it, or a direct
     * {@code setVisible(false)}) takes its menu, and anything opened below it, off the selected
     * path, so the menu is deselected and its bar index cleared as when the manager closes it.
     * When the manager is the one hiding it the popup is already off the path and nothing happens.
     */
    private void closeMenuPath(MenuSelectionManager manager) {
        MenuElement[] path = manager.getSelectedPath();
        for (int i = 1; i < path.length; i++) {
            if (path[i] == this && path[i - 1] == invoker) {
                MenuElement[] kept = new MenuElement[i - 1];
                System.arraycopy(path, 0, kept, 0, kept.length);
                // A bar with no open menu is no selection; a context popup above stays open.
                if (kept.length == 0 || kept.length == 1 && kept[0] instanceof JMenuBar) {
                    manager.clearSelectedPath();
                } else {
                    manager.setSelectedPath(kept);
                }
                return;
            }
        }
    }
    private boolean paintBorder = true;
    public boolean isBorderPainted() { return paintBorder; }
    public void setBorderPainted(boolean b) { paintBorder = b; repaint(); }
    @Override protected void paintBorder(java.awt.Graphics g) { if (isBorderPainted()) super.paintBorder(g); }
    private boolean lightWeightPopupEnabled = defaultLightWeightPopupEnabled;
    public boolean isLightWeightPopupEnabled() { return lightWeightPopupEnabled; }
    public void setLightWeightPopupEnabled(boolean enabled) { lightWeightPopupEnabled = enabled; }

    private static boolean defaultLightWeightPopupEnabled = true;
    public static void setDefaultLightWeightPopupEnabled(boolean aFlag) { defaultLightWeightPopupEnabled = aFlag; }
    public static boolean getDefaultLightWeightPopupEnabled() { return defaultLightWeightPopupEnabled; }

    // The menu's sub-elements are its MenuElement children (JMenuItem/JMenu); plain
    // Components (e.g. Separator) are excluded, matching real Swing. quest-helper uses
    // getSubElements().length to decide whether a right-click menu has any entries.
    public MenuElement[] getSubElements() {
        java.util.List<MenuElement> items = new java.util.ArrayList<>();
        for (java.awt.Component c : getComponents()) {
            if (c instanceof MenuElement) items.add((MenuElement) c);
        }
        return items.toArray(new MenuElement[0]);
    }


    /**
     * Factory method which creates the <code>JMenuItem</code> for
     * <code>Actions</code> added to the <code>JPopupMenu</code>.
     *
     * @param a the <code>Action</code> for the menu item to be added
     * @return the new menu item
     * @see Action
     *
     * @since 1.3
     */
    protected JMenuItem createActionComponent(Action a) {
        JMenuItem mi = new JMenuItem() {
            protected PropertyChangeListener createActionPropertyChangeListener(Action a) {
                PropertyChangeListener pcl = createActionChangeListener(this);
                if (pcl == null) {
                    pcl = super.createActionPropertyChangeListener(a);
                }
                return pcl;
            }
        };
        mi.setHorizontalTextPosition(JButton.TRAILING);
        mi.setVerticalTextPosition(JButton.CENTER);
        return mi;
    }


    /**
     * Returns a properly configured <code>PropertyChangeListener</code>
     * which updates the control as changes to the <code>Action</code> occur.
     */
    protected PropertyChangeListener createActionChangeListener(JMenuItem b) {
        return b.createActionPropertyChangeListener0(b.getAction());
    }
}
