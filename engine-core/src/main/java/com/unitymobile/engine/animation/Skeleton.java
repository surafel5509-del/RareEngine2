package com.unitymobile.engine.animation;

import com.unitymobile.engine.math.Matrix4;
import com.unitymobile.engine.math.Quaternion;
import com.unitymobile.engine.math.Vector3;
import com.unitymobile.engine.util.Log;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Bone hierarchy used by GPU-skinned meshes.
 *
 * <p>Bones are stored parents-first; {@link #addBone(String, int, TransformPose)} returns
 * the new bone's index. {@link #computeSkinMatrices(Map)} composes the global pose of
 * each bone and multiplies it by its inverse bind matrix — the result feeds the shader
 * palette ({@code uBones[MAX_BONES]}).</p>
 *
 * <p>The Android host binds at most {@code MAX_BONES} matrices; meshes with more bones
 * must be split.</p>
 */
public class Skeleton {

    /** Shader palette size — must match the GLSL uniform declaration. */
    public static final int MAX_BONES = 48;

    private final List<Bone> bones = new ArrayList<>();

    public int getBoneCount() {
        return bones.size();
    }

    public List<Bone> getBones() {
        return Collections.unmodifiableList(bones);
    }

    /** Index of the named bone, or -1. */
    public int indexOf(String name) {
        for (int i = 0; i < bones.size(); i++) {
            if (bones.get(i).getName().equals(name)) {
                return i;
            }
        }
        return -1;
    }

    /**
     * Add a bone. {@code parentIndex} must reference an existing bone or be -1 (root).
     * The inverse bind matrix is derived from the bind pose composed up the chain.
     *
     * @return the index of the new bone
     */
    public int addBone(String name, int parentIndex, TransformPose bindPose) {
        if (name == null || name.isEmpty()) {
            throw new IllegalArgumentException("Bone name must not be empty");
        }
        if (bones.size() >= MAX_BONES) {
            throw new IllegalStateException("Skeletons are limited to " + MAX_BONES + " bones");
        }
        if (parentIndex >= bones.size()) {
            throw new IllegalArgumentException("Parent bone index out of range: " + parentIndex);
        }
        TransformPose pose = bindPose != null ? bindPose.copy() : TransformPose.IDENTITY.copy();
        bones.add(new Bone(name, parentIndex, pose, Matrix4.IDENTITY)); // placeholder, fixed below
        int index = bones.size() - 1;
        // Recompute the global bind pose for this bone and store its inverse.
        Matrix4 global = globalBindMatrix(index);
        bones.set(index, new Bone(name, parentIndex, pose, global.invert()));
        return index;
    }

    private Matrix4 globalBindMatrix(int index) {
        Bone bone = bones.get(index);
        TransformPose pose = bone.getBindPose();
        Matrix4 local = Matrix4.fromTRS(pose.getPosition(), pose.getRotation(), pose.getScale());
        if (bone.getParentIndex() < 0) {
            return local;
        }
        return globalBindMatrix(bone.getParentIndex()).multiply(local);
    }

    /**
     * Compose the skinning palette for the given LOCAL poses (node path → pose).
     * Bones missing from the map fall back to their bind pose.
     *
     * @return flat float array, 16 floats per bone, column-major (ready for glUniformMatrix4fv)
     */
    public float[] computeSkinMatrices(Map<String, TransformPose> localPoses) {
        Matrix4[] global = new Matrix4[bones.size()];
        for (int i = 0; i < bones.size(); i++) {
            Bone bone = bones.get(i);
            TransformPose pose;
            if (localPoses != null && localPoses.containsKey(bone.getName())) {
                pose = localPoses.get(bone.getName());
            } else {
                pose = bone.getBindPose();
            }
            Matrix4 local = Matrix4.fromTRS(pose.getPosition(), pose.getRotation(), pose.getScale());
            global[i] = (bone.getParentIndex() < 0) ? local : global[bone.getParentIndex()].multiply(local);
        }

        float[] out = new float[bones.size() * 16];
        for (int i = 0; i < bones.size(); i++) {
            Matrix4 skin = global[i].multiply(bones.get(i).getInverseBindMatrix());
            System.arraycopy(skin.toFloatArray(), 0, out, i * 16, 16);
        }
        return out;
    }

    /** Bind-pose palette (useful for debugging — should be all identity rotations/translations ≈ origin). */
    public float[] computeBindPoseSkinMatrices() {
        return computeSkinMatrices(null);
    }

    /** Convenience factory: a default humanoid-ish biped skeleton used by the demo robot. */
    public static Skeleton createBiped() {
        Skeleton skeleton = new Skeleton();
        int pelvis = skeleton.addBone("Pelvis", -1,
                new TransformPose(new Vector3(0f, 1.16f, 0f), Quaternion.IDENTITY, Vector3.ONE));
        int spine = skeleton.addBone("Pelvis/Spine", pelvis,
                new TransformPose(new Vector3(0f, 0.35f, 0f), Quaternion.IDENTITY, Vector3.ONE));
        int chest = skeleton.addBone("Pelvis/Spine/Chest", spine,
                new TransformPose(new Vector3(0f, 0.30f, 0f), Quaternion.IDENTITY, Vector3.ONE));
        int head = skeleton.addBone("Pelvis/Spine/Chest/Head", chest,
                new TransformPose(new Vector3(0f, 0.42f, 0f), Quaternion.IDENTITY, Vector3.ONE));

        int shoulderR = skeleton.addBone("Pelvis/Spine/Chest/UpperArmR", chest,
                new TransformPose(new Vector3(0.32f, 0.28f, 0f), Quaternion.IDENTITY, Vector3.ONE));
        skeleton.addBone("Pelvis/Spine/Chest/UpperArmR/LowerArmR", shoulderR,
                new TransformPose(new Vector3(0.0f, -0.34f, 0f), Quaternion.IDENTITY, Vector3.ONE));

        int shoulderL = skeleton.addBone("Pelvis/Spine/Chest/UpperArmL", chest,
                new TransformPose(new Vector3(-0.32f, 0.28f, 0f), Quaternion.IDENTITY, Vector3.ONE));
        skeleton.addBone("Pelvis/Spine/Chest/UpperArmL/LowerArmL", shoulderL,
                new TransformPose(new Vector3(0.0f, -0.34f, 0f), Quaternion.IDENTITY, Vector3.ONE));

        int hipR = skeleton.addBone("Pelvis/HipR", pelvis,
                new TransformPose(new Vector3(0.16f, -0.08f, 0f), Quaternion.IDENTITY, Vector3.ONE));
        skeleton.addBone("Pelvis/HipR/ShinR", hipR,
                new TransformPose(new Vector3(0f, -0.44f, 0f), Quaternion.IDENTITY, Vector3.ONE));

        int hipL = skeleton.addBone("Pelvis/HipL", pelvis,
                new TransformPose(new Vector3(-0.16f, -0.08f, 0f), Quaternion.IDENTITY, Vector3.ONE));
        skeleton.addBone("Pelvis/HipL/ShinL", hipL,
                new TransformPose(new Vector3(0f, -0.44f, 0f), Quaternion.IDENTITY, Vector3.ONE));

        Log.d("Skeleton", "Created biped skeleton with " + skeleton.getBoneCount() + " bones");
        return skeleton;
    }
}
