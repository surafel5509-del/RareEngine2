package com.unitymobile.app.gl;

import android.content.Context;
import android.opengl.GLES30;
import android.opengl.GLSurfaceView;
import android.util.Log;

import com.unitymobile.app.demos.DemoScene;
import com.unitymobile.app.demos.DemoSceneFactory;
import com.unitymobile.engine.graphics.Material;
import com.unitymobile.engine.graphics.Mesh;
import com.unitymobile.engine.graphics.PrimitiveFactory;
import com.unitymobile.engine.graphics.Shader;
import com.unitymobile.engine.graphics.Texture2D;
import com.unitymobile.engine.math.Color;
import com.unitymobile.engine.math.Matrix4;
import com.unitymobile.engine.math.Vector3;
import com.unitymobile.engine.render.Camera;
import com.unitymobile.engine.render.Light;
import com.unitymobile.engine.render.MeshRenderer;
import com.unitymobile.engine.scene.GameObject;
import com.unitymobile.engine.scene.Scene;
import com.unitymobile.engine.scene.EngineLoop;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * GLES 3.0 renderer for engine scenes.
 *
 * <p>Pipeline per frame: advance the engine loop → draw gradient sky (optional) → draw
 * opaque items (front-to-back by sortingOrder) → draw transparent items with depth writes
 * off → report FPS/draw-call/triangle stats to the host activity.</p>
 *
 * <p>GPU resources (programs, meshes, textures) are rebuilt automatically when the EGL
 * context is recreated.</p>
 */
public class EngineGlRenderer implements GLSurfaceView.Renderer {

    private static final String TAG = "EngineGlRenderer";

    public interface StatsListener {
        void onStats(float fps, int drawCalls, int triangles);
    }

    private final Context context;
    private final String demoId;

    private DemoScene demo;
    private Scene scene;
    private EngineLoop loop;

    private GlProgram litProgram;
    private GlProgram litSkinnedProgram;
    private GlProgram unlitProgram;
    private GlProgram skyProgram;

    private final Map<Mesh, GlMesh> meshGpu = new HashMap<>();
    private final Map<Texture2D, Integer> textureGpu = new HashMap<>();

    private float aspect = 1f;

    // Editor play/pause: when paused the scene is rendered but never simulated.
    private volatile boolean simulationPaused = false;
    private volatile boolean stepOnce = false;

    // Frame statistics.
    private long lastFrameNanos = 0L;
    private float fpsSmoothed = 60f;
    private float statAccum = 0f;
    private int statFrames = 0;
    private int drawCalls = 0;
    private int triangles = 0;
    private int lastDrawCalls = 0;
    private int lastTriangles = 0;
    private StatsListener statsListener;

    public EngineGlRenderer(Context context, String demoId) {
        this.context = context.getApplicationContext();
        this.demoId = demoId;
    }

    public void setStatsListener(StatsListener listener) {
        this.statsListener = listener;
    }

    /** Pause/resume simulation (rendering continues). Editor play/pause button. */
    public void setSimulationPaused(boolean paused) {
        simulationPaused = paused;
    }

    /** True while the simulation is paused. */
    public boolean isSimulationPaused() {
        return simulationPaused;
    }

    /** Advance exactly one frame while paused (editor step button). */
    public void requestStep() {
        stepOnce = true;
    }

    /**
     * Drop every GPU handle and rebuild the scene from the factory. Must run on the
     * GL thread — callers use {@code glView.queueEvent(renderer::reloadScene)}.
     */
    public void reloadScene() {
        for (GlMesh mesh : meshGpu.values()) {
            try {
                mesh.delete();
            } catch (RuntimeException ignored) {
                // Context may be tearing down; GL objects die with it anyway.
            }
        }
        meshGpu.clear();
        for (Integer handle : textureGpu.values()) {
            GlTexture.delete(handle);
        }
        textureGpu.clear();
        if (skyDomeMesh != null) {
            try {
                skyDomeMesh.delete();
            } catch (RuntimeException ignored) {
                // Context may be tearing down.
            }
            skyDomeMesh = null;
        }
        demo = DemoSceneFactory.create(demoId);
        scene = demo.scene;
        loop = new EngineLoop();
        loop.update(0.0001f); // Pre-warm awake/start before the next presented frame.
        lastFrameNanos = System.nanoTime();
        drawCalls = 0;
        triangles = 0;
        simulationPaused = false;
        stepOnce = false;
        Log.i(TAG, "Scene reloaded: " + scene.getName());
    }

    /** The demo scene currently being rendered (created on surface creation). */
    public DemoScene getDemo() {
        return demo;
    }

