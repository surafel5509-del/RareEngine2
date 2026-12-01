package com.unitymobile.engine.animation;

import com.unitymobile.engine.math.Mathf;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * One-dimensional interpolated keyframe curve (Unity's AnimationCurve equivalent).
 *
 * <p>SMOOTH keys are interpolated with a Catmull-Rom/Hermite spline using finite-difference
 * tangents (one-sided at the ends); LINEAR keys use straight lerp. Wrapping outside the
 * keyed range follows the curve's {@link WrapMode}.</p>
 */
public class AnimationCurve {

    private final List<Keyframe> keys = new ArrayList<>();
    private WrapMode wrapMode = WrapMode.CLAMP_FOREVER;

    public AnimationCurve() {
    }

    /** Build from flat {@code t, v, t, v, ...} pairs. */
    public static AnimationCurve fromPoints(float... timeValuePairs) {
        if (timeValuePairs.length < 2 || (timeValuePairs.length & 1) != 0) {
            throw new IllegalArgumentException("fromPoints expects flat t,v pairs (even count ≥ 2)");
        }
        AnimationCurve curve = new AnimationCurve();
        for (int i = 0; i < timeValuePairs.length; i += 2) {
            curve.addKey(timeValuePairs[i], timeValuePairs[i + 1]);
        }
        return curve;
    }

    /** Constant curve (single key). */
    public static AnimationCurve constant(float value) {
        return new AnimationCurve().addKey(0f, value);
    }

    /** Add a SMOOTH key (list stays time-sorted). */
    public AnimationCurve addKey(float time, float value) {
        return addKey(time, value, Keyframe.Interpolation.SMOOTH);
    }

    public AnimationCurve addKey(float time, float value, Keyframe.Interpolation interpolation) {
        Keyframe key = new Keyframe(time, value, interpolation);
        int index = 0;
        while (index < keys.size() && keys.get(index).getTime() < time) {
            index++;
        }
        keys.add(index, key);
        return this;
    }

    public List<Keyframe> getKeys() {
        return Collections.unmodifiableList(keys);
    }

    public WrapMode getWrapMode() {
        return wrapMode;
    }

    public AnimationCurve setWrapMode(WrapMode mode) {
        this.wrapMode = mode != null ? mode : WrapMode.CLAMP_FOREVER;
        return this;
    }

    /** First key time, or 0 when empty. */
    public float getFirstTime() {
        return keys.isEmpty() ? 0f : keys.get(0).getTime();
    }

    /** Last key time, or 0 when empty. */
    public float getLastTime() {
        return keys.isEmpty() ? 0f : keys.get(keys.size() - 1).getTime();
    }

    public float getLength() {
        return getLastTime() - getFirstTime();
    }

    public float evaluate(float time) {
        int count = keys.size();
        if (count == 0) {
            return 0f;
        }
        if (count == 1) {
            return keys.get(0).getValue();
        }

        float first = keys.get(0).getTime();
        float last = keys.get(count - 1).getTime();
        float span = last - first;
        float t = wrapTime(time, first, last, span);

        int i = findSegment(t);
        Keyframe a = keys.get(i);
        Keyframe b = keys.get(i + 1);
        float segmentLength = b.getTime() - a.getTime();
        if (segmentLength < Mathf.EPSILON) {
            return b.getValue();
        }

        // LINEAR when either neighboring key asks for it.
        if (a.getInterpolation() == Keyframe.Interpolation.LINEAR
                || b.getInterpolation() == Keyframe.Interpolation.LINEAR) {
            return Mathf.lerpUnclamped(a.getValue(), b.getValue(), (t - a.getTime()) / segmentLength);
        }

        // Hermite with Catmull-Rom tangents (finite differences over key spacing).
        float tA = tangent(i);       // dv/dt at a
        float tB = tangent(i + 1);   // dv/dt at b
        float u = (t - a.getTime()) / segmentLength;
        float u2 = u * u;
        float u3 = u2 * u;
        float h00 = 2f * u3 - 3f * u2 + 1f;
        float h10 = u3 - 2f * u2 + u;
        float h01 = -2f * u3 + 3f * u2;
        float h11 = u3 - u2;
        return h00 * a.getValue()
                + h10 * tA * segmentLength
                + h01 * b.getValue()
                + h11 * tB * segmentLength;
    }

    private float wrapTime(float time, float first, float last, float span) {
        switch (wrapMode) {
            case LOOP:
                return Mathf.repeat(time - first, span) + first;
            case PING_PONG:
                return first + Mathf.pingPong(time - first, span);
            case ONCE:
            case CLAMP_FOREVER:
            default:
                return Mathf.clamp(time, first, last);
        }
    }

    private int findSegment(float t) {
        int lo = 0, hi = keys.size() - 2;
        while (lo < hi) {
            int mid = (lo + hi + 1) >>> 1;
            if (keys.get(mid).getTime() <= t) {
                lo = mid;
            } else {
                hi = mid - 1;
            }
        }
        return lo;
    }

    /** dv/dt at key index, from a centered difference (one-sided at the ends). */
    private float tangent(int index) {
        Keyframe cur = keys.get(index);
        int prev = Math.max(0, index - 1);
        int next = Math.min(keys.size() - 1, index + 1);
        Keyframe a = keys.get(prev);
        Keyframe b = keys.get(next);
        float dt = b.getTime() - a.getTime();
        if (Math.abs(dt) < Mathf.EPSILON) {
            return 0f;
        }
        return (b.getValue() - a.getValue()) / dt;
    }
}
