package com.unitymobile.engine.scene;

import com.unitymobile.engine.math.Matrix4;
import com.unitymobile.engine.math.Quaternion;
import com.unitymobile.engine.math.Space;
import com.unitymobile.engine.math.Vector3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Position / rotation / scale of a {@link GameObject}, and parent/child hierarchy.
 *
 * <p>Local TRS is stored directly; world values are composed up the parent chain.
 * World scale is the component-wise product of local scales (standard game-engine
 * approximation — shear is not supported).</p>
 */
public class Transform {

    private final GameObject owner;
    private Vector3 localPosition = Vector3.ZERO;
    private Quaternion localRotation = Quaternion.IDENTITY;
    private Vector3 localScale = Vector3.ONE;

    private Transform parent;
    private final List<Transform> children = new ArrayList<>();

    Transform(GameObject owner) {
        this.owner = owner;
    }

    // ------------------------------------------------------------------
    // Hierarchy
    // ------------------------------------------------------------------

    public Transform getParent() {
        return parent;
    }

    /** Re-parent this transform. World position is NOT preserved (local TRS is kept). */
    public void setParent(Transform newParent) {
        setParent(newParent, true);
    }

    /**
     * @param keepLocalTransforms when true (default) the local TRS is kept; when false,
     *                            the world TRS is preserved approximately (uniform-scale-safe).
     */
    public void setParent(Transform newParent, boolean keepLocalTransforms) {
        if (newParent == this) {
            return;
        }
        // Cycle guard: newParent may not be a descendant of this transform.
        for (Transform t = newParent; t != null; t = t.parent) {
            if (t == this) {
                throw new IllegalArgumentException("Cannot parent a transform to one of its own descendants");
            }
        }

        Vector3 worldPos = null, worldScale = null;
        Quaternion worldRot = null;
        if (!keepLocalTransforms) {
            worldPos = getPosition();
            worldRot = getRotation();
            worldScale = getScale();
        }

        if (parent != null) {
            parent.children.remove(this);
        }
        parent = newParent;
        if (newParent != null) {
            newParent.children.add(this);
        }

        if (!keepLocalTransforms && worldPos != null) {
            setPosition(worldPos);
            setRotation(worldRot);
            setScale(worldScale);
        }
    }

    public List<Transform> getChildren() {
        return Collections.unmodifiableList(children);
    }

    public int getChildCount() {
        return children.size();
    }

    public Transform getChild(int index) {
        return children.get(index);
    }

    /** Depth-first search for a child by name (inclusive of direct children and below). */
    public Transform find(String name) {
        for (Transform child : children) {
            if (child.owner.getName().equals(name)) {
                return child;
            }
            Transform nested = child.find(name);
            if (nested != null) {
                return nested;
            }
        }
        return null;
    }

    public Transform getRoot() {
        Transform t = this;
        while (t.parent != null) {
            t = t.parent;
        }
        return t;
    }

    /** Detach every child (they become roots of nothing — their parent is cleared). */
    public void detachChildren() {
        for (Transform child : new ArrayList<>(children)) {
            child.setParent(null);
        }
    }

    // ------------------------------------------------------------------
    // Local TRS
    // ------------------------------------------------------------------

    public Vector3 getLocalPosition() {
        return localPosition;
    }

    public void setLocalPosition(Vector3 position) {
        this.localPosition = position != null ? position : Vector3.ZERO;
    }

    public void setLocalPosition(float x, float y, float z) {
        setLocalPosition(new Vector3(x, y, z));
    }

    public Quaternion getLocalRotation() {
        return localRotation;
    }

    public void setLocalRotation(Quaternion rotation) {
        this.localRotation = rotation != null ? rotation.normalized() : Quaternion.IDENTITY;
    }

    public Vector3 getLocalScale() {
        return localScale;
    }

    public void setLocalScale(Vector3 scale) {
        this.localScale = scale != null ? scale : Vector3.ONE;
    }

    public void setLocalScale(float uniform) {
        setLocalScale(new Vector3(uniform, uniform, uniform));
    }

