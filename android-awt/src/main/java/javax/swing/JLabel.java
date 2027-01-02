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

import java.text.BreakIterator;

import javax.swing.text.StyledDocument;
import javax.swing.text.Element;
import javax.swing.text.BadLocationException;
import javax.swing.text.View;
import javax.swing.text.AttributeSet;
import javax.swing.text.Position;
import javax.swing.text.Document;
import javax.accessibility.AccessibleRelationSet;
import javax.accessibility.Accessible;
import javax.accessibility.AccessibleRelation;
import javax.accessibility.AccessibleText;
import javax.accessibility.AccessibleContext;
import javax.accessibility.AccessibleRole;
import javax.accessibility.AccessibleKeyBinding;
import javax.accessibility.AccessibleIcon;
import javax.accessibility.AccessibleExtendedComponent;
import java.awt.geom.Rectangle2D;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.Insets;
import java.awt.Point;
import java.awt.Component;
import java.awt.Image;

public class JLabel extends JComponent implements SwingConstants, javax.accessibility.Accessible {
    private static final String uiClassID = "LabelUI";
    public javax.swing.plaf.LabelUI getUI() { return (javax.swing.plaf.LabelUI) ui; }
    public String getUIClassID() { return uiClassID; }

    public javax.accessibility.AccessibleContext getAccessibleContext() {
        if (accessibleContext == null) {
            accessibleContext = new AccessibleJLabel();
        }
        return accessibleContext;
    }

    /**
     * The class used to obtain the accessible role for this object.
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
    protected class AccessibleJLabel extends AccessibleJComponent
        implements AccessibleText, AccessibleExtendedComponent {

        /**
         * Get the accessible name of this object.
         *
         * @return the localized name of the object -- can be null if this
         * object does not have a name
         * @see AccessibleContext#setAccessibleName
         */
        public String getAccessibleName() {
            String name = accessibleName;

            if (name == null) {
                name = (String)getClientProperty(AccessibleContext.ACCESSIBLE_NAME_PROPERTY);
            }
            if (name == null) {
                name = JLabel.this.getText();
            }
            if (name == null) {
                name = super.getAccessibleName();
            }
            return name;
        }

        /**
         * Get the role of this object.
         *
         * @return an instance of AccessibleRole describing the role of the
         * object
         * @see AccessibleRole
         */
        public AccessibleRole getAccessibleRole() {
            return AccessibleRole.LABEL;
        }

        /**
         * Get the AccessibleIcons associated with this object if one
         * or more exist.  Otherwise return null.
         * @since 1.3
         */
        public AccessibleIcon [] getAccessibleIcon() {
            Icon icon = getIcon();
            if (icon instanceof Accessible) {
                AccessibleContext ac =
                ((Accessible)icon).getAccessibleContext();
                if (ac != null && ac instanceof AccessibleIcon) {
                    return new AccessibleIcon[] { (AccessibleIcon)ac };
                }
            }
            return null;
        }

        /**
         * Get the AccessibleRelationSet associated with this object if one
         * exists.  Otherwise return null.
         * @see AccessibleRelation
         * @since 1.3
         */
        public AccessibleRelationSet getAccessibleRelationSet() {
            // Check where the AccessibleContext's relation
            // set already contains a LABEL_FOR relation.
            AccessibleRelationSet relationSet
                = super.getAccessibleRelationSet();

            if (!relationSet.contains(AccessibleRelation.LABEL_FOR)) {
                Component c = JLabel.this.getLabelFor();
                if (c != null) {
                    AccessibleRelation relation
                        = new AccessibleRelation(AccessibleRelation.LABEL_FOR);
                    relation.setTarget(c);
                    relationSet.add(relation);
                }
            }
            return relationSet;
        }


        /* AccessibleText ---------- */

