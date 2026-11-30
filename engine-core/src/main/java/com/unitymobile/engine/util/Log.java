package com.unitymobile.engine.util;

import java.io.PrintStream;

/**
 * Engine logging facade. Hosts (Android shell, desktop tools, tests) plug in their
 * own {@link Sink}; by default everything goes to stdout/stderr.
 */
public final class Log {

    public interface Sink {
        void d(String tag, String message);
        void w(String tag, String message);
        void e(String tag, String message);
    }

    private static final PrintStream OUT = System.out;
    private static final PrintStream ERR = System.err;

    private static Sink defaultSink() {
        return new Sink() {
            @Override
            public void d(String tag, String message) {
                OUT.println("D/" + tag + ": " + message);
            }

            @Override
            public void w(String tag, String message) {
                ERR.println("W/" + tag + ": " + message);
            }

            @Override
            public void e(String tag, String message) {
                ERR.println("E/" + tag + ": " + message);
            }
        };
    }

    private static volatile Sink sink = defaultSink();

    private Log() {
        // Static facade — no instances.
    }

    /** Install a custom sink (pass {@code null} to restore the default console sink). */
    public static void setSink(Sink custom) {
        sink = (custom != null) ? custom : defaultSink();
    }

    public static void d(String tag, String message) {
        sink.d(tag, message);
    }

    public static void w(String tag, String message) {
        sink.w(tag, message);
    }

    public static void e(String tag, String message) {
        sink.e(tag, message);
    }
}
