package com.unitymobile.app.demos;

import com.unitymobile.engine.animation.Animator;
import com.unitymobile.engine.animation.AnimationClip;
import com.unitymobile.engine.animation.AnimationCurve;
import com.unitymobile.engine.animation.QuaternionCurve;
import com.unitymobile.engine.animation.WrapMode;
import com.unitymobile.engine.graphics.Material;
import com.unitymobile.engine.graphics.Mesh;
import com.unitymobile.engine.graphics.PrimitiveFactory;
import com.unitymobile.engine.graphics.Shader;
import com.unitymobile.engine.graphics.Texture2D;
import com.unitymobile.engine.math.Color;
import com.unitymobile.engine.math.Quaternion;
import com.unitymobile.engine.math.Vector3;
import com.unitymobile.engine.render.Camera;
import com.unitymobile.engine.render.Light;
import com.unitymobile.engine.render.MeshRenderer;
import com.unitymobile.engine.scene.GameObject;
import com.unitymobile.engine.scene.Scene;
import com.unitymobile.engine.scene.SceneManager;

/**
 * Builds the three demo scenes shipped with the engine. Everything is procedural —
 * zero binary assets required; geometry from {@link PrimitiveFactory}, textures from
 * {@link Texture2D}'s procedural factories.
 *
 * <ul>
 *   <li>{@code showcase} — lit primitives on grass under a gradient sky, orbit camera</li>
 *   <li>{@code materials} — material/lighting comparison rig, tap to cycle presets</li>
 *   <li>{@code robot} — procedurally animated biped (clips + crossfade), tap to cycle modes</li>
 * </ul>
 */
public final class DemoSceneFactory {

    public static final String SHOWCASE = "showcase";
    public static final String MATERIALS = "materials";
    public static final String ROBOT = "robot";
    /** The interactive in-app engine editor sandbox (hierarchy · inspector · console). */
    public static final String EDITOR = "editor";

    private DemoSceneFactory() {
        // Static factory.
    }

    public static DemoScene create(String demoId) {
        SceneManager.unloadAllScenes();
        Scene scene = SceneManager.createScene(demoName(demoId));
        switch (demoId) {
            case MATERIALS:
                return buildMaterials(scene);
            case ROBOT:
                return buildRobot(scene);
            case EDITOR:
                return buildEditor(scene);
            case SHOWCASE:
            default:
                return buildShowcase(scene);
        }
    }

    private static String demoName(String demoId) {
        switch (demoId) {
            case MATERIALS:
                return "Material Lab";
            case ROBOT:
                return "Skeletal Animation";
            case EDITOR:
                return "Editor Sandbox";
            default:
                return "3D Showcase";
        }
    }

    // ==================================================================
    // Demo 1 — 3D Showcase
    // ==================================================================

    private static DemoScene buildShowcase(Scene scene) {
        scene.setSkyboxEnabled(true);
        scene.setSkyZenith(Color.hex("#2C5B8F"));
        scene.setSkyHorizon(Color.hex("#B8D4E8"));
        scene.setBackgroundColor(Color.hex("#1A2E44"));
        scene.setAmbientColor(Color.hex("#565D68"));

        // Sun (directional) — direction inferred from its position.
        GameObject sun = new GameObject("Sun");
        sun.getTransform().setPosition(new Vector3(10f, 14f, 6f));
        Light sunLight = sun.addComponent(Light.class);
        sunLight.setType(Light.LightType.DIRECTIONAL);
        sunLight.setColor(Color.hex("#FFF3E0"));
        sunLight.setIntensity(1.15f);
        scene.addObject(sun);

        // Grass field.
        Mesh grassPlane = PrimitiveFactory.createPlane(1);
        tileUvs(grassPlane, 12f);
        Texture2D grass = Texture2D.noise(256, 1234L, Color.hex("#16331D"), Color.hex("#4E8A3A"), 9);
        grass.setWrapMode(Texture2D.WrapMode.Repeat);
        grass.setAnisotropicLevel(8);
        grass.generateMipmaps();
        GameObject ground = addMeshObject(scene, "Ground", grassPlane,
                Material.createLitTextured(Color.WHITE, grass, 6f), new Vector3(0f, 0f, 0f));

        // Pedestal + spinning red cube.
        Texture2D stone = Texture2D.noise(256, 77L, Color.hex("#8F8B84"), Color.hex("#CBC7BE"), 14);
        stone.generateMipmaps();
        GameObject pedestal = addMeshObject(scene, "Pedestal",
                PrimitiveFactory.createCylinder(1.15f, 0.8f, 28),
                Material.createLitTextured(Color.WHITE, stone, 14f),
                new Vector3(0f, 0.4f, 0f));
        pedestal.getTransform().setLocalScale(new Vector3(1f, 1f, 1f));

        Material redLit = Material.createLit(Color.hex("#E5484D"));
        redLit.setFloat("uShininess", 36f);
        GameObject cube = addMeshObject(scene, "HeroCube",
                PrimitiveFactory.createCube(), redLit, new Vector3(0f, 1.45f, 0f));
        cube.getTransform().setLocalScale(new Vector3(1.3f, 1.3f, 1.3f));
        cube.addComponent(Spin.class).degreesPerSecond = 28f;

        // Accent spheres.
        Material blue = Material.createLit(Color.hex("#2F6FED"));
        blue.setFloat("uShininess", 96f).setFloat("uSpecularStrength", 0.85f);
        addMeshObject(scene, "AccentSphere", PrimitiveFactory.createSphere(0.75f),
                blue, new Vector3(-2.7f, 0.75f, 0.7f));

        Material green = Material.createLit(Color.hex("#30A46C"));
        green.setFloat("uShininess", 52f);
        GameObject capsule = addMeshObject(scene, "AccentCapsule",
                PrimitiveFactory.createCapsule(0.52f, 0.85f, 6, 18), green, new Vector3(2.6f, 0.95f, -0.4f));

        // Rugged rock.
        Material rockMat = Material.createLit(Color.hex("#6E6A63"));
        rockMat.setFloat("uShininess", 8f).setFloat("uSpecularStrength", 0.15f);
        addMeshObject(scene, "Rock", PrimitiveFactory.createRock(0.95f, 42), rockMat,
                new Vector3(-4.3f, 0.42f, -2.6f));

        // Contact shadows.
        addBlobShadow(scene, new Vector3(0f, 0.015f, 0f), 4.4f);
        addBlobShadow(scene, new Vector3(-2.7f, 0.015f, 0.7f), 2.4f);
        addBlobShadow(scene, new Vector3(2.6f, 0.015f, -0.4f), 2.4f);
        addBlobShadow(scene, new Vector3(-4.3f, 0.015f, -2.6f), 2.8f);

        GameObject cameraObject = createCamera(scene, "Main Camera");
        OrbitCamera orbit = new OrbitCamera(cameraObject, new Vector3(0f, 1.0f, 0f), 32f, 21f, 9.5f);

        DemoScene demo = new DemoScene(SHOWCASE, "3D Showcase",
                "Drag to orbit • Pinch to zoom", scene, orbit);
        return demo;
    }

