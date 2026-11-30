package com.unitymobile.engine.math;

import java.util.Locale;

/** Immutable 3D vector. Right-handed coordinate system, Y is up. */
public final class Vector3 {

    public static final Vector3 ZERO = new Vector3(0f, 0f, 0f);
    public static final Vector3 ONE = new Vector3(1f, 1f, 1f);
    public static final Vector3 UP = new Vector3(0f, 1f, 0f);
    public static final Vector3 DOWN = new Vector3(0f, -1f, 0f);
    public static final Vector3 LEFT = new Vector3(-1f, 0f, 0f);
    public static final Vector3 RIGHT = new Vector3(1f, 0f, 0f);
    /** −Z forward (right-handed, Y-up, camera convention — matches OpenGL view space). */
    public static final Vector3 FORWARD = new Vector3(0f, 0f, -1f);
    public static final Vector3 BACK = new Vector3(0f, 0f, 1f);

    public final float x;
    public final float y;
    public final float z;

    public Vector3(float x, float y, float z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public static Vector3 zero() {
        return ZERO;
    }

    public static Vector3 one() {
        return ONE;
    }

    public static Vector3 of(float x, float y, float z) {
        return new Vector3(x, y, z);
    }

    public float getX() {
        return x;
    }

    public float getY() {
        return y;
    }

    public float getZ() {
        return z;
    }

    public Vector3 plus(Vector3 other) {
        return new Vector3(x + other.x, y + other.y, z + other.z);
    }

    public Vector3 minus(Vector3 other) {
        return new Vector3(x - other.x, y - other.y, z - other.z);
    }

    public Vector3 negate() {
        return new Vector3(-x, -y, -z);
    }

    public Vector3 times(float scalar) {
        return new Vector3(x * scalar, y * scalar, z * scalar);
    }

    public Vector3 dividedBy(float scalar) {
        return new Vector3(x / scalar, y / scalar, z / scalar);
    }

    /** Component-wise multiply. */
    public Vector3 scale(Vector3 other) {
        return new Vector3(x * other.x, y * other.y, z * other.z);
    }

    public float dot(Vector3 other) {
        return x * other.x + y * other.y + z * other.z;
    }

    public Vector3 cross(Vector3 other) {
        return new Vector3(
                y * other.z - z * other.y,
                z * other.x - x * other.z,
                x * other.y - y * other.x);
    }

    public float length() {
        return (float) Math.sqrt(dot(this));
    }

    public float sqrMagnitude() {
        return dot(this);
    }

    public Vector3 normalized() {
        float len = length();
        return (len < Mathf.EPSILON) ? ZERO : dividedBy(len);
    }

    /** Angle in degrees between the two vectors; 0 when either is zero-length. */
    public static float angle(Vector3 a, Vector3 b) {
        float denom = a.length() * b.length();
        if (denom < Mathf.EPSILON) {
            return 0f;
        }
        float cos = Mathf.clamp(a.dot(b) / denom, -1f, 1f);
        return (float) Math.toDegrees(Math.acos(cos));
    }

    /** Project {@code vector} onto the plane described by a normalized normal. */
    public static Vector3 projectOnPlane(Vector3 vector, Vector3 planeNormal) {
        Vector3 n = planeNormal.normalized();
        return vector.minus(n.times(vector.dot(n)));
    }

    public static float distance(Vector3 a, Vector3 b) {
        return b.minus(a).length();
    }

    public static float sqrDistance(Vector3 a, Vector3 b) {
        return b.minus(a).sqrMagnitude();
    }

    public static Vector3 lerp(Vector3 a, Vector3 b, float t) {
        return new Vector3(
                Mathf.lerpUnclamped(a.x, b.x, t),
                Mathf.lerpUnclamped(a.y, b.y, t),
                Mathf.lerpUnclamped(a.z, b.z, t));
    }

    public boolean approximately(Vector3 other) {
        return other != null
                && Math.abs(x - other.x) < Mathf.EPSILON
                && Math.abs(y - other.y) < Mathf.EPSILON
                && Math.abs(z - other.z) < Mathf.EPSILON;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Vector3
                && Float.compare(x, ((Vector3) o).x) == 0
                && Float.compare(y, ((Vector3) o).y) == 0
                && Float.compare(z, ((Vector3) o).z) == 0;
    }

    @Override
    public int hashCode() {
        int r = Float.hashCode(x);
        r = 31 * r + Float.hashCode(y);
        r = 31 * r + Float.hashCode(z);
        return r;
    }

    @Override
    public String toString() {
        return String.format(Locale.US, "(%.3f, %.3f, %.3f)", x, y, z);
    }
}
