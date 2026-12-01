package com.unitymobile.engine.animation;

import com.unitymobile.engine.math.Matrix4;
import com.unitymobile.engine.math.Quaternion;
import com.unitymobile.engine.math.Vector3;

/** A bone in a {@link Skeleton}: name, parent index and bind pose. */
public final class Bone {

    private final String name;
    private final int parentIndex;
    private final TransformPose bindPose;
    /** Inverse of the bone's world bind-pose matrix — maps model space into bone space. */
    private final Matrix4 inverseBindMatrix;

    Bone(String name, int parentIndex, TransformPose bindPose, Matrix4 inverseBindMatrix) {
        this.name = name;
        this.parentIndex = parentIndex;
        this.bindPose = bindPose != null ? bindPose.copy() : TransformPose.IDENTITY.copy();
        this.inverseBindMatrix = inverseBindMatrix != null ? inverseBindMatrix : Matrix4.identity();
    }

    public String getName() {
        return name;
    }

    /** Index of the parent bone, or -1 for roots. */
    public int getParentIndex() {
        return parentIndex;
    }

    /** Local bind pose (relative to the parent bone). */
    public TransformPose getBindPose() {
        return bindPose.copy();
    }

    public Matrix4 getInverseBindMatrix() {
        return inverseBindMatrix;
    }
}
