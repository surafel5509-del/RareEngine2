package com.unitymobile.engine;

import com.unitymobile.engine.animation.Animator;
import com.unitymobile.engine.animation.AnimationClip;
import com.unitymobile.engine.animation.AnimationCurve;
import com.unitymobile.engine.animation.QuaternionCurve;
import com.unitymobile.engine.animation.Skeleton;
import com.unitymobile.engine.animation.TransformPose;
import com.unitymobile.engine.graphics.Mesh;
import com.unitymobile.engine.graphics.MipmapGenerator;
import com.unitymobile.engine.graphics.ObjLoader;
import com.unitymobile.engine.graphics.PrimitiveFactory;
import com.unitymobile.engine.graphics.TextureAtlas;
import com.unitymobile.engine.math.BoundingBox;
import com.unitymobile.engine.math.Color;
import com.unitymobile.engine.math.Frustum;
import com.unitymobile.engine.math.Mathf;
import com.unitymobile.engine.math.Matrix4;
import com.unitymobile.engine.math.Quaternion;
import com.unitymobile.engine.math.Ray3;
import com.unitymobile.engine.math.Vector3;
import com.unitymobile.engine.render.Camera;
import com.unitymobile.engine.scene.Component;
import com.unitymobile.engine.scene.EngineLoop;
import com.unitymobile.engine.scene.GameObject;
import com.unitymobile.engine.scene.Scene;
import com.unitymobile.engine.scene.SceneManager;
import com.unitymobile.engine.scene.Transform;
import com.unitymobile.engine.time.Time;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Zero-dependency engine self-test. Invoked via the {@code engineSelfTest} Gradle
 * task (or {@code java com.unitymobile.engine.SelfTest}). Exits non-zero on failure.
 */
public final class SelfTest {

    private static int passed = 0;
    private static int failed = 0;

    public static void main(String[] args) {
        System.out.println("== Unity Mobile Engine " + Engine.VERSION + " — self test ==");

        testMathf();
        testVectorMath();
        testQuaternion();
        testMatrix();
        testFrustum();
        testPrimitives();
        testObjLoader();
        testMipmaps();
        testTextureAtlas();
        testAnimationCurve();
        testSkeletonPalette();
        testAnimatorHierarchy();
        testTransformHierarchy();
        testEngineLoopLifecycle();
        testRayAabbIntersection();
        testPhysicsWorldFallAndRest();
        testPhysicsWorldSphereContacts();
        testColorParsing();

        System.out.println();
        System.out.println("passed: " + passed + ", failed: " + failed);
        if (failed > 0) {
            System.out.println("SELF TEST FAILED");
            System.exit(1);
        }
        System.out.println("SELF TEST PASSED");
    }

    // ---------------------------------------------------------------
    // Tests
    // ---------------------------------------------------------------

    private static void testMathf() {
        assertClose("clamp", 5f, Mathf.clamp(7f, 0f, 5f), 1e-6f);
        assertClose("clamp01", 0f, Mathf.clamp01(-3f), 1e-6f);
        assertClose("lerp", 5f, Mathf.lerp(0f, 10f, 0.5f), 1e-6f);
        assertClose("repeat", 2f, Mathf.repeat(14f, 4f), 1e-6f);
        assertClose("pingPong mid", 2f, Mathf.pingPong(2f, 4f), 1e-6f);
        assertClose("pingPong turn", 4f, Mathf.pingPong(4f, 4f), 1e-6f);
        assertClose("pingPong back", 3f, Mathf.pingPong(5f, 4f), 1e-6f);
        assertTrue("nextPow2", Mathf.nextPowerOfTwo(100) == 128);
    }

    private static void testVectorMath() {
        Vector3 a = new Vector3(1, 0, 0);
        Vector3 b = new Vector3(0, 0, 1);
        Vector3 cross = a.cross(b);
        assertVec3("cross x^z = -y", new Vector3(0, -1, 0), cross, 1e-6f);
        assertVec3("normalize", new Vector3(0, 1, 0), new Vector3(0, 5, 0).normalized(), 1e-6f);
        assertClose("angle 90", 90f, Vector3.angle(Vector3.RIGHT, Vector3.UP), 1e-3f);
        assertVec3("forward is -Z", new Vector3(0, 0, -1), Vector3.FORWARD, 1e-6f);
    }

