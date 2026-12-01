package com.unitymobile.engine.graphics;

/**
 * Names of the built-in shader programs. The host (Android shell) maps each name to a
 * GLSL source file loaded from the app's assets; names match Unity's slash convention
 * ("Company/Shader") so project tooling can round-trip them.
 */
public final class Shader {

    /** Blinn-Phong lit surface with optional albedo texture. GLSL ES 3.00. */
    public static final String LIT = "UnityMobile/Lit";

    /** GPU-skinned variant of {@link #LIT} (up to 48 bones, one mat4 palette). */
    public static final String LIT_SKINNED = "UnityMobile/LitSkinned";

    /** Unlit surface (raw color / texture, optional alpha blend). GLSL ES 3.00. */
    public static final String UNLIT = "UnityMobile/Unlit";

    /** Fullscreen gradient sky dome (zenith → horizon), no lighting. */
    public static final String SKY = "UnityMobile/Sky";

    private Shader() {
        // Constants only.
    }
}
