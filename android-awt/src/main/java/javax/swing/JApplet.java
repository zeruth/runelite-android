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

import java.applet.Applet;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics;
import java.awt.LayoutManager;

/**
 * An extended version of {@code java.applet.Applet} that adds support for the
 * Swing component architecture: a single {@link JRootPane} child, with
 * children, layout and removal forwarded to its content pane while root pane
 * checking is enabled.
 */
public class JApplet extends Applet implements RootPaneContainer {
    private static final long serialVersionUID = 1L;

    /**
     * @see #getRootPane
     * @see #setRootPane
     */
    protected JRootPane rootPane;

    /** The <code>TransferHandler</code> for this top-level. */
    private TransferHandler transferHandler;

    /**
     * If true then calls to {@code add} and {@code setLayout} will be forwarded
     * to the {@code contentPane}. This is initially false, but is set to true
     * when the {@code JApplet} is constructed.
     */
    protected boolean rootPaneCheckingEnabled = false;

    /**
     * Creates a swing applet instance, with a {@code BorderLayout} holding its
     * root pane.
     */
    public JApplet() {
        super();
        setForeground(Color.black);
        setBackground(Color.white);
        setLayout(new BorderLayout());
        setRootPane(createRootPane());
        setRootPaneCheckingEnabled(true);
    }

    /**
     * Called by the constructor methods to create the default rootPane.
     *
     * @return the new root pane
     */
    protected JRootPane createRootPane() {
        JRootPane rp = new JRootPane();
        rp.setOpaque(true);
        return rp;
    }

    /**
     * Just calls {@code paint(g)}. This method was overridden to prevent an
     * unnecessary call to clear the background.
     */
    @Override
    public void update(Graphics g) {
        paint(g);
    }

    /**
     * Sets the menubar for this applet.
     *
     * @param menuBar the menubar being placed in the applet
     */
    public void setJMenuBar(JMenuBar menuBar) {
        getRootPane().setJMenuBar(menuBar);
    }

    /**
     * Returns the menubar set on this applet.
     *
     * @return the menubar
     */
    public JMenuBar getJMenuBar() {
        return getRootPane().getJMenuBar();
    }

    /**
     * Returns whether calls to {@code add} and {@code setLayout} are forwarded
     * to the {@code contentPane}.
     *
     * @return true if {@code add} and {@code setLayout} are forwarded
     */
    protected boolean isRootPaneCheckingEnabled() {
        return rootPaneCheckingEnabled;
    }

    /**
     * Sets whether calls to {@code add} and {@code setLayout} are forwarded to
     * the {@code contentPane}.
     *
     * @param enabled true if {@code add} and {@code setLayout} are forwarded
     */
    protected void setRootPaneCheckingEnabled(boolean enabled) {
        rootPaneCheckingEnabled = enabled;
    }

    // The shadow Container has no addImpl, so each add overload forwards itself.
    @Override
    public Component add(Component comp) {
        if (isRootPaneCheckingEnabled()) {
            return getContentPane().add(comp);
        }
        return super.add(comp);
    }

    @Override
    public Component add(Component comp, int index) {
        if (isRootPaneCheckingEnabled()) {
            return getContentPane().add(comp, index);
        }
        return super.add(comp, index);
    }

    @Override
    public Component add(String name, Component comp) {
        if (isRootPaneCheckingEnabled()) {
            return getContentPane().add(name, comp);
        }
        return super.add(name, comp);
    }

    @Override
    public void add(Component comp, Object constraints) {
        if (isRootPaneCheckingEnabled()) {
            getContentPane().add(comp, constraints);
        } else {
            super.add(comp, constraints);
        }
    }

    @Override
    public void add(Component comp, Object constraints, int index) {
        if (isRootPaneCheckingEnabled()) {
            getContentPane().add(comp, constraints, index);
        } else {
            super.add(comp, constraints, index);
        }
    }

    /**
     * Removes the specified component from the container. If {@code comp} is
     * not the {@code rootPane}, this will forward the call to the
     * {@code contentPane}.
     *
     * @param comp the component to be removed
     */
    @Override
    public void remove(Component comp) {
        if (comp == rootPane) {
            super.remove(comp);
        } else {
            getContentPane().remove(comp);
        }
    }

