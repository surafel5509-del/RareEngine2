package com.unitymobile.engine.animation;

import com.unitymobile.engine.math.Quaternion;

/**
 * Component-wise keyframed rotation curve (quaternion).
 *
 * <p>Keys are stored as four independent scalar curves; sampling lerps each component
 * and normalizes — perfectly fine for the continuous rotations a game clip contains.
 * For 180° flips prefer composing via parent nodes.</p>
 */
public final class QuaternionCurve {

    public final AnimationCurve x = new AnimationCurve();
    public final AnimationCurve y = new AnimationCurve();
    public final AnimationCurve z = new AnimationCurve();
    public final AnimationCurve w = new AnimationCurve().addKey(0f, 1f);

    public QuaternionCurve() {
    }

    /** Build from four scalar curves (shared reference — mutate the curves, not the holder). */
    public static QuaternionCurve of(AnimationCurve x, AnimationCurve y, AnimationCurve z, AnimationCurve w) {
        QuaternionCurve curve = new QuaternionCurve();
        copyInto(curve.x, x);
        copyInto(curve.y, y);
        copyInto(curve.z, z);
        copyInto(curve.w, w);
        return curve;
    }

    private static void copyInto(AnimationCurve target, AnimationCurve source) {
        if (source == null) {
            return;
        }
        // AnimationCurve has no bulk copy; re-add keys (addKey sorts automatically).
        for (Keyframe key : source.getKeys()) {
            target.addKey(key.getTime(), key.getValue(), key.getInterpolation());
        }
    }

    /** Set all four components at one time. */
    public QuaternionCurve key(float time, float xDeg, float yDeg, float zDeg, float w) {
        this.x.addKey(time, xDeg);
        this.y.addKey(time, yDeg);
        this.z.addKey(time, zDeg);
        this.w.addKey(time, w);
        return this;
    }

    /** Convenience: key from an axis-angle rotation in degrees. */
    public QuaternionCurve key(float time, Quaternion rotation) {
        return key(time, rotation.x, rotation.y, rotation.z, rotation.w);
    }

    public Quaternion evaluate(float time) {
        return new Quaternion(x.evaluate(time), y.evaluate(time), z.evaluate(time), w.evaluate(time)).normalized();
    }

    /** Last keyed time across all four component curves. */
    public float getLength() {
        float m = 0f;
        for (AnimationCurve c : new AnimationCurve[]{x, y, z, w}) {
            m = Math.max(m, c.getLastTime());
        }
        return m;
    }

    /** Propagate a wrap mode to all component curves. */
    public QuaternionCurve setWrapMode(WrapMode mode) {
        x.setWrapMode(mode);
        y.setWrapMode(mode);
        z.setWrapMode(mode);
        w.setWrapMode(mode);
        return this;
    }
}
