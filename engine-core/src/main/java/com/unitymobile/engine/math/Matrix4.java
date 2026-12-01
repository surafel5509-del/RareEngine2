package com.unitymobile.engine.math;

import java.util.Arrays;
import java.util.Locale;

/**
 * Immutable 4×4 matrix, column-major storage ({@code m[col * 4 + row]}) — the same
 * layout OpenGL expects. Right-handed, Y-up, camera looks down −Z in view space.
 */
public final class Matrix4 {

    public static final Matrix4 IDENTITY = new Matrix4(new float[]{
            1f, 0f, 0f, 0f,
            0f, 1f, 0f, 0f,
            0f, 0f, 1f, 0f,
            0f, 0f, 0f, 1f});

    /** Column-major elements, 16 entries. */
    public final float[] data;

    public Matrix4(float[] columnMajor16) {
        if (columnMajor16.length != 16) {
            throw new IllegalArgumentException("Matrix4 requires exactly 16 floats, got " + columnMajor16.length);
        }
        this.data = columnMajor16.clone();
    }

    private Matrix4(boolean copyUnused) {
        this.data = new float[16];
    }

    public static Matrix4 identity() {
        return IDENTITY;
    }

    /** Raw column-major copy (safe to hand to OpenGL). */
    public float[] toFloatArray() {
        return data.clone();
    }

    public float get(int row, int col) {
        return data[col * 4 + row];
    }

    /** Rotation (from a quaternion) combined with translation and non-uniform scale. */
    public static Matrix4 fromTRS(Vector3 position, Quaternion rotation, Vector3 scale) {
        Quaternion q = rotation.normalized();
        float x = q.x, y = q.y, z = q.z, w = q.w;
        float xx = x * x, yy = y * y, zz = z * z;
        float xy = x * y, xz = x * z, yz = y * z;
        float wx = w * x, wy = w * y, wz = w * z;

        float r00 = 1f - 2f * (yy + zz);
        float r01 = 2f * (xy - wz);
        float r02 = 2f * (xz + wy);
        float r10 = 2f * (xy + wz);
        float r11 = 1f - 2f * (xx + zz);
        float r12 = 2f * (yz - wx);
        float r20 = 2f * (xz - wy);
        float r21 = 2f * (yz + wx);
        float r22 = 1f - 2f * (xx + yy);

        float[] m = new float[16];
        m[0] = r00 * scale.x;
        m[1] = r10 * scale.x;
        m[2] = r20 * scale.x;
        m[3] = 0f;
        m[4] = r01 * scale.y;
        m[5] = r11 * scale.y;
        m[6] = r21 * scale.y;
        m[7] = 0f;
        m[8] = r02 * scale.z;
        m[9] = r12 * scale.z;
        m[10] = r22 * scale.z;
        m[11] = 0f;
        m[12] = position.x;
        m[13] = position.y;
        m[14] = position.z;
        m[15] = 1f;
        return new Matrix4(m);
    }

    /**
     * Standard GL perspective projection. {@code fovYDegrees} is the vertical field of view.
     */
    public static Matrix4 perspective(float fovYDegrees, float aspect, float near, float far) {
        if (near <= 0f) {
            near = 0.001f;
        }
        if (far <= near) {
            far = near + 0.001f;
        }
        float f = (float) (1.0 / Math.tan(Math.toRadians(fovYDegrees) * 0.5));
        float[] m = new float[16];
        m[0] = f / aspect;
        m[5] = f;
        m[10] = (far + near) / (near - far);
        m[11] = -1f;
        m[14] = (2f * far * near) / (near - far);
        return new Matrix4(m);
    }

    /** Orthographic projection. */
    public static Matrix4 orthographic(float left, float right, float bottom, float top, float near, float far) {
        float[] m = new float[16];
        m[0] = 2f / (right - left);
        m[5] = 2f / (top - bottom);
        m[10] = -2f / (far - near);
        m[12] = -(right + left) / (right - left);
        m[13] = -(top + bottom) / (top - bottom);
        m[14] = -(far + near) / (far - near);
        m[15] = 1f;
        return new Matrix4(m);
    }

    /**
     * View matrix placing the camera at {@code eye}, looking at {@code target}.
     * Resulting view space: camera looks down −Z.
     */
    public static Matrix4 lookAt(Vector3 eye, Vector3 target, Vector3 up) {
        Vector3 f = target.minus(eye);
        if (f.length() < Mathf.EPSILON) {
            f = Vector3.FORWARD;
        }
        f = f.normalized();
        Vector3 s = f.cross(up);
        if (s.length() < Mathf.EPSILON) {
            s = f.cross(Vector3.UP);
            if (s.length() < Mathf.EPSILON) {
                s = f.cross(Vector3.RIGHT);
            }
        }
        s = s.normalized();
        Vector3 u = s.cross(f);

        float[] m = new float[16];
        m[0] = s.x;
        m[4] = s.y;
        m[8] = s.z;
        m[1] = u.x;
        m[5] = u.y;
        m[9] = u.z;
        m[2] = -f.x;
        m[6] = -f.y;
        m[10] = -f.z;
        m[12] = -s.dot(eye);
        m[13] = -u.dot(eye);
        m[14] = f.dot(eye);
        m[15] = 1f;
        return new Matrix4(m);
    }

