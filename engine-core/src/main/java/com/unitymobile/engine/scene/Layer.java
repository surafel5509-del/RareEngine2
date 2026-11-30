package com.unitymobile.engine.scene;

/** Layer indices (0–31). Games may define their own beyond the reserved engine slots. */
public final class Layer {

    public static final int DEFAULT = 0;
    public static final int TRANSPARENT_FX = 1;
    public static final int IGNORE_RAYCAST = 2;
    public static final int WATER = 4;
    public static final int UI = 5;

    /** First layer index available for user content. */
    public static final int USER_START = 8;

    private Layer() {
        // Constants only.
    }

    public static boolean isUserLayer(int layer) {
        return layer >= USER_START && layer <= 31;
    }
}
