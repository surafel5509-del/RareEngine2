package com.unitymobile.engine.scene;

import com.unitymobile.engine.time.Time;

import java.util.ArrayDeque;
import java.util.ArrayList;

/**
 * The engine heartbeat. One loop per running game; drives {@link Time} and every
 * component lifecycle message in loaded scenes.
 *
 * <h3>Per-frame order</h3>
 * <ol>
 *   <li>{@link Time#tick(float)}</li>
 *   <li>awake/start for newly attached components (depth-first, active branches only)</li>
 *   <li>{@code update()} on every active component</li>
 *   <li>{@code lateUpdate()} on every active component</li>
 *   <li>deferred destruction queue (components see a consistent world during update)</li>
 * </ol>
 */
public class EngineLoop {

    private final ArrayDeque<GameObject> destroyQueue = new ArrayDeque<>();

    /** Advance the simulation by {@code realDeltaSeconds}. */
    public void update(float realDeltaSeconds) {
        Time.tick(realDeltaSeconds);

        for (Scene scene : SceneManager.getLoadedScenes()) {
            for (GameObject root : scene.getRootObjects()) {
                wakeTree(root);
            }
        }
        for (Scene scene : SceneManager.getLoadedScenes()) {
            for (GameObject root : scene.getRootObjects()) {
                updateTree(root, false);
            }
        }
        for (Scene scene : SceneManager.getLoadedScenes()) {
            for (GameObject root : scene.getRootObjects()) {
                updateTree(root, true);
            }
        }
        flushDestroyQueue();
    }

    /** Queue a GameObject subtree for destruction at the end of the current frame. */
    public void destroy(GameObject object) {
        if (object != null) {
            destroyQueue.add(object);
        }
    }

    private static boolean skipSubtree(GameObject obj) {
        return !obj.isActiveSelf();
    }

    private void wakeTree(GameObject root) {
        if (skipSubtree(root)) {
            return;
        }
        for (Component component : root.getComponents()) {
            component.internalAwake();
        }
        for (Component component : root.getComponents()) {
            if (component.isEnabled()) {
                component.internalStartIfNeeded();
            }
        }
        for (Transform child : root.getTransform().getChildren()) {
            wakeTree(child.getGameObject());
        }
    }

    private void updateTree(GameObject root, boolean latePhase) {
        if (skipSubtree(root)) {
            return;
        }
        for (Component component : root.getComponents()) {
            if (!component.isActiveAndEnabled()) {
                continue;
            }
            if (latePhase) {
                component.internalLateUpdate();
            } else {
                component.internalUpdate();
            }
        }
        for (Transform child : root.getTransform().getChildren()) {
            updateTree(child.getGameObject(), latePhase);
        }
    }

    private void flushDestroyQueue() {
        while (!destroyQueue.isEmpty()) {
            GameObject victim = destroyQueue.poll();
            destroySubtreeNow(victim);
        }
    }

    private void destroySubtreeNow(GameObject victim) {
        for (Transform child : new ArrayList<>(victim.getTransform().getChildren())) {
            destroySubtreeNow(child.getGameObject());
            child.setParent(null);
        }
        for (Component component : new ArrayList<>(victim.getComponents())) {
            component.internalDestroy();
        }
        Scene scene = victim.getScene();
        if (scene != null) {
            scene.removeObject(victim);
        } else {
            // Non-root victim: detach from parent (children of a destroyed object always die first).
            victim.getTransform().setParent(null);
        }
    }
}