    // ==================================================================
    // Demo 2 — Material Lab
    // ==================================================================

    private static final class Preset {
        final String name;
        final Material material;

        Preset(String name, Material material) {
            this.name = name;
            this.material = material;
        }
    }

    private static DemoScene buildMaterials(Scene scene) {
        scene.setSkyboxEnabled(false);
        scene.setBackgroundColor(Color.hex("#08090D"));
        scene.setAmbientColor(Color.hex("#3B3B44"));

        GameObject key = new GameObject("KeyLight");
        key.getTransform().setPosition(new Vector3(6f, 10f, 4f));
        Light keyLight = key.addComponent(Light.class);
        keyLight.setType(Light.LightType.DIRECTIONAL);
        keyLight.setColor(Color.hex("#FFE9C4"));
        keyLight.setIntensity(1.2f);
        scene.addObject(key);

        GameObject accent = new GameObject("AccentLight");
        accent.getTransform().setPosition(new Vector3(-4f, 3.2f, 2.4f));
        Light accentLight = accent.addComponent(Light.class);
        accentLight.setType(Light.LightType.POINT);
        accentLight.setColor(Color.hex("#8A5CF6"));
        accentLight.setIntensity(1.6f);
        accentLight.setRange(9f);
        scene.addObject(accent);

        // Dark showroom floor.
        Mesh floorMesh = PrimitiveFactory.createPlane(1);
        tileUvs(floorMesh, 7f);
        Texture2D panelGrid = Texture2D.grid(256, 6, Color.hex("#0E0F13"), Color.hex("#262B36"), 2);
        panelGrid.setWrapMode(Texture2D.WrapMode.Repeat);
        panelGrid.generateMipmaps();
        addMeshObject(scene, "Floor", floorMesh,
                Material.createLitTextured(Color.WHITE, panelGrid, 22f), Vector3.ZERO);

        Texture2D stone = Texture2D.noise(256, 77L, Color.hex("#66635E"), Color.hex("#B7B3AA"), 16);
        stone.generateMipmaps();
        Texture2D circuit = Texture2D.grid(256, 14, Color.hex("#051418"), Color.hex("#18E0FF"), 3);
        circuit.generateMipmaps();
        Texture2D checker = Texture2D.checkerboard(256, 8, Color.hex("#F5C542"), Color.hex("#1B1B1F"));
        checker.generateMipmaps();

        // Pedestals + spheres.
        Material pedestalMat = Material.createLit(Color.hex("#2A2D34"));
        pedestalMat.setFloat("uShininess", 40f).setFloat("uSpecularStrength", 0.5f);

        addMeshObject(scene, "PedestalL", PrimitiveFactory.createCylinder(0.7f, 1.5f, 24),
                pedestalMat, new Vector3(-2.6f, 0.75f, 0f));
        addMeshObject(scene, "PedestalC", PrimitiveFactory.createCylinder(0.7f, 1.5f, 24),
                pedestalMat, new Vector3(0f, 0.75f, 0f));
        addMeshObject(scene, "PedestalR", PrimitiveFactory.createCylinder(0.7f, 1.5f, 24),
                pedestalMat, new Vector3(2.6f, 0.75f, 0f));

        Material chrome = Material.createLit(Color.hex("#DDE3EE"));
        chrome.setFloat("uShininess", 128f).setFloat("uSpecularStrength", 1.0f);
        addMeshObject(scene, "SphereChrome", PrimitiveFactory.createSphere(0.88f), chrome,
                new Vector3(-2.6f, 2.4f, 0f));

        Material stoneMat = Material.createLitTextured(Color.hex("#B9B4A9"), stone, 7f);
        stoneMat.setFloat("uSpecularStrength", 0.12f);
        addMeshObject(scene, "SphereStone", PrimitiveFactory.createSphere(0.88f), stoneMat,
                new Vector3(2.6f, 2.4f, 0f));

        // Center sphere — preset-cycled by tap.
        Material presetMetal = Material.createLit(Color.hex("#E8ECF5"));
        presetMetal.setFloat("uShininess", 128f).setFloat("uSpecularStrength", 1.0f);
        Material presetStone = Material.createLitTextured(Color.hex("#B9B4A9"), stone, 7f);
        presetStone.setFloat("uSpecularStrength", 0.12f);
        Material presetCircuit = Material.createLitTextured(Color.WHITE, circuit, 64f);
        presetCircuit.setFloat("uSpecularStrength", 0.55f);
        Material presetHazard = Material.createLitTextured(Color.WHITE, checker, 18f);
        presetHazard.setFloat("uSpecularStrength", 0.35f);

        final Preset[] presets = {
                new Preset("Polished Chrome", presetMetal),
                new Preset("Weathered Stone", presetStone),
                new Preset("Neon Circuit", presetCircuit),
                new Preset("Hazard Check", presetHazard)};
        final int[] presetIndex = {0};

        GameObject center = addMeshObject(scene, "SphereCenter", PrimitiveFactory.createSphere(0.88f),
                presets[0].material, new Vector3(0f, 2.4f, 0f));
        MeshRenderer centerRenderer = center.getComponent(MeshRenderer.class);

        addBlobShadow(scene, new Vector3(-2.6f, 0.015f, 0f), 2.1f);
        addBlobShadow(scene, new Vector3(0f, 0.015f, 0f), 2.1f);
        addBlobShadow(scene, new Vector3(2.6f, 0.015f, 0f), 2.1f);

        GameObject cameraObject = createCamera(scene, "Main Camera");
        OrbitCamera orbit = new OrbitCamera(cameraObject, new Vector3(0f, 1.7f, 0f), 0f, 14f, 8.6f);

        DemoScene demo = new DemoScene(MATERIALS, "Material Lab",
                "Tap the center sphere to cycle presets", scene, orbit);
        demo.onTap = () -> {
            presetIndex[0] = (presetIndex[0] + 1) % presets.length;
            centerRenderer.setMaterial(presets[presetIndex[0]].material);
        };
        demo.hudLabel = () -> "Center preset: " + presets[presetIndex[0]].name;
        return demo;
    }