    /** Direct access for touch handling (orbit rig). */
    public DemoScene requireDemo() {
        if (demo == null) {
            throw new IllegalStateException("Demo not created yet — wait for surface creation");
        }
        return demo;
    }

    @Override
    public void onSurfaceCreated(javax.microedition.khronos.opengles.GL10 gl,
                                 javax.microedition.khronos.egl.EGLConfig config) {
        // Fresh context — every cached GPU handle is stale now.
        meshGpu.clear();
        textureGpu.clear();

        GLES30.glEnable(GLES30.GL_DEPTH_TEST);
        GLES30.glDepthFunc(GLES30.GL_LESS);
        GLES30.glEnable(GLES30.GL_CULL_FACE);
        GLES30.glCullFace(GLES30.GL_BACK);
        GLES30.glFrontFace(GLES30.GL_CCW);
        GLES30.glEnable(GLES30.GL_BLEND);
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA);
        GLES30.glClearColor(0.06f, 0.07f, 0.09f, 1f);
        GLES30.glClearDepthf(1.0f);

        litProgram = GlProgram.fromSource(
                ShaderAssets.load(context, "lit.vert"),
                ShaderAssets.load(context, "lit.frag"));
        litSkinnedProgram = GlProgram.fromSource(
                ShaderAssets.load(context, "lit_skinned.vert"),
                ShaderAssets.load(context, "lit.frag"));
        unlitProgram = GlProgram.fromSource(
                ShaderAssets.load(context, "unlit.vert"),
                ShaderAssets.load(context, "unlit.frag"));
        skyProgram = GlProgram.fromSource(
                ShaderAssets.load(context, "sky.vert"),
                ShaderAssets.load(context, "sky.frag"));

        demo = DemoSceneFactory.create(demoId);
        scene = demo.scene;
        loop = new EngineLoop();
        // Pre-warm: fire awake/start before the first presented frame.
        loop.update(0.0001f);

