package com.unitymobile.engine.math;

import java.util.Locale;

/**
 * Immutable unit quaternion (x, y, z, w) for 3D rotations.
 *
 * <p>Conventions: right-handed, Y-up. {@link #fromEuler(float, float, float)} applies
 * Z (roll) first, then X (pitch), then Y (yaw) — matching Unity's Euler order.</p>
 */
public final class Quaternion {

    public static final Quaternion IDENTITY = new Quaternion(0f, 0f, 0f, 1f);

    public final float x;
    public final float y;
    public final float z;
    public final float w;

    public Quaternion(float x, float y, float z, float w) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.w = w;
    }

    public static Quaternion identity() {
        return IDENTITY;
    }

    /** Rotation of {@code degrees} around {@code axis} (axis need not be normalized). */
    public static Quaternion axisAngle(Vector3 axis, float degrees) {
        float len = axis.length();
        if (len < Mathf.EPSILON) {
            return IDENTITY;
        }
        float half = Mathf.toRadians(degrees) * 0.5f;
        float s = (float) Math.sin(half) / len;
        return new Quaternion(axis.x * s, axis.y * s, axis.z * s, (float) Math.cos(half));
    }

    /** Euler rotation (degrees). Applied as Z, then X, then Y — identical to Unity's order. */
    public static Quaternion fromEuler(float xDeg, float yDeg, float zDeg) {
        Quaternion qx = axisAngle(new Vector3(1f, 0f, 0f), xDeg);
        Quaternion qy = axisAngle(new Vector3(0f, 1f, 0f), yDeg);
        Quaternion qz = axisAngle(new Vector3(0f, 0f, 1f), zDeg);
        return qy.multiply(qx).multiply(qz);
    }

    /** Hamilton product — this rotation applied, then {@code other}. */
    public Quaternion multiply(Quaternion other) {
        float w1 = w, x1 = x, y1 = y, z1 = z;
        float w2 = other.w, x2 = other.x, y2 = other.y, z2 = other.z;
        return new Quaternion(
                w1 * x2 + x1 * w2 + y1 * z2 - z1 * y2,
                w1 * y2 + y1 * w2 + z1 * x2 - x1 * z2,
                w1 * z2 + z1 * w2 + x1 * y2 - y1 * x2,
                w1 * w2 - x1 * x2 - y1 * y2 - z1 * z2);
    }

    /** Rotate a vector by this quaternion. */
    public Vector3 rotate(Vector3 v) {
        Vector3 qv = new Vector3(x, y, z);
        Vector3 t = qv.cross(v).times(2f);
        return v.plus(t.times(w)).plus(qv.cross(t));
    }

    public Quaternion conjugate() {
        return new Quaternion(-x, -y, -z, w);
    }

    /** Inverse of a unit quaternion (same as the conjugate). */
    public Quaternion inverse() {
        float norm = x * x + y * y + z * z + w * w;
        if (norm < Mathf.EPSILON) {
            return IDENTITY;
        }
        return new Quaternion(-x / norm, -y / norm, -z / norm, w / norm);
    }

    public Quaternion normalized() {
        float len = (float) Math.sqrt(x * x + y * y + z * z + w * w);
        if (len < Mathf.EPSILON) {
            return IDENTITY;
        }
        return new Quaternion(x / len, y / len, z / len, w / len);
    }

    /** Rotate from {@code from} to {@code to}; falls back sensibly for opposite vectors. */
    public static Quaternion fromToRotation(Vector3 from, Vector3 to) {
        Vector3 a = from.normalized();
        Vector3 b = to.normalized();
        float dot = Mathf.clamp(a.dot(b), -1f, 1f);
        if (dot > 1f - 1e-6f) {
            return IDENTITY;
        }
        if (dot < -1f + 1e-6f) {
            // 180° apart — pick an arbitrary orthogonal axis.
            Vector3 axis = Math.abs(a.x) < 0.9f ? a.cross(Vector3.RIGHT) : a.cross(Vector3.UP);
            return axisAngle(axis, 180f);
        }
        Vector3 axis = a.cross(b);
        return new Quaternion(axis.x, axis.y, axis.z, 1f + dot).normalized();
    }

    /** Build a rotation looking along {@code forward} with {@code up} as the up reference. */
    public static Quaternion lookRotation(Vector3 forward, Vector3 up) {
        Vector3 d = forward.normalized();
        // Unity-style: local +Z is the backward axis, so it faces away from the target;
        // local -Z (Vector3.FORWARD) ends up along `forward`.
        Vector3 zAxis = d.negate();
        Vector3 xAxis = up.cross(zAxis);
        if (xAxis.length() < Mathf.EPSILON) {
            xAxis = Math.abs(zAxis.y) > 0.999f ? Vector3.RIGHT : Vector3.UP.cross(zAxis);
        }
        xAxis = xAxis.normalized();
        Vector3 yAxis = zAxis.cross(xAxis).normalized();
        return fromBasis(xAxis, yAxis, zAxis);
    }

    /** Quaternion from a rotation matrix given by its three basis columns. */
    public static Quaternion fromBasis(Vector3 xAxis, Vector3 yAxis, Vector3 zAxis) {
        // Matrix: columns xAxis, yAxis, zAxis.
        float m00 = xAxis.x, m01 = yAxis.x, m02 = zAxis.x, m03 = 0f;
        float m10 = xAxis.y, m11 = yAxis.y, m12 = zAxis.y, m13 = 0f;
        float m20 = xAxis.z, m21 = yAxis.z, m22 = zAxis.z, m23 = 0f;
        float trace = m00 + m11 + m22;
        Quaternion q;
        if (trace > 0f) {
            float s = (float) Math.sqrt(trace + 1f) * 2f;
            q = new Quaternion((m21 - m12) / s, (m02 - m20) / s, (m10 - m01) / s, s / 4f);
        } else if (m00 > m11 && m00 > m22) {
            float s = (float) Math.sqrt(1f + m00 - m11 - m22) * 2f;
            q = new Quaternion(s / 4f, (m01 + m10) / s, (m02 + m20) / s, (m21 - m12) / s);
        } else if (m11 > m22) {
            float s = (float) Math.sqrt(1f + m11 - m00 - m22) * 2f;
            q = new Quaternion((m01 + m10) / s, s / 4f, (m12 + m21) / s, (m02 - m20) / s);
        } else {
            float s = (float) Math.sqrt(1f + m22 - m00 - m11) * 2f;
            q = new Quaternion((m02 + m20) / s, (m12 + m21) / s, s / 4f, (m10 - m01) / s);
        }
        return q.normalized();
    }

    /** Spherical linear interpolation between two rotations. */
    public static Quaternion slerp(Quaternion a, Quaternion b, float t) {
        Quaternion from = a.normalized();
        Quaternion to = b.normalized();
        float dot = from.x * to.x + from.y * to.y + from.z * to.z + from.w * to.w;
        Quaternion target = to;
        if (dot < 0f) {
            // Take the short path around the sphere.
            target = new Quaternion(-to.x, -to.y, -to.z, -to.w);
            dot = -dot;
        }
        if (dot > 0.9995f) {
            // Nearly identical — fall back to lerp to avoid divide-by-zero.
            return new Quaternion(
                    from.x + (target.x - from.x) * t,
                    from.y + (target.y - from.y) * t,
                    from.z + (target.z - from.z) * t,
                    from.w + (target.w - from.w) * t).normalized();
        }
        float theta0 = (float) Math.acos(Mathf.clamp(dot, -1f, 1f));
        float theta = theta0 * t;
        float sinTheta = (float) Math.sin(theta);
        float sinTheta0 = (float) Math.sin(theta0);
        float s0 = (float) Math.cos(theta) - dot * sinTheta / sinTheta0;
        float s1 = sinTheta / sinTheta0;
        return new Quaternion(
                from.x * s0 + target.x * s1,
                from.y * s0 + target.y * s1,
                from.z * s0 + target.z * s1,
                from.w * s0 + target.w * s1).normalized();
    }

    /** Decompose into Euler angles in degrees, matching {@link #fromEuler(float, float, float)}. */
    public float[] toEuler() {
        // Inverse of fromEuler's composition R = Ry(yaw) Rx(pitch) Rz(roll):
        // from the rotation matrix, r12 = -sin(pitch), r02/r22 give yaw, r10/r11 give roll.
        float sinp = 2f * (w * x - y * z);
        float pitch;
        if (Math.abs(sinp) >= 1f) {
            pitch = Mathf.sign(sinp) * (float) (Math.PI / 2f);
        } else {
            pitch = (float) Math.asin(sinp);
        }

        float yaw = (float) Math.atan2(2f * (x * z + w * y), 1f - 2f * (x * x + y * y));
        float roll = (float) Math.atan2(2f * (x * y + w * z), 1f - 2f * (x * x + z * z));

        return new float[]{Mathf.toDegrees(pitch), Mathf.toDegrees(yaw), Mathf.toDegrees(roll)};
    }

    public boolean approximately(Quaternion other) {
        if (other == null) {
            return false;
        }
        // q and -q describe the same rotation; compare the absolute dot product.
        float dot = Math.abs(x * other.x + y * other.y + z * other.z + w * other.w);
        return dot > 1f - 1e-4f;
    }

    @Override
    public String toString() {
        float[] e = toEuler();
        return String.format(Locale.US, "(%.2f, %.2f, %.2f) deg", e[0], e[1], e[2]);
    }
}
