package com.unitymobile.engine.math;

/** Scalar math helpers used across the engine. All angles in degrees unless suffixed otherwise. */
public final class Mathf {

    public static final float PI = (float) Math.PI;
    public static final float DEG_TO_RAD = PI / 180f;
    public static final float RAD_TO_DEG = 180f / PI;
    public static final float EPSILON = 1e-6f;

    private Mathf() {
        // Static helpers only.
    }

    public static float clamp(float value, float min, float max) {
        if (value < min) return min;
        if (value > max) return max;
        return value;
    }

    public static float clamp01(float value) {
        return clamp(value, 0f, 1f);
    }

    public static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }

    public static float lerpUnclamped(float a, float b, float t) {
        return a + (b - a) * t;
    }

    public static float inverseLerp(float a, float b, float value) {
        if (Math.abs(b - a) < EPSILON) {
            return 0f;
        }
        return clamp01((value - a) / (b - a));
    }

    /** Smooth Hermite interpolation (3t² - 2t³). */
    public static float smoothstep(float a, float b, float value) {
        float t = inverseLerp(a, b, value);
        return t * t * (3f - 2f * t);
    }

    /** Repeats t inside [0, length), always returning a positive offset. */
    public static float repeat(float t, float length) {
        if (length <= EPSILON) {
            return 0f;
        }
        return t - (float) Math.floor(t / length) * length;
    }

    /** Ping-pong: t bounces inside [0, length]. */
    public static float pingPong(float t, float length) {
        if (length <= EPSILON) {
            return 0f;
        }
        float m = repeat(t, length * 2f);
        return length - Math.abs(m - length);
    }

    public static boolean approximately(float a, float b) {
        return Math.abs(a - b) < EPSILON;
    }

    public static float abs(float v) {
        return Math.abs(v);
    }

    public static float min(float a, float b) {
        return Math.min(a, b);
    }

    public static float max(float a, float b) {
        return Math.max(a, b);
    }

    public static float sign(float v) {
        return (v >= 0f) ? 1f : -1f;
    }

    public static float toRadians(float degrees) {
        return degrees * DEG_TO_RAD;
    }

    public static float toDegrees(float radians) {
        return radians * RAD_TO_DEG;
    }

    /** Smallest power of two greater than or equal to {@code value} (min 1). */
    public static int nextPowerOfTwo(int value) {
        if (value <= 1) {
            return 1;
        }
        int p = 1;
        while (p < value && p < (1 << 30)) {
            p <<= 1;
        }
        return p;
    }

    public static boolean isPowerOfTwo(int value) {
        return value > 0 && (value & (value - 1)) == 0;
    }
}
