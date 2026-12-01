package com.unitymobile.engine.scene;

import com.unitymobile.engine.math.Color;
import com.unitymobile.engine.math.Vector3;
import com.unitymobile.engine.render.Camera;
import com.unitymobile.engine.render.Light;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

/**
 * A loaded scene: root GameObjects, ambient/render settings and lookup helpers.
 *
 * <p>Create scenes via {@link SceneManager#createScene(String)} or attach objects
 * to a standalone {@code new Scene(name)} and set it as the active scene.</p>
 */
public class Scene {

    private final String name;
    private final List<GameObject> roots = new ArrayList<>();

    // Render settings — consumed by the renderer host.
    private Color backgroundColor = new Color(0.055f, 0.063f, 0.078f, 1f);
    private Color ambientColor = new Color(0.32f, 0.34f, 0.38f, 1f);
    private Color skyZenith = new Color(0.16f, 0.34f, 0.62f, 1f);
    private Color skyHorizon = new Color(0.72f, 0.83f, 0.94f, 1f);
    /** When true, the host draws a gradient sky dome instead of clearing to {@link #getBackgroundColor()}. */
    private boolean skyboxEnabled = true;

    public Scene(String name) {
        this.name = (name != null && !name.isEmpty()) ? name : "Untitled";
    }

    public String getName() {
        return name;
    }

    // ------------------------------------------------------------------
    // Render settings
    // ------------------------------------------------------------------

    public Color getBackgroundColor() {
        return backgroundColor;
    }

    public void setBackgroundColor(Color color) {
        this.backgroundColor = color != null ? color : backgroundColor;
    }

    public Color getAmbientColor() {
        return ambientColor;
    }

    public void setAmbientColor(Color color) {
        this.ambientColor = color != null ? color : ambientColor;
    }

    public Color getSkyZenith() {
        return skyZenith;
    }

    public void setSkyZenith(Color color) {
        this.skyZenith = color != null ? color : skyZenith;
    }

    public Color getSkyHorizon() {
        return skyHorizon;
    }

    public void setSkyHorizon(Color color) {
        this.skyHorizon = color != null ? color : skyHorizon;
    }

    public boolean isSkyboxEnabled() {
        return skyboxEnabled;
    }

    public void setSkyboxEnabled(boolean enabled) {
        this.skyboxEnabled = enabled;
    }

    // ------------------------------------------------------------------
    // Object management
    // ------------------------------------------------------------------

    /** Attach {@code object} as a root of this scene (detaches it from any previous scene). */
    public void addObject(GameObject object) {
        if (object == null) {
            return;
        }
        if (object.getScene() == this) {
            return;
        }
        object.detachFromScene();
        object.setScene(this);
        roots.add(object);
    }

    public void removeObject(GameObject object) {
        if (roots.remove(object)) {
            if (object.getScene() == this) {
                object.setScene(null);
            }
        }
    }

    /** Root objects of this scene (unmodifiable view). */
    public List<GameObject> getRootObjects() {
        return Collections.unmodifiableList(roots);
    }

    /** Pre-order traversal of every GameObject in the scene. */
    public void walk(Consumer<GameObject> visitor) {
        for (GameObject root : roots) {
            root.walk(visitor);
        }
    }

    /** First object found by name (depth-first), or null. */
    public GameObject find(String name) {
        if (name == null) {
            return null;
        }
        List<GameObject> found = new ArrayList<>();
        walk(obj -> {
            if (found.isEmpty() && obj.getName().equals(name)) {
                found.add(obj);
            }
        });
        return found.isEmpty() ? null : found.get(0);
    }

    /** All objects with the given tag. */
    public List<GameObject> findWithTag(String tag) {
        List<GameObject> out = new ArrayList<>();
        walk(obj -> {
            if (obj.getTag().equals(tag)) {
                out.add(obj);
            }
        });
        return out;
    }

    /** All enabled cameras in the scene, in hierarchy order. */
    public List<Camera> getCameras() {
        List<Camera> out = new ArrayList<>();
        walk(obj -> {
            Camera cam = obj.getComponent(Camera.class);
            if (cam != null && cam.isEnabled() && obj.isActiveInHierarchy()) {
                out.add(cam);
            }
        });
        return out;
    }

    /** The primary camera — the first enabled camera, or null. */
    public Camera getMainCamera() {
        List<Camera> cameras = getCameras();
        return cameras.isEmpty() ? null : cameras.get(0);
    }

    /** All enabled lights in the scene, in hierarchy order. */
    public List<Light> getLights() {
        List<Light> out = new ArrayList<>();
        walk(obj -> {
            Light light = obj.getComponent(Light.class);
            if (light != null && light.isEnabled() && obj.isActiveInHierarchy()) {
                out.add(light);
            }
        });
        return out;
    }

    /** Directional light with the highest intensity, or null. */
    public Light getSunLight() {
        Light best = null;
        for (Light light : getLights()) {
            if (light.getType() == Light.LightType.DIRECTIONAL) {
                if (best == null || light.getIntensity() > best.getIntensity()) {
                    best = light;
                }
            }
        }
        return best;
    }

    /** Total active GameObject count (statistics / diagnostics). */
    public int getObjectCount() {
        int[] count = {0};
        walk(obj -> count[0]++);
        return count[0];
    }

    @Override
    public String toString() {
        return "Scene{name='" + name + "', roots=" + roots.size() + "}";
    }
}
