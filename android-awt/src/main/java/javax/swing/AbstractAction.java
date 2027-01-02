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

import javax.swing.event.SwingPropertyChangeSupport;
import java.security.AccessController;
import sun.security.action.GetPropertyAction;

import java.awt.event.ActionEvent;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

public abstract class AbstractAction implements Action, Cloneable, Serializable {
    private static final long serialVersionUID = -1748743320228L;

    private static Boolean RECONFIGURE_ON_NULL;
    protected boolean enabled = true;
    private Map<String, Object> values = new HashMap<>();
    // Buttons built from this action (AbstractButton.setAction) listen here to follow
    // NAME/enabled/icon edits, as Swing's SwingPropertyChangeSupport does.
    private transient CopyOnWriteArrayList<PropertyChangeListener> listeners;

    public AbstractAction() {}
    public AbstractAction(String name) { putValue(NAME, name); }
    public AbstractAction(String name, Icon icon) { this(name); putValue(SMALL_ICON, icon); }

    @Override public Object getValue(String key) {
        if ("enabled".equals(key)) return enabled;
        return values.get(key);
    }

    @Override public void putValue(String key, Object newValue) {
        Object oldValue;
        if ("enabled".equals(key)) {
            if (!(newValue instanceof Boolean)) newValue = false;
            oldValue = enabled;
            enabled = (Boolean) newValue;
        } else {
            oldValue = newValue == null ? values.remove(key) : values.put(key, newValue);
        }
        firePropertyChange(key, oldValue, newValue);
    }

    @Override public boolean isEnabled() { return enabled; }
    @Override public void setEnabled(boolean b) {
        boolean old = enabled;
        if (old != b) {
            enabled = b;
            firePropertyChange("enabled", old, b);
        }
    }

    public Object[] getKeys() { return values.isEmpty() ? null : values.keySet().toArray(); }

    @Override public synchronized void addPropertyChangeListener(PropertyChangeListener l) {
        if (l == null) return;
        if (listeners == null) listeners = new CopyOnWriteArrayList<>();
        listeners.add(l);
    }
    @Override public synchronized void removePropertyChangeListener(PropertyChangeListener l) {
        if (listeners != null) listeners.remove(l);
    }
    public synchronized PropertyChangeListener[] getPropertyChangeListeners() {
        return listeners == null ? new PropertyChangeListener[0] : listeners.toArray(new PropertyChangeListener[0]);
    }

    protected void firePropertyChange(String propertyName, Object oldValue, Object newValue) {
        CopyOnWriteArrayList<PropertyChangeListener> ls = listeners;
        if (ls == null || ls.isEmpty() || (oldValue != null && newValue != null && oldValue.equals(newValue))) return;
        PropertyChangeEvent e = new PropertyChangeEvent(this, propertyName, oldValue, newValue);
        for (PropertyChangeListener l : ls) l.propertyChange(e);
    }

    @Override public abstract void actionPerformed(ActionEvent e);

    @Override public Object clone() throws CloneNotSupportedException {
        AbstractAction copy = (AbstractAction) super.clone();
        // Swing clones the key table but not the listeners.
        copy.values = new HashMap<>(values);
        copy.listeners = null;
        return copy;
    }

    /**
     * Whether or not to reconfigure all action properties from the
     * specified event.
     */
    static boolean shouldReconfigure(PropertyChangeEvent e) {
        if (e.getPropertyName() == null) {
            synchronized(AbstractAction.class) {
                if (RECONFIGURE_ON_NULL == null) {
                    RECONFIGURE_ON_NULL = Boolean.valueOf(
                        AccessController.doPrivileged(new GetPropertyAction(
                        "swing.actions.reconfigureOnNull", "false")));
                }
                return RECONFIGURE_ON_NULL;
            }
        }
        return false;
    }

    /**
     * Sets the enabled state of a component from an Action.
     *
     * @param c the Component to set the enabled state on
     * @param a the Action to set the enabled state from, may be null
     */
    static void setEnabledFromAction(JComponent c, Action a) {
        c.setEnabled((a != null) ? a.isEnabled() : true);
    }

    /**
     * Sets the tooltip text of a component from an Action.
     *
     * @param c the Component to set the tooltip text on
     * @param a the Action to set the tooltip text from, may be null
     */
    static void setToolTipTextFromAction(JComponent c, Action a) {
        c.setToolTipText(a != null ?
                         (String)a.getValue(Action.SHORT_DESCRIPTION) : null);
    }

    static boolean hasSelectedKey(Action a) {
        return (a != null && a.getValue(Action.SELECTED_KEY) != null);
    }

    static boolean isSelected(Action a) {
        return Boolean.TRUE.equals(a.getValue(Action.SELECTED_KEY));
    }


    /**
     * If any <code>PropertyChangeListeners</code> have been registered, the
     * <code>changeSupport</code> field describes them.
     */
    protected SwingPropertyChangeSupport changeSupport;
}
