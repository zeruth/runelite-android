/*
 * Copyright (c) 2026, Tyler Bochard
 * All rights reserved.
 *
 * Part of android-awt, the Android shadow of the desktop JDK surface used by
 * runelite-android. Original work of this project, not derived from OpenJDK;
 * licensed under the BSD 2-Clause License (see the LICENSE file at the
 * repository root). Files ported from OpenJDK carry the OpenJDK header instead;
 * see android-awt/LICENSE.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are met:
 *
 * 1. Redistributions of source code must retain the above copyright notice, this
 *    list of conditions and the following disclaimer.
 * 2. Redistributions in binary form must reproduce the above copyright notice,
 *    this list of conditions and the following disclaimer in the documentation
 *    and/or other materials provided with the distribution.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
 * AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
 * IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE
 * DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDER OR CONTRIBUTORS BE LIABLE
 * FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL
 * DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR
 * SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER
 * CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY,
 * OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE
 * OF THIS SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package sun.awt;

import java.util.HashMap;
import java.util.Map;

/**
 * The per-application table Swing keeps its shared state in. The JDK makes one per applet thread
 * group; an Android process is a single application, so there is exactly one here and it is never
 * disposed.
 */
public final class AppContext {
    /** Guards the lazy creation of the event queue in the JDK; kept for callers that lock on it. */
    public static final Object EVENT_QUEUE_KEY = new StringBuffer("EventQueue");

    private static final AppContext MAIN = new AppContext();

    private final Map<Object, Object> table = new HashMap<>();

    private AppContext() {
    }

    /** The application's context; never null. */
    public static AppContext getAppContext() {
        return MAIN;
    }

    public static boolean isMainContext(AppContext context) {
        return context == MAIN;
    }

    public Object get(Object key) {
        synchronized (table) {
            return table.get(key);
        }
    }

    /** Stores {@code value}, or removes the key when it is null as the JDK does not; returns the old value. */
    public Object put(Object key, Object value) {
        synchronized (table) {
            return value == null ? table.remove(key) : table.put(key, value);
        }
    }

    public Object remove(Object key) {
        synchronized (table) {
            return table.remove(key);
        }
    }

    public boolean isDisposed() {
        return false;
    }
}