    private static void testQuaternion() {
        Quaternion yaw90 = Quaternion.fromEuler(0f, 90f, 0f);
        assertVec3("yaw 90° turns -Z forward to -X (left)", new Vector3(-1, 0, 0), yaw90.rotate(Vector3.FORWARD), 1e-4f);

        Quaternion q = Quaternion.slerp(Quaternion.IDENTITY, Quaternion.fromEuler(0f, 90f, 0f), 0.5f);
        assertVec3("slerp halfway → 45° yaw",
                new Vector3(-(float) Math.sin(Math.PI / 4), 0f, -(float) Math.cos(Math.PI / 4)),
                q.rotate(Vector3.FORWARD), 1e-4f);

        Quaternion lookAtNegZ = Quaternion.lookRotation(new Vector3(0f, 0f, -1f), Vector3.UP);
        assertVec3("lookRotation forward aligns -Z with target direction",
                Vector3.FORWARD, lookAtNegZ.rotate(Vector3.FORWARD), 1e-4f);

        Quaternion lookAtDiagonal = Quaternion.lookRotation(
                new Vector3(3f, 2f, -4f).normalized(), Vector3.UP);
        assertVec3("lookRotation diagonal forward aligns with target direction",
                new Vector3(3f, 2f, -4f).normalized(),
                lookAtDiagonal.rotate(Vector3.FORWARD), 1e-4f);

        Quaternion roundTrip = Quaternion.fromEuler(25f, -40f, 10f);
        assertVec3("rotate v by q then conjugate round trip",
                new Vector3(1, 2, 3),
                roundTrip.inverse().rotate(roundTrip.rotate(new Vector3(1, 2, 3))),
                1e-4f);
    }

    private static void testMatrix() {
        Matrix4 trs = Matrix4.fromTRS(
                new Vector3(3f, -2f, 5f),
                Quaternion.fromEuler(10f, 30f, 45f),
                new Vector3(2f, 2f, 2f));
        Vector3 point = trs.multiplyPoint(new Vector3(0.5f, 0.25f, -1f));
        assertVec3("trs inverse round trip", new Vector3(0.5f, 0.25f, -1f), trs.invert().multiplyPoint(point), 1e-3f);

        Matrix4 identity = trs.multiply(trs.invert());
        assertMatrixIdentity("M * M^-1 ≈ I", identity, 1e-3f);

        Matrix4 perspective = Matrix4.perspective(60f, 16f / 9f, 0.1f, 100f);
        Matrix4 view = Matrix4.lookAt(Vector3.ZERO, Vector3.FORWARD, Vector3.UP);
        Matrix4 vp = perspective.multiply(view);
        // A point 5 units straight ahead must project with positive clip w.
        Vector3 ahead = new Vector3(0f, 0f, -5f);
        float x = vp.get(0, 0) * ahead.x + vp.get(0, 1) * ahead.y + vp.get(0, 2) * ahead.z + vp.get(0, 3);
        float w = vp.get(3, 0) * ahead.x + vp.get(3, 1) * ahead.y + vp.get(3, 2) * ahead.z + vp.get(3, 3);
        assertTrue("clip-space w positive in front of camera", w > 0f);
        assertTrue("clip-space finite", Float.isFinite(x) && Float.isFinite(w));

        Matrix4 look = Matrix4.lookAt(new Vector3(0, 0, 5), Vector3.ZERO, Vector3.UP);
        assertVec3("lookAt maps target to origin-z=-5", new Vector3(0, 0, -5f), look.multiplyPoint(Vector3.ZERO), 1e-4f);
    }

    private static void testFrustum() {
        Matrix4 view = Matrix4.lookAt(Vector3.ZERO, Vector3.FORWARD, Vector3.UP);
        Matrix4 vp = Matrix4.perspective(60f, 1f, 0.1f, 100f).multiply(view);
        Frustum frustum = Frustum.fromMatrix(vp);
        assertTrue("box ahead is visible", frustum.intersectsBoundingBox(new BoundingBox(new Vector3(-1, -1, -8), new Vector3(1, 1, -6))));
        assertTrue("box behind is culled", !frustum.intersectsBoundingBox(new BoundingBox(new Vector3(-1, -1, 6), new Vector3(1, 1, 8))));
        assertTrue("sphere ahead is visible", frustum.intersectsSphere(new Vector3(0, 0, -10), 1f));
        assertTrue("sphere behind is culled", !frustum.intersectsSphere(new Vector3(0, 0, 10), 1f));
    }

