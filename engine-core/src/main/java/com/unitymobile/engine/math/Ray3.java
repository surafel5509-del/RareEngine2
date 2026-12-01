package com.unitymobile.engine.math;

/** Simple 3D ray. The direction is normalized at construction. */
public final class Ray3 {

    public final Vector3 origin;
    public final Vector3 direction;

    public Ray3(Vector3 origin, Vector3 direction) {
        this.origin = origin;
        Vector3 d = direction.normalized();
        this.direction = (d.length() == 0f) ? Vector3.FORWARD : d;
    }

    public Vector3 getPoint(float distance) {
        return origin.plus(direction.times(distance));
    }

    /**
     * Slab-method intersection against an axis-aligned box (world space).
     *
     * @return the entry distance along the ray (&ge; 0), {@code 0} when the origin is
     *         inside the box, or a negative value when the ray misses.
     */
    public float intersectAabb(BoundingBox box) {
        if (box == null || box.isEmpty()) {
            return -1f;
        }
        float tMin = 0f;
        float tMax = Float.POSITIVE_INFINITY;
        float[] origins = {origin.x, origin.y, origin.z};
        float[] dirs = {direction.x, direction.y, direction.z};
        float[] mins = {box.min.x, box.min.y, box.min.z};
        float[] maxs = {box.max.x, box.max.y, box.max.z};
        for (int axis = 0; axis < 3; axis++) {
            float d = dirs[axis];
            if (Math.abs(d) < 1e-8f) {
                if (origins[axis] < mins[axis] || origins[axis] > maxs[axis]) {
                    return -1f;
                }
                continue;
            }
            float inv = 1f / d;
            float t1 = (mins[axis] - origins[axis]) * inv;
            float t2 = (maxs[axis] - origins[axis]) * inv;
            if (t1 > t2) {
                float tmp = t1;
                t1 = t2;
                t2 = tmp;
            }
            tMin = Math.max(tMin, t1);
            tMax = Math.min(tMax, t2);
            if (tMin > tMax) {
                return -1f;
            }
        }
        return tMin;
    }
}
