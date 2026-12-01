package com.unitymobile.app.demos;

import com.unitymobile.engine.math.Vector3;
import com.unitymobile.engine.scene.GameObject;

/**
 * Touch-orbit camera rig for demo scenes: drag rotates (yaw/pitch), pinch zooms.
 * Call {@link #apply()} after any parameter change.
 */
public final class OrbitCamera {

    private final GameObject cameraObject;
    private final Vector3 target;

    private final float initialYaw;
    private final float initialPitch;
    private final float initialDistance;

    private float yawDegrees = 0f;
    private float pitchDegrees = 25f;
    private float distance = 9f;

    public OrbitCamera(GameObject cameraObject, Vector3 target, float yawDegrees, float pitchDegrees, float distance) {
        this.cameraObject = cameraObject;
        this.target = target;
        this.yawDegrees = yawDegrees;
        this.pitchDegrees = pitchDegrees;
        this.distance = distance;
        this.initialYaw = yawDegrees;
        this.initialPitch = pitchDegrees;
        this.initialDistance = distance;
        apply();
    }

    /** Return to the rig's composition (undo all user orbiting). */
    public void resetToInitial() {
        reset(initialYaw, initialPitch, initialDistance);
    }

    public void rotate(float dxDegrees, float dyDegrees) {
        yawDegrees = (yawDegrees + dxDegrees) % 360f;
        pitchDegrees = clamp(pitchDegrees - dyDegrees, 6f, 78f);
        apply();
    }

    public void zoom(float factor) {
        distance = clamp(distance * factor, 3.2f, 26f);
        apply();
    }

    public void reset(float yawDegrees, float pitchDegrees, float distance) {
        this.yawDegrees = yawDegrees;
        this.pitchDegrees = pitchDegrees;
        this.distance = distance;
        apply();
    }

    public void apply() {
        float yaw = (float) Math.toRadians(yawDegrees);
        float pitch = (float) Math.toRadians(pitchDegrees);
        float horizontal = (float) Math.cos(pitch) * distance;
        float x = (float) Math.sin(yaw) * horizontal;
        float y = (float) Math.sin(pitch) * distance;
        float z = (float) Math.cos(yaw) * horizontal;
        cameraObject.getTransform().setPosition(target.plus(new Vector3(x, y, z)));
        cameraObject.getTransform().lookAt(target);
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }
}