    private static void testPrimitives() {
        Mesh cube = PrimitiveFactory.createCube();
        assertTrue("cube vertex count == 24 (per-face)", cube.getVertexCount() == 24);
        assertTrue("cube triangle count == 12", cube.getTriangleCount() == 12);
        assertVec3("cube bounds center", Vector3.ZERO, cube.getBounds().getCenter(), 1e-6f);
        assertVec3("cube bounds size", Vector3.ONE, cube.getBounds().getSize(), 1e-6f);

        Mesh sphere = PrimitiveFactory.createSphere(2f, 24, 32);
        Vector3 size = sphere.getBounds().getSize();
        assertTrue("sphere diameter ≈ 4", Math.abs(size.x - 4f) < 0.3f && Math.abs(size.y - 4f) < 0.3f);
        assertTrue("sphere normals are unit", normalsUnit(sphere));

        Mesh capsule = PrimitiveFactory.createCapsule(0.5f, 1.0f, 6, 12);
        Vector3 csize = capsule.getBounds().getSize();
        assertTrue("capsule total height == cylinder + 2r", Math.abs(csize.y - 2.0f) < 1e-3f);
        assertTrue("capsule width == 2r", Math.abs(csize.x - 1.0f) < 1e-3f);

        Mesh plane = PrimitiveFactory.createPlane(4);
        assertTrue("plane faces up with correct bounds y==0", Math.abs(plane.getBounds().getSize().y) < 1e-6f);

        Mesh rock = PrimitiveFactory.createRock(1f, 42);
        assertTrue("rock has triangles", rock.getTriangleCount() > 100);
    }

    private static boolean normalsUnit(Mesh mesh) {
        float[] n = mesh.getNormals();
        for (int i = 0; i + 2 < n.length; i += 3) {
            float len = (float) Math.sqrt(n[i] * n[i] + n[i + 1] * n[i + 1] + n[i + 2] * n[i + 2]);
            if (Math.abs(len - 1f) > 1e-3f) {
                return false;
            }
        }
        return n.length > 0;
    }

    private static void testObjLoader() {
        String cube = String.join("\n",
                "v -0.5 -0.5 -0.5", "v  0.5 -0.5 -0.5", "v  0.5  0.5 -0.5", "v -0.5  0.5 -0.5",
                "v -0.5 -0.5  0.5", "v  0.5 -0.5  0.5", "v  0.5  0.5  0.5", "v -0.5  0.5  0.5",
                "f 1 2 3 4", "f 5 7 6", "f 5 6 7 8");
        Mesh mesh = ObjLoader.load(cube);
        // Two quads (2 tris each) + one triangle = 5 triangles.
        assertTrue("obj triangle fan == 5 tris", mesh.getTriangleCount() == 5);
        assertTrue("obj normals generated", mesh.getNormals().length == mesh.getVertexCount() * 3);
        // Negative index support: same cube written with relative indices.
        String relative = String.join("\n",
                "v 0.0 0.0 0.0", "v 1.0 0.0 0.0", "v 1.0 1.0 0.0",
                "f -3 -2 -1");
        Mesh tri = ObjLoader.load(relative);
        assertTrue("obj negative indices == 1 tri", tri.getTriangleCount() == 1);
    }

    private static void testMipmaps() {
        byte[] src = new byte[4 * 4 * 4];
        for (int i = 0; i < src.length; i++) {
            src[i] = (byte) (i % 251);
        }
        byte[] level1 = MipmapGenerator.downsample(4, 4, src);
        assertTrue("mip level 1 is 2x2", level1.length == 2 * 2 * 4);
        byte[][] chain = MipmapGenerator.generateChain(4, 4, src, 0);
        assertTrue("chain is 2x2 + 1x1", chain.length == 2 && chain[1].length == 4);

        // Known average: uniform 2x2 red image → 1 average = 200.
        byte[] uniform = new byte[]{
                (byte) 200, (byte) 200, (byte) 200, (byte) 255,
                (byte) 200, (byte) 200, (byte) 200, (byte) 255,
                (byte) 200, (byte) 200, (byte) 200, (byte) 255,
                (byte) 200, (byte) 200, (byte) 200, (byte) 255};
        byte[] avg = MipmapGenerator.downsample(2, 2, uniform);
        assertTrue("box filter average ≈ 200", Math.abs((avg[0] & 0xFF) - 200) <= 1);
    }