    /**
     * Sets the {@code LayoutManager}; forwarded to the {@code contentPane}
     * while root pane checking is enabled.
     *
     * @param manager the {@code LayoutManager}
     */
    @Override
    public void setLayout(LayoutManager manager) {
        if (isRootPaneCheckingEnabled()) {
            getContentPane().setLayout(manager);
        } else {
            super.setLayout(manager);
        }
    }

    /**
     * Returns the rootPane object for this applet.
     *
     * @return the root pane
     */
    @Override
    public JRootPane getRootPane() {
        return rootPane;
    }

    /**
     * Sets the rootPane property. This method is called by the constructor.
     *
     * @param root the {@code rootPane} object for this applet
     */
    protected void setRootPane(JRootPane root) {
        if (rootPane != null) {
            super.remove(rootPane);
        }
        rootPane = root;
        if (rootPane != null) {
            boolean checkingEnabled = isRootPaneCheckingEnabled();
            try {
                setRootPaneCheckingEnabled(false);
                add(rootPane, BorderLayout.CENTER);
            } finally {
                setRootPaneCheckingEnabled(checkingEnabled);
            }
        }
    }

    @Override
    public Container getContentPane() {
        return getRootPane().getContentPane();
    }

    @Override
    public void setContentPane(Container contentPane) {
        getRootPane().setContentPane(contentPane);
    }

    @Override
    public JLayeredPane getLayeredPane() {
        return getRootPane().getLayeredPane();
    }

    @Override
    public void setLayeredPane(JLayeredPane layeredPane) {
        getRootPane().setLayeredPane(layeredPane);
    }

    @Override
    public Component getGlassPane() {
        return getRootPane().getGlassPane();
    }

    @Override
    public void setGlassPane(Component glassPane) {
        getRootPane().setGlassPane(glassPane);
    }


    /**
     * This class implements accessibility support for the
     * <code>JApplet</code> class.
     */
    protected class AccessibleJApplet extends AccessibleApplet {
        // everything moved to new parent, AccessibleApplet
    }


    /**
     * Sets the {@code transferHandler} property, which is a mechanism to
     * support transfer of data into this component. Use {@code null}
     * if the component does not support data transfer operations.
     * <p>
     * If the system property {@code suppressSwingDropSupport} is {@code false}
     * (the default) and the current drop target on this component is either
     * {@code null} or not a user-set drop target, this method will change the
     * drop target as follows: If {@code newHandler} is {@code null} it will
     * clear the drop target. If not {@code null} it will install a new
     * {@code DropTarget}.
     * <p>
     * Note: When used with {@code JApplet}, {@code TransferHandler} only
     * provides data import capability, as the data export related methods
     * are currently typed to {@code JComponent}.
     * <p>
     * Please see
     * <a href="https://docs.oracle.com/javase/tutorial/uiswing/dnd/index.html">
     * How to Use Drag and Drop and Data Transfer</a>, a section in
     * <em>The Java Tutorial</em>, for more information.
     *
     * @param newHandler the new {@code TransferHandler}
     *
     * @see TransferHandler
     * @see #getTransferHandler
     * @see java.awt.Component#setDropTarget
     * @since 1.6
     *
     * @beaninfo
     *        bound: true
     *       hidden: true
     *  description: Mechanism for transfer of data into the component
     */
    public void setTransferHandler(TransferHandler newHandler) {
        TransferHandler oldHandler = transferHandler;
        transferHandler = newHandler;
        SwingUtilities.installSwingDropTargetAsNecessary(this, transferHandler);
        firePropertyChange("transferHandler", oldHandler, newHandler);
    }


    /**
     * Gets the <code>transferHandler</code> property.
     *
     * @return the value of the <code>transferHandler</code> property
     *
     * @see TransferHandler
     * @see #setTransferHandler
     * @since 1.6
     */
    public TransferHandler getTransferHandler() {
        return transferHandler;
    }

    /**
     * Gets the AccessibleContext associated with this JApplet.
     * For JApplets, the AccessibleContext takes the form of an
     * AccessibleJApplet.
     * A new AccessibleJApplet instance is created if necessary.
     *
     * @return an AccessibleJApplet that serves as the
     *         AccessibleContext of this JApplet
     */
    public javax.accessibility.AccessibleContext getAccessibleContext() {
        if (accessibleContext == null) {
            accessibleContext = new AccessibleJApplet();
        }
        return accessibleContext;
    }
}
