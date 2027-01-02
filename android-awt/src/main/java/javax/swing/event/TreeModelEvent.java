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
package javax.swing.event;

import java.util.EventObject;
import javax.swing.tree.TreePath;

public class TreeModelEvent extends EventObject {
    private static final long serialVersionUID = 5061611472566089751L;
    protected TreePath path;
    protected int[] childIndices;
    protected Object[] children;

    public TreeModelEvent(Object source, TreePath path) {
        super(source);
        this.path = path;
    }

    public TreeModelEvent(Object source, TreePath path, int[] indices, Object[] children) {
        super(source);
        this.path = path; this.childIndices = indices; this.children = children;
    }

    public TreeModelEvent(Object source, Object[] path) {
        super(source);
        this.path = path == null ? null : new TreePath(path);
    }

    public TreeModelEvent(Object source, Object[] path, int[] indices, Object[] children) {
        this(source, path == null ? null : new TreePath(path), indices, children);
    }
    public Object[] getPath() { return path == null ? null : path.getPath(); }
    public TreePath getTreePath() { return path; }
    public int[] getChildIndices() { return childIndices == null ? null : childIndices.clone(); }
    public Object[] getChildren() { return children == null ? null : children.clone(); }


    /**
     * Returns a string that displays and identifies this object's
     * properties.
     *
     * @return a String representation of this object
     */
    public String toString() {
        StringBuffer   retBuffer = new StringBuffer();

        retBuffer.append(getClass().getName() + " " +
                         Integer.toString(hashCode()));
        if(path != null)
            retBuffer.append(" path " + path);
        if(childIndices != null) {
            retBuffer.append(" indices [ ");
            for(int counter = 0; counter < childIndices.length; counter++)
                retBuffer.append(Integer.toString(childIndices[counter])+ " ");
            retBuffer.append("]");
        }
        if(children != null) {
            retBuffer.append(" children [ ");
            for(int counter = 0; counter < children.length; counter++)
                retBuffer.append(children[counter] + " ");
            retBuffer.append("]");
        }
        return retBuffer.toString();
    }
}