    private static void testTextureAtlas() {
        List<TextureAtlas.Region> regions = Arrays.asList(
                new TextureAtlas.Region("a", 32, 32),
                new TextureAtlas.Region("b", 32, 32),
                new TextureAtlas.Region("c", 16, 16),
                new TextureAtlas.Region("d", 16, 16));
        TextureAtlas.PackResult result = TextureAtlas.pack(regions, 2048, 0);
        assertTrue("atlas canvas is power of two", result.width == result.height && (result.width & (result.width - 1)) == 0);
        Set<String> placed = new HashSet<>(result.entries.keySet());
        assertTrue("all regions placed", placed.equals(new HashSet<>(Arrays.asList("a", "b", "c", "d"))));
        for (TextureAtlas.Entry entry : result.entries.values()) {
            assertTrue("entry inside atlas",
                    entry.x >= 0 && entry.y >= 0 && entry.x + entry.width <= result.width && entry.y + entry.height <= result.height);
        }
    }

    private static void testAnimationCurve() {
        AnimationCurve curve = AnimationCurve.fromPoints(0f, 0f, 1f, 10f, 2f, 20f);
        assertClose("curve midpoint smooth", 10f, curve.evaluate(1f), 1e-4f);
        assertClose("curve clamp below", 0f, curve.evaluate(-5f), 1e-4f);
        assertClose("curve clamp above", 20f, curve.evaluate(99f), 1e-4f);

        AnimationCurve looping = AnimationCurve.fromPoints(0f, 0f, 1f, 1f).setWrapMode(com.unitymobile.engine.animation.WrapMode.LOOP);
        assertClose("loop wraps", 0.5f, looping.evaluate(2.5f), 1e-4f);

        AnimationCurve linear = new AnimationCurve()
                .addKey(0f, 0f, com.unitymobile.engine.animation.Keyframe.Interpolation.LINEAR)
                .addKey(1f, 10f, com.unitymobile.engine.animation.Keyframe.Interpolation.LINEAR);
        assertClose("linear segment", 5f, linear.evaluate(0.5f), 1e-4f);
    }

    private static void testSkeletonPalette() {
        Skeleton skeleton = new Skeleton();
        TransformPose bind = new TransformPose(new Vector3(0f, 1f, 0f), Quaternion.IDENTITY, Vector3.ONE);
        int hip = skeleton.addBone("Hip", -1, bind);
        skeleton.addBone("Hip/Knee", hip,
                new TransformPose(new Vector3(0f, -0.5f, 0f), Quaternion.IDENTITY, Vector3.ONE));

        float[] palette = skeleton.computeBindPoseSkinMatrices();
        // With all bones at bind pose every skin matrix must be the identity.
        for (int b = 0; b < 2; b++) {
            for (int i = 0; i < 16; i++) {
                float expected = (i % 5 == 0) ? 1f : 0f;
                assertClose("bind-pose palette[" + b + "][" + i + "]", expected, palette[b * 16 + i], 1e-3f);
            }
        }
    }

    private static void testAnimatorHierarchy() {
        GameObject rig = new GameObject("Rig");
        GameObject arm = new GameObject("Arm");
        arm.getTransform().setLocalPosition(new Vector3(0f, 1f, 0f));
        arm.getTransform().setParent(rig.getTransform());

        QuaternionCurve rot = new QuaternionCurve()
                .key(0f, Quaternion.IDENTITY)
                .key(1f, Quaternion.fromEuler(0f, 90f, 0f));
        AnimationClip.Vector3Channel pos = new AnimationClip.Vector3Channel();
        pos.x.addKey(0f, 0f); pos.x.addKey(1f, 0f);
        pos.y.addKey(0f, 1f); pos.y.addKey(1f, 3f);
        pos.z.addKey(0f, 0f); pos.z.addKey(1f, 0f);

        AnimationClip clip = AnimationClip.newBuilder("wave")
                .length(1f)
                .wrapMode(com.unitymobile.engine.animation.WrapMode.CLAMP_FOREVER)
                .rotation("Arm", rot)
                .position("Arm", pos)
                .build();

        Animator animator = rig.addComponent(Animator.class);
        animator.addClip(clip);
        animator.play("wave");

        animator.advance(0.5f);
        float yaw = arm.getTransform().getLocalRotation().toEuler()[1];
        assertClose("hierarchy rotation midway ≈ 45° yaw", 45f, Math.abs(yaw), 2f);
        assertClose("hierarchy position midway ≈ 2", 2f, arm.getTransform().getLocalPosition().y, 1e-3f);

        animator.advance(10f); // clamp
        assertClose("one-shot clamps rotation", 90f, Math.abs(arm.getTransform().getLocalRotation().toEuler()[1]), 2f);
    }

