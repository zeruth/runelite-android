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

import javax.accessibility.Accessible;
import javax.accessibility.AccessibleContext;
import javax.accessibility.AccessibleRole;

/**
 * The AWT menu bar of a {@link Frame}. The Android host has no native menu bar, so a
 * bar set on a frame keeps its menus and shortcuts for callers to query but is not drawn;
 * Swing's {@code JMenuBar} is the rendered equivalent.
 */
public class MenuBar extends MenuComponent implements MenuContainer, Accessible {
    private static final long serialVersionUID = -4930327919388951260L;

    private final java.util.Vector<Menu> menus = new java.util.Vector<>();
    private Menu helpMenu;

    private static int nameCounter = 0;

    public MenuBar() {
    }

    /** The JDK's generated name of an unnamed bar: "menubar0", "menubar1", ... */
    @Override
    String constructComponentName() {
        synchronized (MenuBar.class) {
            return "menubar" + nameCounter++;
        }
    }

    /** Deliberate no-op: there is no native menu bar peer to create. */
    public void addNotify() {
    }

    @Override
    public void removeNotify() {
    }

    public Menu getHelpMenu() {
        return helpMenu;
    }

    public void setHelpMenu(Menu m) {
        synchronized (menus) {
            if (helpMenu == m) return;
            if (helpMenu != null) remove(helpMenu);
            helpMenu = m;
            if (m != null) {
                if (m.parent != this) add(m);
            }
        }
    }

    public Menu add(Menu m) {
        synchronized (menus) {
            if (m.parent != null) m.parent.remove(m);
            m.parent = this;
            menus.addElement(m);
            return m;
        }
    }

    public void remove(int index) {
        synchronized (menus) {
            Menu m = menus.elementAt(index);
            menus.removeElementAt(index);
            m.parent = null;
            if (helpMenu == m) helpMenu = null;
        }
    }

    @Override
    public void remove(MenuComponent m) {
        synchronized (menus) {
            int index = menus.indexOf(m);
            if (index >= 0) remove(index);
        }
    }

    public int getMenuCount() {
        return menus.size();
    }

    /** @deprecated As of JDK 1.1, replaced by {@link #getMenuCount}. */
    @Deprecated
    public int countMenus() {
        return getMenuCount();
    }

    public Menu getMenu(int i) {
        return menus.elementAt(i);
    }

    /** The shortcuts of every enabled item, in menu order, as the JDK enumerates them. */
    public synchronized java.util.Enumeration<MenuShortcut> shortcuts() {
        java.util.Vector<MenuShortcut> shortcuts = new java.util.Vector<>();
        for (Menu menu : new java.util.ArrayList<>(menus)) collectShortcuts(menu, shortcuts);
        return shortcuts.elements();
    }

    private static void collectShortcuts(Menu menu, java.util.Vector<MenuShortcut> out) {
        for (int i = 0; i < menu.getItemCount(); i++) {
            MenuItem item = menu.getItem(i);
            if (item instanceof Menu) {
                collectShortcuts((Menu) item, out);
            } else if (item.isEnabled() && item.getShortcut() != null) {
                out.addElement(item.getShortcut());
            }
        }
    }

    public MenuItem getShortcutMenuItem(MenuShortcut s) {
        for (Menu menu : new java.util.ArrayList<>(menus)) {
            MenuItem found = shortcutItem(menu, s);
            if (found != null) return found;
        }
        return null;
    }

    private static MenuItem shortcutItem(Menu menu, MenuShortcut s) {
        if (!menu.isEnabled()) return null;
        for (int i = 0; i < menu.getItemCount(); i++) {
            MenuItem item = menu.getItem(i);
            if (item instanceof Menu) {
                MenuItem found = shortcutItem((Menu) item, s);
                if (found != null) return found;
            } else if (item.isEnabled() && s != null && s.equals(item.getShortcut())) {
                return item;
            }
        }
        return null;
    }

    public void deleteShortcut(MenuShortcut s) {
        MenuItem item = getShortcutMenuItem(s);
        if (item != null) item.deleteShortcut();
    }

/////////////////
// Accessibility support
////////////////

    /**
     * Gets the AccessibleContext associated with this MenuBar.
     * For menu bars, the AccessibleContext takes the form of an
     * AccessibleAWTMenuBar.
     * A new AccessibleAWTMenuBar instance is created if necessary.
     *
     * @return an AccessibleAWTMenuBar that serves as the
     *         AccessibleContext of this MenuBar
     * @since 1.3
     */
    public AccessibleContext getAccessibleContext() {
        if (accessibleContext == null) {
            accessibleContext = new AccessibleAWTMenuBar();
        }
        return accessibleContext;
    }

    /**
     * Inner class of MenuBar used to provide default support for
     * accessibility.  This class is not meant to be used directly by
     * application developers, but is instead meant only to be
     * subclassed by menu component developers.
     * <p>
     * This class implements accessibility support for the
     * <code>MenuBar</code> class.  It provides an implementation of the
     * Java Accessibility API appropriate to menu bar user-interface elements.
     * @since 1.3
     */
    protected class AccessibleAWTMenuBar extends AccessibleAWTMenuComponent
    {
        /*
         * JDK 1.3 serialVersionUID
         */
        private static final long serialVersionUID = -8577604491830083815L;

        /**
         * Get the role of this object.
         *
         * @return an instance of AccessibleRole describing the role of the
         * object
         * @since 1.4
         */
        public AccessibleRole getAccessibleRole() {
            return AccessibleRole.MENU_BAR;
        }

    }
}
