package com.unitymobile.engine.animation;

import com.unitymobile.engine.math.Mathf;
import com.unitymobile.engine.scene.Component;
import com.unitymobile.engine.scene.GameObject;
import com.unitymobile.engine.scene.Transform;
import com.unitymobile.engine.time.Time;
import com.unitymobile.engine.util.Log;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Plays {@link AnimationClip}s on this GameObject's subtree (Unity's Animator equivalent).
 *
 * <h3>Two driving modes</h3>
 * <ol>
 *   <li><b>Hierarchy mode</b> (default): node paths (e.g. {@code "Pelvis/Spine"}) are resolved
 *   against this Animator's children and the sampled local TRS is written every frame.
 *   Works with any transform hierarchy — no skinning data needed.</li>
 *   <li><b>Skinned mode</b>: when constructed with a {@link Skeleton}, the sampled local poses
 *   are also composed into a GPU skinning palette ({@link #getSkinMatrices()}); the host
 *   uploads it as {@code uBones[]} to the skinned shader variant.</li>
 * </ol>
 *
 * <p>Cross-fading between clips is supported: {@link #crossFade(String, float)} blends the
 * outgoing clip's pose into the incoming one over the given seconds.</p>
 */
public class Animator extends Component {

    private final Skeleton skeleton; // nullable — hierarchy mode when null
    private final Map<String, AnimationClip> clips = new HashMap<>();

    private String currentClipName;
    private String previousClipName;
    private float clipTime = 0f;
    private float previousClipTime = 0f;
    private float crossFadeDuration = -1f; // <0 → not blending
    private float crossFadeElapsed = 0f;
    private float speed = 1f;

    /** Latest sampled pose (node path → pose) — shared by both driving modes. */
    private final Map<String, TransformPose> currentPoses = new HashMap<>();
    private float[] skinMatrices = null;

    public Animator() {
        this(null);
    }

    public Animator(Skeleton skeleton) {
        this.skeleton = skeleton;
    }

    // ------------------------------------------------------------------
    // Clip registration / playback control
    // ------------------------------------------------------------------

    public void addClip(AnimationClip clip) {
        if (clip == null) {
            return;
        }
        clips.put(clip.getName(), clip);
        if (currentClipName == null) {
            currentClipName = clip.getName();
        }
    }

    public AnimationClip getClip(String name) {
        return clips.get(name);
    }

    public List<String> getClipNames() {
        return new ArrayList<>(clips.keySet());
    }

    public boolean isPlaying(String name) {
        return name != null && name.equals(currentClipName);
    }

    /** Immediately switch to {@code clipName} and restart its clock. */
    public void play(String clipName) {
        AnimationClip clip = requireClip(clipName);
        currentClipName = clip.getName();
        clipTime = 0f;
        crossFadeDuration = -1f;
        previousClipName = null;
    }

    /** Blend from the current clip into {@code clipName} over {@code duration} seconds. */
    public void crossFade(String clipName, float duration) {
        AnimationClip clip = requireClip(clipName);
        if (clip.getName().equals(currentClipName) || duration <= 0f) {
            play(clipName);
            return;
        }
        previousClipName = currentClipName;
        previousClipTime = clipTime;
        currentClipName = clip.getName();
        clipTime = 0f;
        crossFadeDuration = duration;
        crossFadeElapsed = 0f;
    }

    public float getSpeed() {
        return speed;
    }

    public void setSpeed(float speed) {
        this.speed = Math.max(0f, speed);
    }

    public Skeleton getSkeleton() {
        return skeleton;
    }

    /** Full skinning palette for the GPU ({@code null} unless a skeleton is attached). */
    public float[] getSkinMatrices() {
        return skinMatrices;
    }

    /** Latest blended pose (defensive copy). */
    public Map<String, TransformPose> getCurrentPoses() {
        Map<String, TransformPose> copy = new HashMap<>();
        for (Map.Entry<String, TransformPose> e : currentPoses.entrySet()) {
            copy.put(e.getKey(), e.getValue().copy());
        }
        return copy;
    }

    // ------------------------------------------------------------------
    // Lifecycle
    // ------------------------------------------------------------------

    @Override
    public void update() {
        advance(Time.getDeltaTime());
    }

    /** Manual step, primarily for tests and headless simulations. */
    public void advance(float deltaSeconds) {
        AnimationClip current = currentClipName != null ? clips.get(currentClipName) : null;
        if (current == null) {
            return;
        }

        float dt = deltaSeconds * speed;
        clipTime += dt;
        previousClipTime += dt;

        // Clamp one-shot clips to their end.
        clipTime = clampToLength(current, clipTime);
        if (previousClipName != null) {
            AnimationClip previous = clips.get(previousClipName);
            if (previous != null) {
                previousClipTime = clampToLength(previous, previousClipTime);
            }
        }

        Map<String, TransformPose> currentSample = current.sample(clipTime, null);

        // Blend with the outgoing clip when cross-fading.
        if (crossFadeDuration >= 0f && previousClipName != null) {
            AnimationClip previous = clips.get(previousClipName);
            crossFadeElapsed += dt;
            float u = Mathf.clamp01(crossFadeElapsed / crossFadeDuration);
            float blend = u * u * (3f - 2f * u); // smoothstep easing
            if (previous != null) {
                Map<String, TransformPose> previousSample = previous.sample(previousClipTime, null);
                currentSample = blendPoses(previousSample, currentSample, blend);
            }
            if (u >= 1f) {
                crossFadeDuration = -1f;
                previousClipName = null;
            }
        }

        currentPoses.clear();
        currentPoses.putAll(currentSample);

        applyToHierarchy(currentSample);

        if (skeleton != null) {
            skinMatrices = skeleton.computeSkinMatrices(currentSample);
        }
    }

    private static float clampToLength(AnimationClip clip, float time) {
        switch (clip.getWrapMode()) {
            case LOOP:
                if (clip.getLength() > 0f) {
                    return time % clip.getLength();
                }
                return time;
            case PING_PONG:
                return time; // Curves handle ping-pong themselves; keep raw time.
            default:
                return Math.min(time, clip.getLength());
        }
    }

    private static Map<String, TransformPose> blendPoses(Map<String, TransformPose> from,
                                                         Map<String, TransformPose> to,
                                                         float t) {
        Map<String, TransformPose> out = new HashMap<>();
        java.util.HashSet<String> nodes = new java.util.HashSet<>();
        nodes.addAll(from.keySet());
        nodes.addAll(to.keySet());
        for (String node : nodes) {
            TransformPose a = from.get(node);
            TransformPose b = to.get(node);
            if (a == null) {
                out.put(node, b.copy());
            } else if (b == null) {
                out.put(node, a.copy());
            } else {
                out.put(node, TransformPose.lerp(a, b, t));
            }
        }
        return out;
    }

    private void applyToHierarchy(Map<String, TransformPose> poses) {
        Transform root = getTransform();
        if (root == null) {
            return;
        }
        for (Map.Entry<String, TransformPose> e : poses.entrySet()) {
            Transform target = findNode(root, e.getKey());
            if (target == null) {
                // Skinned mode may target bones without a scene node — skip silently there.
                if (skeleton == null) {
                    Log.w("Animator", "Node path not found: '" + e.getKey() + "' on '" + root.getGameObject().getName() + "'");
                }
                continue;
            }
            TransformPose pose = e.getValue();
            target.setLocalPosition(pose.getPosition());
            target.setLocalRotation(pose.getRotation());
            target.setLocalScale(pose.getScale());
        }
    }

    /** Resolve a slash-separated path ("Pelvis/Spine") relative to {@code root}. */
    private static Transform findNode(Transform root, String path) {
        if (path == null || path.isEmpty()) {
            return root;
        }
        Transform current = root;
        for (String segment : path.split("/")) {
            if (segment.isEmpty()) {
                continue;
            }
            Transform next = null;
            for (Transform child : current.getChildren()) {
                if (child.getGameObject().getName().equals(segment)) {
                    next = child;
                    break;
                }
            }
            if (next == null) {
                return null;
            }
            current = next;
        }
        return current;
    }

    private AnimationClip requireClip(String name) {
        AnimationClip clip = clips.get(name);
        if (clip == null) {
            throw new IllegalArgumentException(
                    "Animator on '" + (getGameObject() != null ? getGameObject().getName() : "?")
                            + "' has no clip named '" + name + "'. Registered: " + clips.keySet());
        }
        return clip;
    }
}
