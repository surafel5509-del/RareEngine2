package com.unitymobile.engine.animation;

import com.unitymobile.engine.math.Quaternion;
import com.unitymobile.engine.math.Vector3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A named animation clip: local TRS curves bound to scene-graph node paths
 * (e.g. {@code "Pelvis", "Pelvis/Spine"}) or bone names when used with a
 * {@link Skeleton}.
 *
 * <p>Build clips with {@link #newBuilder(String)} — curves default to identity
 * (position 0, rotation 0, scale 1) so you only key what changes.</p>
 */
public class AnimationClip {

    private final String name;
    private float length;
    private WrapMode wrapMode = WrapMode.LOOP;

    /** node path → curves. Only provided channels are sampled; the rest keep their bind pose. */
    private final Map<String, Vector3Channel> positionCurves = new HashMap<>();
    private final Map<String, QuaternionCurve> rotationCurves = new HashMap<>();
    private final Map<String, Vector3Channel> scaleCurves = new HashMap<>();

    /** Per-axis scalar curves for a Vector3 channel. */
    public static final class Vector3Channel {
        public final AnimationCurve x = new AnimationCurve();
        public final AnimationCurve y = new AnimationCurve();
        public final AnimationCurve z = new AnimationCurve();

        public static Vector3Channel constant(float x, float y, float z) {
            Vector3Channel channel = new Vector3Channel();
            channel.x.addKey(0f, x);
            channel.y.addKey(0f, y);
            channel.z.addKey(0f, z);
            return channel;
        }

        public Vector3Channel setWrapMode(WrapMode mode) {
            x.setWrapMode(mode);
            y.setWrapMode(mode);
            z.setWrapMode(mode);
            return this;
        }

        public float getLength() {
            float m = 0f;
            m = Math.max(m, x.getLastTime());
            m = Math.max(m, y.getLastTime());
            m = Math.max(m, z.getLastTime());
            return m;
        }

        public Vector3 evaluate(float time) {
            return new Vector3(x.evaluate(time), y.evaluate(time), z.evaluate(time));
        }
    }

    private AnimationClip(String name) {
        if (name == null || name.isEmpty()) {
            throw new IllegalArgumentException("Clip name must not be empty");
        }
        this.name = name;
    }

    public String getName() {
        return name;
    }

    public float getLength() {
        return length;
    }

    public WrapMode getWrapMode() {
        return wrapMode;
    }

    /** Node paths that carry at least one channel. */
    public List<String> getNodePaths() {
        List<String> paths = new ArrayList<>();
        paths.addAll(positionCurves.keySet());
        for (String p : rotationCurves.keySet()) {
            if (!paths.contains(p)) {
                paths.add(p);
            }
        }
        for (String p : scaleCurves.keySet()) {
            if (!paths.contains(p)) {
                paths.add(p);
            }
        }
        return Collections.unmodifiableList(paths);
    }

    /**
     * Sample the clip at {@code timeSeconds}. Missing channels keep the
     * {@code bindPose} for that node (or identity when the node has no bind pose).
     */
    public Map<String, TransformPose> sample(float timeSeconds, Map<String, TransformPose> bindPose) {
        Map<String, TransformPose> out = new HashMap<>();
        List<String> nodes = getNodePaths();
        for (String node : nodes) {
            TransformPose bind = bindPose != null ? bindPose.get(node) : null;
            TransformPose pose = bind != null ? bind.copy() : new TransformPose(
                    Vector3.ZERO, Quaternion.IDENTITY, Vector3.ONE);

            Vector3Channel pos = positionCurves.get(node);
            if (pos != null) {
                pose.setPosition(pos.evaluate(timeSeconds));
            }
            QuaternionCurve rot = rotationCurves.get(node);
            if (rot != null) {
                pose.setRotation(rot.evaluate(timeSeconds));
            }
            Vector3Channel scl = scaleCurves.get(node);
            if (scl != null) {
                pose.setScale(scl.evaluate(timeSeconds));
            }
            out.put(node, pose);
        }
        return out;
    }

    // ------------------------------------------------------------------
    // Builder
    // ------------------------------------------------------------------

    public static Builder newBuilder(String name) {
        return new Builder(name);
    }

    public static final class Builder {
        private final AnimationClip clip;
        private float explicitLength = -1f;

        private Builder(String name) {
            this.clip = new AnimationClip(name);
        }

        public Builder length(float seconds) {
            this.explicitLength = seconds;
            return this;
        }

        public Builder wrapMode(WrapMode mode) {
            this.clip.wrapMode = mode != null ? mode : WrapMode.LOOP;
            return this;
        }

        public Builder position(String node, Vector3Channel channel) {
            clip.positionCurves.put(node, channel);
            channel.setWrapMode(clip.wrapMode);
            return this;
        }

        public Builder rotation(String node, QuaternionCurve curve) {
            clip.rotationCurves.put(node, curve);
            curve.setWrapMode(clip.wrapMode);
            return this;
        }

        public Builder scale(String node, Vector3Channel channel) {
            clip.scaleCurves.put(node, channel);
            channel.setWrapMode(clip.wrapMode);
            return this;
        }

        public AnimationClip build() {
            float max = 0f;
            for (Vector3Channel c : clip.positionCurves.values()) {
                max = Math.max(max, c.getLength());
            }
            for (QuaternionCurve c : clip.rotationCurves.values()) {
                max = Math.max(max, c.getLength());
            }
            for (Vector3Channel c : clip.scaleCurves.values()) {
                max = Math.max(max, c.getLength());
            }
            clip.length = explicitLength >= 0f ? explicitLength : max;
            if (clip.length <= 0f) {
                clip.length = 1f;
            }
            return clip;
        }
    }
}
