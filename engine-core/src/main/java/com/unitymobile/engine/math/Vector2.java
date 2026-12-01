package com.unitymobile.engine.math;

import java.util.Locale;

/** Immutable 2D vector. Angles/axes follow a right-handed, Y-up convention. */
public final class Vector2 {

    public static final Vector2 ZERO = new Vector2(0f, 0f);
    public static final Vector2 ONE = new Vector2(1f, 1f);
    public static final Vector2 UP = new Vector2(0f, 1f);
    public static final Vector2 DOWN = new Vector2(0f, -1f);
    public static final Vector2 LEFT = new Vector2(-1f, 0f);
    public static final Vector2 RIGHT = new Vector2(1f, 0f);

    public final float x;
    public final float y;

    public Vector2(float x, float y) {
        this.x = x;
        this.y = y;
    }

    public static Vector2 zero() {
        return ZERO;
    }

    public static Vector2 one() {
        return ONE;
    }

    public static Vector2 of(float x, float y) {
        return new Vector2(x, y);
    }

    public float getX() {
        return x;
    }

    public float getY() {
        return y;
    }

    public Vector2 plus(Vector2 other) {
        return new Vector2(x + other.x, y + other.y);
    }

    public Vector2 minus(Vector2 other) {
        return new Vector2(x - other.x, y - other.y);
    }

    public Vector2 times(float scalar) {
        return new Vector2(x * scalar, y * scalar);
    }

    public Vector2 dividedBy(float scalar) {
        return new Vector2(x / scalar, y / scalar);
    }

    /** Component-wise multiply. */
    public Vector2 scale(Vector2 other) {
        return new Vector2(x * other.x, y * other.y);
    }

    public float dot(Vector2 other) {
        return x * other.x + y * other.y;
    }

    public float length() {
        return (float) Math.sqrt(dot(this));
    }

    public float sqrMagnitude() {
        return dot(this);
    }

    public Vector2 normalized() {
        float len = length();
        return (len < Mathf.EPSILON) ? ZERO : dividedBy(len);
    }

    public static float distance(Vector2 a, Vector2 b) {
        return b.minus(a).length();
    }

    public static float sqrDistance(Vector2 a, Vector2 b) {
        return b.minus(a).sqrMagnitude();
    }

    public static Vector2 lerp(Vector2 a, Vector2 b, float t) {
        return new Vector2(Mathf.lerpUnclamped(a.x, b.x, t), Mathf.lerpUnclamped(a.y, b.y, t));
    }

    public boolean approximately(Vector2 other) {
        return other != null
                && Math.abs(x - other.x) < Mathf.EPSILON
                && Math.abs(y - other.y) < Mathf.EPSILON;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Vector2 && Float.compare(x, ((Vector2) o).x) == 0 && Float.compare(y, ((Vector2) o).y) == 0;
    }

    @Override
    public int hashCode() {
        return 31 * Float.hashCode(x) + Float.hashCode(y);
    }

    @Override
    public String toString() {
        return String.format(Locale.US, "(%.3f, %.3f)", x, y);
    }
}
