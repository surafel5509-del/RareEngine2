package com.unitymobile.app.util;

import android.util.Log;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Ring buffer that captures everything the engine logs, so the in-app editor console
 * can show engine diagnostics without a device attached. Also mirrors to logcat.
 *
 * <p>Capacity is bounded — the editor never grows memory unboundedly.</p>
 */
public final class InMemoryLog {

    private static final int MAX_LINES = 300;
    private static final Object LOCK = new Object();
    private static final ArrayDeque<String> LINES = new ArrayDeque<>();

    private InMemoryLog() {
        // Static utility.
    }

    /** Install the buffer as the engine's log sink. Safe to call once at app start. */
    public static void install() {
        com.unitymobile.engine.util.Log.setSink(new com.unitymobile.engine.util.Log.Sink() {
            @Override
            public void d(String tag, String message) {
                append("D/" + tag + ": " + message);
                Log.d("UnityMobile/" + tag, message);
            }

            @Override
            public void w(String tag, String message) {
                append("W/" + tag + ": " + message);
                Log.w("UnityMobile/" + tag, message);
            }

            @Override
            public void e(String tag, String message) {
                append("E/" + tag + ": " + message);
                Log.e("UnityMobile/" + tag, message);
            }
        });
    }

    /** Append a raw line (used by the editor console for its own messages too). */
    public static void append(String line) {
        synchronized (LOCK) {
            LINES.addLast(line);
            while (LINES.size() > MAX_LINES) {
                LINES.removeFirst();
            }
        }
    }

    /** Unmodifiable copy of the buffer, oldest first. */
    public static List<String> snapshot() {
        synchronized (LOCK) {
            return Collections.unmodifiableList(new ArrayList<>(LINES));
        }
    }

    /** Number of buffered lines. */
    public static int size() {
        synchronized (LOCK) {
            return LINES.size();
        }
    }

    /** Drop every buffered line. */
    public static void clear() {
        synchronized (LOCK) {
            LINES.clear();
        }
    }
}
