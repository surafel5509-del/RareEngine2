package com.unitymobile.engine.math;

/**
 * View-frustum planes extracted from a combined projection×view matrix
 * (Gribb–Hartmann). Used for software frustum culling.
 */
public final class Frustum {

    // Order: left, right, bottom, top, near, far.
    public final Plane[] planes;

    private Frustum(Plane[] planes) {
        this.planes = planes;
    }

    /** Build a frustum from the combined clip matrix (projection × view). */
    public static Frustum fromMatrix(Matrix4 mvp) {
        float[] m = mvp.data; // column-major
        // Rows of the matrix, as planes L=r3+r0 etc.
        float r0x = m[0], r0y = m[4], r0z = m[8], r0w = m[12];
        float r1x = m[1], r1y = m[5], r1z = m[9], r1w = m[13];
        float r2x = m[2], r2y = m[6], r2z = m[10], r2w = m[14];
        float r3x = m[3], r3y = m[7], r3z = m[11], r3w = m[15];

        Plane left = makePlane(r3x + r0x, r3y + r0y, r3z + r0z, r3w + r0w);
        Plane right = makePlane(r3x - r0x, r3y - r0y, r3z - r0z, r3w - r0w);
        Plane bottom = makePlane(r3x + r1x, r3y + r1y, r3z + r1z, r3w + r1w);
        Plane top = makePlane(r3x - r1x, r3y - r1y, r3z - r1z, r3w - r1w);
        Plane near = makePlane(r3x + r2x, r3y + r2y, r3z + r2z, r3w + r2w);
        Plane far = makePlane(r3x - r2x, r3y - r2y, r3z - r2z, r3w - r2w);
        return new Frustum(new Plane[]{left, right, bottom, top, near, far});
    }

    private static Plane makePlane(float a, float b, float c, float d) {
        float len = (float) Math.sqrt(a * a + b * b + c * c);
        if (len < Mathf.EPSILON) {
            len = Mathf.EPSILON;
        }
        return new Plane(new Vector3(a / len, b / len, c / len), d / len);
    }

    public boolean intersectsBoundingBox(BoundingBox box) {
        for (Plane plane : planes) {
            // If the box's most-positive vertex is still behind the plane, it's fully outside.
            if (plane.getDistanceToPoint(box.positiveVertex(plane.normal)) < 0f) {
                return false;
            }
        }
        return true;
    }

    public boolean intersectsSphere(Vector3 center, float radius) {
        for (Plane plane : planes) {
            if (plane.getDistanceToPoint(center) < -radius) {
                return false;
            }
        }
        return true;
    }
}
