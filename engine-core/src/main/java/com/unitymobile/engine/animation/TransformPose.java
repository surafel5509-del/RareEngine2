package com.unitymobile.engine.animation;

import com.unitymobile.engine.math.Quaternion;
import com.unitymobile.engine.math.Vector3;

/** Local TRS sample for one node at one moment in time. */
public final class TransformPose {

    private Vector3 position;
    private Quaternion rotation;
    private Vector3 scale;

    public static final TransformPose IDENTITY =
            new TransformPose(Vector3.ZERO, Quaternion.IDENTITY, Vector3.ONE);

    public TransformPose(Vector3 position, Quaternion rotation, Vector3 scale) {
        this.position = position != null ? position : Vector3.ZERO;
        this.rotation = rotation != null ? rotation.normalized() : Quaternion.IDENTITY;
        this.scale = scale != null ? scale : Vector3.ONE;
    }

    public Vector3 getPosition() {
        return position;
    }

    public void setPosition(Vector3 position) {
        this.position = position != null ? position : Vector3.ZERO;
    }

    public Quaternion getRotation() {
        return rotation;
    }

    public void setRotation(Quaternion rotation) {
        this.rotation = rotation != null ? rotation.normalized() : Quaternion.IDENTITY;
    }

    public Vector3 getScale() {
        return scale;
    }

    public void setScale(Vector3 scale) {
        this.scale = scale != null ? scale : Vector3.ONE;
    }

    public TransformPose copy() {
        return new TransformPose(position, rotation, scale);
    }

    /** Interpolate: lerp position/scale, slerp rotation. */
    public static TransformPose lerp(TransformPose a, TransformPose b, float t) {
        return new TransformPose(
                Vector3.lerp(a.position, b.position, t),
                Quaternion.slerp(a.rotation, b.rotation, t),
                Vector3.lerp(a.scale, b.scale, t));
    }
}
