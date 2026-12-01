package com.unitymobile.engine.scene;

import com.unitymobile.engine.util.Log;

/**
 * Base class for every object that can be attached to a {@link GameObject}.
 *
 * <p>Lifecycle messages (called by the engine loop, in order):
 * {@link #awake()} → {@link #onEnable()} → {@link #start()} →
 * ({@link #update()} → {@link #lateUpdate()}) per frame → {@link #onDisable()} →
 * {@link #onDestroy()}.</p>
 */
public class Component {

    private GameObject gameObject;
    private boolean isEnabled = true;
    private boolean awakeCalled = false;
    private boolean startCalled = false;

    /** True when the owning GameObject is active in the hierarchy and this component is enabled. */
    public boolean isActiveAndEnabled() {
        return isEnabled && gameObject != null && gameObject.isActiveInHierarchy();
    }

    public boolean isEnabled() {
        return isEnabled;
    }

    /** Runtime enable toggle — fires {@link #onEnable()} / {@link #onDisable()} immediately when awake. */
    public void setEnabled(boolean enabled) {
        if (this.isEnabled == enabled) {
            return;
        }
        this.isEnabled = enabled;
        if (awakeCalled) {
            if (enabled) {
                onEnable();
            } else {
                onDisable();
            }
        }
    }

    /** The GameObject this component belongs to (null until attached). */
    public GameObject getGameObject() {
        return gameObject;
    }

    /** Convenience access to the owning GameObject's transform. */
    public Transform getTransform() {
        return gameObject != null ? gameObject.getTransform() : null;
    }

    // -------------------------------------------------------------------------
    // Lifecycle messages — override in subclasses.
    // -------------------------------------------------------------------------

    public void awake() { }

    public void onEnable() { }

    public void start() { }

    public void update() { }

    public void lateUpdate() { }

    public void onDisable() { }

    public void onDestroy() { }

    /**
     * Default copy used by {@code GameObject.instantiate}. Creates a fresh instance
     * via the no-arg constructor; returns null when the subclass can't be cloned
     * (override for custom copy semantics).
     */
    public Component copy() {
        try {
            return getClass().getDeclaredConstructor().newInstance();
        } catch (ReflectiveOperationException e) {
            Log.w("Component", "instantiate: cannot copy " + getClass().getSimpleName()
                    + " (needs a public no-arg constructor)");
            return null;
        }
    }

    // -------------------------------------------------------------------------
    // Engine-internal plumbing (not for user code).
    // -------------------------------------------------------------------------

    void attachTo(GameObject owner) {
        this.gameObject = owner;
    }

    void internalAwake() {
        if (awakeCalled) {
            return;
        }
        awakeCalled = true;
        awake();
        if (isEnabled) {
            onEnable();
        }
    }

    void internalStartIfNeeded() {
        if (!startCalled && awakeCalled) {
            startCalled = true;
            start();
        }
    }

    void internalUpdate() {
        internalStartIfNeeded();
        if (isEnabled) {
            update();
        }
    }

    void internalLateUpdate() {
        if (isEnabled) {
            lateUpdate();
        }
    }

    void internalDisable() {
        if (awakeCalled && isEnabled) {
            onDisable();
        }
    }

    void internalDestroy() {
        if (!awakeCalled) {
            return;
        }
        if (isEnabled) {
            onDisable();
        }
        onDestroy();
        awakeCalled = false;
        startCalled = false;
    }

    boolean isAwakeCalled() {
        return awakeCalled;
    }
}
