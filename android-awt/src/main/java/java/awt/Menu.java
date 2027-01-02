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

import javax.accessibility.Accessible;
import javax.accessibility.AccessibleContext;
import javax.accessibility.AccessibleRole;
public class Menu extends MenuItem implements MenuContainer, Accessible {
    private final java.util.List<MenuItem> items = new java.util.ArrayList<>();
    private final boolean tearOff;
    public Menu() { this(""); }
    public Menu(String label) { this(label, false); }
    public Menu(String label, boolean tearOff) { super(label); this.tearOff = tearOff; }
    private static int nameCounter = 0;
    @Override String constructComponentName() { synchronized (Menu.class) { return "menu" + nameCounter++; } }
    public boolean isTearOff() { return tearOff; }
    public MenuItem add(MenuItem item) { insert(item, items.size()); return item; }
    public void add(String label) { add(new MenuItem(label)); }
    public void addSeparator() { add("-"); }
    public void insert(MenuItem item, int index) {
        if (index < 0) throw new IllegalArgumentException("negative index");
        if (item == null) throw new NullPointerException("item");
        for (MenuContainer ancestor = this; ancestor instanceof Menu; ancestor = ((Menu) ancestor).getParent())
            if (ancestor == item) throw new IllegalArgumentException("menu cycle");
        if (item.parent != null) item.parent.remove(item);
        items.add(Math.min(index, items.size()), item); item.parent = this;
    }
    public void insert(String label, int index) { insert(new MenuItem(label), index); }
    public void insertSeparator(int index) { insert("-", index); }
    public int getItemCount() { return items.size(); }
    public int countItems() { return getItemCount(); }
    public MenuItem getItem(int index) { return items.get(index); }
    public void remove(int index) { MenuItem item = items.remove(index); item.parent = null; }
    @Override public void remove(MenuComponent item) { if (items.remove(item)) item.parent = null; }
    public void removeAll() { for (MenuItem item : items) item.parent = null; items.clear(); }
    /** There is no native menu peer on Android; the menu is realized as a Swing popup when shown. */
    public void addNotify() {}
    @Override public String paramString() { return super.paramString() + ",tearOff=" + tearOff + ",isHelpMenu=" + (getParent() instanceof MenuBar && ((MenuBar) getParent()).getHelpMenu() == this); }
    void fill(javax.swing.JPopupMenu popup) {
        for (MenuItem item : new java.util.ArrayList<>(items)) {
            if ("-".equals(item.getLabel())) popup.addSeparator(); else popup.add(item.swingItem());
        }
    }
    @Override javax.swing.JMenuItem swingItem() {
        javax.swing.JMenu menu = new javax.swing.JMenu(getLabel()); configure(menu); fill(menu.getPopupMenu()); return menu;
    }

/////////////////
// Accessibility support
////////////////

    /**
     * Gets the AccessibleContext associated with this Menu.
     * For menus, the AccessibleContext takes the form of an
     * AccessibleAWTMenu.
     * A new AccessibleAWTMenu instance is created if necessary.
     *
     * @return an AccessibleAWTMenu that serves as the
     *         AccessibleContext of this Menu
     * @since 1.3
     */
    public AccessibleContext getAccessibleContext() {
        if (accessibleContext == null) {
            accessibleContext = new AccessibleAWTMenu();
        }
        return accessibleContext;
    }

    /**
     * Inner class of Menu used to provide default support for
     * accessibility.  This class is not meant to be used directly by
     * application developers, but is instead meant only to be
     * subclassed by menu component developers.
     * <p>
     * This class implements accessibility support for the
     * <code>Menu</code> class.  It provides an implementation of the
     * Java Accessibility API appropriate to menu user-interface elements.
     * @since 1.3
     */
    protected class AccessibleAWTMenu extends AccessibleAWTMenuItem
    {
        /*
         * JDK 1.3 serialVersionUID
         */
        private static final long serialVersionUID = 5228160894980069094L;

        /**
         * Get the role of this object.
         *
         * @return an instance of AccessibleRole describing the role of the
         * object
         */
        public AccessibleRole getAccessibleRole() {
            return AccessibleRole.MENU;
        }

    }
}