    // ==================================================================
    // Demo 3 — Skeletal Animation (robot)
    // ==================================================================

    private static DemoScene buildRobot(Scene scene) {
        scene.setSkyboxEnabled(true);
        scene.setSkyZenith(Color.hex("#3A2C52"));
        scene.setSkyHorizon(Color.hex("#E8895A"));
        scene.setBackgroundColor(Color.hex("#241A2E"));
        scene.setAmbientColor(Color.hex("#585064"));

        GameObject sun = new GameObject("Sun");
        sun.getTransform().setPosition(new Vector3(-8f, 11f, 7f));
        Light sunLight = sun.addComponent(Light.class);
        sunLight.setType(Light.LightType.DIRECTIONAL);
        sunLight.setColor(Color.hex("#FFD9B0"));
        sunLight.setIntensity(1.15f);
        scene.addObject(sun);

        // Stage disc.
        Mesh disc = PrimitiveFactory.createCylinder(1.9f, 0.26f, 40);
        Material discMat = Material.createLit(Color.hex("#23252D"));
        discMat.setFloat("uShininess", 60f).setFloat("uSpecularStrength", 0.6f);
        addMeshObject(scene, "Stage", disc, discMat, new Vector3(0f, 0.13f, 0f));

        Mesh groundMesh = PrimitiveFactory.createPlane(1);
        tileUvs(groundMesh, 9f);
        Texture2D grid = Texture2D.grid(256, 10, Color.hex("#101217"), Color.hex("#252A34"), 2);
        grid.setWrapMode(Texture2D.WrapMode.Repeat);
        grid.generateMipmaps();
        addMeshObject(scene, "Ground", groundMesh,
                Material.createLitTextured(Color.WHITE, grid, 18f), Vector3.ZERO);

        // ---- Robot rig (paths match the clips below) ----
        Material orange = Material.createLit(Color.hex("#F2762E"));
        orange.setFloat("uShininess", 42f).setFloat("uSpecularStrength", 0.55f);
        Material limb = Material.createLit(Color.hex("#D8D3C8"));
        limb.setFloat("uShininess", 58f).setFloat("uSpecularStrength", 0.5f);
        Material darkJoint = Material.createLit(Color.hex("#3B3E45"));
        darkJoint.setFloat("uShininess", 24f).setFloat("uSpecularStrength", 0.3f);
        Material visor = Material.createUnlit(Color.hex("#22D3EE"));

        float stage = 0.26f; // stage top height
        GameObject robot = new GameObject("Robot");
        robot.getTransform().setPosition(new Vector3(0f, stage, 0f));
        scene.addObject(robot);

        GameObject pelvis = bone(robot, "Pelvis", new Vector3(0f, 1.16f, 0f));
        addMesh(pelvis, "PelvisMesh", PrimitiveFactory.createCube(), darkJoint,
                new Vector3(0.30f, 0.24f, 0.20f));

        GameObject spine = bone(pelvis, "Spine", new Vector3(0f, 0.34f, 0f));
        addMesh(spine, "SpineMesh", PrimitiveFactory.createCylinder(0.14f, 0.26f, 12), limb,
                new Vector3(1f, 1f, 1f));

        GameObject chest = bone(spine, "Chest", new Vector3(0f, 0.32f, 0f));
        addMesh(chest, "ChestMesh", PrimitiveFactory.createCube(), orange,
                new Vector3(0.52f, 0.40f, 0.30f));
        addMesh(chest, "ChestCore", PrimitiveFactory.createSphere(0.09f), visor,
                new Vector3(1f, 1f, 1f), new Vector3(0f, 0.02f, -0.175f));

        GameObject head = bone(chest, "Head", new Vector3(0f, 0.40f, 0f));
        addMesh(head, "HeadMesh", PrimitiveFactory.createCube(), limb,
                new Vector3(0.28f, 0.26f, 0.26f));
        addMesh(head, "Visor", PrimitiveFactory.createCube(), visor,
                new Vector3(0.20f, 0.07f, 0.02f), new Vector3(0f, 0.03f, -0.14f));

        GameObject upperArmR = bone(chest, "UpperArmR", new Vector3(0.37f, 0.16f, 0f));
        addMesh(upperArmR, "UpperArmRMesh", PrimitiveFactory.createCapsule(0.085f, 0.24f, 4, 12), limb,
                new Vector3(1f, 1f, 1f), new Vector3(0f, -0.17f, 0f));
        GameObject lowerArmR = bone(upperArmR, "LowerArmR", new Vector3(0f, -0.34f, 0f));
        addMesh(lowerArmR, "LowerArmRMesh", PrimitiveFactory.createCapsule(0.075f, 0.24f, 4, 12), darkJoint,
                new Vector3(1f, 1f, 1f), new Vector3(0f, -0.17f, 0f));
        addMesh(lowerArmR, "HandR", PrimitiveFactory.createCube(), orange,
                new Vector3(0.12f, 0.14f, 0.10f), new Vector3(0f, -0.36f, 0f));

        GameObject upperArmL = bone(chest, "UpperArmL", new Vector3(-0.37f, 0.16f, 0f));
        addMesh(upperArmL, "UpperArmLMesh", PrimitiveFactory.createCapsule(0.085f, 0.24f, 4, 12), limb,
                new Vector3(1f, 1f, 1f), new Vector3(0f, -0.17f, 0f));
        GameObject lowerArmL = bone(upperArmL, "LowerArmL", new Vector3(0f, -0.34f, 0f));
        addMesh(lowerArmL, "LowerArmLMesh", PrimitiveFactory.createCapsule(0.075f, 0.24f, 4, 12), darkJoint,
                new Vector3(1f, 1f, 1f), new Vector3(0f, -0.17f, 0f));
        addMesh(lowerArmL, "HandL", PrimitiveFactory.createCube(), orange,
                new Vector3(0.12f, 0.14f, 0.10f), new Vector3(0f, -0.36f, 0f));

        GameObject hipR = bone(pelvis, "HipR", new Vector3(0.17f, -0.20f, 0f));
        addMesh(hipR, "ThighRMesh", PrimitiveFactory.createCapsule(0.10f, 0.28f, 4, 12), limb,
                new Vector3(1f, 1f, 1f), new Vector3(0f, -0.22f, 0f));
        GameObject shinR = bone(hipR, "ShinR", new Vector3(0f, -0.46f, 0f));
        addMesh(shinR, "ShinRMesh", PrimitiveFactory.createCapsule(0.085f, 0.28f, 4, 12), darkJoint,
                new Vector3(1f, 1f, 1f), new Vector3(0f, -0.21f, 0f));
        addMesh(shinR, "FootR", PrimitiveFactory.createCube(), orange,
                new Vector3(0.16f, 0.10f, 0.30f), new Vector3(0f, -0.45f, -0.06f));

        GameObject hipL = bone(pelvis, "HipL", new Vector3(-0.17f, -0.20f, 0f));
        addMesh(hipL, "ThighLMesh", PrimitiveFactory.createCapsule(0.10f, 0.28f, 4, 12), limb,
                new Vector3(1f, 1f, 1f), new Vector3(0f, -0.22f, 0f));
        GameObject shinL = bone(hipL, "ShinL", new Vector3(0f, -0.46f, 0f));
        addMesh(shinL, "ShinLMesh", PrimitiveFactory.createCapsule(0.085f, 0.28f, 4, 12), darkJoint,
                new Vector3(1f, 1f, 1f), new Vector3(0f, -0.21f, 0f));
        addMesh(shinL, "FootL", PrimitiveFactory.createCube(), orange,
                new Vector3(0.16f, 0.10f, 0.30f), new Vector3(0f, -0.45f, -0.06f));

        // ---- Clips ----
        AnimationClip idle = buildIdleClip();
        AnimationClip march = buildMarchClip();
        AnimationClip wave = buildWaveClip();

        Animator animator = robot.addComponent(Animator.class);
        animator.addClip(idle);
        animator.addClip(march);
        animator.addClip(wave);
        animator.play("Idle");

        RobotController controller = robot.addComponent(RobotController.class);

        addBlobShadow(scene, new Vector3(0f, stage + 0.005f, 0f), 3.1f);

        GameObject cameraObject = createCamera(scene, "Main Camera");
        OrbitCamera orbit = new OrbitCamera(cameraObject, new Vector3(0f, 1.15f + stage, 0f), 180f, 16f, 6.4f);

        DemoScene demo = new DemoScene(ROBOT, "Skeletal Animation",
                "Tap: idle → march → wave", scene, orbit);
        demo.onTap = controller::nextMode;
        demo.hudLabel = controller::modeLabel;
        return demo;
    }