    /** this * other — applies {@code other} first (rightmost). */
    public Matrix4 multiply(Matrix4 other) {
        Matrix4 result = new Matrix4(true);
        for (int col = 0; col < 4; col++) {
            for (int row = 0; row < 4; row++) {
                float sum = 0f;
                for (int k = 0; k < 4; k++) {
                    sum += get(row, k) * other.get(k, col);
                }
                result.data[col * 4 + row] = sum;
            }
        }
        return result;
    }

    /** Transform a point (implicit w = 1), including perspective divide. */
    public Vector3 multiplyPoint(Vector3 p) {
        float x = get(0, 0) * p.x + get(0, 1) * p.y + get(0, 2) * p.z + get(0, 3);
        float y = get(1, 0) * p.x + get(1, 1) * p.y + get(1, 2) * p.z + get(1, 3);
        float z = get(2, 0) * p.x + get(2, 1) * p.y + get(2, 2) * p.z + get(2, 3);
        float w = get(3, 0) * p.x + get(3, 1) * p.y + get(3, 2) * p.z + get(3, 3);
        if (Math.abs(w) > Mathf.EPSILON) {
            return new Vector3(x / w, y / w, z / w);
        }
        return new Vector3(x, y, z);
    }

    /** Transform a direction (implicit w = 0), no perspective divide. */
    public Vector3 multiplyDirection(Vector3 v) {
        float x = get(0, 0) * v.x + get(0, 1) * v.y + get(0, 2) * v.z;
        float y = get(1, 0) * v.x + get(1, 1) * v.y + get(1, 2) * v.z;
        float z = get(2, 0) * v.x + get(2, 1) * v.y + get(2, 2) * v.z;
        return new Vector3(x, y, z);
    }

    public Vector3 getTranslation() {
        return new Vector3(data[12], data[13], data[14]);
    }

    public Matrix4 transpose() {
        Matrix4 t = new Matrix4(true);
        for (int col = 0; col < 4; col++) {
            for (int row = 0; row < 4; row++) {
                t.data[col * 4 + row] = get(row, col);
            }
        }
        return t;
    }

    private static float det3(float a, float b, float c,
                              float d, float e, float f,
                              float g, float h, float i) {
        return a * (e * i - f * h) - b * (d * i - f * g) + c * (d * h - e * g);
    }

    /** Minor of M (row r, col c) — determinant of the 3×3 sub-matrix with row r and col c removed. */
    private float minor(int r, int c) {
        float[] v = new float[9];
        int k = 0;
        for (int i = 0; i < 4; i++) {
            if (i == r) continue;
            for (int j = 0; j < 4; j++) {
                if (j == c) continue;
                v[k++] = get(i, j);
            }
        }
        return det3(v[0], v[1], v[2], v[3], v[4], v[5], v[6], v[7], v[8]);
    }

    /** Cofactor C(r, c) = (−1)^(r+c) · minor(r, c). */
    private float cofactor(int r, int c) {
        float m = minor(r, c);
        return (((r + c) & 1) == 0) ? m : -m;
    }

    public float determinant() {
        // cofactor() already carries the (-1)^(r+c) sign, so all terms add.
        return get(0, 0) * cofactor(0, 0)
                + get(0, 1) * cofactor(0, 1)
                + get(0, 2) * cofactor(0, 2)
                + get(0, 3) * cofactor(0, 3);
    }

    /**
     * General 4×4 inverse. Returns {@link #IDENTITY} when the matrix is singular
     * (determinant ≈ 0) — use {@link #tryInvert(float[])} when failure must be detected.
     */
    public Matrix4 invert() {
        float[] out = new float[16];
        return tryInvert(out) ? new Matrix4(out) : IDENTITY;
    }

    /** Attempt an inverse; returns false for singular matrices. */
    public boolean tryInvert(float[] out16) {
        if (out16 == null || out16.length != 16) {
            throw new IllegalArgumentException("out16 must be a 16-element array");
        }
        float det = determinant();
        if (Math.abs(det) < 1e-12f) {
            return false;
        }
        float inv = 1f / det;
        // Inverse[i][j] = C(j, i) / det; stored column-major: out[j * 4 + i].
        for (int i = 0; i < 4; i++) {
            for (int j = 0; j < 4; j++) {
                out16[j * 4 + i] = cofactor(j, i) * inv;
            }
        }
        return true;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Matrix4 && Arrays.equals(data, ((Matrix4) o).data);
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(data);
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder("Matrix4[\n");
        for (int row = 0; row < 4; row++) {
            sb.append("  ");
            for (int col = 0; col < 4; col++) {
                sb.append(String.format(Locale.US, "%8.3f", get(row, col)));
            }
            sb.append('\n');
        }
        sb.append(']');
        return sb.toString();
    }
}
