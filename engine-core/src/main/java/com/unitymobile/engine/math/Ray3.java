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
}
