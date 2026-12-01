package com.unitymobile.engine.physics;

import com.unitymobile.engine.math.Vector3;
import com.unitymobile.engine.scene.Component;
import com.unitymobile.engine.scene.GameObject;
import com.unitymobile.engine.scene.Scene;
import com.unitymobile.engine.time.Time;

import java.util.ArrayList;
import java.util.List;

/**
 * Deterministic 3D physics simulation for a scene. Attach once per scene (the editor
 * sandbox ships with a "Physics" host object); it discovers every active
 * {@link RigidBody3D} in its scene each frame, so bodies spawned or destroyed at
 * runtime are picked up automatically.
 *
 * <p>Model: sphere bodies with semi-implicit Euler integration, a ground plane at
 * {@code y = 0}, sphere-vs-sphere impulse resolution, positional de-penetration and a
 * sleep threshold so resting bodies stop jittering. All math is pure Java and runs
 * identically on device and in the headless self-test.</p>
 *
 * <p>Kinematics respect {@link Time#getTimeScale()} — a paused editor does not simulate
 * physics.</p>
 */
public class PhysicsWorld extends Component {

    private Vector3 gravity = new Vector3(0f, -9.81f, 0f);

    /** Below this speed (m/s) a grounded body is put to sleep (linear velocity zeroed). */
    private float sleepSpeed = 0.08f;

    /** Extra ground friction applied while resting on the plane (tangential velocity kept fraction). */
    private float groundFriction = 0.88f;

    private int activeBodyCount = 0;
    private int contactCount = 0;

    public Vector3 getGravity() {
        return gravity;
    }

    public void setGravity(Vector3 gravity) {
        if (gravity != null) {
            this.gravity = gravity;
        }
    }

    public float getSleepSpeed() {
        return sleepSpeed;
    }

    public void setSleepSpeed(float sleepSpeed) {
        this.sleepSpeed = Math.max(0f, sleepSpeed);
    }

    public float getGroundFriction() {
        return groundFriction;
    }

    public void setGroundFriction(float groundFriction) {
        this.groundFriction = Math.min(1f, Math.max(0f, groundFriction));
    }

    /** Number of bodies discovered during the last update (diagnostics). */
    public int getActiveBodyCount() {
        return activeBodyCount;
    }

    /** Sphere-sphere contacts resolved during the last update (diagnostics). */
    public int getContactCount() {
        return contactCount;
    }

    @Override
    public void update() {
        float dt = Time.getDeltaTime();
        if (dt <= 0f) {
            return; // Editor pause — simulation frozen.
        }
        Scene scene = getGameObject().getOwningScene();
        if (scene == null) {
            return;
        }
        List<RigidBody3D> bodies = collectBodies(scene);
        activeBodyCount = bodies.size();
        contactCount = 0;

        integrate(bodies, dt);
        solveGroundPlane(bodies);
        resolveSphereContacts(bodies);
    }

    private static List<RigidBody3D> collectBodies(Scene scene) {
        List<RigidBody3D> bodies = new ArrayList<>();
        scene.walk(obj -> {
            if (!obj.isActiveInHierarchy()) {
                return;
            }
            RigidBody3D body = obj.getComponent(RigidBody3D.class);
            if (body != null) {
                bodies.add(body);
            }
        });
        return bodies;
    }

    private void integrate(List<RigidBody3D> bodies, float dt) {
        for (RigidBody3D body : bodies) {
            if (body.isStatic()) {
                continue;
            }
            Vector3 v = body.getVelocity();
            v = v.plus(gravity.times(body.getGravityScale() * dt));
            float damping = Math.max(0f, 1f - body.getLinearDamping() * dt);
            v = v.times(damping);
            GameObject obj = body.getGameObject();
            obj.getTransform().setPosition(obj.getTransform().getPosition().plus(v.times(dt)));
            body.setVelocity(v);
        }
    }

    private void solveGroundPlane(List<RigidBody3D> bodies) {
        for (RigidBody3D body : bodies) {
            if (body.isStatic()) {
                continue;
            }
            GameObject obj = body.getGameObject();
            float radius = body.getRadius();
            Vector3 p = obj.getTransform().getPosition();
            if (p.y < radius) {
                p = new Vector3(p.x, radius, p.z);
                obj.getTransform().setPosition(p);
            }
            Vector3 v = body.getVelocity();
            boolean grounded = p.y <= radius + 1e-3f;
            if (grounded && v.y < 0f) {
                float vy = -v.y * body.getRestitution();
                if (vy < sleepSpeed) {
                    vy = 0f;
                }
                v = new Vector3(v.x * groundFriction, vy, v.z * groundFriction);
                body.setVelocity(v);
            }
            if (grounded && body.getVelocity().sqrMagnitude() < sleepSpeed * sleepSpeed) {
                body.setVelocity(Vector3.ZERO);
            }
        }
    }

    private void resolveSphereContacts(List<RigidBody3D> bodies) {
        int count = bodies.size();
        for (int i = 0; i < count; i++) {
            for (int j = i + 1; j < count; j++) {
                resolvePair(bodies.get(i), bodies.get(j));
            }
        }
    }

    private void resolvePair(RigidBody3D a, RigidBody3D b) {
        if (a.isStatic() && b.isStatic()) {
            return;
        }
        GameObject objA = a.getGameObject();
        GameObject objB = b.getGameObject();
        Vector3 posA = objA.getTransform().getPosition();
        Vector3 posB = objB.getTransform().getPosition();
        Vector3 delta = posB.minus(posA);
        float distance = delta.length();
        float minDistance = a.getRadius() + b.getRadius();
        if (distance >= minDistance || distance < 1e-6f) {
            return;
        }
        contactCount++;
        Vector3 normal = delta.dividedBy(distance);

        float invMassA = a.isStatic() ? 0f : 1f / a.getMass();
        float invMassB = b.isStatic() ? 0f : 1f / b.getMass();
        float invMassSum = invMassA + invMassB;
        if (invMassSum <= 0f) {
            return;
        }

        // Positional de-penetration, split by inverse mass.
        float penetration = minDistance - distance;
        Vector3 correction = normal.times(penetration / invMassSum);
        objA.getTransform().setPosition(posA.minus(correction.times(invMassA)));
        objB.getTransform().setPosition(posB.plus(correction.times(invMassB)));

        // Normal impulse with combined restitution.
        Vector3 velA = a.getVelocity();
        Vector3 velB = b.getVelocity();
        float relativeNormalVelocity = velB.minus(velA).dot(normal);
        if (relativeNormalVelocity > 0f) {
            return; // Already separating.
        }
        float restitution = Math.min(a.getRestitution(), b.getRestitution());
        float impulseMag = -(1f + restitution) * relativeNormalVelocity / invMassSum;
        Vector3 impulse = normal.times(impulseMag);
        a.setVelocity(velA.minus(impulse.times(invMassA)));
        b.setVelocity(velB.plus(impulse.times(invMassB)));
    }
}
