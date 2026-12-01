package com.unitymobile.engine.math;

/** Axis-aligned 3D bounding box. */
public final class BoundingBox {

    public final Vector3 min;
    public final Vector3 max;

    /** Empty box with inverted bounds — unions with it work naturally. */
    public static BoundingBox empty() {
        return new BoundingBox(
                new Vector3(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY),
                new Vector3(Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY));
    }

    public BoundingBox(Vector3 min, Vector3 max) {
        this.min = min;
        this.max = max;
    }

    public static BoundingBox fromCenterExtents(Vector3 center, Vector3 extents) {
        return new BoundingBox(center.minus(extents), center.plus(extents));
    }

    public boolean isEmpty() {
        return min.x > max.x || min.y > max.y || min.z > max.z;
    }

    public Vector3 getCenter() {
        return new Vector3((min.x + max.x) * 0.5f, (min.y + max.y) * 0.5f, (min.z + max.z) * 0.5f);
    }

    public Vector3 getExtents() {
        return new Vector3((max.x - min.x) * 0.5f, (max.y - min.y) * 0.5f, (max.z - min.z) * 0.5f);
    }

    public Vector3 getSize() {
        return new Vector3(max.x - min.x, max.y - min.y, max.z - min.z);
    }

    /** Union — grows the box to contain {@code other}. */
    public BoundingBox union(BoundingBox other) {
        if (isEmpty()) {
            return other;
        }
        if (other.isEmpty()) {
            return this;
        }
        return new BoundingBox(
                new Vector3(Math.min(min.x, other.min.x), Math.min(min.y, other.min.y), Math.min(min.z, other.min.z)),
                new Vector3(Math.max(max.x, other.max.x), Math.max(max.y, other.max.y), Math.max(max.z, other.max.z)));
    }

    public BoundingBox extend(Vector3 point) {
        if (isEmpty()) {
            return new BoundingBox(point, point);
        }
        return new BoundingBox(
                new Vector3(Math.min(min.x, point.x), Math.min(min.y, point.y), Math.min(min.z, point.z)),
                new Vector3(Math.max(max.x, point.x), Math.max(max.y, point.y), Math.max(max.z, point.z)));
    }

    public boolean contains(Vector3 point) {
        return point.x >= min.x && point.y >= min.y && point.z >= min.z
                && point.x <= max.x && point.y <= max.y && point.z <= max.z;
    }

    public boolean intersects(BoundingBox other) {
        return min.x <= other.max.x && max.x >= other.min.x
                && min.y <= other.max.y && max.y >= other.min.y
                && min.z <= other.max.z && max.z >= other.min.z;
    }

    /** Furthest corner in the direction of {@code normal} (gives the smallest projection support). */
    public Vector3 positiveVertex(Vector3 normal) {
        return new Vector3(
                normal.x >= 0f ? max.x : min.x,
                normal.y >= 0f ? max.y : min.y,
                normal.z >= 0f ? max.z : min.z);
    }

    /** Nearest corner in the direction of {@code normal}. */
    public Vector3 negativeVertex(Vector3 normal) {
        return new Vector3(
                normal.x >= 0f ? min.x : max.x,
                normal.y >= 0f ? min.y : max.y,
                normal.z >= 0f ? min.z : max.z);
    }
}