    // ------------------------------------------------------------------
    // Robot clips
    // ------------------------------------------------------------------

    private static AnimationClip buildIdleClip() {
        float duration = 2.2f;

        AnimationClip.Vector3Channel chestPos = new AnimationClip.Vector3Channel();
        chestPos.y.addKey(0f, 0.32f).addKey(duration * 0.5f, 0.348f).addKey(duration, 0.32f);
        chestPos.x.addKey(0f, 0f).addKey(duration, 0f);
        chestPos.z.addKey(0f, 0f).addKey(duration, 0f);

        QuaternionCurve chestRot = new QuaternionCurve()
                .key(0f, Quaternion.IDENTITY)
                .key(duration * 0.5f, Quaternion.fromEuler(4f, 0f, 0f))
                .key(duration, Quaternion.IDENTITY);

        QuaternionCurve headRot = new QuaternionCurve()
                .key(0f, Quaternion.fromEuler(0f, -6f, 0f))
                .key(duration * 0.5f, Quaternion.fromEuler(2f, 6f, 0f))
                .key(duration, Quaternion.fromEuler(0f, -6f, 0f));

        return AnimationClip.newBuilder("Idle")
                .length(duration)
                .wrapMode(WrapMode.LOOP)
                .position("Pelvis/Spine/Chest", chestPos)
                .rotation("Pelvis/Spine/Chest", chestRot)
                .rotation("Pelvis/Spine/Chest/Head", headRot)
                .build();
    }

