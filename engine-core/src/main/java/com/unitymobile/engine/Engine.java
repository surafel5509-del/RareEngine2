package com.unitymobile.engine;

/**
 * Unity Mobile Engine — product facade.
 *
 * <p>Single source of truth for engine identity, versioning and feature flags that
 * the host application (Android shell, tests, build scripts) can query.</p>
 */
public final class Engine {

    /** Marketing name of the engine. */
    public static final String NAME = "Unity Mobile";

    /** Engine (and product) version. */
    public static final String VERSION = "1.0.0";

    /** Engine API compatibility level. Incremented on breaking API changes. */
    public static final int API_LEVEL = 1;

    /** GPU pipeline implemented by the Android host. */
    public static final String RENDER_API = "OpenGL ES 3.0";

    /** Brand tagline shown on splash / about screens. */
    public static final String TAGLINE = "Create without limits";

    private Engine() {
        // Static facade — no instances.
    }

    /** Human-readable one-line engine description for diagnostics and the About screen. */
    public static String describe() {
        return NAME + " Engine " + VERSION + " (API level " + API_LEVEL + ") — " + RENDER_API;
    }
}
