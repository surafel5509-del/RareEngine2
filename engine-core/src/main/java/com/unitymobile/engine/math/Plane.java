package com.unitymobile.engine.math;

/** Immutable infinite plane: {@code normal · p + distance = 0}. The normal is always normalized. */
public final class Plane {

    public final Vector3 normal;
    /** Signed distance from the origin to the plane along the normal. */
    public final float distance;

    public Plane(Vector3 normal, float distance) {
        float len = normal.length();
        if (len < Mathf.EPSILON) {
            throw new IllegalArgumentException("Plane normal must be non-zero");
        }
        this.normal = normal.dividedBy(len);
        this.distance = distance / len;
    }

    /** Build from a normalized-ish normal and a point on the plane. */
    public static Plane fromNormalAndPoint(Vector3 normal, Vector3 point) {
        Vector3 n = normal.normalized();
        return new Plane(n, -n.dot(point));
    }

    /** Signed distance from the point to the plane (positive = side the normal points to). */
    public float getDistanceToPoint(Vector3 point) {
        return normal.dot(point) + distance;
    }

    /**
     * Ray/plane intersection parameter t such that ray.origin + t * ray.direction lies on the plane.
     * Returns NaN when the ray is parallel to the plane or the hit is behind the ray origin.
     */
    public float raycast(Ray3 ray) {
        float denom = normal.dot(ray.direction);
        if (Math.abs(denom) < Mathf.EPSILON) {
            return Float.NaN;
        }
        float t = -(normal.dot(ray.origin) + distance) / denom;
        return (t >= 0f) ? t : Float.NaN;
    }
}
