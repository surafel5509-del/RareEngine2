package com.unitymobile.app;

import com.unitymobile.app.gl.GlEngineView;

/** Shared preference keys for the Unity Mobile shell (single source of truth). */
public final class Prefs {

    public static final String NAME = "unity_mobile_prefs";

    public static final String MSAA = GlEngineView.PREF_MSAA;             // "msaa4x"
    public static final String SHOW_FPS = GlEngineView.PREF_SHOW_FPS;     // "show_fps"
    public static final String INVERT_ORBIT = GlEngineView.PREF_INVERT_ORBIT; // "invert_orbit"

    private Prefs() {
        // Constants only.
    }
}