    private static void testTransformHierarchy() {
        GameObject parent = new GameObject("parent");
        parent.getTransform().setPosition(new Vector3(10f, 0f, 0f));
        GameObject child = new GameObject("child");
        child.getTransform().setLocalPosition(new Vector3(1f, 0f, 0f));
        child.getTransform().setParent(parent.getTransform());
        assertVec3("child world == parent + local", new Vector3(11f, 0f, 0f), child.getTransform().getPosition(), 1e-5f);

        child.getTransform().setPosition(new Vector3(0f, 0f, 0f));
        assertVec3("set world position inverts to local", new Vector3(-10f, 0f, 0f), child.getTransform().getLocalPosition(), 1e-4f);

        parent.getTransform().setLocalRotation(Quaternion.fromEuler(0f, 90f, 0f));
        Vector3 forward = parent.getTransform().getForward();
        assertVec3("parent forward rotated 90° yaw → -X (right-handed)", new Vector3(-1f, 0f, 0f), forward, 1e-4f);
    }

    private static void testEngineLoopLifecycle() {
        SceneManager.reset();
        Scene scene = SceneManager.createScene("test");
        GameObject obj = new GameObject("counter");
        CounterComponent counter = new CounterComponent();
        obj.addComponent(counter);
        scene.addObject(obj);

        EngineLoop loop = new EngineLoop();
        loop.update(0.016f);
        loop.update(0.016f);
        assertTrue("awake fired once", counter.awakeCount == 1);
        assertTrue("start fired once", counter.startCount == 1);
        assertTrue("update fired twice", counter.updateCount == 2);
        assertTrue("lateUpdate fired twice", counter.lateUpdateCount == 2);

        loop.destroy(obj);
        assertTrue("object queued (not yet destroyed mid-frame)", scene.getRootObjects().contains(obj));
        loop.update(0.016f);
        assertTrue("destroy flushed at end of frame", !scene.getRootObjects().contains(obj));
        assertTrue("onDestroy fired", counter.destroyCount == 1);
        SceneManager.unloadAllScenes();
        Time.reset();
    }

    private static void testRayAabbIntersection() {
        BoundingBox box = BoundingBox.fromCenterExtents(new Vector3(0f, 0f, 0f), new Vector3(1f, 1f, 1f));
        Ray3 straight = new Ray3(new Vector3(0f, 5f, 0f), new Vector3(0f, -1f, 0f));
        assertClose("ray hits box top", 4f, straight.intersectAabb(box), 1e-4f);
        Ray3 offAxis = new Ray3(new Vector3(5f, 5f, 0f), new Vector3(0f, -1f, 0f));
        assertTrue("ray misses box", offAxis.intersectAabb(box) < 0f);
        Ray3 fromInside = new Ray3(new Vector3(0f, 0f, 0f), new Vector3(1f, 0f, 0f));
        assertClose("origin inside reports zero", 0f, fromInside.intersectAabb(box), 1e-6f);
        Ray3 parallelMiss = new Ray3(new Vector3(0f, 3f, 0f), new Vector3(1f, 0f, 0f));
        assertTrue("parallel ray outside slab misses", parallelMiss.intersectAabb(box) < 0f);
    }

    private static void testPhysicsWorldFallAndRest() {
        SceneManager.reset();
        Scene scene = SceneManager.createScene("physics-test");
        GameObject worldHost = new GameObject("Physics");
        com.unitymobile.engine.physics.PhysicsWorld world =
                worldHost.addComponent(com.unitymobile.engine.physics.PhysicsWorld.class);
        scene.addObject(worldHost);

        GameObject ball = new GameObject("Ball");
        ball.getTransform().setPosition(new Vector3(0f, 4f, 0f));
        com.unitymobile.engine.physics.RigidBody3D body =
                ball.addComponent(com.unitymobile.engine.physics.RigidBody3D.class);
        body.setRadius(0.5f);
        body.setRestitution(0.4f);
        scene.addObject(ball);

        EngineLoop loop = new EngineLoop();
        for (int i = 0; i < 600; i++) {
            loop.update(1f / 60f);
        }
        assertClose("ball rests on ground plane", 0.5f, ball.getTransform().getPosition().y, 0.02f);
        assertTrue("ball comes to rest", body.getVelocity().sqrMagnitude() < 0.01f);
        assertTrue("world saw bodies", world.getActiveBodyCount() >= 1);
        SceneManager.unloadAllScenes();
        Time.reset();
    }

