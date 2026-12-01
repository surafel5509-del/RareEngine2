package com.unitymobile.engine.scene;

import com.unitymobile.engine.util.Log;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Every entity in a Unity Mobile scene is a GameObject: a named bag of components
 * with a {@link Transform} and an active flag.
 *
 * <p>Components are attached with {@link #addComponent(Class)} and looked up with
 * {@link #getComponent(Class)} — exactly the model Unity popularized.</p>
 */
public class GameObject {

    private String name = "GameObject";
    private String tag = "Untagged";
    private int layer = Layer.DEFAULT;
    private boolean activeSelf = true;

    private final Transform transform;
    private final List<Component> components = new ArrayList<>();
    private Scene scene; // owning scene, or null while unattached

    public GameObject() {
        this.transform = new Transform(this);
    }

    public GameObject(String name) {
        this();
        this.name = (name != null && !name.isEmpty()) ? name : "GameObject";
    }

    // ------------------------------------------------------------------
    // Identity
    // ------------------------------------------------------------------

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = (name != null && !name.isEmpty()) ? name : "GameObject";
    }

    public String getTag() {
        return tag;
    }

    public void setTag(String tag) {
        this.tag = (tag != null && !tag.isEmpty()) ? tag : "Untagged";
    }

    public int getLayer() {
        return layer;
    }

    public void setLayer(int layer) {
        if (layer < 0 || layer > 31) {
            throw new IllegalArgumentException("Layer must be in [0, 31], got " + layer);
        }
        this.layer = layer;
    }

    // ------------------------------------------------------------------
    // Active state
    // ------------------------------------------------------------------

    /** Active flag of this object only (parents may still deactivate it). */
    public boolean isActiveSelf() {
        return activeSelf;
    }

    /** True only when every ancestor is active and this object is active. */
    public boolean isActiveInHierarchy() {
        if (!activeSelf) {
            return false;
        }
        Transform parent = transform.getParent();
        return parent == null || parent.getGameObject().isActiveInHierarchy();
    }

    public void setActive(boolean active) {
        if (this.activeSelf == active) {
            return;
        }
        this.activeSelf = active;
        // Mirror Unity: toggling active fires onEnable/onDisable through the tree.
        List<GameObject> subtree = collectSelfAndDescendants();
        if (active) {
            for (GameObject obj : subtree) {
                for (Component c : obj.components) {
                    boolean wasAwake = c.isAwakeCalled();
                    c.internalAwake(); // fires onEnable itself for freshly-awakened components
                    if (wasAwake && c.isEnabled()) {
                        c.onEnable();
                    }
                }
            }
        } else {
            for (int i = subtree.size() - 1; i >= 0; i--) {
                for (Component c : subtree.get(i).components) {
                    if (c.isAwakeCalled() && c.isEnabled()) {
                        c.onDisable();
                    }
                }
            }
        }
    }

    private List<GameObject> collectSelfAndDescendants() {
        List<GameObject> out = new ArrayList<>();
        walk(obj -> out.add(obj));
        return out;
    }

    /** Pre-order traversal of this object and its transform descendants. */
    public void walk(java.util.function.Consumer<GameObject> visitor) {
        visitor.accept(this);
        for (Transform child : transform.getChildren()) {
            child.getGameObject().walk(visitor);
        }
    }

    // ------------------------------------------------------------------
    // Transform / components
    // ------------------------------------------------------------------

    public Transform getTransform() {
        return transform;
    }

    /** Create and attach a component of the given type (needs a public no-arg constructor). */
    public <T extends Component> T addComponent(Class<T> type) {
        try {
            T instance = type.getDeclaredConstructor().newInstance();
            addComponent(instance);
            return instance;
        } catch (ReflectiveOperationException e) {
            throw new IllegalArgumentException(
                    "Cannot instantiate component " + type.getName() + " — public no-arg constructor required", e);
        }
    }

    /** Attach an existing component instance. */
    public <T extends Component> T addComponent(T component) {
        if (component == null) {
            throw new IllegalArgumentException("component must not be null");
        }
        if (component.getGameObject() != null) {
            throw new IllegalStateException(
                    "Component " + component.getClass().getSimpleName() + " is already attached to a GameObject");
        }
        component.attachTo(this);
        components.add(component);
        // Live-added component: wake it immediately (matches Unity's behaviour).
        if (scene != null) {
            component.internalAwake();
        }
        return component;
    }

    /** First component assignable to {@code type}, or null. */
    @SuppressWarnings("unchecked")
    public <T extends Component> T getComponent(Class<T> type) {
        for (Component c : components) {
            if (type.isInstance(c)) {
                return (T) c;
            }
        }
        return null;
    }

    /** All components assignable to {@code type} (copy, safe to iterate while modifying). */
    @SuppressWarnings("unchecked")
    public <T extends Component> List<T> getComponents(Class<T> type) {
        List<T> matches = new ArrayList<>();
        for (Component c : components) {
            if (type.isInstance(c)) {
                matches.add((T) c);
            }
        }
        return matches;
    }

    /** All components on this object and its transform descendants, matching {@code type}. */
    @SuppressWarnings("unchecked")
    public <T extends Component> List<T> getComponentsInChildren(Class<T> type) {
        List<T> matches = new ArrayList<>();
        walk(obj -> {
            for (Component c : obj.components) {
                if (type.isInstance(c)) {
                    matches.add((T) c);
                }
            }
        });
        return matches;
    }

    public boolean removeComponent(Component component) {
        if (component == null) {
            return false;
        }
        int index = components.indexOf(component);
        if (index < 0) {
            return false;
        }
        components.remove(index);
        component.internalDestroy();
        return true;
    }

    /** All attached components (unmodifiable view — attachment order). */
    public List<Component> getComponents() {
        return Collections.unmodifiableList(components);
    }

    // ------------------------------------------------------------------
    // Scene ownership (engine-internal)
    // ------------------------------------------------------------------

    Scene getScene() {
        return scene;
    }

    /** The scene this object currently belongs to, or null while unattached. */
    public Scene getOwningScene() {
        return scene;
    }

    void setScene(Scene scene) {
        this.scene = scene;
    }

    boolean detachFromScene() {
        if (scene == null) {
            return false;
        }
        scene.removeObject(this);
        this.scene = null;
        return true;
    }

    // ------------------------------------------------------------------
    // Instantiation
    // ------------------------------------------------------------------

    /**
     * Deep-copy a GameObject subtree: name, tag, layer, active flag, local TRS and
     * component instances (each cloned via {@link Component#copy()}).
     */
    public static GameObject instantiate(GameObject original) {
        if (original == null) {
            throw new IllegalArgumentException("original must not be null");
        }
        GameObject copy = new GameObject();
        copy.name = original.name;
        copy.tag = original.tag;
        copy.layer = original.layer;
        copy.activeSelf = original.activeSelf;
        copy.transform.setLocalPosition(original.transform.getLocalPosition());
        copy.transform.setLocalRotation(original.transform.getLocalRotation());
        copy.transform.setLocalScale(original.transform.getLocalScale());
        for (Component c : original.components) {
            Component cloned = c.copy();
            if (cloned != null) {
                try {
                    copy.addComponent(cloned);
                } catch (IllegalStateException alreadyAttached) {
                    Log.w("GameObject", "instantiate: component " + cloned.getClass().getSimpleName()
                            + " refused attach (already owned) — skipped");
                }
            }
        }
        for (Transform child : original.transform.getChildren()) {
            GameObject childCopy = instantiate(child.getGameObject());
            childCopy.transform.setParent(copy.transform);
        }
        return copy;
    }

    @Override
    public String toString() {
        return "GameObject{name='" + name + "', layer=" + layer + ", tag='" + tag + "'}";
    }
}