    private static AnimationClip buildMarchClip() {
        float duration = 0.8f; // one full left+right cycle

        AnimationClip.Vector3Channel pelvisPos = new AnimationClip.Vector3Channel();
        pelvisPos.y.addKey(0f, 1.16f).addKey(duration * 0.25f, 1.21f).addKey(duration * 0.5f, 1.16f)
                .addKey(duration * 0.75f, 1.21f).addKey(duration, 1.16f);
        pelvisPos.x.addKey(0f, 0f).addKey(duration * 0.5f, 0.035f).addKey(duration, 0f);
        pelvisPos.z.addKey(0f, 0f).addKey(duration, 0f);

        QuaternionCurve hipR = swingX(0f, duration, 38f, 0f);
        QuaternionCurve hipL = swingX(0f, duration, 38f, (float) Math.PI);
        QuaternionCurve shinR = swingX(0f, duration, -52f, (float) Math.PI * 0.5f);
        QuaternionCurve shinL = swingX(0f, duration, -52f, (float) Math.PI * 1.5f);
        QuaternionCurve armR = swingX(0f, duration, 26f, (float) Math.PI);
        QuaternionCurve armL = swingX(0f, duration, 26f, 0f);
        QuaternionCurve lowerArmR = new QuaternionCurve()
                .key(0f, Quaternion.fromEuler(0f, 0f, -14f)).key(duration, Quaternion.fromEuler(0f, 0f, -14f));
        QuaternionCurve lowerArmL = new QuaternionCurve()
                .key(0f, Quaternion.fromEuler(0f, 0f, 14f)).key(duration, Quaternion.fromEuler(0f, 0f, 14f));

        return AnimationClip.newBuilder("March")
                .length(duration)
                .wrapMode(WrapMode.LOOP)
                .position("Pelvis", pelvisPos)
                .rotation("Pelvis/HipR", hipR)
                .rotation("Pelvis/HipL", hipL)
                .rotation("Pelvis/HipR/ShinR", shinR)
                .rotation("Pelvis/HipL/ShinL", shinL)
                .rotation("Pelvis/Spine/Chest/UpperArmR", armR)
                .rotation("Pelvis/Spine/Chest/UpperArmL", armL)
                .rotation("Pelvis/Spine/Chest/UpperArmR/LowerArmR", lowerArmR)
                .rotation("Pelvis/Spine/Chest/UpperArmL/LowerArmL", lowerArmL)
                .build();
    }

