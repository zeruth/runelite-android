/*
 * Copyright (c) 1997, 2015, Oracle and/or its affiliates. All rights reserved.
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

import java.awt.event.ActionEvent;

import java.text.BreakIterator;

import javax.swing.text.StyledDocument;
import javax.swing.text.Element;
import javax.swing.text.BadLocationException;
import javax.swing.text.View;
import javax.swing.text.AttributeSet;
import javax.swing.text.Position;
import javax.swing.text.Document;
import javax.accessibility.AccessibleState;
import javax.accessibility.AccessibleRelationSet;
import javax.accessibility.Accessible;
import javax.accessibility.AccessibleRelation;
import javax.accessibility.AccessibleText;
import javax.accessibility.AccessibleContext;
import javax.accessibility.AccessibleValue;
import javax.accessibility.AccessibleKeyBinding;
import javax.accessibility.AccessibleStateSet;
import javax.accessibility.AccessibleIcon;
import javax.accessibility.AccessibleAction;
import javax.accessibility.AccessibleExtendedComponent;
import javax.swing.event.ChangeEvent;
import java.io.Serializable;
import java.util.Enumeration;
import java.awt.geom.Rectangle2D;
import java.awt.event.ItemEvent;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.Insets;
import java.awt.Point;
import java.awt.Component;
import java.awt.LayoutManager;
import java.awt.Image;

import java.awt.event.ActionListener;
import java.awt.event.ItemListener;
import javax.swing.event.ChangeListener;

public abstract class AbstractButton extends JComponent implements java.awt.ItemSelectable, SwingConstants {
    private static final long serialVersionUID = -937921912697029109L;

///////////////////
// Accessibility support
///////////////////
    /**
     * This class implements accessibility support for the
     * <code>AbstractButton</code> class.  It provides an implementation of the
     * Java Accessibility API appropriate to button and menu item
     * user-interface elements.
     * <p>
     * <strong>Warning:</strong>
     * Serialized objects of this class will not be compatible with
     * future Swing releases. The current serialization support is
     * appropriate for short term storage or RMI between applications running
     * the same version of Swing.  As of 1.4, support for long term storage
     * of all JavaBeans&trade;
     * has been added to the <code>java.beans</code> package.
     * Please see {@link java.beans.XMLEncoder}.
     * @since 1.4
     */
    protected abstract class AccessibleAbstractButton
        extends AccessibleJComponent implements AccessibleAction,
        AccessibleValue, AccessibleText, AccessibleExtendedComponent {

        /**
         * Returns the accessible name of this object.
         *
         * @return the localized name of the object -- can be
         *              <code>null</code> if this
         *              object does not have a name
         */
        public String getAccessibleName() {
            String name = accessibleName;

            if (name == null) {
                name = (String)getClientProperty(AccessibleContext.ACCESSIBLE_NAME_PROPERTY);
            }
            if (name == null) {
                name = AbstractButton.this.getText();
            }
            if (name == null) {
                name = super.getAccessibleName();
            }
            return name;
        }

        /**
         * Get the AccessibleIcons associated with this object if one
         * or more exist.  Otherwise return null.
         * @since 1.3
         */
        public AccessibleIcon [] getAccessibleIcon() {
            Icon defaultIcon = getIcon();

            if (defaultIcon instanceof Accessible) {
                AccessibleContext ac =
                    ((Accessible)defaultIcon).getAccessibleContext();
                if (ac != null && ac instanceof AccessibleIcon) {
                    return new AccessibleIcon[] { (AccessibleIcon)ac };
                }
            }
            return null;
        }

        /**
         * Get the state set of this object.
         *
         * @return an instance of AccessibleState containing the current state
         * of the object
         * @see AccessibleState
         */
        public AccessibleStateSet getAccessibleStateSet() {
        AccessibleStateSet states = super.getAccessibleStateSet();
            if (getModel().isArmed()) {
                states.add(AccessibleState.ARMED);
            }
            if (isFocusOwner()) {
                states.add(AccessibleState.FOCUSED);
            }
            if (getModel().isPressed()) {
                states.add(AccessibleState.PRESSED);
            }
            if (isSelected()) {
                states.add(AccessibleState.CHECKED);
            }
            return states;
        }

        /**
         * Get the AccessibleRelationSet associated with this object if one
         * exists.  Otherwise return null.
         * @see AccessibleRelation
         * @since 1.3
         */
        public AccessibleRelationSet getAccessibleRelationSet() {

            // Check where the AccessibleContext's relation
            // set already contains a MEMBER_OF relation.
            AccessibleRelationSet relationSet
                = super.getAccessibleRelationSet();

            if (!relationSet.contains(AccessibleRelation.MEMBER_OF)) {
                // get the members of the button group if one exists
                ButtonModel model = getModel();
                if (model != null && model instanceof DefaultButtonModel) {
                    ButtonGroup group = ((DefaultButtonModel)model).getGroup();
                    if (group != null) {
                        // set the target of the MEMBER_OF relation to be
                        // the members of the button group.
                        int len = group.getButtonCount();
                        Object [] target = new Object[len];
                        Enumeration<AbstractButton> elem = group.getElements();
                        for (int i = 0; i < len; i++) {
                            if (elem.hasMoreElements()) {
                                target[i] = elem.nextElement();
                            }
                        }
                        AccessibleRelation relation =
                            new AccessibleRelation(AccessibleRelation.MEMBER_OF);
                        relation.setTarget(target);
                        relationSet.add(relation);
                    }
                }
            }
            return relationSet;
        }

        /**
         * Get the AccessibleAction associated with this object.  In the
         * implementation of the Java Accessibility API for this class,
         * return this object, which is responsible for implementing the
         * AccessibleAction interface on behalf of itself.
         *
         * @return this object
         */
        public AccessibleAction getAccessibleAction() {
            return this;
        }

        /**
         * Get the AccessibleValue associated with this object.  In the
         * implementation of the Java Accessibility API for this class,
         * return this object, which is responsible for implementing the
         * AccessibleValue interface on behalf of itself.
         *
         * @return this object
         */
        public AccessibleValue getAccessibleValue() {
            return this;
        }

        /**
         * Returns the number of Actions available in this object.  The
         * default behavior of a button is to have one action - toggle
         * the button.
         *
         * @return 1, the number of Actions in this object
         */
        public int getAccessibleActionCount() {
            return 1;
        }

        /**
         * Return a description of the specified action of the object.
         *
         * @param i zero-based index of the actions
         */
        public String getAccessibleActionDescription(int i) {
            if (i == 0) {
                return UIManager.getString("AbstractButton.clickText");
            } else {
                return null;
            }
        }

        /**
         * Perform the specified Action on the object
         *
         * @param i zero-based index of actions
         * @return true if the the action was performed; else false.
         */
        public boolean doAccessibleAction(int i) {
            if (i == 0) {
                doClick();
                return true;
            } else {
                return false;
            }
        }

        /**
         * Get the value of this object as a Number.
         *
         * @return An Integer of 0 if this isn't selected or an Integer of 1 if
         * this is selected.
         * @see AbstractButton#isSelected
         */
        public Number getCurrentAccessibleValue() {
            if (isSelected()) {
                return Integer.valueOf(1);
            } else {
                return Integer.valueOf(0);
            }
        }

        /**
         * Set the value of this object as a Number.
         *
         * @return True if the value was set.
         */
        public boolean setCurrentAccessibleValue(Number n) {
            // TIGER - 4422535
            if (n == null) {
                return false;
            }
            int i = n.intValue();
            if (i == 0) {
                setSelected(false);
            } else {
                setSelected(true);
            }
            return true;
        }

        /**
         * Get the minimum value of this object as a Number.
         *
         * @return an Integer of 0.
         */
        public Number getMinimumAccessibleValue() {
            return Integer.valueOf(0);
        }

        /**
         * Get the maximum value of this object as a Number.
         *
         * @return An Integer of 1.
         */
        public Number getMaximumAccessibleValue() {
            return Integer.valueOf(1);
        }


        /* AccessibleText ---------- */

        public AccessibleText getAccessibleText() {
            View view = (View)AbstractButton.this.getClientProperty("html");
            if (view != null) {
                return this;
            } else {
                return null;
            }
        }

        /**
         * Given a point in local coordinates, return the zero-based index
         * of the character under that Point.  If the point is invalid,
         * this method returns -1.
         *
         * Note: the AbstractButton must have a valid size (e.g. have
         * been added to a parent container whose ancestor container
         * is a valid top-level window) for this method to be able
         * to return a meaningful value.
         *
         * @param p the Point in local coordinates
         * @return the zero-based index of the character under Point p; if
         * Point is invalid returns -1.
         * @since 1.3
         */
        public int getIndexAtPoint(Point p) {
            View view = (View) AbstractButton.this.getClientProperty("html");
            if (view != null) {
                Rectangle r = getTextRectangle();
                if (r == null) {
                    return -1;
                }
                Rectangle2D.Float shape =
                    new Rectangle2D.Float(r.x, r.y, r.width, r.height);
                Position.Bias bias[] = new Position.Bias[1];
                return view.viewToModel(p.x, p.y, shape, bias);
            } else {
                return -1;
            }
        }

        /**
         * Determine the bounding box of the character at the given
         * index into the string.  The bounds are returned in local
         * coordinates.  If the index is invalid an empty rectangle is
         * returned.
         *
         * Note: the AbstractButton must have a valid size (e.g. have
         * been added to a parent container whose ancestor container
         * is a valid top-level window) for this method to be able
         * to return a meaningful value.
         *
         * @param i the index into the String
         * @return the screen coordinates of the character's the bounding box,
         * if index is invalid returns an empty rectangle.
         * @since 1.3
         */
        public Rectangle getCharacterBounds(int i) {
            View view = (View) AbstractButton.this.getClientProperty("html");
            if (view != null) {
                Rectangle r = getTextRectangle();
                if (r == null) {
                    return null;
                }
                Rectangle2D.Float shape =
                    new Rectangle2D.Float(r.x, r.y, r.width, r.height);
                try {
                    Shape charShape =
                        view.modelToView(i, shape, Position.Bias.Forward);
                    return charShape.getBounds();
                } catch (BadLocationException e) {
                    return null;
                }
            } else {
                return null;
            }
        }

        /**
         * Return the number of characters (valid indicies)
         *
         * @return the number of characters
         * @since 1.3
         */
        public int getCharCount() {
            View view = (View) AbstractButton.this.getClientProperty("html");
            if (view != null) {
                Document d = view.getDocument();
                if (d instanceof StyledDocument) {
                    StyledDocument doc = (StyledDocument)d;
                    return doc.getLength();
                }
            }
            return accessibleContext.getAccessibleName().length();
        }

        /**
         * Return the zero-based offset of the caret.
         *
         * Note: That to the right of the caret will have the same index
         * value as the offset (the caret is between two characters).
         * @return the zero-based offset of the caret.
         * @since 1.3
         */
        public int getCaretPosition() {
            // There is no caret.
            return -1;
        }

        /**
         * Returns the String at a given index.
         *
         * @param part the AccessibleText.CHARACTER, AccessibleText.WORD,
         * or AccessibleText.SENTENCE to retrieve
         * @param index an index within the text &gt;= 0
         * @return the letter, word, or sentence,
         *   null for an invalid index or part
         * @since 1.3
         */
        public String getAtIndex(int part, int index) {
            if (index < 0 || index >= getCharCount()) {
                return null;
            }
            switch (part) {
            case AccessibleText.CHARACTER:
                try {
                    return getText(index, 1);
                } catch (BadLocationException e) {
                    return null;
                }
            case AccessibleText.WORD:
                try {
                    String s = getText(0, getCharCount());
                    BreakIterator words = BreakIterator.getWordInstance(getLocale());
                    words.setText(s);
                    int end = words.following(index);
                    return s.substring(words.previous(), end);
                } catch (BadLocationException e) {
                    return null;
                }
            case AccessibleText.SENTENCE:
                try {
                    String s = getText(0, getCharCount());
                    BreakIterator sentence =
                        BreakIterator.getSentenceInstance(getLocale());
                    sentence.setText(s);
                    int end = sentence.following(index);
                    return s.substring(sentence.previous(), end);
                } catch (BadLocationException e) {
                    return null;
                }
            default:
                return null;
            }
        }

        /**
         * Returns the String after a given index.
         *
         * @param part the AccessibleText.CHARACTER, AccessibleText.WORD,
         * or AccessibleText.SENTENCE to retrieve
         * @param index an index within the text &gt;= 0
         * @return the letter, word, or sentence, null for an invalid
         *  index or part
         * @since 1.3
         */
        public String getAfterIndex(int part, int index) {
            if (index < 0 || index >= getCharCount()) {
                return null;
            }
            switch (part) {
            case AccessibleText.CHARACTER:
                if (index+1 >= getCharCount()) {
                   return null;
                }
                try {
                    return getText(index+1, 1);
                } catch (BadLocationException e) {
                    return null;
                }
            case AccessibleText.WORD:
                try {
                    String s = getText(0, getCharCount());
                    BreakIterator words = BreakIterator.getWordInstance(getLocale());
                    words.setText(s);
                    int start = words.following(index);
                    if (start == BreakIterator.DONE || start >= s.length()) {
                        return null;
                    }
                    int end = words.following(start);
                    if (end == BreakIterator.DONE || end >= s.length()) {
                        return null;
                    }
                    return s.substring(start, end);
                } catch (BadLocationException e) {
                    return null;
                }
            case AccessibleText.SENTENCE:
                try {
                    String s = getText(0, getCharCount());
                    BreakIterator sentence =
                        BreakIterator.getSentenceInstance(getLocale());
                    sentence.setText(s);
                    int start = sentence.following(index);
                    if (start == BreakIterator.DONE || start > s.length()) {
                        return null;
                    }
                    int end = sentence.following(start);
                    if (end == BreakIterator.DONE || end > s.length()) {
                        return null;
                    }
                    return s.substring(start, end);
                } catch (BadLocationException e) {
                    return null;
                }
            default:
                return null;
            }
        }

        /**
         * Returns the String before a given index.
         *
         * @param part the AccessibleText.CHARACTER, AccessibleText.WORD,
         *   or AccessibleText.SENTENCE to retrieve
         * @param index an index within the text &gt;= 0
         * @return the letter, word, or sentence, null for an invalid index
         *  or part
         * @since 1.3
         */
        public String getBeforeIndex(int part, int index) {
            if (index < 0 || index > getCharCount()-1) {
                return null;
            }
            switch (part) {
            case AccessibleText.CHARACTER:
                if (index == 0) {
                    return null;
                }
                try {
                    return getText(index-1, 1);
                } catch (BadLocationException e) {
                    return null;
                }
            case AccessibleText.WORD:
                try {
                    String s = getText(0, getCharCount());
                    BreakIterator words = BreakIterator.getWordInstance(getLocale());
                    words.setText(s);
                    int end = words.following(index);
                    end = words.previous();
                    int start = words.previous();
                    if (start == BreakIterator.DONE) {
                        return null;
                    }
                    return s.substring(start, end);
                } catch (BadLocationException e) {
                    return null;
                }
            case AccessibleText.SENTENCE:
                try {
                    String s = getText(0, getCharCount());
                    BreakIterator sentence =
                        BreakIterator.getSentenceInstance(getLocale());
                    sentence.setText(s);
                    int end = sentence.following(index);
                    end = sentence.previous();
                    int start = sentence.previous();
                    if (start == BreakIterator.DONE) {
                        return null;
                    }
                    return s.substring(start, end);
                } catch (BadLocationException e) {
                    return null;
                }
            default:
                return null;
            }
        }

        /**
         * Return the AttributeSet for a given character at a given index
         *
         * @param i the zero-based index into the text
         * @return the AttributeSet of the character
         * @since 1.3
         */
        public AttributeSet getCharacterAttribute(int i) {
            View view = (View) AbstractButton.this.getClientProperty("html");
            if (view != null) {
                Document d = view.getDocument();
                if (d instanceof StyledDocument) {
                    StyledDocument doc = (StyledDocument)d;
                    Element elem = doc.getCharacterElement(i);
                    if (elem != null) {
                        return elem.getAttributes();
                    }
                }
            }
            return null;
        }

        /**
         * Returns the start offset within the selected text.
         * If there is no selection, but there is
         * a caret, the start and end offsets will be the same.
         *
         * @return the index into the text of the start of the selection
         * @since 1.3
         */
        public int getSelectionStart() {
            // Text cannot be selected.
            return -1;
        }

        /**
         * Returns the end offset within the selected text.
         * If there is no selection, but there is
         * a caret, the start and end offsets will be the same.
         *
         * @return the index into the text of the end of the selection
         * @since 1.3
         */
        public int getSelectionEnd() {
            // Text cannot be selected.
            return -1;
        }

        /**
         * Returns the portion of the text that is selected.
         *
         * @return the String portion of the text that is selected
         * @since 1.3
         */
        public String getSelectedText() {
            // Text cannot be selected.
            return null;
        }

        /*
         * Returns the text substring starting at the specified
         * offset with the specified length.
         */
        private String getText(int offset, int length)
            throws BadLocationException {

            View view = (View) AbstractButton.this.getClientProperty("html");
            if (view != null) {
                Document d = view.getDocument();
                if (d instanceof StyledDocument) {
                    StyledDocument doc = (StyledDocument)d;
                    return doc.getText(offset, length);
                }
            }
            return null;
        }

        /*
         * Returns the bounding rectangle for the component text.
         */
        private Rectangle getTextRectangle() {

            String text = AbstractButton.this.getText();
            Icon icon = (AbstractButton.this.isEnabled()) ? AbstractButton.this.getIcon() : AbstractButton.this.getDisabledIcon();

            if ((icon == null) && (text == null)) {
                return null;
            }

            Rectangle paintIconR = new Rectangle();
            Rectangle paintTextR = new Rectangle();
            Rectangle paintViewR = new Rectangle();
            Insets paintViewInsets = new Insets(0, 0, 0, 0);

            paintViewInsets = AbstractButton.this.getInsets(paintViewInsets);
            paintViewR.x = paintViewInsets.left;
            paintViewR.y = paintViewInsets.top;
            paintViewR.width = AbstractButton.this.getWidth() - (paintViewInsets.left + paintViewInsets.right);
            paintViewR.height = AbstractButton.this.getHeight() - (paintViewInsets.top + paintViewInsets.bottom);

            String clippedText = SwingUtilities.layoutCompoundLabel(
                AbstractButton.this,
                getFontMetrics(getFont()),
                text,
                icon,
                AbstractButton.this.getVerticalAlignment(),
                AbstractButton.this.getHorizontalAlignment(),
                AbstractButton.this.getVerticalTextPosition(),
                AbstractButton.this.getHorizontalTextPosition(),
                paintViewR,
                paintIconR,
                paintTextR,
                0);

            return paintTextR;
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
            return AbstractButton.this.getToolTipText();
        }

        /**
         * Returns the titled border text
         *
         * @return the titled border text, if supported, of the object;
         * otherwise, null
         * @since 1.4
         */
        public String getTitledBorderText() {
            return super.getTitledBorderText();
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
            int mnemonic = AbstractButton.this.getMnemonic();
            if (mnemonic == 0) {
                return null;
            }
            return new ButtonKeyBinding(mnemonic);
        }

        class ButtonKeyBinding implements AccessibleKeyBinding {
            int mnemonic;

            ButtonKeyBinding(int mnemonic) {
                this.mnemonic = mnemonic;
            }

            /**
             * Returns the number of key bindings for this object
             *
             * @return the zero-based number of key bindings for this object
             */
            public int getAccessibleKeyBindingCount() {
                return 1;
            }

            /**
             * Returns a key binding for this object.  The value returned is an
             * java.lang.Object which must be cast to appropriate type depending
             * on the underlying implementation of the key.  For example, if the
             * Object returned is a javax.swing.KeyStroke, the user of this
             * method should do the following:
             * <nf><code>
             * Component c = <get the component that has the key bindings>
             * AccessibleContext ac = c.getAccessibleContext();
             * AccessibleKeyBinding akb = ac.getAccessibleKeyBinding();
             * for (int i = 0; i < akb.getAccessibleKeyBindingCount(); i++) {
             *     Object o = akb.getAccessibleKeyBinding(i);
             *     if (o instanceof javax.swing.KeyStroke) {
             *         javax.swing.KeyStroke keyStroke = (javax.swing.KeyStroke)o;
             *         <do something with the key binding>
             *     }
             * }
             * </code></nf>
             *
             * @param i zero-based index of the key bindings
             * @return a javax.lang.Object which specifies the key binding
             * @exception IllegalArgumentException if the index is
             * out of bounds
             * @see #getAccessibleKeyBindingCount
             */
            public java.lang.Object getAccessibleKeyBinding(int i) {
                if (i != 0) {
                    throw new IllegalArgumentException();
                }
                return KeyStroke.getKeyStroke(mnemonic, 0);
            }
        }
    }

    public static final String TEXT_CHANGED_PROPERTY = "text";
    public static final String ICON_CHANGED_PROPERTY = "icon";
    public static final String SELECTED_CHANGED_PROPERTY = "selected";
    public static final String MODEL_CHANGED_PROPERTY = "model";
    public static final String MNEMONIC_CHANGED_PROPERTY = "mnemonic";
    public static final String MARGIN_CHANGED_PROPERTY = "margin";
    public static final String VERTICAL_ALIGNMENT_CHANGED_PROPERTY = "verticalAlignment";
    public static final String HORIZONTAL_ALIGNMENT_CHANGED_PROPERTY = "horizontalAlignment";
    public static final String VERTICAL_TEXT_POSITION_CHANGED_PROPERTY = "verticalTextPosition";
    public static final String HORIZONTAL_TEXT_POSITION_CHANGED_PROPERTY = "horizontalTextPosition";
    public static final String BORDER_PAINTED_CHANGED_PROPERTY = "borderPainted";
    public static final String FOCUS_PAINTED_CHANGED_PROPERTY = "focusPainted";
    public static final String ROLLOVER_ENABLED_CHANGED_PROPERTY = "rolloverEnabled";
    public static final String CONTENT_AREA_FILLED_CHANGED_PROPERTY = "contentAreaFilled";
    public static final String PRESSED_ICON_CHANGED_PROPERTY = "pressedIcon";
    public static final String SELECTED_ICON_CHANGED_PROPERTY = "selectedIcon";
    public static final String ROLLOVER_ICON_CHANGED_PROPERTY = "rolloverIcon";
    public static final String ROLLOVER_SELECTED_ICON_CHANGED_PROPERTY = "rolloverSelectedIcon";
    public static final String DISABLED_ICON_CHANGED_PROPERTY = "disabledIcon";
    public static final String DISABLED_SELECTED_ICON_CHANGED_PROPERTY = "disabledSelectedIcon";

    public static final int HORIZONTAL = SwingConstants.HORIZONTAL;
    public static final int VERTICAL = SwingConstants.VERTICAL;

    protected ButtonModel model = new DefaultButtonModel();
    protected String text = "";
    protected Icon icon;
    private Icon pressedIcon, selectedIcon, rolloverIcon, disabledIcon, rolloverSelectedIcon, disabledSelectedIcon;
    private int horizontalAlignment = CENTER;
    private int horizontalTextPosition = TRAILING;
    private int verticalAlignment = CENTER;
    private int verticalTextPosition = CENTER;
    private boolean borderPainted = true;
    private boolean contentAreaFilled = true;
    private boolean focusPainted = true;
    private boolean rolloverEnabled;
    private Action action;

    // Swing's AbstractButton.init(): buttons default to LEFT_ALIGNMENT in BoxLayouts.
    public AbstractButton() { setAlignmentX(0f); setModel(model); }

    // Unlike 8u the text is never null: the panel host and the painters read it unguarded.
    public String getText() { return text; }

    public void setText(String text) {
        String old = this.text;
        this.text = text == null ? "" : text;
        firePropertyChange(TEXT_CHANGED_PROPERTY, old, this.text);
        updateDisplayedMnemonicIndex(this.text, getMnemonic());
        if (!this.text.equals(old)) { revalidate(); repaint(); }
        invalidate();
    }
    public Icon getIcon() { return icon; }
    public void setIcon(Icon icon) {
        Icon old = this.icon;
        this.icon = icon;
        // 8u drops a disabled icon it derived itself from the old default icon.
        if (icon != old && disabledIcon instanceof javax.swing.plaf.UIResource) disabledIcon = null;
        firePropertyChange(ICON_CHANGED_PROPERTY, old, icon);
        if (icon != old) { revalidate(); repaint(); }
        invalidate();
    }
    public Icon getPressedIcon() { return pressedIcon; }
    public void setPressedIcon(Icon icon) { Icon old = pressedIcon; pressedIcon = icon; firePropertyChange(PRESSED_ICON_CHANGED_PROPERTY, old, icon); if (icon != old && getModel().isPressed()) repaint(); }
    public Icon getSelectedIcon() { return selectedIcon; }
    public void setSelectedIcon(Icon icon) {
        Icon old = selectedIcon;
        selectedIcon = icon;
        if (icon != old && disabledSelectedIcon instanceof javax.swing.plaf.UIResource) disabledSelectedIcon = null;
        firePropertyChange(SELECTED_ICON_CHANGED_PROPERTY, old, icon);
        if (icon != old && isSelected()) repaint();
    }
    public Icon getRolloverIcon() { return rolloverIcon; }
    public void setRolloverIcon(Icon icon) {
        Icon old = rolloverIcon;
        rolloverIcon = icon;
        firePropertyChange(ROLLOVER_ICON_CHANGED_PROPERTY, old, icon);
        // As in 8u, giving a rollover icon turns rollover on.
        setRolloverEnabled(true);
        if (icon != old) repaint();
    }
    // Shown when a button is both rolled-over AND selected. RuneLite's
    // SwingUtil.removeButtonDecorations() sets all icon variants including this one;
    // without it external plugin panels (quest-helper) crash at startUp with
    // NoSuchMethodError before any UI is built.
    public Icon getRolloverSelectedIcon() { return rolloverSelectedIcon; }
    public void setRolloverSelectedIcon(Icon icon) {
        Icon old = rolloverSelectedIcon;
        rolloverSelectedIcon = icon;
        firePropertyChange(ROLLOVER_SELECTED_ICON_CHANGED_PROPERTY, old, icon);
        setRolloverEnabled(true);
        if (icon != old && isSelected()) repaint();
    }
    /** The disabled icon, derived from the default icon by the look and feel when none is set. */
    public Icon getDisabledIcon() {
        if (disabledIcon == null) {
            disabledIcon = UIManager.getLookAndFeel() == null ? null : UIManager.getLookAndFeel().getDisabledIcon(this, getIcon());
            if (disabledIcon != null) firePropertyChange(DISABLED_ICON_CHANGED_PROPERTY, null, disabledIcon);
        }
        return disabledIcon;
    }
    public void setDisabledIcon(Icon icon) { Icon old = disabledIcon; disabledIcon = icon; firePropertyChange(DISABLED_ICON_CHANGED_PROPERTY, old, icon); if (icon != old && !isEnabled()) repaint(); }
    /** As in 8u: falls back to a disabled form of the selected icon, then to the disabled icon. */
    public Icon getDisabledSelectedIcon() {
        if (disabledSelectedIcon == null) {
            if (selectedIcon == null) return getDisabledIcon();
            disabledSelectedIcon = UIManager.getLookAndFeel() == null ? null
                : UIManager.getLookAndFeel().getDisabledSelectedIcon(this, selectedIcon);
        }
        return disabledSelectedIcon;
    }
    public void setDisabledSelectedIcon(Icon icon) {
        Icon old = disabledSelectedIcon;
        disabledSelectedIcon = icon;
        firePropertyChange(DISABLED_SELECTED_ICON_CHANGED_PROPERTY, old, icon);
        if (icon != old && !isEnabled() && isSelected()) repaint();
    }

    public int getHorizontalAlignment() { return horizontalAlignment; }
    public void setHorizontalAlignment(int alignment) {
        if (alignment == horizontalAlignment) return;
        int old = horizontalAlignment;
        horizontalAlignment = checkHorizontalKey(alignment, "horizontalAlignment");
        firePropertyChange(HORIZONTAL_ALIGNMENT_CHANGED_PROPERTY, old, horizontalAlignment);
        repaint();
    }
    public int getHorizontalTextPosition() { return horizontalTextPosition; }
    public void setHorizontalTextPosition(int textPosition) {
        if (textPosition == horizontalTextPosition) return;
        int old = horizontalTextPosition;
        horizontalTextPosition = checkHorizontalKey(textPosition, "horizontalTextPosition");
        firePropertyChange(HORIZONTAL_TEXT_POSITION_CHANGED_PROPERTY, old, horizontalTextPosition);
        revalidate(); repaint();
    }
    public int getVerticalAlignment() { return verticalAlignment; }
    public void setVerticalAlignment(int alignment) {
        if (alignment == verticalAlignment) return;
        int old = verticalAlignment;
        verticalAlignment = checkVerticalKey(alignment, "verticalAlignment");
        firePropertyChange(VERTICAL_ALIGNMENT_CHANGED_PROPERTY, old, verticalAlignment);
        repaint();
    }
    public int getVerticalTextPosition() { return verticalTextPosition; }
    public void setVerticalTextPosition(int textPosition) {
        if (textPosition == verticalTextPosition) return;
        int old = verticalTextPosition;
        verticalTextPosition = checkVerticalKey(textPosition, "verticalTextPosition");
        firePropertyChange(VERTICAL_TEXT_POSITION_CHANGED_PROPERTY, old, verticalTextPosition);
        revalidate(); repaint();
    }

    protected int checkHorizontalKey(int key, String exception) {
        if (key == LEFT || key == CENTER || key == RIGHT || key == SwingConstants.LEADING || key == TRAILING) return key;
        throw new IllegalArgumentException(exception);
    }

    protected int checkVerticalKey(int key, String exception) {
        if (key == TOP || key == CENTER || key == BOTTOM) return key;
        throw new IllegalArgumentException(exception);
    }

    // As in 8u: set once a client calls the setter, so a look and feel's installProperty
    // no longer overrides the client's choice.
    private boolean borderPaintedSet, contentAreaFilledSet, rolloverEnabledSet, iconTextGapSet;

    public boolean isBorderPainted() { return borderPainted; }

    /**
     * 8u: paints the border only if borderPainted is set, so a button stripped with
     * setBorderPainted(false) (RuneLite's SwingUtil.removeButtonDecorations) draws no
     * look-and-feel border around its icon.
     */
    @Override
    protected void paintBorder(java.awt.Graphics g) {
        if (isBorderPainted()) {
            super.paintBorder(g);
        }
    }
    public void setBorderPainted(boolean b) { boolean old = borderPainted; borderPainted = b; borderPaintedSet = true; firePropertyChange(BORDER_PAINTED_CHANGED_PROPERTY, old, b); if (b != old) { revalidate(); repaint(); } }
    public boolean isContentAreaFilled() { return contentAreaFilled; }
    public void setContentAreaFilled(boolean b) { boolean old = contentAreaFilled; contentAreaFilled = b; contentAreaFilledSet = true; firePropertyChange(CONTENT_AREA_FILLED_CHANGED_PROPERTY, old, b); if (b != old) repaint(); }
    public boolean isFocusPainted() { return focusPainted; }
    public void setFocusPainted(boolean b) { boolean old = focusPainted; focusPainted = b; firePropertyChange(FOCUS_PAINTED_CHANGED_PROPERTY, old, b); if (b != old && isFocusOwner()) { revalidate(); repaint(); } }
    public boolean isRolloverEnabled() { return rolloverEnabled; }
    public void setRolloverEnabled(boolean b) { boolean old = rolloverEnabled; rolloverEnabled = b; rolloverEnabledSet = true; firePropertyChange(ROLLOVER_ENABLED_CHANGED_PROPERTY, old, b); if (b != old) repaint(); }

    /** 8u: the look and feel's defaults for the button's own properties, unless the client set them. */
    @Override
    void setUIProperty(String propertyName, Object value) {
        if ("borderPainted".equals(propertyName)) {
            if (!borderPaintedSet) {
                setBorderPainted(((Boolean) value).booleanValue());
                borderPaintedSet = false;
            }
        } else if ("rolloverEnabled".equals(propertyName)) {
            if (!rolloverEnabledSet) {
                setRolloverEnabled(((Boolean) value).booleanValue());
                rolloverEnabledSet = false;
            }
        } else if ("iconTextGap".equals(propertyName)) {
            if (!iconTextGapSet) {
                setIconTextGap(((Number) value).intValue());
                iconTextGapSet = false;
            }
        } else if ("contentAreaFilled".equals(propertyName)) {
            if (!contentAreaFilledSet) {
                setContentAreaFilled(((Boolean) value).booleanValue());
                contentAreaFilledSet = false;
            }
        } else {
            super.setUIProperty(propertyName, value);
        }
    }

    /** 8u: the constructors' shared tail; installs the look and feel's delegate. */
    protected void init(String text, Icon icon) {
        if (text != null) setText(text);
        if (icon != null) setIcon(icon);
        updateUI();
        // Component.LEFT_ALIGNMENT and CENTER_ALIGNMENT; the shadow Component lacks the constants.
        setAlignmentX(0.0f);
        setAlignmentY(0.5f);
    }

    private long multiClickThreshhold;
    /** Clicks closer together than this many milliseconds produce one action event. */
    public void setMultiClickThreshhold(long threshhold) {
        if (threshhold < 0) throw new IllegalArgumentException("threshhold must be >= 0");
        multiClickThreshhold = threshhold;
    }
    public long getMultiClickThreshhold() { return multiClickThreshhold; }

    public ButtonModel getModel() { return model; }
    public void setModel(ButtonModel newModel) {
        if (newModel == null) throw new IllegalArgumentException("model");
        ButtonModel old = model;
        if (old != null) {
            old.removeChangeListener(changeListener);
            old.removeActionListener(actionListener);
            old.removeItemListener(itemListener);
        }
        model = newModel;
        changeListener = createChangeListener();
        actionListener = createActionListener();
        itemListener = createItemListener();
        model.addChangeListener(changeListener);
        model.addActionListener(actionListener);
        model.addItemListener(itemListener);
        updateMnemonicProperties();
        firePropertyChange(MODEL_CHANGED_PROPERTY, old, newModel);
        repaint();
    }
    @Override public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        if (model != null) model.setEnabled(enabled);
    }

    /**
     * Notifies the action listeners with an event whose source is this button;
     * the command falls back to the button's action command.
     */
    protected void fireActionPerformed(java.awt.event.ActionEvent e) {
        String command = e.getActionCommand();
        if (command == null) command = getActionCommand();
        java.awt.event.ActionEvent event = new java.awt.event.ActionEvent(this,
            java.awt.event.ActionEvent.ACTION_PERFORMED, command, e.getWhen(), e.getModifiers());
        for (ActionListener listener : getActionListeners()) listener.actionPerformed(event);
    }
    private Handler handler;

    private Handler getHandler() {
        if (handler == null) handler = new Handler();
        return handler;
    }

    /** Follows the model, as 8u's class of the same name. */
    private class Handler implements ActionListener, ChangeListener, ItemListener, java.io.Serializable {
        public void stateChanged(ChangeEvent e) {
            updateMnemonicProperties();
            if (isEnabled() != model.isEnabled()) setEnabled(model.isEnabled());
            fireStateChanged();
            repaint();
        }

        public void actionPerformed(ActionEvent event) {
            fireActionPerformed(event);
        }

        public void itemStateChanged(ItemEvent event) {
            fireItemStateChanged(event);
            if (shouldUpdateSelectedStateFromAction()) {
                Action current = getAction();
                if (current != null && AbstractAction.hasSelectedKey(current)) {
                    boolean selected = isSelected();
                    if (AbstractAction.isSelected(current) != selected) current.putValue(Action.SELECTED_KEY, selected);
                }
            }
            repaint();
        }
    }

    // Typed UI-delegate accessors. javac resolves `button.setUI(new BasicButtonUI())`
    // (and BasicToggleButtonUI) to AbstractButton.setUI(ButtonUI) — the most specific
    // overload — so without this typed method present, every plugin/RuneLite call that
    // strips a button's L&F decorations dies with NoSuchMethodError at panel build (this
    // hit quest-helper plus internal SkillCalculator/Info/LootTracker panels). The
    // delegate paints the button: JComponent.paintComponent hands it to ui.update.
    public void setUI(javax.swing.plaf.ButtonUI ui) { super.setUI(ui); }
    public javax.swing.plaf.ButtonUI getUI() { return (javax.swing.plaf.ButtonUI) super.getUI(); }

    /** Padding between the icon and the text when both are shown. Default 4 mirrors Swing.
     *  External plugins (quest-helper / loot-tracker) call this on JButton, JToggleButton,
     *  etc. — without it Dalvik throws NoSuchMethodError at plugin startup. */
    private int iconTextGap = 4;
    public int getIconTextGap() { return iconTextGap; }
    public void setIconTextGap(int gap) {
        int old = iconTextGap;
        iconTextGap = gap;
        iconTextGapSet = true;
        firePropertyChange("iconTextGap", old, gap);
        if (gap != old) { revalidate(); repaint(); }
    }

    /** Content margins are consumed by the installed look-and-feel border. */
    private java.awt.Insets margin;
    public java.awt.Insets getMargin() { return margin; }
    public void setMargin(java.awt.Insets m) { java.awt.Insets old=margin;margin=m==null?null:new java.awt.Insets(m.top,m.left,m.bottom,m.right);firePropertyChange("margin",old,margin);revalidate();repaint(); }

    /**
     * The delegate's preferred size, as JComponent of the JDK asks for it. Without a delegate
     * answer, a measure from text + icon + padding: a 0x0 button made DynamicGridLayout
     * place Reset/Back in the plugin config panel with height 0.
     */
    @Override
    public java.awt.Dimension getPreferredSize() {
        if (isPreferredSizeSet()) return super.getPreferredSize();
        // JComponent.getPreferredSize of the JDK: the delegate answers first.
        if (ui != null) {
            java.awt.Dimension d = ui.getPreferredSize(this);
            if (d != null) return d;
        }
        int textW = 0, textH = 0;
        String t = text;
        java.awt.Font font = getFont();
        // A button outside any tree may have no font yet; it is measured by its icon and padding.
        if (t != null && !t.isEmpty() && font != null) {
            java.awt.FontMetrics fm = getFontMetrics(font);
            if (fm != null) {
                textW = fm.stringWidth(t);
                textH = fm.getHeight();
            }
        }
        int iconW = icon != null ? icon.getIconWidth() : 0;
        int iconH = icon != null ? icon.getIconHeight() : 0;
        int gap = (textW > 0 && iconW > 0) ? iconTextGap : 0;
        int padX = 16, padY = 6;
        int w = Math.max(textW + iconW + gap + padX * 2, 24);
        int h = Math.max(Math.max(textH, iconH) + padY * 2, 24);
        return new java.awt.Dimension(w, h);
    }

    // As JComponent of the JDK the delegate answers first; BasicButtonUI reports min = max =
    // preferred, so a BoxLayout neither stretches nor squeezes a button unless the caller
    // sets explicit bounds. Without a delegate answer, the preferred size stands in.
    @Override
    public java.awt.Dimension getMinimumSize() {
        if (isMinimumSizeSet()) return super.getMinimumSize();
        if (ui != null && !boundingByUI) {
            boundingByUI = true;
            try {
                java.awt.Dimension d = ui.getMinimumSize(this);
                if (d != null) return d;
            } finally {
                boundingByUI = false;
            }
        }
        return getPreferredSize();
    }

    @Override
    public java.awt.Dimension getMaximumSize() {
        if (isMaximumSizeSet()) return super.getMaximumSize();
        if (ui != null && !boundingByUI) {
            boundingByUI = true;
            try {
                java.awt.Dimension d = ui.getMaximumSize(this);
                if (d != null) return d;
            } finally {
                boundingByUI = false;
            }
        }
        return getPreferredSize();
    }

    // Its own guard, so a delegate whose minimum asks the button for its preferred size
    // still reaches ui.getPreferredSize, and one that asks for the minimum does not recurse.
    private transient boolean boundingByUI;

    public boolean isSelected() { return model.isSelected(); }
    public void setSelected(boolean b) { model.setSelected(b); }


    public void doClick() { doClick(68); }
    /**
     * Presses and releases the button through its model. Deliberately does not sleep
     * {@code pressTime} as 8u does: 8u paints the pressed state in between, the panel host
     * repaints only after the EDT task, so the sleep would stall the EDT for nothing.
     */
    public void doClick(int pressTime) {
        if (!isEnabled()) return;
        model.setArmed(true);
        model.setPressed(true);
        model.setPressed(false);
        model.setArmed(false);
    }

    // The mnemonic last published; the model's is the source of truth (8u updateMnemonicProperties).
    private int mnemonic;

    public void setMnemonic(int mnemonic) {
        model.setMnemonic(mnemonic);
        updateMnemonicProperties();
    }
    public int getMnemonic() { return mnemonic; }
    /** As in 8u: a lower-case letter is taken as its VK_ code. */
    public void setMnemonic(char mnemonic) {
        int vk = mnemonic;
        if (vk >= 'a' && vk <= 'z') vk -= ('a' - 'A');
        setMnemonic(vk);
    }

    private void updateMnemonicProperties() {
        int newMnemonic = model.getMnemonic();
        if (mnemonic != newMnemonic) {
            int old = mnemonic;
            mnemonic = newMnemonic;
            firePropertyChange(MNEMONIC_CHANGED_PROPERTY, old, mnemonic);
            updateDisplayedMnemonicIndex(getText(), mnemonic);
            revalidate();
            repaint();
        }
    }

    private int displayedMnemonicIndex = -1;
    public void setDisplayedMnemonicIndex(int index) {
        int old = displayedMnemonicIndex;
        if (index != -1) {
            String t = getText();
            int length = t == null ? 0 : t.length();
            if (index < -1 || index >= length) throw new IllegalArgumentException("index == " + index);
        }
        displayedMnemonicIndex = index;
        firePropertyChange("displayedMnemonicIndex", old, index);
        if (index != old) { revalidate(); repaint(); }
    }
    public int getDisplayedMnemonicIndex() { return displayedMnemonicIndex; }

    private void updateDisplayedMnemonicIndex(String t, int key) {
        setDisplayedMnemonicIndex(findDisplayedMnemonicIndex(t, key));
    }

    /** 8u SwingUtilities.findDisplayedMnemonicIndex: first case-insensitive match of the key. */
    static int findDisplayedMnemonicIndex(String t, int key) {
        if (t == null || key == '\0') return -1;
        char upper = Character.toUpperCase((char) key);
        char lower = Character.toLowerCase((char) key);
        int upperIndex = t.indexOf(upper);
        int lowerIndex = t.indexOf(lower);
        if (upperIndex == -1) return lowerIndex;
        if (lowerIndex == -1) return upperIndex;
        return lowerIndex < upperIndex ? lowerIndex : upperIndex;
    }

    public void setActionCommand(String s) { model.setActionCommand(s); }
    public String getActionCommand() { return model.getActionCommand() != null ? model.getActionCommand() : text; }

    /**
     * Swing's Action binding: the button takes its text/icon/tooltip/mnemonic/command/
     * enabled (and, for toggles, selected) state from the Action, follows later edits to
     * it, and fires it as an ActionListener. Storing it alone left menu items built as
     * `new JMenuItem(new AbstractAction("Go to wiki..") {...})` blank and inert.
     */
    public void setAction(Action a) {
        Action old = action;
        if (old != null && old.equals(a)) return;
        action = a;
        if (old != null) {
            removeActionListener(old);
            if (actionPropertyListener != null) old.removePropertyChangeListener(actionPropertyListener);
            actionPropertyListener = null;
        }
        configurePropertiesFromAction(a);
        if (a != null) {
            if (!java.util.Arrays.asList(getActionListeners()).contains(a)) addActionListener(a);
            actionPropertyListener = createActionPropertyChangeListener(a);
            a.addPropertyChangeListener(actionPropertyListener);
        }
    }
    public Action getAction() { return action; }

    private java.beans.PropertyChangeListener actionPropertyListener;
    private boolean hideActionText;

    @Override
    void clientPropertyChanged(Object key, Object oldValue, Object newValue) {
        if (key == "hideActionText") {
            boolean current = (newValue instanceof Boolean) ? (Boolean) newValue : false;
            if (getHideActionText() != current) {
                setHideActionText(current);
            }
        }
    }

    public boolean getHideActionText() { return hideActionText; }
    public void setHideActionText(boolean hide) {
        if (hide == hideActionText) return;
        hideActionText = hide;
        if (action != null) setTextFromAction(action, false);
        firePropertyChange("hideActionText", !hide, hide);
    }

    protected void configurePropertiesFromAction(Action a) {
        setMnemonicFromAction(a);
        setTextFromAction(a, false);
        setToolTipText(a != null ? (String) a.getValue(Action.SHORT_DESCRIPTION) : null);
        setIconFromAction(a);
        setActionCommand(a != null ? (String) a.getValue(Action.ACTION_COMMAND_KEY) : null);
        setEnabled(a == null || a.isEnabled());
        if (a != null && a.getValue(Action.SELECTED_KEY) != null && shouldUpdateSelectedStateFromAction()) {
            setSelectedFromAction(a);
        }
        setDisplayedMnemonicIndexFromAction(a, false);
    }

    private void setDisplayedMnemonicIndexFromAction(Action a, boolean fromPropertyChange) {
        Object value = a == null ? null : a.getValue(Action.DISPLAYED_MNEMONIC_INDEX_KEY);
        if (fromPropertyChange || value instanceof Integer) {
            int index = value instanceof Integer ? (Integer) value : -1;
            String t = getText();
            if (t == null || index >= t.length()) index = -1;
            setDisplayedMnemonicIndex(index);
        }
    }

    /** Follows the Action's PropertyChangeEvents. Weakly held, like Swing, so a long-lived
     *  shared Action doesn't pin every button ever built from it. */
    protected java.beans.PropertyChangeListener createActionPropertyChangeListener(Action a) {
        return createActionPropertyChangeListener0(a);
    }

    java.beans.PropertyChangeListener createActionPropertyChangeListener0(Action a) {
        final java.lang.ref.WeakReference<AbstractButton> ref = new java.lang.ref.WeakReference<>(this);
        return new java.beans.PropertyChangeListener() {
            @Override public void propertyChange(java.beans.PropertyChangeEvent e) {
                AbstractButton b = ref.get();
                Action source = (Action) e.getSource();
                if (b == null) { source.removePropertyChangeListener(this); return; }
                if (b.getAction() != source) return;
                b.actionPropertyChanged(source, e.getPropertyName());
            }
        };
    }

    protected void actionPropertyChanged(Action a, String propertyName) {
        if (propertyName == null) { configurePropertiesFromAction(a); return; }
        switch (propertyName) {
            case Action.NAME: setTextFromAction(a, true); break;
            case "enabled": setEnabled(a.isEnabled()); break;
            case Action.SHORT_DESCRIPTION: setToolTipText((String) a.getValue(Action.SHORT_DESCRIPTION)); break;
            case Action.SMALL_ICON:
            case Action.LARGE_ICON_KEY: setIconFromAction(a); break;
            case Action.MNEMONIC_KEY: setMnemonicFromAction(a); break;
            case Action.ACTION_COMMAND_KEY: setActionCommand((String) a.getValue(Action.ACTION_COMMAND_KEY)); break;
            case Action.SELECTED_KEY:
                if (a.getValue(Action.SELECTED_KEY) != null && shouldUpdateSelectedStateFromAction()) setSelectedFromAction(a);
                break;
            case Action.DISPLAYED_MNEMONIC_INDEX_KEY: setDisplayedMnemonicIndexFromAction(a, true); break;
            default: break;
        }
    }

    private void setTextFromAction(Action a, boolean propertyChange) {
        if (!propertyChange) setText(a != null && !hideActionText ? (String) a.getValue(Action.NAME) : null);
        else if (!hideActionText) setText((String) a.getValue(Action.NAME));
    }

    /** LARGE_ICON_KEY wins over SMALL_ICON for buttons; JMenuItem only uses SMALL_ICON. */
    void setIconFromAction(Action a) {
        Icon ic = null;
        if (a != null) {
            ic = (Icon) a.getValue(Action.LARGE_ICON_KEY);
            if (ic == null) ic = (Icon) a.getValue(Action.SMALL_ICON);
        }
        setIcon(ic);
    }

    private void setMnemonicFromAction(Action a) {
        Object n = a == null ? null : a.getValue(Action.MNEMONIC_KEY);
        setMnemonic(n instanceof Integer ? (Integer) n : '\0');
    }

    private void setSelectedFromAction(Action a) {
        boolean selected = a != null && Boolean.TRUE.equals(a.getValue(Action.SELECTED_KEY));
        if (selected != isSelected()) setSelected(selected);
    }

    /** Only toggle-style buttons mirror Action.SELECTED_KEY. */
    boolean shouldUpdateSelectedStateFromAction() { return false; }

    public void addActionListener(ActionListener l) { listenerList.add(ActionListener.class, l); }
    public void removeActionListener(ActionListener l) { listenerList.remove(ActionListener.class, l); }
    public ActionListener[] getActionListeners() { return listenerList.getListeners(ActionListener.class); }
    public void addItemListener(ItemListener l) { listenerList.add(ItemListener.class, l); }
    public void removeItemListener(ItemListener l) { listenerList.remove(ItemListener.class, l); }
    public ItemListener[] getItemListeners() { return listenerList.getListeners(ItemListener.class); }
    public ChangeListener[] getChangeListeners() { return listenerList.getListeners(ChangeListener.class); }
    public void addChangeListener(ChangeListener l) { listenerList.add(ChangeListener.class, l); }
    public void removeChangeListener(ChangeListener l) { listenerList.remove(ChangeListener.class, l); }

    // Whether or not we've set the LayoutManager.
    private boolean setLayout = false;

    /**
     * Adds the specified component to this container at the specified
     * index, refer to
     * {@link java.awt.Container#addImpl(Component, Object, int)}
     * for a complete description of this method.
     *
     * @param     comp the component to be added
     * @param     constraints an object expressing layout constraints
     *                 for this component
     * @param     index the position in the container's list at which to
     *                 insert the component, where <code>-1</code>
     *                 means append to the end
     * @exception IllegalArgumentException if <code>index</code> is invalid
     * @exception IllegalArgumentException if adding the container's parent
     *                  to itself
     * @exception IllegalArgumentException if adding a window to a container
     * @since 1.5
     */
    protected void addImpl(Component comp, Object constraints, int index) {
        if (!setLayout) {
            setLayout(new OverlayLayout(this));
        }
        super.addImpl(comp, constraints, index);
    }

    /**
     * Sets the layout manager for this container, refer to
     * {@link java.awt.Container#setLayout(LayoutManager)}
     * for a complete description of this method.
     *
     * @param mgr the specified layout manager
     * @since 1.5
     */
    public void setLayout(LayoutManager mgr) {
        setLayout = true;
        super.setLayout(mgr);
    }

    // *** Deprecated java.awt.Button APIs below *** //

    /**
     * Returns the label text.
     *
     * @return a <code>String</code> containing the label
     * @deprecated - Replaced by <code>getText</code>
     */
    @Deprecated
    public String getLabel() {
        return getText();
    }

    /**
     * Sets the label text.
     *
     * @param label  a <code>String</code> containing the text
     * @deprecated - Replaced by <code>setText(text)</code>
     * @beaninfo
     *        bound: true
     *  description: Replace by setText(text)
     */
    @Deprecated
    public void setLabel(String label) {
        setText(label);
    }

   /**
     * Returns an array (length 1) containing the label or
     * <code>null</code> if the button is not selected.
     *
     * @return an array containing 1 Object: the text of the button,
     *         if the item is selected; otherwise <code>null</code>
     */
    public Object[] getSelectedObjects() {
        if (isSelected() == false) {
            return null;
        }
        Object[] selectedObjects = new Object[1];
        selectedObjects[0] = getText();
        return selectedObjects;
    }

    /**
     * This is overridden to return false if the current <code>Icon</code>'s
     * <code>Image</code> is not equal to the
     * passed in <code>Image</code> <code>img</code>.
     *
     * @param img  the <code>Image</code> to be compared
     * @param infoflags flags used to repaint the button when the image
     *          is updated and which determine how much is to be painted
     * @param x  the x coordinate
     * @param y  the y coordinate
     * @param w  the width
     * @param h  the height
     * @see     java.awt.image.ImageObserver
     * @see     java.awt.Component#imageUpdate(java.awt.Image, int, int, int, int, int)
     */
    public boolean imageUpdate(Image img, int infoflags,
                               int x, int y, int w, int h) {
        Icon iconDisplayed = null;

        if (!model.isEnabled()) {
            if (model.isSelected()) {
                iconDisplayed = getDisabledSelectedIcon();
            } else {
                iconDisplayed = getDisabledIcon();
            }
        } else if (model.isPressed() && model.isArmed()) {
            iconDisplayed = getPressedIcon();
        } else if (isRolloverEnabled() && model.isRollover()) {
            if (model.isSelected()) {
                iconDisplayed = getRolloverSelectedIcon();
            } else {
                iconDisplayed = getRolloverIcon();
            }
        } else if (model.isSelected()) {
            iconDisplayed = getSelectedIcon();
        }

        if (iconDisplayed == null) {
            iconDisplayed = getIcon();
        }

        if (iconDisplayed == null
            || !SwingUtilities.doesIconReferenceImage(iconDisplayed, img)) {
            // We don't know about this image, disable the notification so
            // we don't keep repainting.
            return false;
        }
        return super.imageUpdate(img, infoflags, x, y, w, h);
    }

    /**
     * Returns a string representation of this <code>AbstractButton</code>.
     * This method
     * is intended to be used only for debugging purposes, and the
     * content and format of the returned string may vary between
     * implementations. The returned string may be empty but may not
     * be <code>null</code>.
     * <P>
     * Overriding <code>paramString</code> to provide information about the
     * specific new aspects of the JFC components.
     *
     * @return  a string representation of this <code>AbstractButton</code>
     */
    protected String paramString() {
        String iconString = ((icon != null)
                                    && (icon != this) ?
                                    icon.toString() : "");
        String pressedIconString = ((pressedIcon != null)
                                    && (pressedIcon != this) ?
                                    pressedIcon.toString() : "");
        String disabledIconString = ((disabledIcon != null)
                                     && (disabledIcon != this) ?
                                     disabledIcon.toString() : "");
        String selectedIconString = ((selectedIcon != null)
                                     && (selectedIcon != this) ?
                                     selectedIcon.toString() : "");
        String disabledSelectedIconString = ((disabledSelectedIcon != null) &&
                                             (disabledSelectedIcon != this) ?
                                             disabledSelectedIcon.toString()
                                             : "");
        String rolloverIconString = ((rolloverIcon != null)
                                     && (rolloverIcon != this) ?
                                     rolloverIcon.toString() : "");
        String rolloverSelectedIconString = ((rolloverSelectedIcon != null) &&
                                             (rolloverSelectedIcon != this) ?
                                             rolloverSelectedIcon.toString()
                                             : "");
        String paintBorderString = (isBorderPainted() ? "true" : "false");
        String paintFocusString = (isFocusPainted() ? "true" : "false");
        String rolloverEnabledString = (rolloverEnabled ? "true" : "false");

        return super.paramString() +
        ",icon=" + iconString +
        ",disabledIcon=" + disabledIconString +
        ",disabledSelectedIcon=" + disabledSelectedIconString +
        ",margin=" + margin +
        ",paintBorder=" + paintBorderString +
        ",paintFocus=" + paintFocusString +
        ",pressedIcon=" + pressedIconString +
        ",rolloverEnabled=" + rolloverEnabledString +
        ",rolloverIcon=" + rolloverIconString +
        ",rolloverSelectedIcon=" + rolloverSelectedIconString +
        ",selectedIcon=" + selectedIconString +
        ",text=" + text;
    }


    /**
     * Extends <code>ChangeListener</code> to be serializable.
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
    @SuppressWarnings("serial")
    protected class ButtonChangeListener implements ChangeListener, Serializable {
        // NOTE: This class is NOT used, instead the functionality has
        // been moved to Handler.
        ButtonChangeListener() {
        }

        public void stateChanged(ChangeEvent e) {
            getHandler().stateChanged(e);
        }
    }


    /**
     * The button model's <code>changeListener</code>.
     */
    protected ChangeListener changeListener = null;

    /**
     * The button model's <code>ActionListener</code>.
     */
    protected ActionListener actionListener = null;

    /**
     * The button model's <code>ItemListener</code>.
     */
    protected ItemListener itemListener = null;


    /**
     * Only one <code>ChangeEvent</code> is needed per button
     * instance since the
     * event's only state is the source property.  The source of events
     * generated is always "this".
     */
    protected transient ChangeEvent changeEvent;


    /**
     * Notifies all listeners that have registered interest for
     * notification on this event type.  The event instance
     * is lazily created.
     * @see EventListenerList
     */
    protected void fireStateChanged() {
        // Guaranteed to return a non-null array
        Object[] listeners = listenerList.getListenerList();
        // Process the listeners last to first, notifying
        // those that are interested in this event
        for (int i = listeners.length-2; i>=0; i-=2) {
            if (listeners[i]==ChangeListener.class) {
                // Lazily create the event:
                if (changeEvent == null)
                    changeEvent = new ChangeEvent(this);
                ((ChangeListener)listeners[i+1]).stateChanged(changeEvent);
            }
        }
    }


    /**
     * Subclasses that want to handle <code>ChangeEvents</code> differently
     * can override this to return another <code>ChangeListener</code>
     * implementation.
     *
     * @return the new <code>ChangeListener</code>
     */
    protected ChangeListener createChangeListener() {
        return getHandler();
    }


    /**
     * Notifies all listeners that have registered interest for
     * notification on this event type.  The event instance
     * is lazily created using the <code>event</code> parameter.
     *
     * @param event  the <code>ItemEvent</code> object
     * @see EventListenerList
     */
    protected void fireItemStateChanged(ItemEvent event) {
        // Guaranteed to return a non-null array
        Object[] listeners = listenerList.getListenerList();
        ItemEvent e = null;
        // Process the listeners last to first, notifying
        // those that are interested in this event
        for (int i = listeners.length-2; i>=0; i-=2) {
            if (listeners[i]==ItemListener.class) {
                // Lazily create the event:
                if (e == null) {
                    e = new ItemEvent(AbstractButton.this,
                                      ItemEvent.ITEM_STATE_CHANGED,
                                      AbstractButton.this,
                                      event.getStateChange());
                }
                ((ItemListener)listeners[i+1]).itemStateChanged(e);
            }
        }
        if (accessibleContext != null) {
            if (event.getStateChange() == ItemEvent.SELECTED) {
                accessibleContext.firePropertyChange(
                    AccessibleContext.ACCESSIBLE_STATE_PROPERTY,
                    null, AccessibleState.SELECTED);
                accessibleContext.firePropertyChange(
                    AccessibleContext.ACCESSIBLE_VALUE_PROPERTY,
                    Integer.valueOf(0), Integer.valueOf(1));
            } else {
                accessibleContext.firePropertyChange(
                    AccessibleContext.ACCESSIBLE_STATE_PROPERTY,
                    AccessibleState.SELECTED, null);
                accessibleContext.firePropertyChange(
                    AccessibleContext.ACCESSIBLE_VALUE_PROPERTY,
                    Integer.valueOf(1), Integer.valueOf(0));
            }
        }
    }



    protected ActionListener createActionListener() {
        return getHandler();
    }



    protected ItemListener createItemListener() {
        return getHandler();
    }
}
