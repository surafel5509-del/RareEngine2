package com.unitymobile.engine.math;

import java.util.Locale;

/** Immutable RGBA color, components in [0, 1]. */
public final class Color {

    public static final Color WHITE = new Color(1f, 1f, 1f, 1f);
    public static final Color BLACK = new Color(0f, 0f, 0f, 1f);
    public static final Color RED = new Color(1f, 0.21f, 0.19f, 1f);
    public static final Color GREEN = new Color(0.30f, 0.85f, 0.39f, 1f);
    public static final Color BLUE = new Color(0.22f, 0.55f, 1f, 1f);
    public static final Color YELLOW = new Color(1f, 0.85f, 0.22f, 1f);
    public static final Color CYAN = new Color(0.25f, 0.90f, 0.95f, 1f);
    public static final Color MAGENTA = new Color(0.85f, 0.35f, 0.95f, 1f);
    public static final Color GRAY = new Color(0.55f, 0.56f, 0.60f, 1f);
    public static final Color CLEAR = new Color(0f, 0f, 0f, 0f);

    public final float r;
    public final float g;
    public final float b;
    public final float a;

    public Color(float r, float g, float b, float a) {
        this.r = Mathf.clamp01(r);
        this.g = Mathf.clamp01(g);
        this.b = Mathf.clamp01(b);
        this.a = Mathf.clamp01(a);
    }

    public Color(float r, float g, float b) {
        this(r, g, b, 1f);
    }

    public static Color rgb(int r, int g, int b) {
        return new Color(r / 255f, g / 255f, b / 255f, 1f);
    }

    public static Color rgba(int r, int g, int b, int a) {
        return new Color(r / 255f, g / 255f, b / 255f, a / 255f);
    }

    /** Parse "#RGB", "#RRGGBB" or "#RRGGBBAA" (case-insensitive, leading '#' optional). */
    public static Color hex(String hex) {
        if (hex == null) {
            throw new IllegalArgumentException("hex color must not be null");
        }
        String s = hex.startsWith("#") ? hex.substring(1) : hex;
        if (s.length() == 3) {
            s = "" + s.charAt(0) + s.charAt(0) + s.charAt(1) + s.charAt(1) + s.charAt(2) + s.charAt(2);
        }
        if (s.length() != 6 && s.length() != 8) {
            throw new IllegalArgumentException("Invalid hex color: " + hex);
        }
        int rgb = Integer.parseInt(s.substring(0, 6), 16);
        float a = (s.length() == 8) ? Integer.parseInt(s.substring(6, 8), 16) / 255f : 1f;
        return new Color(((rgb >> 16) & 0xFF) / 255f, ((rgb >> 8) & 0xFF) / 255f, (rgb & 0xFF) / 255f, a);
    }

    public Color withAlpha(float alpha) {
        return new Color(r, g, b, alpha);
    }

    public static Color lerp(Color a, Color b, float t) {
        return new Color(
                Mathf.lerpUnclamped(a.r, b.r, t),
                Mathf.lerpUnclamped(a.g, b.g, t),
                Mathf.lerpUnclamped(a.b, b.b, t),
                Mathf.lerpUnclamped(a.a, b.a, t));
    }

    /** @return interleaved RGBA floats [r, g, b, a]. */
    public float[] toFloatArray() {
        return new float[]{r, g, b, a};
    }

    @Override
    public String toString() {
        return String.format(Locale.US, "Color(%.3f, %.3f, %.3f, %.3f)", r, g, b, a);
    }
}
