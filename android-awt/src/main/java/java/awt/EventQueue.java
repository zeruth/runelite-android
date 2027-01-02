/*
 * Copyright (c) 1996, 2014, Oracle and/or its affiliates. All rights reserved.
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

import java.util.ArrayDeque;
import java.util.Deque;

public class EventQueue {
    private static final ThreadLocal<AWTEvent> CURRENT_EVENT = new ThreadLocal<>();
    private static volatile long mostRecentEventTime = System.currentTimeMillis();
    public static AWTEvent getCurrentEvent() { return isDispatchThread() ? CURRENT_EVENT.get() : null; }
    public static long getMostRecentEventTime() { return isDispatchThread() ? mostRecentEventTime : System.currentTimeMillis(); }
    static AWTEvent beginDispatch(AWTEvent event) {
        AWTEvent previous = CURRENT_EVENT.get();
        CURRENT_EVENT.set(event);
        if (event instanceof java.awt.event.InputEvent)
            mostRecentEventTime = Math.max(mostRecentEventTime, ((java.awt.event.InputEvent) event).getWhen());
        else if (event instanceof java.awt.event.ActionEvent)
            mostRecentEventTime = Math.max(mostRecentEventTime, ((java.awt.event.ActionEvent) event).getWhen());
        return previous;
    }
    static void endDispatch(AWTEvent previous) { if (previous == null) CURRENT_EVENT.remove(); else CURRENT_EVENT.set(previous); }
    private final Deque<AWTEvent> queue = new ArrayDeque<>();

    public EventQueue() {
    }

    /**
     * Queues the event and schedules its dispatch on the EDT, in posting order. The event
     * stays visible to {@link #peekEvent} until then, so RuneLite's
     * {@code SwingUtil.pumpPendingEvents} can still drain it early through a secondary loop.
     */
    public void postEvent(AWTEvent event) {
        if (event == null) throw new NullPointerException("event");
        EventQueue next = nextQueue;
        if (next != null) {
            next.postEvent(event);
            return;
        }
        synchronized (this) {
            if (!coalesce(event)) queue.addLast(event);
            notifyAll();
        }
        EDT.execute(() -> runGuarded(this::dispatchNextPending));
    }

    /**
     * Folds the event into a pending one of the same source and id when the source's class overrides
     * {@link Component#coalesceEvents}, as the JDK does before it queues.
     */
    private boolean coalesce(AWTEvent event) {
        if (!(event.getSource() instanceof Component) || queue.isEmpty()) return false;
        Component source = (Component) event.getSource();
        if (!Component.coalescingEnabled(source.getClass())) return false;
        for (java.util.Iterator<AWTEvent> pending = queue.iterator(); pending.hasNext();) {
            AWTEvent earlier = pending.next();
            if (earlier.getSource() != source || earlier.getID() != event.getID()) continue;
            AWTEvent merged = source.coalesceEvents(earlier, event);
            if (merged == null) continue;
            java.util.List<AWTEvent> all = new java.util.ArrayList<>(queue);
            all.set(all.indexOf(earlier), merged);
            queue.clear();
            queue.addAll(all);
            return true;
        }
        return false;
    }

    private static final Object PUSH_POP_LOCK = new Object();
    private volatile EventQueue nextQueue, previousQueue;

    /** The queue events go to now: the last one pushed on top of this one. */
    final EventQueue top() {
        EventQueue top = this;
        for (EventQueue next = top.nextQueue; next != null; next = top.nextQueue) top = next;
        return top;
    }

    /**
     * Replaces the existing <code>EventQueue</code> with the specified one. Any pending events are
     * transferred to the new <code>EventQueue</code> for processing by it.
     */
    public void push(EventQueue newEventQueue) {
        if (newEventQueue == null) throw new NullPointerException("newEventQueue");
        synchronized (PUSH_POP_LOCK) {
            EventQueue top = top();
            top.moveEventsTo(newEventQueue);
            newEventQueue.previousQueue = top;
            top.nextQueue = newEventQueue;
        }
    }

    /**
     * Stops dispatching events using this <code>EventQueue</code>. Any pending events are
     * transferred to the previous <code>EventQueue</code> for processing.
     *
     * @exception java.util.EmptyStackException if no previous push was made on this <code>EventQueue</code>
     */
    protected void pop() throws java.util.EmptyStackException {
        synchronized (PUSH_POP_LOCK) {
            EventQueue top = top(), previous = top.previousQueue;
            if (previous == null) throw new java.util.EmptyStackException();
            top.previousQueue = null;
            previous.nextQueue = null;
            top.moveEventsTo(previous);
        }
    }

    private void moveEventsTo(EventQueue target) {
        java.util.List<AWTEvent> pending;
        synchronized (this) {
            pending = new java.util.ArrayList<>(queue);
            queue.clear();
        }
        for (AWTEvent event : pending) target.postEvent(event);
    }

    private void dispatchNextPending() {
        AWTEvent event;
        synchronized (this) { event = queue.pollFirst(); }
        // Null when a secondary loop or getNextEvent already took it.
        if (event != null) dispatchEvent(event);
    }

    /**
     * JDK routing: an {@link ActiveEvent} dispatches itself, a component or menu event goes
     * to its source's {@code dispatchEvent} (which notifies the Toolkit's AWTEventListeners).
     */
    protected void dispatchEvent(AWTEvent event) {
        Object src = event.getSource();
        if (event instanceof ActiveEvent) {
            AWTEvent previous = beginDispatch(event);
            try { ((ActiveEvent) event).dispatch(); } finally { endDispatch(previous); }
        } else if (src instanceof Component) {
            ((Component) src).dispatchEvent(event);
        } else if (src instanceof MenuComponent) {
            ((MenuComponent) src).dispatchEvent(event);
        } else {
            System.err.println("unable to dispatch event: " + event);
        }
    }

    public synchronized AWTEvent getNextEvent() throws InterruptedException {
        while (queue.isEmpty()) {
            wait();
        }
        return queue.pollFirst();
    }

    public synchronized AWTEvent peekEvent() {
        return queue.peekFirst();
    }

    public synchronized AWTEvent peekEvent(int id) {
        for (AWTEvent e : queue) {
            if (e.getID() == id) return e;
        }
        return null;
    }

    /**
     * Legacy rule, selected with {@code -Dnet.runelite.awt.edtByName=true} (see PORTING.md):
     * any thread whose name starts with "AWT-Invoke" counts as the EDT, which device probes
     * use to impersonate it. The default is the JDK's: only the one dispatch thread.
     */
    private static final boolean EDT_BY_NAME = Boolean.getBoolean("net.runelite.awt.edtByName");
    private static volatile Thread dispatchThread;

    public static boolean isDispatchThread() {
        // Never answer true for other threads: RuneLite's HTTP interceptor
        // (RuneLiteModule.provideHttpClient) rejects blocking calls from the EDT, so a
        // too-wide answer breaks jav_config loading, world fetch and login.
        Thread current = Thread.currentThread();
        if (EDT_BY_NAME) {
            String name = current.getName();
            return name != null && name.startsWith("AWT-Invoke");
        }
        return current == dispatchThread;
    }

    /**
     * The single Event Dispatch Thread. Every {@link #invokeLater}/{@link #invokeAndWait}
     * task runs HERE, serialized in submission order — exactly like a real Swing EDT.
     *
     * <p>The previous implementation spawned a fresh {@code new Thread(r, "AWT-InvokeLater")}
     * per call, so multiple invokeLater tasks ran CONCURRENTLY. Any Swing component that
     * mutates its child list off one task while another reads/mutates it
     * (WorldSwitcherPanel.updateList → Container.removeAll() is the canonical case) then
     * threw ConcurrentModificationException. RuneLite is written to Swing's
     * single-thread-confinement contract — all UI mutation marshalled onto the EDT via
     * invokeLater — so honoring that contract with one serial thread is both correct and
     * the real fix.</p>
     *
     * <p>The factory records the worker as {@code dispatchThread}, which is what
     * {@link #isDispatchThread()} compares against (it keeps the "AWT-InvokeLater" name for
     * the legacy by-name rule). Single-thread executor replaces the worker if it ever dies,
     * but {@link #runGuarded} catches throwables per-task so it shouldn't.</p>
     */
    private static final Thread.UncaughtExceptionHandler EDT_UEH =
        new Thread.UncaughtExceptionHandler() {
            @Override
            public void uncaughtException(Thread t, Throwable e) {
                android.util.Log.w("AWT-EDT", "Uncaught exception on " + t.getName(), e);
            }
        };

    private static final java.util.concurrent.ThreadPoolExecutor EDT =
        new java.util.concurrent.ThreadPoolExecutor(1, 1, 0L, java.util.concurrent.TimeUnit.MILLISECONDS,
            new java.util.concurrent.LinkedBlockingQueue<Runnable>(), r -> {
            Thread t = new Thread(r, "AWT-InvokeLater");
            t.setUncaughtExceptionHandler(EDT_UEH);
            dispatchThread = t;
            return t;
        });

    /** RuneLite drains pending removal events inside the existing EDT, not a second worker. */
    public SecondaryLoop createSecondaryLoop() {
        return new SecondaryLoop() {
            private volatile boolean active;
            @Override public boolean enter() {
                synchronized (this) {
                    if (active) return false;
                    active = true;
                }
                try {
                    if (isDispatchThread()) {
                        while (active) {
                            AWTEvent event;
                            synchronized (EventQueue.this) { event = queue.pollFirst(); }
                            if (event != null) {
                                dispatchEvent(event);
                                continue;
                            }
                            // Includes SwingUtil's invokeLater(loop::exit), preserving
                            // serialization and allowing nested invokeAndWait to finish.
                            Runnable task = EDT.getQueue().poll(50, java.util.concurrent.TimeUnit.MILLISECONDS);
                            if (task != null) runGuarded(task);
                        }
                    } else {
                        synchronized (this) { while (active) wait(); }
                    }
                    return true;
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    return false;
                } finally {
                    synchronized (this) { active = false; notifyAll(); }
                }
            }
            @Override public synchronized boolean exit() {
                if (!active) return false;
                active = false;
                notifyAll();
                return true;
            }
        };
    }

    /**
     * As on the JDK the task travels as an {@link java.awt.event.InvocationEvent} sourced at
     * the default Toolkit, so {@link #getCurrentEvent()} inside it answers that event. It runs
     * on the single EDT executor rather than through {@link #postEvent}'s queue: SwingUtil's
     * {@code pumpPendingEvents} only enters its secondary loop when {@link #peekEvent} sees a
     * pending component event, and every queued task would otherwise satisfy it.
     */
    public static void invokeLater(Runnable r) {
        if (r == null) return;
        java.awt.event.InvocationEvent event = new java.awt.event.InvocationEvent(Toolkit.getDefaultToolkit(), r);
        EDT.execute(() -> runGuarded(() -> dispatchActive(event)));
    }

    /**
     * As in the JDK, a throwable from {@code r} reaches the caller wrapped in an
     * {@link java.lang.reflect.InvocationTargetException} instead of the EDT's handler.
     * Deliberate divergence: on the EDT the JDK throws an Error; here {@code r} runs
     * inline, since host bridges call it from code that can already be on the EDT and the
     * Error would kill the task it was called from.
     */
    public static void invokeAndWait(Runnable r) throws InterruptedException, java.lang.reflect.InvocationTargetException {
        if (r == null) return;
        final Throwable[] failure = new Throwable[1];
        Runnable capturing = () -> {
            try {
                r.run();
            } catch (Throwable t) {
                failure[0] = t;
            }
        };
        // The task is the current InvocationEvent while it runs, as on the JDK.
        java.awt.event.InvocationEvent event = new java.awt.event.InvocationEvent(Toolkit.getDefaultToolkit(), capturing);
        Runnable dispatching = () -> dispatchActive(event);
        if (isDispatchThread()) {
            runGuarded(dispatching);
        } else {
            java.util.concurrent.CountDownLatch done = new java.util.concurrent.CountDownLatch(1);
            EDT.execute(() -> {
                try {
                    runGuarded(dispatching);
                } finally {
                    done.countDown();
                }
            });
            done.await();
        }
        if (failure[0] != null) throw new java.lang.reflect.InvocationTargetException(failure[0]);
    }

    private static void dispatchActive(ActiveEvent event) {
        EventQueue top = Toolkit.getDefaultToolkit().getSystemEventQueue();
        if (top != null && top.previousQueue != null) {
            top.dispatchEvent((AWTEvent) event); // a pushed queue sees every task, as on the JDK
            return;
        }
        AWTEvent previous = beginDispatch((AWTEvent) event);
        try { event.dispatch(); } finally { endDispatch(previous); }
    }

    /**
     * Real Swing wraps EDT callbacks in a try/catch and logs uncaught exceptions — a
     * misbehaving listener doesn't kill the process (or, here, the single EDT worker;
     * letting it propagate would tear down the executor's only thread and freeze all
     * future UI updates). Plugin startup is full of code that throws here (NoSuchMethod
     * on missing Swing API, NPE on half-constructed components, etc.).
     */
    private static void runGuarded(Runnable r) {
        boolean outermost = taskDepth++ == 0;
        if (outermost) {
            edtThread = Thread.currentThread();
            taskStart = android.os.SystemClock.uptimeMillis();
        }
        try {
            r.run();
        } catch (Throwable e) {
            android.util.Log.w("AWT-EDT", "Uncaught exception on " + Thread.currentThread().getName(), e);
        } finally {
            if (--taskDepth == 0) taskStart = 0;
        }
    }

    // ---- EDT watchdog -------------------------------------------------------------------
    // One stuck task freezes every Swing panel and anything that invokeAndWaits on the EDT,
    // and a release build can't be thread-dumped from adb. So when a single task runs past
    // STALL_MS, log the EDT's stack (again every REPEAT_MS while it stays stuck).

    private static final long STALL_MS = 4000, REPEAT_MS = 10_000;
    private static int taskDepth; // EDT only
    private static volatile Thread edtThread;
    private static volatile long taskStart; // uptime of the outermost running task, 0 when idle

    static {
        Thread watchdog = new Thread(() -> {
            long reportedFor = 0, lastReport = 0;
            while (true) {
                try { Thread.sleep(1000); } catch (InterruptedException e) { return; }
                long start = taskStart;
                Thread edt = edtThread;
                if (start == 0 || edt == null) continue;
                long now = android.os.SystemClock.uptimeMillis();
                if (now - start < STALL_MS) continue;
                if (start == reportedFor && now - lastReport < REPEAT_MS) continue;
                boolean firstReport = start != reportedFor;
                reportedFor = start;
                lastReport = now;
                StringBuilder sb = new StringBuilder("EDT blocked for ").append(now - start).append(" ms in one task:");
                for (StackTraceElement e : edt.getStackTrace()) sb.append("\n\tat ").append(e);
                android.util.Log.w("AWT-EDT", sb.toString());
                // A blocked EDT alone cannot show the other side of a startup lock cycle.
                // Sample the Android UI/launcher workers once per stalled task, not every poll.
                if (firstReport) {
                    try {
                        for (java.util.Map.Entry<Thread, StackTraceElement[]> entry : Thread.getAllStackTraces().entrySet()) {
                            String name = entry.getKey().getName();
                            if (!name.equals("main") && !name.startsWith("DefaultDispatcher")) continue;
                            StringBuilder trace = new StringBuilder("Startup thread ").append(name)
                                .append(" state=").append(entry.getKey().getState());
                            StackTraceElement[] frames = entry.getValue();
                            for (int i = 0; i < Math.min(frames.length, 24); i++) trace.append("\n\tat ").append(frames[i]);
                            android.util.Log.w("AWT-EDT", trace.toString());
                        }
                    } catch (Throwable error) { android.util.Log.w("AWT-EDT", "Could not sample startup threads", error); }
                }
            }
        }, "AWT-EDT-Watchdog");
        watchdog.setDaemon(true);
        watchdog.start();
    }
}