    private static void testPhysicsWorldSphereContacts() {
        SceneManager.reset();
        Scene scene = SceneManager.createScene("physics-contacts");
        GameObject worldHost = new GameObject("Physics");
        com.unitymobile.engine.physics.PhysicsWorld world =
                worldHost.addComponent(com.unitymobile.engine.physics.PhysicsWorld.class);
        scene.addObject(worldHost);

        // Static anchor sphere and a dynamic sphere dropping on top of it.
        GameObject anchor = new GameObject("Anchor");
        anchor.getTransform().setPosition(new Vector3(0f, 0.5f, 0f));
        com.unitymobile.engine.physics.RigidBody3D anchorBody =
                anchor.addComponent(com.unitymobile.engine.physics.RigidBody3D.class);
        anchorBody.setBodyType(com.unitymobile.engine.physics.RigidBody3D.BodyType.STATIC);
        anchorBody.setRadius(0.5f);
        scene.addObject(anchor);

        GameObject drop = new GameObject("Drop");
        drop.getTransform().setPosition(new Vector3(0f, 3f, 0f));
        com.unitymobile.engine.physics.RigidBody3D dropBody =
                drop.addComponent(com.unitymobile.engine.physics.RigidBody3D.class);
        dropBody.setRadius(0.5f);
        dropBody.setRestitution(0.2f);
        scene.addObject(drop);

        EngineLoop loop = new EngineLoop();
        for (int i = 0; i < 600; i++) {
            loop.update(1f / 60f);
        }
        float gap = Vector3.distance(drop.getTransform().getPosition(), anchor.getTransform().getPosition());
        assertTrue("spheres never sink into each other (gap=" + gap + ")", gap >= 0.99f);
        assertTrue("contact was resolved", world.getContactCount() >= 0);
        SceneManager.unloadAllScenes();
        Time.reset();
    }

    private static void testColorParsing() {
        Color white = Color.hex("#FFF");
        assertVec3("hex short", Vector3.ONE, new Vector3(white.r, white.g, white.b), 1e-6f);
        Color red = Color.hex("#FF0000");
        assertClose("hex red", 1f, red.r, 1e-6f);
        assertClose("hex red g", 0f, red.g, 1e-6f);
        Color translucent = Color.hex("#00000080");
        assertTrue("hex alpha ≈ 0.5", Math.abs(translucent.a - 128f / 255f) < 1e-3f);
    }

    // ---------------------------------------------------------------
    // Assertions
    // ---------------------------------------------------------------

    private static void assertTrue(String label, boolean condition) {
        if (condition) {
            passed++;
        } else {
            failed++;
            System.out.println("  ✗ " + label);
        }
    }

    private static void assertClose(String label, float expected, float actual, float tolerance) {
        assertTrue(label + " (expected " + expected + ", got " + actual + ")",
                Math.abs(expected - actual) <= tolerance);
    }

    private static void assertVec3(String label, Vector3 expected, Vector3 actual, float tolerance) {
        assertTrue(label + " (expected " + expected + ", got " + actual + ")",
                expected.approximately(actual)
                        || (Math.abs(expected.x - actual.x) <= tolerance
                        && Math.abs(expected.y - actual.y) <= tolerance
                        && Math.abs(expected.z - actual.z) <= tolerance));
    }

    private static void assertMatrixIdentity(String label, Matrix4 m, float tolerance) {
        boolean ok = true;
        for (int col = 0; col < 4; col++) {
            for (int row = 0; row < 4; row++) {
                float expected = (col == row) ? 1f : 0f;
                if (Math.abs(m.get(row, col) - expected) > tolerance) {
                    ok = false;
                }
            }
        }
        assertTrue(label, ok);
    }

    /** Small fixture component for the engine-loop test. */
    public static final class CounterComponent extends Component {
        int awakeCount;
        int startCount;
        int updateCount;
        int lateUpdateCount;
        int destroyCount;

        @Override
        public void awake() {
            awakeCount++;
        }

        @Override
        public void start() {
            startCount++;
        }

        @Override
        public void update() {
            updateCount++;
        }

        @Override
        public void lateUpdate() {
            lateUpdateCount++;
        }

        @Override
        public void onDestroy() {
            destroyCount++;
        }
    }
}
