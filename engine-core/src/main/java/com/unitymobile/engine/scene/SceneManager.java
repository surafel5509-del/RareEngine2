package com.unitymobile.engine.scene;

import com.unitymobile.engine.util.Log;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Registry of loaded scenes. Scenes are built in code (the shipped demos do this),
 * so the manager tracks what is loaded and which one is the active render target.
 */
public final class SceneManager {

    private static final List<Scene> loadedScenes = new ArrayList<>();
    private static Scene activeScene;

    private SceneManager() {
        // Static registry.
    }

    /** Create, register and (if first) activate a new scene. */
    public static Scene createScene(String name) {
        Scene scene = new Scene(name);
        loadedScenes.add(scene);
        if (activeScene == null) {
            activeScene = scene;
        }
        return scene;
    }

    public static List<Scene> getLoadedScenes() {
        return Collections.unmodifiableList(loadedScenes);
    }

    public static Scene getActiveScene() {
        return activeScene;
    }

    /** Make {@code scene} the active scene (must be created via {@link #createScene(String)} or passed to {@link #registerScene(Scene)}). */
    public static void setActiveScene(Scene scene) {
        if (scene == null) {
            return;
        }
        if (!loadedScenes.contains(scene)) {
            loadedScenes.add(scene);
        }
        activeScene = scene;
    }

    /** Register an externally built scene (e.g. a test fixture) without activating it. */
    public static void registerScene(Scene scene) {
        if (scene != null && !loadedScenes.contains(scene)) {
            loadedScenes.add(scene);
            if (activeScene == null) {
                activeScene = scene;
            }
        }
    }

    /**
     * Unload a scene: invoke {@code onDestroy} on every component (depth-first),
     * then detach all roots. Returns false when the scene wasn't loaded.
     */
    public static boolean unloadScene(Scene scene) {
        if (scene == null || !loadedScenes.remove(scene)) {
            return false;
        }
        List<GameObject> roots = new ArrayList<>(scene.getRootObjects());
        for (GameObject root : roots) {
            destroySubtree(root);
            scene.removeObject(root);
        }
        if (activeScene == scene) {
            activeScene = loadedScenes.isEmpty() ? null : loadedScenes.get(0);
        }
        Log.d("SceneManager", "Unloaded scene '" + scene.getName() + "'");
        return true;
    }

    private static void destroySubtree(GameObject root) {
        // Destroy children first so parents can observe their components dying.
        for (Transform child : new ArrayList<>(root.getTransform().getChildren())) {
            destroySubtree(child.getGameObject());
            child.setParent(null);
        }
        for (Component component : new ArrayList<>(root.getComponents())) {
            component.internalDestroy();
        }
        root.setScene(null);
    }

    public static void unloadAllScenes() {
        for (Scene scene : new ArrayList<>(loadedScenes)) {
            unloadScene(scene);
        }
        activeScene = null;
    }

    /** Test/debug hook — drop all registrations without running lifecycle messages. */
    public static void reset() {
        loadedScenes.clear();
        activeScene = null;
    }
}