    private static AnimationClip buildWaveClip() {
        float duration = 2.4f;
        float raise = 0.45f;
        float lower = duration - 0.45f;

        // Right arm sweeps up (z from hanging to raised), forearm oscillates.
        Quaternion hang = Quaternion.fromEuler(0f, 0f, 10f);
        Quaternion raised = Quaternion.fromEuler(0f, 0f, 138f);
        QuaternionCurve upperArmR = new QuaternionCurve()
                .key(0f, hang)
                .key(raise, raised)
                .key(lower, raised)
                .key(duration, hang);

        QuaternionCurve lowerArmR = new QuaternionCurve()
                .key(0f, Quaternion.fromEuler(0f, 0f, -12f))
                .key(raise, Quaternion.fromEuler(0f, 0f, -95f))
                .key(raise + 0.25f, Quaternion.fromEuler(0f, 0f, -45f))
                .key(raise + 0.5f, Quaternion.fromEuler(0f, 0f, -95f))
                .key(raise + 0.75f, Quaternion.fromEuler(0f, 0f, -45f))
                .key(raise + 1.0f, Quaternion.fromEuler(0f, 0f, -95f))
                .key(lower, Quaternion.fromEuler(0f, 0f, -60f))
                .key(duration, Quaternion.fromEuler(0f, 0f, -12f));

        QuaternionCurve head = new QuaternionCurve()
                .key(0f, Quaternion.IDENTITY)
                .key(duration * 0.5f, Quaternion.fromEuler(0f, 14f, 4f))
                .key(duration, Quaternion.IDENTITY);

        return AnimationClip.newBuilder("Wave")
                .length(duration)
                .wrapMode(WrapMode.CLAMP_FOREVER)
                .rotation("Pelvis/Spine/Chest/UpperArmR", upperArmR)
                .rotation("Pelvis/Spine/Chest/UpperArmR/LowerArmR", lowerArmR)
                .rotation("Pelvis/Spine/Chest/Head", head)
                .build();
    }

    /** Rotation channel swinging ±amplitude on X with a phase offset (radians). */
    private static QuaternionCurve swingX(float start, float duration, float amplitudeDeg, double phase) {
        QuaternionCurve curve = new QuaternionCurve();
        int steps = 8;
        for (int i = 0; i <= steps; i++) {
            float t = start + duration * (i / (float) steps);
            float angle = amplitudeDeg * (float) Math.sin(phase + 2.0 * Math.PI * (i / (float) steps));
            curve.key(t, Quaternion.fromEuler(angle, 0f, 0f));
        }
        return curve;
    }

    // ==================================================================
    // Demo 4 — Editor Sandbox
    // ==================================================================