        public AccessibleText getAccessibleText() {
            View view = (View)JLabel.this.getClientProperty("html");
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
         * @param p the Point in local coordinates
         * @return the zero-based index of the character under Point p; if
         * Point is invalid returns -1.
         * @since 1.3
         */
        public int getIndexAtPoint(Point p) {
            View view = (View) JLabel.this.getClientProperty("html");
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
         * Returns the bounding box of the character at the given
         * index in the string.  The bounds are returned in local
         * coordinates. If the index is invalid, <code>null</code> is returned.
         *
         * @param i the index into the String
         * @return the screen coordinates of the character's bounding box.
         * If the index is invalid, <code>null</code> is returned.
         * @since 1.3
         */
        public Rectangle getCharacterBounds(int i) {
            View view = (View) JLabel.this.getClientProperty("html");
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
            View view = (View) JLabel.this.getClientProperty("html");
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
            View view = (View) JLabel.this.getClientProperty("html");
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

            View view = (View) JLabel.this.getClientProperty("html");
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

            String text = JLabel.this.getText();
            Icon icon = (JLabel.this.isEnabled()) ? JLabel.this.getIcon() : JLabel.this.getDisabledIcon();

            if ((icon == null) && (text == null)) {
                return null;
            }

            Rectangle paintIconR = new Rectangle();
            Rectangle paintTextR = new Rectangle();
            Rectangle paintViewR = new Rectangle();
            Insets paintViewInsets = new Insets(0, 0, 0, 0);

            paintViewInsets = JLabel.this.getInsets(paintViewInsets);
            paintViewR.x = paintViewInsets.left;
            paintViewR.y = paintViewInsets.top;
            paintViewR.width = JLabel.this.getWidth() - (paintViewInsets.left + paintViewInsets.right);
            paintViewR.height = JLabel.this.getHeight() - (paintViewInsets.top + paintViewInsets.bottom);

            String clippedText = SwingUtilities.layoutCompoundLabel(
                (JComponent)JLabel.this,
                getFontMetrics(getFont()),
                text,
                icon,
                JLabel.this.getVerticalAlignment(),
                JLabel.this.getHorizontalAlignment(),
                JLabel.this.getVerticalTextPosition(),
                JLabel.this.getHorizontalTextPosition(),
                paintViewR,
                paintIconR,
                paintTextR,
                JLabel.this.getIconTextGap());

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
            return JLabel.this.getToolTipText();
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
            int mnemonic = JLabel.this.getDisplayedMnemonic();
            if (mnemonic == 0) {
                return null;
            }
            return new LabelKeyBinding(mnemonic);
        }

        class LabelKeyBinding implements AccessibleKeyBinding {
            int mnemonic;

            LabelKeyBinding(int mnemonic) {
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
    private static final long serialVersionUID = 5496508283662221534L;

    private String text = "";
    private Icon icon;
    private int horizontalAlignment = LEADING;
    private int verticalAlignment = CENTER;
    private int horizontalTextPosition = TRAILING;
    private int verticalTextPosition = CENTER;
    private int iconTextGap = 4;

    // Each constructor ends with updateUI() as in 8u, so every label paints through its
    // look and feel's LabelUI.
    public JLabel() { updateUI(); }
    public JLabel(Icon image) { this.icon = image; updateUI(); }
    public JLabel(Icon image, int horizontalAlignment) { this.icon = image; this.horizontalAlignment = horizontalAlignment; updateUI(); }
    public JLabel(String text) { this.text = text == null ? "" : text; updateUI(); }
    public JLabel(String text, int horizontalAlignment) { this.text = text == null ? "" : text; this.horizontalAlignment = horizontalAlignment; updateUI(); }
    public JLabel(String text, Icon icon, int horizontalAlignment) {
        this.text = text == null ? "" : text; this.icon = icon; this.horizontalAlignment = horizontalAlignment;
        updateUI();
    }

    /**
     * Resets the UI property to a value from the current look and feel.
     *
     * @see JComponent#updateUI
     */
    public void updateUI() {
        setUI((javax.swing.plaf.LabelUI) UIManager.getUI(this));
    }

    public String getText() { return text; }
    public void setText(String text) {
        String old = this.text;
        this.text = text == null ? "" : text; cachedPref = null;
        firePropertyChange("text", old, this.text);
        // 8u: setText re-derives the underline position from the mnemonic.
        if (displayedMnemonic != 0) {
            setDisplayedMnemonicIndex(findDisplayedMnemonicIndex(this.text, displayedMnemonic));
        }
        if (!this.text.equals(old)) {
            revalidate();
            repaint();
        }
    }
    public Icon getIcon() { return icon; }
    public void setIcon(Icon icon) {
        Icon old = this.icon;
        // 8u: a derived (not explicitly set) disabled icon is dropped so it tracks the new icon.
        if (icon != old && !disabledIconSet) {
            disabledIcon = null;
        }
        this.icon = icon;
        cachedPref = null;
        firePropertyChange("icon", old, icon);
        if (icon != old) {
            if (icon == null || old == null || icon.getIconWidth() != old.getIconWidth()
                    || icon.getIconHeight() != old.getIconHeight()) {
                revalidate();
            }
            repaint();
        }
    }
    @Override
    public void setFont(java.awt.Font f) { super.setFont(f); cachedPref = null; invalidate(); }
    private Icon disabledIcon;
    protected java.awt.Component labelFor;
    private boolean disabledIconSet;
    private int displayedMnemonic,displayedMnemonicIndex=-1;

    /** Client property key set on the labelled component by {@link #setLabelFor}. */
    static final String LABELED_BY_PROPERTY = "labeledBy";

    /**
     * Returns the icon used by the label when it's disabled. As in 8u, when no
     * disabled icon was set one is derived once from the default icon through
     * the look and feel, and {@code null} is returned when none can be made.
     */
    public Icon getDisabledIcon() {
        if (!disabledIconSet && disabledIcon == null && icon != null) {
            LookAndFeel laf = UIManager.getLookAndFeel();
            disabledIcon = laf != null ? laf.getDisabledIcon(this, icon)
                    : icon instanceof ImageIcon
                            ? new ImageIcon(GrayFilter.createDisabledImage(((ImageIcon) icon).getImage()))
                            : null;
            if (disabledIcon != null) {
                firePropertyChange("disabledIcon", null, disabledIcon);
            }
        }
        return disabledIcon;
    }

    public void setDisabledIcon(Icon disabledIcon) {
        Icon oldValue = this.disabledIcon;
        this.disabledIcon = disabledIcon;
        disabledIconSet = (disabledIcon != null);
        firePropertyChange("disabledIcon", oldValue, disabledIcon);
        if (disabledIcon != oldValue) {
            if (disabledIcon == null || oldValue == null
                    || disabledIcon.getIconWidth() != oldValue.getIconWidth()
                    || disabledIcon.getIconHeight() != oldValue.getIconHeight()) {
                revalidate();
            }
            if (!isEnabled()) {
                repaint();
            }
        }
    }
    public int getHorizontalAlignment() { return horizontalAlignment; }
    public void setHorizontalAlignment(int value) {
        int old = horizontalAlignment;
        horizontalAlignment = checkHorizontalKey(value, "horizontalAlignment");
        cachedPref = null;
        firePropertyChange("horizontalAlignment", old, value);
        if (value != old) {
            revalidate();
            repaint();
        }
    }
    public int getVerticalAlignment() { return verticalAlignment; }
    public void setVerticalAlignment(int value) {
        int old = verticalAlignment;
        verticalAlignment = checkVerticalKey(value, "verticalAlignment");
        cachedPref = null;
        firePropertyChange("verticalAlignment", old, value);
        if (value != old) {
            revalidate();
            repaint();
        }
    }
    public int getHorizontalTextPosition() { return horizontalTextPosition; }
    public void setHorizontalTextPosition(int value) {
        int old = horizontalTextPosition;
        horizontalTextPosition = checkHorizontalKey(value, "horizontalTextPosition");
        cachedPref = null;
        firePropertyChange("horizontalTextPosition", old, value);
        if (value != old) {
            revalidate();
            repaint();
        }
    }
    public int getVerticalTextPosition() { return verticalTextPosition; }
    public void setVerticalTextPosition(int value) {
        int old = verticalTextPosition;
        verticalTextPosition = checkVerticalKey(value, "verticalTextPosition");
        cachedPref = null;
        firePropertyChange("verticalTextPosition", old, value);
        if (value != old) {
            revalidate();
            repaint();
        }
    }
    public int getIconTextGap() { return iconTextGap; }
    public void setIconTextGap(int value) {
        int old = iconTextGap;
        iconTextGap = value;
        cachedPref = null;
        firePropertyChange("iconTextGap", old, value);
        if (value != old) {
            revalidate();
            repaint();
        }
    }
    /**
     * Sets the component this label labels; as in 8u the labelled
     * {@code JComponent} gets the {@code labeledBy} client property, which its
     * accessible name falls back to.
     */
    public void setLabelFor(java.awt.Component c) {
        java.awt.Component oldC = labelFor;
        labelFor = c;
        firePropertyChange("labelFor", oldC, c);
        if (oldC instanceof JComponent) {
            ((JComponent) oldC).putClientProperty(LABELED_BY_PROPERTY, null);
        }
        if (c instanceof JComponent) {
            ((JComponent) c).putClientProperty(LABELED_BY_PROPERTY, this);
        }
    }
    public java.awt.Component getLabelFor() { return labelFor; }

    /*
     * 8u leaves the Alt+key binding to BasicLabelUI's input map; the shadow label
     * usually has no delegate, so it registers the focus-transfer action itself.
     */
    public void setDisplayedMnemonic(int key) {
        int oldKey = displayedMnemonic;
        if (oldKey != 0) {
            unregisterKeyboardAction(KeyStroke.getKeyStroke(oldKey, java.awt.event.InputEvent.ALT_DOWN_MASK));
        }
        displayedMnemonic = key;
        if (key != 0) {
            registerKeyboardAction(e -> {
                if (labelFor != null) {
                    labelFor.requestFocusInWindow();
                }
            }, KeyStroke.getKeyStroke(key, java.awt.event.InputEvent.ALT_DOWN_MASK), WHEN_IN_FOCUSED_WINDOW);
        }
        firePropertyChange("displayedMnemonic", oldKey, key);
        setDisplayedMnemonicIndex(findDisplayedMnemonicIndex(getText(), key));
        if (key != oldKey) {
            revalidate();
            repaint();
        }
    }
    public void setDisplayedMnemonic(char aChar) {
        int vk = java.awt.event.KeyEvent.getExtendedKeyCodeForChar(aChar);
        if (vk != java.awt.event.KeyEvent.VK_UNDEFINED) {
            setDisplayedMnemonic(vk);
        }
    }
    public int getDisplayedMnemonic() { return displayedMnemonic; }

    public void setDisplayedMnemonicIndex(int index) throws IllegalArgumentException {
        int oldValue = displayedMnemonicIndex;
        if (index != -1) {
            int textLength = text == null ? 0 : text.length();
            if (index < -1 || index >= textLength) {
                throw new IllegalArgumentException("index == " + index);
            }
        }
        displayedMnemonicIndex = index;
        firePropertyChange("displayedMnemonicIndex", oldValue, index);
        if (index != oldValue) {
            revalidate();
            repaint();
        }
    }
    public int getDisplayedMnemonicIndex() { return displayedMnemonicIndex; }

    /** SwingUtilities.findDisplayedMnemonicIndex of 8u: first case-insensitive hit. */
    private static int findDisplayedMnemonicIndex(String text, int mnemonic) {
        if (text == null || mnemonic == '\0') {
            return -1;
        }
        char uc = Character.toUpperCase((char) mnemonic);
        char lc = Character.toLowerCase((char) mnemonic);
        int uci = text.indexOf(uc);
        int lci = text.indexOf(lc);
        if (uci == -1) {
            return lci;
        } else if (lci == -1) {
            return uci;
        }
        return (lci < uci) ? lci : uci;
    }

    /** JShadowedLabel and friends call the typed overload — accept and discard. */
    public void setUI(javax.swing.plaf.LabelUI ui) { super.setUI(ui); }

    /*
     * The shadow JLabel paints itself and installs no delegate unless one is set, while a
     * JDK JLabel always has one; without it the shared Basic delegate answers, so the
     * baseline (GroupLayout baseline groups, TitledBorder) matches the JDK's for plain text.
     */
    @Override
    public int getBaseline(int width, int height) {
        if (ui != null) {
            return super.getBaseline(width, height);
        }
        return javax.swing.plaf.basic.BasicLabelUI.createUI(this).getBaseline(this, width, height);
    }

    @Override
    public java.awt.Component.BaselineResizeBehavior getBaselineResizeBehavior() {
        if (ui != null) {
            return super.getBaselineResizeBehavior();
        }
        return javax.swing.plaf.basic.BasicLabelUI.createUI(this).getBaselineResizeBehavior(this);
    }

    /** Cached content size (text + icon, no insets) — invalidated when text/icon/font
     * changes. Without this every BorderLayout layout pass remeasures the text via
     * JNI/Minikin, which dominated profile. Insets are added per call so a border change
     * needs no extra invalidation. */
    private java.awt.Dimension cachedPref;

    // Swing's JLabel constructor ends with setAlignmentX(LEFT_ALIGNMENT).
    { setAlignmentX(0f); }

    /** The delegate {@link #uiMeasures} was last computed for. */
    private transient javax.swing.plaf.ComponentUI measuredUI;
    private transient boolean uiMeasures;

    /**
     * Whether the installed delegate measures the label itself, as the JDK's
     * JComponent.getPreferredSize asks it to. BasicLabelUI's own measurement is the
     * layoutCompoundLabel one this class caches, so a delegate that inherits it (FlatLaf's
     * included) is answered from the cache rather than remeasured on every layout pass.
     */
    private boolean delegateMeasures() {
        javax.swing.plaf.ComponentUI current = ui;
        if (current == null) return false;
        if (current != measuredUI) {
            boolean measures;
            try {
                Class<?> owner = current.getClass().getMethod("getPreferredSize", JComponent.class).getDeclaringClass();
                measures = owner != javax.swing.plaf.ComponentUI.class
                        && owner != javax.swing.plaf.basic.BasicLabelUI.class;
            } catch (NoSuchMethodException impossible) {
                measures = false;
            }
            uiMeasures = measures;
            measuredUI = current;
        }
        return uiMeasures;
    }

    @Override
    public java.awt.Dimension getPreferredSize() {
        // A View answers for html, and a delegate with its own measurement for itself; only the
        // plain BasicLabelUI measurement is worth remembering between layout passes.
        if (isPreferredSizeSet() || !remembersSize()) {
            return super.getPreferredSize();
        }
        java.awt.Insets in = getInsets();
        if (cachedPref == null) {
            java.awt.Dimension d = ui.getPreferredSize(this);
            int w = d.width - in.left - in.right, h = d.height - in.top - in.bottom;
            // The +2 slack on real content absorbs Android's measurement rounding, so a label at
            // its preferred width never clips; an empty label is 0x0 as on the desktop.
            cachedPref = w <= 0 && h <= 0 ? new java.awt.Dimension() : new java.awt.Dimension(w + 2, h + 2);
        }
        return new java.awt.Dimension(cachedPref.width + in.left + in.right, cachedPref.height + in.top + in.bottom);
    }

    /**
     * Verify that key is a legal value for the horizontalAlignment properties.
     *
     * @param key the property value to check
     * @param message the IllegalArgumentException detail message
     * @exception IllegalArgumentException if key isn't LEFT, CENTER, RIGHT,
     * LEADING or TRAILING.
     * @see #setHorizontalTextPosition
     * @see #setHorizontalAlignment
     */
    protected int checkHorizontalKey(int key, String message) {
        if ((key == LEFT) ||
            (key == CENTER) ||
            (key == RIGHT) ||
            (key == LEADING) ||
            (key == TRAILING)) {
            return key;
        }
        else {
            throw new IllegalArgumentException(message);
        }
    }

    /**
     * Verify that key is a legal value for the
     * verticalAlignment or verticalTextPosition properties.
     *
     * @param key the property value to check
     * @param message the IllegalArgumentException detail message
     * @exception IllegalArgumentException if key isn't TOP, CENTER, or BOTTOM.
     * @see #setVerticalAlignment
     * @see #setVerticalTextPosition
     */
    protected int checkVerticalKey(int key, String message) {
        if ((key == TOP) || (key == CENTER) || (key == BOTTOM)) {
            return key;
        }
        else {
            throw new IllegalArgumentException(message);
        }
    }

    /**
     * This is overridden to return false if the current Icon's Image is
     * not equal to the passed in Image <code>img</code>.
     *
     * @see     java.awt.image.ImageObserver
     * @see     java.awt.Component#imageUpdate(java.awt.Image, int, int, int, int, int)
     */
    public boolean imageUpdate(Image img, int infoflags,
                               int x, int y, int w, int h) {
        // Don't use getDisabledIcon, will trigger creation of icon if icon
        // not set.
        if (!isShowing() ||
            !SwingUtilities.doesIconReferenceImage(getIcon(), img) &&
            !SwingUtilities.doesIconReferenceImage(disabledIcon, img)) {

            return false;
        }
        return super.imageUpdate(img, infoflags, x, y, w, h);
    }

    /**
     * Returns a string representation of this JLabel. This method
     * is intended to be used only for debugging purposes, and the
     * content and format of the returned string may vary between
     * implementations. The returned string may be empty but may not
     * be <code>null</code>.
     *
     * @return  a string representation of this JLabel.
     */
    protected String paramString() {
        String textString = (text != null ?
                             text : "");
        String iconString = ((icon != null)
                                    && (icon != this)  ?
                                    icon.toString() : "");
        String disabledIconString = ((disabledIcon != null)
                                     && (disabledIcon != this) ?
                                     disabledIcon.toString() : "");
        String labelForString = (labelFor  != null ?
                                 labelFor.toString() : "");
        String verticalAlignmentString;
        if (verticalAlignment == TOP) {
            verticalAlignmentString = "TOP";
        } else if (verticalAlignment == CENTER) {
            verticalAlignmentString = "CENTER";
        } else if (verticalAlignment == BOTTOM) {
            verticalAlignmentString = "BOTTOM";
        } else verticalAlignmentString = "";
        String horizontalAlignmentString;
        if (horizontalAlignment == LEFT) {
            horizontalAlignmentString = "LEFT";
        } else if (horizontalAlignment == CENTER) {
            horizontalAlignmentString = "CENTER";
        } else if (horizontalAlignment == RIGHT) {
            horizontalAlignmentString = "RIGHT";
        } else if (horizontalAlignment == LEADING) {
            horizontalAlignmentString = "LEADING";
        } else if (horizontalAlignment == TRAILING) {
            horizontalAlignmentString = "TRAILING";
        } else horizontalAlignmentString = "";
        String verticalTextPositionString;
        if (verticalTextPosition == TOP) {
            verticalTextPositionString = "TOP";
        } else if (verticalTextPosition == CENTER) {
            verticalTextPositionString = "CENTER";
        } else if (verticalTextPosition == BOTTOM) {
            verticalTextPositionString = "BOTTOM";
        } else verticalTextPositionString = "";
        String horizontalTextPositionString;
        if (horizontalTextPosition == LEFT) {
            horizontalTextPositionString = "LEFT";
        } else if (horizontalTextPosition == CENTER) {
            horizontalTextPositionString = "CENTER";
        } else if (horizontalTextPosition == RIGHT) {
            horizontalTextPositionString = "RIGHT";
        } else if (horizontalTextPosition == LEADING) {
            horizontalTextPositionString = "LEADING";
        } else if (horizontalTextPosition == TRAILING) {
            horizontalTextPositionString = "TRAILING";
        } else horizontalTextPositionString = "";

        return super.paramString() +
        ",icon=" + iconString +
        ",disabledIcon=" + disabledIconString +
        ",horizontalAlignment=" + horizontalAlignmentString +
        ",horizontalTextPosition=" + horizontalTextPositionString +
        ",iconTextGap=" + iconTextGap +
        ",labelFor=" + labelForString +
        ",text=" + textString +
        ",verticalAlignment=" + verticalAlignmentString +
        ",verticalTextPosition=" + verticalTextPositionString;
    }

    private boolean remembersSize() {
        return ui != null && !delegateMeasures()
                && getClientProperty(javax.swing.plaf.basic.BasicHTML.propertyKey) == null;
    }

    // BasicLabelUI answers a plain label's preferred size for both, here with its rounding slack.
    @Override
    public java.awt.Dimension getMinimumSize() {
        return isMinimumSizeSet() || !remembersSize() ? super.getMinimumSize() : getPreferredSize();
    }

    @Override
    public java.awt.Dimension getMaximumSize() {
        return isMaximumSizeSet() || !remembersSize() ? super.getMaximumSize() : getPreferredSize();
    }
}
