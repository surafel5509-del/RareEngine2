package com.unitymobile.engine.physics;

import com.unitymobile.engine.math.Vector3;
import com.unitymobile.engine.scene.Component;

/**
 * Simple 3D rigid-body dynamics body. Bodies are spheres (position + radius) that are
 * integrated by the scene's {@link PhysicsWorld} component every frame.
 *
 * <p>Use {@code BodyType.STATIC} for immovable colliders (terrain anchors, pedestals).
 * Restitution (bounciness) is 0..1; {@code gravityScale} lets a body float (0) or feel
 * heavier than normal gravity.</p>
 */
public class RigidBody3D extends Component {

    public enum BodyType {
        /** Integrated by gravity and impulses. */
        DYNAMIC,
        /** Infinite mass — position is owned by the editor/user, never integrated. */
        STATIC
    }

    private Vector3 velocity = Vector3.ZERO;
    private float mass = 1f;
    private float radius = 0.5f;
    private float restitution = 0.55f;
    private float gravityScale = 1f;
    private float linearDamping = 0.02f;
    private BodyType bodyType = BodyType.DYNAMIC;

    /** Linear velocity in world units per second. */
    public Vector3 getVelocity() {
        return velocity;
    }

    public void setVelocity(Vector3 velocity) {
        this.velocity = velocity != null ? velocity : Vector3.ZERO;
    }

    /** Mass in kilograms (affects sphere-vs-sphere impulses only; ignored for static bodies). */
    public float getMass() {
        return mass;
    }

    public void setMass(float mass) {
        this.mass = Math.max(0.0001f, mass);
    }

    /** Collision radius of the sphere, in world units. */
    public float getRadius() {
        return radius;
    }

    public void setRadius(float radius) {
        this.radius = Math.max(0.01f, radius);
    }

    /** Bounciness, 0..1. 0 = dead stop, 1 = perfect bounce. */
    public float getRestitution() {
        return restitution;
    }

    public void setRestitution(float restitution) {
        this.restitution = Math.min(1f, Math.max(0f, restitution));
    }

    /** Multiplier on the world's gravity (1 = normal, 0 = weightless). */
    public float getGravityScale() {
        return gravityScale;
    }

    public void setGravityScale(float gravityScale) {
        this.gravityScale = Math.max(0f, gravityScale);
    }

    /** Velocity damping per second (like air drag). 0 = none. */
    public float getLinearDamping() {
        return linearDamping;
    }

    public void setLinearDamping(float linearDamping) {
        this.linearDamping = Math.max(0f, linearDamping);
    }

    public BodyType getBodyType() {
        return bodyType;
    }

    public void setBodyType(BodyType type) {
        this.bodyType = type != null ? type : BodyType.DYNAMIC;
    }

    /** True when the body is immovable (infinite mass). */
    public boolean isStatic() {
        return bodyType == BodyType.STATIC;
    }
}