    private static DemoScene buildEditor(Scene scene) {
        scene.setSkyboxEnabled(true);
        scene.setSkyZenith(Color.hex("#1B2A3F"));
        scene.setSkyHorizon(Color.hex("#7A8B9E"));
        scene.setBackgroundColor(Color.hex("#0F141B"));
        scene.setAmbientColor(Color.hex("#4A5058"));

        // Physics host — one per scene; auto-discovers RigidBody3D components.
        GameObject physics = new GameObject("Physics");
        physics.addComponent(com.unitymobile.engine.physics.PhysicsWorld.class);
        scene.addObject(physics);

        GameObject sun = new GameObject("Sun");
        sun.getTransform().setPosition(new Vector3(8f, 13f, 7f));
        Light sunLight = sun.addComponent(Light.class);
        sunLight.setType(Light.LightType.DIRECTIONAL);
        sunLight.setColor(Color.hex("#FFF1DB"));
        sunLight.setIntensity(1.1f);
        scene.addObject(sun);

        // Dark editor grid floor.
        Mesh floorMesh = PrimitiveFactory.createPlane(1);
        tileUvs(floorMesh, 9f);
        Texture2D grid = Texture2D.grid(256, 8, Color.hex("#171A20"), Color.hex("#2E3440"), 2);
        grid.setWrapMode(Texture2D.WrapMode.Repeat);
        grid.generateMipmaps();
        addMeshObject(scene, "Grid Floor", floorMesh,
                Material.createLitTextured(Color.WHITE, grid, 10f), Vector3.ZERO);

        // Starter props — the editor's own scene is fully editable live.
        Material pedestal = Material.createLit(Color.hex("#2E3138"));
        pedestal.setFloat("uShininess", 42f).setFloat("uSpecularStrength", 0.5f);
        addMeshObject(scene, "Pedestal", PrimitiveFactory.createCylinder(1.05f, 0.7f, 24),
                pedestal, new Vector3(0f, 0.35f, 0f));

        Material redLit = Material.createLit(Color.hex("#E5484D"));
        redLit.setFloat("uShininess", 36f);
        GameObject cube = addMeshObject(scene, "HeroCube",
                PrimitiveFactory.createCube(), redLit, new Vector3(0f, 1.35f, 0f));
        cube.getTransform().setLocalScale(new Vector3(1.1f, 1.1f, 1.1f));
        cube.addComponent(Spin.class).degreesPerSecond = 24f;

        addMeshObject(scene, "ChromeSphere", PrimitiveFactory.createSphere(0.62f),
                chromeMaterial(Color.hex("#DDE3EE")), new Vector3(-2.6f, 1.42f, 0.6f));

        Material green = Material.createLit(Color.hex("#30A46C"));
        green.setFloat("uShininess", 52f);
        addMeshObject(scene, "AccentCapsule", PrimitiveFactory.createCapsule(0.46f, 0.75f, 6, 18),
                green, new Vector3(2.5f, 0.92f, -0.5f));

        // One live rigid body — drops, bounces, and settles in front of the user.
        Material amber = Material.createLit(Color.hex("#F5C542"));
        amber.setFloat("uShininess", 64f);
        GameObject ball = addMeshObject(scene, "BouncyBall",
                PrimitiveFactory.createSphere(0.5f), amber, new Vector3(1.6f, 4.2f, 1.2f));
        com.unitymobile.engine.physics.RigidBody3D ballBody =
                ball.addComponent(com.unitymobile.engine.physics.RigidBody3D.class);
        ballBody.setRadius(0.5f);
        ballBody.setRestitution(0.62f);
        ballBody.setLinearDamping(0.05f);

        GameObject cameraObject = createCamera(scene, "Main Camera");
        OrbitCamera orbit = new OrbitCamera(cameraObject, new Vector3(0f, 1.1f, 0f), 28f, 20f, 9.0f);

        DemoScene demo = new DemoScene(EDITOR, "Editor Sandbox",
                "Tap an object to select · drag to orbit", scene, orbit);
        demo.hudLabel = () -> "Sandbox · " + scene.getObjectCount() + " objects";
        return demo;
    }

    private static Material chromeMaterial(Color base) {
        Material chrome = Material.createLit(base);
        chrome.setFloat("uShininess", 128f).setFloat("uSpecularStrength", 1.0f);
        return chrome;
    }

    /**
     * Spawn a primitive into the editor sandbox. Returns the new GameObject (already
     * added to the scene) or null for an unknown kind. Objects get a fresh material
     * (never shared) so per-object tint edits in the inspector stay isolated.
     */
    public static GameObject spawnPrimitive(Scene scene, String kind) {
        if (scene == null || kind == null) {
            return null;
        }
        String[] palette = {"#E5484D", "#2F6FED", "#30A46C", "#F5C542", "#8A5CF6", "#22D3EE"};
        int index = countNamed(scene, prefixFor(kind));
        Color tint = Color.hex(palette[index % palette.length]);
        float angle = (index * 137f) % 360f;
        float radius = 1.6f + (index % 4) * 0.9f;
        float radians = (float) Math.toRadians(angle);
        Vector3 position = new Vector3(
                (float) Math.cos(radians) * radius, 3.2f + (index % 3) * 0.8f,
                (float) Math.sin(radians) * radius);

        switch (kind) {
            case "cube": {
                Material material = Material.createLit(tint);
                material.setFloat("uShininess", 36f);
                GameObject obj = addMeshObject(scene, "Cube " + (index + 1),
                        PrimitiveFactory.createCube(), material, position);
                obj.getTransform().setLocalScale(new Vector3(0.9f, 0.9f, 0.9f));
                return obj;
            }
            case "sphere": {
                Material material = Material.createLit(tint);
                material.setFloat("uShininess", 64f);
                GameObject obj = addMeshObject(scene, "Sphere " + (index + 1),
                        PrimitiveFactory.createSphere(0.5f), material, position);
                com.unitymobile.engine.physics.RigidBody3D body =
                        obj.addComponent(com.unitymobile.engine.physics.RigidBody3D.class);
                body.setRadius(0.5f);
                body.setRestitution(0.6f);
                return obj;
            }
            case "capsule": {
                Material material = Material.createLit(tint);
                material.setFloat("uShininess", 48f);
                return addMeshObject(scene, "Capsule " + (index + 1),
                        PrimitiveFactory.createCapsule(0.45f, 0.7f, 6, 16), material, position);
            }
            case "rock": {
                Material material = Material.createLit(Color.hex("#6E6A63"));
                material.setFloat("uShininess", 8f).setFloat("uSpecularStrength", 0.15f);
                return addMeshObject(scene, "Rock " + (index + 1),
                        PrimitiveFactory.createRock(0.6f, 1000 + index * 17), material, position);
            }
            case "pointlight": {
                GameObject lightObject = new GameObject("Point Light " + (index + 1));
                lightObject.getTransform().setPosition(
                        new Vector3(position.x * 0.5f, 2.6f, position.z * 0.5f));
                Light light = lightObject.addComponent(Light.class);
                light.setType(Light.LightType.POINT);
                light.setColor(tint);
                light.setIntensity(1.5f);
                light.setRange(9f);
                scene.addObject(lightObject);
                return lightObject;
            }
            default:
                return null;
        }
    }