        lastFrameNanos = System.nanoTime();
        drawCalls = 0;
        triangles = 0;
        Log.i(TAG, "Surface created: " + scene.getName()
                + " (" + scene.getObjectCount() + " objects) — " + demoId);
    }

    @Override
    public void onSurfaceChanged(javax.microedition.khronos.opengles.GL10 gl, int width, int height) {
        GLES30.glViewport(0, 0, width, height);
        aspect = height > 0 ? (float) width / (float) height : 1f;
    }

    @Override
    public void onDrawFrame(javax.microedition.khronos.opengles.GL10 gl) {
        long now = System.nanoTime();
        float dt = (now - lastFrameNanos) / 1_000_000_000f;
        lastFrameNanos = now;
        dt = Math.min(Math.max(dt, 0.0001f), 0.1f);

        if (!simulationPaused || stepOnce) {
            loop.update(dt);
            stepOnce = false;
        }
        // Otherwise: render-only frame — Time stays frozen, nothing simulates.

        Camera camera = scene.getMainCamera();
        if (camera == null) {
            GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT | GLES30.GL_DEPTH_BUFFER_BIT);
            return;
        }

        drawCalls = 0;
        triangles = 0;

        Vector3 cameraPos = camera.getTransform().getPosition();
        Matrix4 viewProj = camera.getViewProjectionMatrix(aspect);
        float[] viewProjFloats = viewProj.toFloatArray();

        // ---- Clear / sky pass ----
        Color clear = camera.getBackgroundColor();
        GLES30.glClearColor(clear.r, clear.g, clear.b, clear.a);
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT | GLES30.GL_DEPTH_BUFFER_BIT);
        if (scene.isSkyboxEnabled()) {
            drawSky(cameraPos, viewProjFloats);
        }

        // ---- Lights & ambience (scene-wide, single key + single point) ----
        Light sun = scene.getSunLight();
        Vector3 lightDir;
        Color lightColor = Color.WHITE;
        float lightIntensity = 1f;
        if (sun != null) {
            Vector3 pos = sun.getTransform().getPosition();
            lightDir = pos.length() > 0.001f ? pos.normalized() : new Vector3(0.35f, 0.8f, 0.45f).normalized();
            lightColor = sun.getColor();
            lightIntensity = sun.getIntensity();
        } else {
            lightDir = new Vector3(0.35f, 0.8f, 0.45f).normalized();
        }

        Light pointLight = null;
        for (Light light : scene.getLights()) {
            if (light.getType() == Light.LightType.POINT && light.isEnabled()) {
                pointLight = light;
                break;
            }
        }

        // ---- Gather renderables ----
        List<DrawItem> opaque = new ArrayList<>();
        List<DrawItem> transparent = new ArrayList<>();
        scene.walk(obj -> {
            if (!obj.isActiveInHierarchy()) {
                return;
            }
            MeshRenderer renderer = obj.getComponent(MeshRenderer.class);
            if (renderer == null || renderer.getMesh() == null) {
                return;
            }
            Material material = renderer.getMaterial();
            if (material == null) {
                return;
            }
            DrawItem item = new DrawItem(obj, renderer, material);
            if (material.getFloat("uAlphaBlend", 0f) > 0.5f) {
                transparent.add(item);
            } else {
                opaque.add(item);
            }
        });
        opaque.sort(Comparator.comparingInt(item -> item.renderer.getSortingOrder()));
        transparent.sort(Comparator.comparingInt(item -> item.renderer.getSortingOrder()));

        // ---- Opaque pass ----
        for (DrawItem item : opaque) {
            drawItem(item, cameraPos, viewProjFloats, lightDir, lightColor, lightIntensity, pointLight, false);
        }
        // ---- Transparent pass (no depth writes) ----
        GLES30.glDepthMask(false);
        for (DrawItem item : transparent) {
            drawItem(item, cameraPos, viewProjFloats, lightDir, lightColor, lightIntensity, pointLight, true);
        }
        GLES30.glDepthMask(true);

        lastDrawCalls = drawCalls;
        lastTriangles = triangles;

        // ---- FPS smoothing + HUD callback (throttled) ----
        fpsSmoothed = fpsSmoothed * 0.95f + (1f / dt) * 0.05f;
        statAccum += dt;
        statFrames++;
        if (statAccum >= 0.5f) {
            statAccum = 0f;
            statFrames = 0;
            StatsListener listener = statsListener;
            if (listener != null) {
                listener.onStats(fpsSmoothed, lastDrawCalls, lastTriangles);
            }
        }
    }

    // ------------------------------------------------------------------
    // Sky
    // ------------------------------------------------------------------

    private GlMesh skyDomeMesh;

    private void drawSky(Vector3 cameraPos, float[] viewProjFloats) {
        if (skyDomeMesh == null) {
            skyDomeMesh = GlMesh.upload(PrimitiveFactory.createSphere(1f, 10, 16));
        }
        GLES30.glDepthMask(false);
        GLES30.glDisable(GLES30.GL_DEPTH_TEST);
        GLES30.glDisable(GLES30.GL_CULL_FACE);

        skyProgram.use();
        Matrix4 domeModel = Matrix4.fromTRS(cameraPos, com.unitymobile.engine.math.Quaternion.IDENTITY,
                new Vector3(150f, 150f, 150f));
        skyProgram.setMatrix4("uModel", domeModel.toFloatArray());
        skyProgram.setMatrix4("uViewProj", viewProjFloats);
        Color zenith = scene.getSkyZenith();
        Color horizon = scene.getSkyHorizon();
        skyProgram.setVec3("uZenith", zenith.r, zenith.g, zenith.b);
        skyProgram.setVec3("uHorizon", horizon.r, horizon.g, horizon.b);
        // Ground tone: darkened horizon mixed toward a neutral ground shade.
        skyProgram.setVec3("uGround", horizon.r * 0.32f, horizon.g * 0.32f, horizon.b * 0.32f);

        skyDomeMesh.bindAttributes();
        GLES30.glDrawElements(GLES30.GL_TRIANGLES, skyDomeMesh.getIndexCount(), GLES30.GL_UNSIGNED_INT, 0);
        drawCalls++;
        triangles += skyDomeMesh.getTriangleCount();

        GLES30.glEnable(GLES30.GL_CULL_FACE);
        GLES30.glEnable(GLES30.GL_DEPTH_TEST);
        GLES30.glDepthMask(true);
    }

    // ------------------------------------------------------------------
    // Geometry
    // ------------------------------------------------------------------

    private void drawItem(DrawItem item, Vector3 cameraPos, float[] viewProjFloats,
                          Vector3 lightDir, Color lightColor, float lightIntensity,
                          Light pointLight, boolean transparentPass) {
        Mesh mesh = item.renderer.getMesh();
        Material material = item.material;

        boolean isLitSkinned = Shader.LIT_SKINNED.equals(material.getShaderName()) && mesh.hasSkinningData();
        boolean isUnlit = Shader.UNLIT.equals(material.getShaderName());

        GlProgram program;
        if (isUnlit) {
            program = unlitProgram;
        } else if (isLitSkinned) {
            program = litSkinnedProgram;
        } else {
            program = litProgram;
        }
        program.use();

        // Model matrix + inverse-transpose normal matrix (mat3, column-major).
        Matrix4 model = item.object.getTransform().getWorldMatrix();
        float[] modelFloats = model.toFloatArray();
        program.setMatrix4("uModel", modelFloats);
        program.setMatrix4("uViewProj", viewProjFloats);

        if (!isUnlit) {
            Matrix4 inverseTranspose = model.invert().transpose();
            float[] it = inverseTranspose.toFloatArray();
            float[] normal3x3 = {it[0], it[1], it[2], it[4], it[5], it[6], it[8], it[9], it[10]};
            program.setMatrix3("uNormalMatrix", normal3x3);

            program.setVec3("uViewPos", cameraPos.x, cameraPos.y, cameraPos.z);
            program.setVec3("uLightDir", lightDir.x, lightDir.y, lightDir.z);
            program.setVec3("uLightColor", lightColor.r, lightColor.g, lightColor.b);
            program.setFloat("uLightIntensity", lightIntensity);

            Color ambient = scene.getAmbientColor();
            program.setVec3("uAmbient", ambient.r, ambient.g, ambient.b);
            program.setFloat("uAmbientStrength", material.getFloat("uAmbientStrength", 1f));

            program.setFloat("uShininess", material.getFloat("uShininess", 32f));
            program.setFloat("uSpecularStrength", material.getFloat("uSpecularStrength", 0.5f));

            if (pointLight != null) {
                Vector3 p = pointLight.getTransform().getPosition();
                Color pc = pointLight.getColor();
                program.setVec3("uPointLightPos", p.x, p.y, p.z);
                program.setVec3("uPointLightColor", pc.r, pc.g, pc.b);
                program.setFloat("uPointLightIntensity", pointLight.getIntensity());
                program.setFloat("uPointLightRange", pointLight.getRange());
            } else {
                program.setFloat("uPointLightIntensity", 0f);
                program.setFloat("uPointLightRange", 0f);
            }
        }

        // Albedo color / texture.
        Color albedo = material.getColor("uAlbedoColor", Color.WHITE);
        program.setVec3("uAlbedoColor", albedo.r, albedo.g, albedo.b);
        Texture2D albedoTex = material.getTexture("uAlbedoTex");
        if (albedoTex != null) {
            program.setFloat("uUseAlbedoTexture", 1f);
            int unit = 0;
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0 + unit);
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textureHandle(albedoTex));
            program.setTexture("uAlbedoTex", unit);
        } else {
            program.setFloat("uUseAlbedoTexture", 0f);
        }
        if (isUnlit) {
            program.setFloat("uAlphaBlend", material.getFloat("uAlphaBlend", 0f));
        }

        // Skinning palette when this mesh is GPU-skinned.
        if (isLitSkinned) {
            float[] palette = findSkinPalette();
            if (palette != null) {
                int bones = Math.min(palette.length / 16, 48);
                for (int i = 0; i < bones; i++) {
                    program.setMatrix4("uBones[" + i + "]", slice16(palette, i * 16));
                }
            }
        }

        GlMesh glMesh = meshHandle(mesh);
        glMesh.bindAttributes();
        int drawn = glMesh.draw(slot -> {
            // Materials map 1:1 onto sub-mesh slots; single-material meshes ignore the slot.
        });
        drawCalls += drawn;
        triangles += glMesh.getTriangleCount();
    }

    private float[] skinPaletteCache;

    private float[] findSkinPalette() {
        // Search once per frame — demos typically have a single Animator with a skeleton.
        if (scene == null) {
            return null;
        }
        float[][] found = new float[1][];
        scene.walk(obj -> {
            if (found[0] != null) {
                return;
            }
            com.unitymobile.engine.animation.Animator animator =
                    obj.getComponent(com.unitymobile.engine.animation.Animator.class);
            if (animator != null && animator.getSkeleton() != null && animator.getSkinMatrices() != null) {
                found[0] = animator.getSkinMatrices();
            }
        });
        skinPaletteCache = found[0];
        return skinPaletteCache;
    }

    private static float[] slice16(float[] src, int offset) {
        float[] out = new float[16];
        System.arraycopy(src, offset, out, 0, 16);
        return out;
    }

    private GlMesh meshHandle(Mesh mesh) {
        GlMesh existing = meshGpu.get(mesh);
        if (existing == null) {
            existing = GlMesh.upload(mesh);
            meshGpu.put(mesh, existing);
        }
        return existing;
    }

    private int textureHandle(Texture2D texture) {
        Integer existing = textureGpu.get(texture);
        if (existing == null) {
            int handle = GlTexture.upload(texture);
            textureGpu.put(texture, handle);
            existing = handle;
        }
        return existing;
    }

    /** A renderable queued for drawing. */
    private static final class DrawItem {
        final GameObject object;
        final MeshRenderer renderer;
        final Material material;

        DrawItem(GameObject object, MeshRenderer renderer, Material material) {
            this.object = object;
            this.renderer = renderer;
            this.material = material;
        }
    }
}