    /** Local rotation expressed as Euler angles in degrees (see {@link Quaternion#fromEuler}). */
    public Vector3 getLocalEulerAngles() {
        float[] e = localRotation.toEuler();
        return new Vector3(e[0], e[1], e[2]);
    }

    public void setLocalEulerAngles(float xDeg, float yDeg, float zDeg) {
        setLocalRotation(Quaternion.fromEuler(xDeg, yDeg, zDeg));
    }

    // ------------------------------------------------------------------
    // World TRS
    // ------------------------------------------------------------------

    public Vector3 getPosition() {
        return getWorldMatrix().getTranslation();
    }

    public void setPosition(Vector3 worldPosition) {
        if (parent == null) {
            localPosition = worldPosition;
        } else {
            localPosition = parent.getWorldMatrix().invert().multiplyPoint(worldPosition);
        }
    }

    public void setPosition(float x, float y, float z) {
        setPosition(new Vector3(x, y, z));
    }

    public Quaternion getRotation() {
        Quaternion local = localRotation;
        return parent != null ? parent.getRotation().multiply(local) : local;
    }

    public void setRotation(Quaternion worldRotation) {
        if (parent == null) {
            localRotation = worldRotation.normalized();
        } else {
            localRotation = parent.getRotation().inverse().multiply(worldRotation.normalized());
        }
    }

    public Vector3 getScale() {
        if (parent == null) {
            return localScale;
        }
        Vector3 p = parent.getScale();
        return new Vector3(p.x * localScale.x, p.y * localScale.y, p.z * localScale.z);
    }

    public void setScale(Vector3 worldScale) {
        if (parent == null) {
            localScale = worldScale;
            return;
        }
        Vector3 p = parent.getScale();
        localScale = new Vector3(
                safeDivide(worldScale.x, p.x),
                safeDivide(worldScale.y, p.y),
                safeDivide(worldScale.z, p.z));
    }

    private static float safeDivide(float a, float b) {
        return (Math.abs(b) < 1e-8f) ? a : a / b;
    }

    // Direction helpers (world space).
    public Vector3 getForward() {
        return getRotation().rotate(Vector3.FORWARD);
    }

    public Vector3 getUp() {
        return getRotation().rotate(Vector3.UP);
    }

    public Vector3 getRight() {
        return getRotation().rotate(Vector3.RIGHT);
    }

    // ------------------------------------------------------------------
    // Operations
    // ------------------------------------------------------------------

    /** Translate in world space (default) or along self axes. */
    public void translate(Vector3 delta) {
        translate(delta, Space.World);
    }

    public void translate(Vector3 delta, Space relativeTo) {
        if (relativeTo == Space.Self) {
            setPosition(getPosition().plus(getRotation().rotate(delta)));
        } else {
            setPosition(getPosition().plus(delta));
        }
    }

    /** Rotate by Euler degrees. */
    public void rotate(Vector3 eulerAngles) {
        rotate(eulerAngles, Space.Self);
    }

    public void rotate(Vector3 eulerAngles, Space relativeTo) {
        Quaternion q = Quaternion.fromEuler(eulerAngles.x, eulerAngles.y, eulerAngles.z);
        Quaternion current = getRotation();
        setRotation(relativeTo == Space.Self ? current.multiply(q) : q.multiply(current));
    }

    /** Rotate so this transform faces {@code target} (world-space point). */
    public void lookAt(Vector3 target) {
        Vector3 direction = target.minus(getPosition());
        if (direction.length() < 1e-8f) {
            return;
        }
        setRotation(Quaternion.lookRotation(direction, Vector3.UP));
    }

    // ------------------------------------------------------------------
    // Matrices
    // ------------------------------------------------------------------

    public Matrix4 getLocalMatrix() {
        return Matrix4.fromTRS(localPosition, localRotation, localScale);
    }

    public Matrix4 getWorldMatrix() {
        Matrix4 local = getLocalMatrix();
        return parent != null ? parent.getWorldMatrix().multiply(local) : local;
    }

    /** Inverse of the world matrix — handy for ray picking and gizmos. */
    public Matrix4 getWorldToLocalMatrix() {
        return getWorldMatrix().invert();
    }

    public GameObject getGameObject() {
        return owner;
    }
}