    private static String prefixFor(String kind) {
        switch (kind) {
            case "cube":
                return "Cube";
            case "sphere":
                return "Sphere";
            case "capsule":
                return "Capsule";
            case "rock":
                return "Rock";
            case "pointlight":
                return "Point Light";
            default:
                return kind;
        }
    }

    private static int countNamed(Scene scene, String prefix) {
        int[] count = {0};
        scene.walk(obj -> {
            if (obj.getName().startsWith(prefix)) {
                count[0]++;
            }
        });
        return count[0];
    }

    /** Replace the material of a spawned/selected object with a clone of the given tint. */
    public static void tintObject(GameObject obj, Color color) {
        if (obj == null) {
            return;
        }
        com.unitymobile.engine.render.MeshRenderer renderer =
                obj.getComponent(com.unitymobile.engine.render.MeshRenderer.class);
        if (renderer == null) {
            return;
        }
        Material source = renderer.getMaterial();
        Material tintCopy = source != null ? source.copy() : Material.createLit(color);
        tintCopy.setColor("uAlbedoColor", color);
        renderer.setMaterial(tintCopy);
    }

    // ==================================================================
    // Shared helpers
    // ==================================================================

    private static GameObject createCamera(Scene scene, String name) {
        GameObject cameraObject = new GameObject(name);
        cameraObject.getTransform().setPosition(new Vector3(0f, 2f, 6f));
        cameraObject.getTransform().lookAt(new Vector3(0f, 1f, 0f));
        Camera camera = cameraObject.addComponent(Camera.class);
        camera.setFieldOfView(55f);
        camera.setNearClipPlane(0.1f);
        camera.setFarClipPlane(220f);
        camera.setBackgroundColor(scene.getBackgroundColor());
        scene.addObject(cameraObject);
        return cameraObject;
    }

    private static GameObject addMeshObject(Scene scene, String name, Mesh mesh, Material material, Vector3 position) {
        GameObject obj = new GameObject(name);
        obj.getTransform().setPosition(position);
        MeshRenderer renderer = obj.addComponent(MeshRenderer.class);
        renderer.setMesh(mesh);
        renderer.setMaterial(material);
        scene.addObject(obj);
        return obj;
    }

    /** Create a named node in the rig hierarchy (used for bones). */
    private static GameObject bone(GameObject parent, String name, Vector3 localPosition) {
        GameObject node = new GameObject(name);
        node.getTransform().setLocalPosition(localPosition);
        node.getTransform().setParent(parent.getTransform());
        return node;
    }

    /** Attach a mesh child (with local offset) under a rig node. */
    private static GameObject addMesh(GameObject parent, String name, Mesh mesh, Material material, Vector3 scale) {
        return addMesh(parent, name, mesh, material, scale, Vector3.ZERO);
    }

    private static GameObject addMesh(GameObject parent, String name, Mesh mesh, Material material,
                                      Vector3 scale, Vector3 localOffset) {
        GameObject meshObject = new GameObject(name);
        meshObject.getTransform().setLocalPosition(localOffset);
        meshObject.getTransform().setLocalScale(scale);
        MeshRenderer renderer = meshObject.addComponent(MeshRenderer.class);
        renderer.setMesh(mesh);
        renderer.setMaterial(material);
        meshObject.getTransform().setParent(parent.getTransform());
        return meshObject;
    }

    /** Multiply a mesh's UVs so textures tile (requires Repeat wrap). */
    private static void tileUvs(Mesh mesh, float repeat) {
        float[] uvs = mesh.getUvs();
        for (int i = 0; i < uvs.length; i++) {
            uvs[i] *= repeat;
        }
        mesh.setUvs(uvs);
    }

    /** Cheap fake contact shadow (transparent radial decal). */
    private static void addBlobShadow(Scene scene, Vector3 position, float size) {
        Texture2D radial = Texture2D.radialGradient(128, new Color(0f, 0f, 0f, 0.62f), new Color(0f, 0f, 0f, 0f));
        GameObject shadow = new GameObject("ContactShadow");
        shadow.getTransform().setPosition(position);
        shadow.getTransform().setLocalScale(new Vector3(size, size, size));
        shadow.getTransform().setLocalEulerAngles(-90f, 0f, 0f);
        MeshRenderer renderer = shadow.addComponent(MeshRenderer.class);
        renderer.setMesh(PrimitiveFactory.createQuad());
        renderer.setMaterial(Material.createUnlitTransparent(radial));
        renderer.setSortingOrder(-10);
        scene.addObject(shadow);
    }
}
