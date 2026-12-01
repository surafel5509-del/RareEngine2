package com.unitymobile.engine.animation;

/** A single key in an {@link AnimationCurve}. */
public final class Keyframe {

    public enum Interpolation {
        LINEAR,
        SMOOTH
    }

    private final float time;
    private final float value;
    private final Interpolation interpolation;

    public Keyframe(float time, float value) {
        this(time, value, Interpolation.SMOOTH);
    }

    public Keyframe(float time, float value, Interpolation interpolation) {
        this.time = time;
        this.value = value;
        this.interpolation = interpolation != null ? interpolation : Interpolation.SMOOTH;
    }

    public float getTime() {
        return time;
    }

    public float getValue() {
        return value;
    }

    public Interpolation getInterpolation() {
        return interpolation;
    }

}
