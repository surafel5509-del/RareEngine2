package com.unitymobile.app;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.WindowManager;
import android.widget.ArrayAdapter;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.FrameLayout;
import android.widget.ListView;
import android.widget.PopupMenu;
import android.widget.TextView;

import com.unitymobile.app.demos.DemoScene;
import com.unitymobile.app.demos.DemoSceneFactory;
import com.unitymobile.app.gl.EngineGlRenderer;
import com.unitymobile.app.gl.GlEngineView;
import com.unitymobile.app.util.InMemoryLog;
import com.unitymobile.engine.graphics.Material;
import com.unitymobile.engine.graphics.Mesh;
import com.unitymobile.engine.math.BoundingBox;
import com.unitymobile.engine.math.Matrix4;
import com.unitymobile.engine.math.Ray3;
import com.unitymobile.engine.math.Vector3;
import com.unitymobile.engine.render.Camera;
import com.unitymobile.engine.render.Light;
import com.unitymobile.engine.render.MeshRenderer;
import com.unitymobile.engine.physics.PhysicsWorld;
import com.unitymobile.engine.physics.RigidBody3D;
import com.unitymobile.engine.scene.Component;
import com.unitymobile.engine.scene.GameObject;
import com.unitymobile.engine.scene.Scene;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The in-app Unity Mobile editor: hierarchy on the left, live GLES viewport in the
 * center, inspector on the right, engine console along the bottom, and a play /
 * pause / step / reset toolbar.
 *
 * <p>Everything here runs against the same live scene the renderer draws — selecting,
 * moving, tinting, spawning and physics are not mocked. Scene mutations are posted to
 * the GL thread via {@code queueEvent} so the render walk never races the UI thread;
 * the panels refresh on a 600 ms pump.</p>
 */
public class EditorActivity extends Activity {

    private static final String[][] SPAWN_ITEMS = {
            {"cube", "Cube"},
            {"sphere", "Sphere  (rigid body)"},
            {"capsule", "Capsule"},
            {"rock", "Rock"},
            {"pointlight", "Point Light"},
    };

    private static final int[] TINT_PALETTE = {
            0xFFE5484D, 0xFF2F6FED, 0xFF30A46C, 0xFFF5C542, 0xFF8A5CF6, 0xFF22D3EE,
    };

    private GlEngineView glView;
    private TextView textSelection;
    private TextView textEditorStats;
    private TextView inspectorName;
    private CheckBox inspectorActive;
    private TextView inspectorPosition;
    private TextView inspectorRotation;
    private TextView inspectorScale;
    private TextView inspectorComponents;
    private View materialSwatch;
    private Button buttonPauseResume;
    private ListView listHierarchy;
    private ListView listConsole;
    private TextView consoleCount;

    private GameObject selected;
    private boolean simulationPaused = false;
    private int tintIndex = 0;
    private boolean suppressActiveCallback = false;

    private final List<HierRow> hierarchyRows = new ArrayList<>();
    private BaseAdapter hierarchyAdapter;
    private ArrayAdapter<String> consoleAdapter;
    private final List<String> consoleLines = new ArrayList<>();

    private final Handler pumpHandler = new Handler(Looper.getMainLooper());
    private final Runnable pumpRunnable = new Runnable() {
        @Override
        public void run() {
            refreshHierarchy();
            refreshInspector();
            refreshConsole();
            pumpHandler.postDelayed(this, 600);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setContentView(R.layout.activity_editor);
        applyImmersiveMode();

        SharedPreferences prefs = getSharedPreferences(Prefs.NAME, MODE_PRIVATE);
        boolean msaa = prefs.getBoolean(Prefs.MSAA, true);
        boolean invertOrbit = prefs.getBoolean(Prefs.INVERT_ORBIT, false);

        FrameLayout container = findViewById(R.id.glContainer);
        glView = new GlEngineView(this, DemoSceneFactory.EDITOR, msaa);
        container.addView(glView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));

        bindViews();
        buildHierarchyList();
        buildConsoleList();
        wireToolbar(invertOrbit);
        wireInspector();
        wireViewport(invertOrbit);

        // Live FPS chip (stats arrive on the GL thread).
        glView.setOnStatsListener((fps, drawCalls, triangles) -> runOnUiThread(() -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            textEditorStats.setText(String.format(Locale.US,
                    getString(R.string.demo_fps_format), Math.round(fps), drawCalls, triangles));
        }));

        InMemoryLog.append("I/Editor: scene opened — tap an object to select it");
        refreshHierarchy();
        refreshInspector();
        refreshConsole();
        pumpHandler.postDelayed(pumpRunnable, 600);
    }

    // ------------------------------------------------------------------
    // Wiring
    // ------------------------------------------------------------------

    private void bindViews() {
        textSelection = findViewById(R.id.textSelection);
        textEditorStats = findViewById(R.id.textEditorStats);
        inspectorName = findViewById(R.id.inspectorName);
        inspectorActive = findViewById(R.id.inspectorActive);
        inspectorPosition = findViewById(R.id.inspectorPosition);
        inspectorRotation = findViewById(R.id.inspectorRotation);
        inspectorScale = findViewById(R.id.inspectorScale);
        inspectorComponents = findViewById(R.id.inspectorComponents);
        materialSwatch = findViewById(R.id.materialSwatch);
        buttonPauseResume = findViewById(R.id.buttonPauseResume);
        listHierarchy = findViewById(R.id.listHierarchy);
        listConsole = findViewById(R.id.listConsole);
        consoleCount = findViewById(R.id.consoleCount);
    }

    private void buildHierarchyList() {
        hierarchyAdapter = new BaseAdapter() {
            @Override
            public int getCount() {
                return hierarchyRows.size();
            }

            @Override
            public Object getItem(int position) {
                return hierarchyRows.get(position);
            }

            @Override
            public long getItemId(int position) {
                return position;
            }

            @Override
            public View getView(int position, View convertView, android.view.ViewGroup parent) {
                TextView row;
                if (convertView instanceof TextView) {
                    row = (TextView) convertView;
                } else {
                    row = new TextView(EditorActivity.this);
                    row.setMinHeight(dp(28));
                    row.setGravity(android.view.Gravity.CENTER_VERTICAL);
                    row.setIncludeFontPadding(false);
                    row.setTextSize(10.5f);
                    row.setTypeface(Typeface.MONOSPACE);
                    row.setPadding(0, 0, dp(6), 0);
                }
                HierRow item = hierarchyRows.get(position);
                boolean isSelected = item.object == selected;
                row.setText(item.label);
                row.setPadding(dp(8 + item.depth * 12), 0, dp(6), 0);
                row.setTextColor(isSelected ? 0xFF22D3EE : 0xFFE8E9EC);
                row.setBackground(isSelected
                        ? new ColorDrawable(0x333FB6FF)
                        : new ColorDrawable(Color.TRANSPARENT));
                return row;
            }
        };
        listHierarchy.setAdapter(hierarchyAdapter);
        listHierarchy.setOnItemClickListener((parent, view, position, id) -> {
            if (position >= 0 && position < hierarchyRows.size()) {
                select(hierarchyRows.get(position).object);
            }
        });
    }

    private void buildConsoleList() {
        consoleAdapter = new ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, consoleLines) {
            @Override
            public View getView(int position, View convertView, android.view.ViewGroup parent) {
                TextView row = (TextView) super.getView(position, convertView, parent);
                row.setTextSize(9f);
                row.setTypeface(Typeface.MONOSPACE);
                row.setTextColor(0xFF9A9CA6);
                row.setIncludeFontPadding(false);
                row.setMinHeight(dp(14));
                row.setPadding(0, 0, 0, 0);
                return row;
            }
        };
        listConsole.setAdapter(consoleAdapter);
        findViewById(R.id.buttonConsoleClear).setOnClickListener(v -> {
            InMemoryLog.clear();
            refreshConsole();
        });
    }

    private void wireToolbar(boolean invertOrbit) {
        findViewById(R.id.buttonEditorBack).setOnClickListener(v -> finish());

        buttonPauseResume.setOnClickListener(v -> setSimulationPaused(!simulationPaused));

        findViewById(R.id.buttonStep).setOnClickListener(v -> {
            if (!simulationPaused) {
                setSimulationPaused(true);
            }
            glView.queueEvent(() -> {
                EngineGlRenderer renderer = glView.getEngineRenderer();
                if (renderer != null) {
                    renderer.requestStep();
                }
            });
            InMemoryLog.append("I/Editor: step 1 frame");
        });

        findViewById(R.id.buttonStop).setOnClickListener(v -> {
            selected = null;
            glView.queueEvent(() -> {
                EngineGlRenderer renderer = glView.getEngineRenderer();
                if (renderer != null) {
                    renderer.reloadScene();
                }
            });
            setSimulationPaused(false);
            textSelection.setVisibility(View.GONE);
            InMemoryLog.append("I/Editor: scene reset");
            pumpHandler.postDelayed(() -> {
                refreshHierarchy();
                refreshInspector();
            }, 350);
        });

        findViewById(R.id.buttonSpawn).setOnClickListener(v -> {
            PopupMenu menu = new PopupMenu(this, v);
            for (int i = 0; i < SPAWN_ITEMS.length; i++) {
                menu.getMenu().add(0, i, i, SPAWN_ITEMS[i][1]);
            }
            menu.setOnMenuItemClickListener(item -> {
                spawnKind(SPAWN_ITEMS[item.getItemId()][0]);
                return true;
            });
            menu.show();
        });
    }

    private void wireInspector() {
        inspectorActive.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (suppressActiveCallback) {
                return; // Programmatic refresh — not a user tap.
            }
            GameObject obj = selected;
            if (obj == null) {
                return;
            }
            glView.queueEvent(() -> obj.setActive(isChecked));
            InMemoryLog.append("I/Editor: " + obj.getName() + (isChecked ? " activated" : " deactivated"));
        });

        wireMoveButton(R.id.buttonMoveNX, -0.25f, 0f, 0f);
        wireMoveButton(R.id.buttonMovePX, 0.25f, 0f, 0f);
        wireMoveButton(R.id.buttonMoveNY, 0f, -0.25f, 0f);
        wireMoveButton(R.id.buttonMovePY, 0f, 0.25f, 0f);
        wireMoveButton(R.id.buttonMoveNZ, 0f, 0f, -0.25f);
        wireMoveButton(R.id.buttonMovePZ, 0f, 0f, 0.25f);

        findViewById(R.id.buttonRotateY).setOnClickListener(v -> withSelected(obj ->
                obj.getTransform().rotate(new Vector3(0f, 15f, 0f))));

        findViewById(R.id.buttonScaleDown).setOnClickListener(v -> scaleSelected(0.9f));
        findViewById(R.id.buttonScaleUp).setOnClickListener(v -> scaleSelected(1.1f));

        findViewById(R.id.buttonColorCycle).setOnClickListener(v -> {
            GameObject obj = selected;
            if (obj == null || obj.getComponent(MeshRenderer.class) == null) {
                return;
            }
            tintIndex = (tintIndex + 1) % TINT_PALETTE.length;
            int argb = TINT_PALETTE[tintIndex];
            com.unitymobile.engine.math.Color tint = new com.unitymobile.engine.math.Color(
                    ((argb >> 16) & 0xFF) / 255f,
                    ((argb >> 8) & 0xFF) / 255f,
                    (argb & 0xFF) / 255f, 1f);
            glView.queueEvent(() -> DemoSceneFactory.tintObject(obj, tint));
            updateSwatch(argb);
        });

        findViewById(R.id.buttonDuplicate).setOnClickListener(v -> duplicateSelected());
        findViewById(R.id.buttonDelete).setOnClickListener(v -> deleteSelected());
    }

    private void wireMoveButton(int id, float dx, float dy, float dz) {
        findViewById(id).setOnClickListener(v -> withSelected(obj ->
                obj.getTransform().setPosition(
                        obj.getTransform().getPosition().plus(new Vector3(dx, dy, dz)))));
    }

    private void wireViewport(boolean invertOrbit) {
        glView.setGestureListener(new GlEngineView.GestureListener() {
            @Override
            public void onOrbit(float yawDeltaDegrees, float pitchDeltaDegrees) {
                DemoScene demo = demoOrNull();
                if (demo != null) {
                    float sign = invertOrbit ? -1f : 1f;
                    demo.orbit.rotate(yawDeltaDegrees * sign, pitchDeltaDegrees * sign);
                }
            }

            @Override
            public void onZoom(float zoomFactor) {
                DemoScene demo = demoOrNull();
                if (demo != null) {
                    demo.orbit.zoom(zoomFactor);
                }
            }

            @Override
            public void onTap(float x, float y) {
                pickAt(x, y);
            }
        });
    }

    // ------------------------------------------------------------------
    // Scene actions (always executed on the GL thread)
    // ------------------------------------------------------------------

    private void withSelected(java.util.function.Consumer<GameObject> action) {
        GameObject obj = selected;
        if (obj == null) {
            return;
        }
        glView.queueEvent(() -> action.accept(obj));
        pumpHandler.postDelayed(this::refreshInspector, 120);
    }

    private void scaleSelected(float factor) {
        withSelected(obj -> {
            Vector3 current = obj.getTransform().getLocalScale();
            Vector3 scaled = new Vector3(
                    clampScale(current.x * factor),
                    clampScale(current.y * factor),
                    clampScale(current.z * factor));
            obj.getTransform().setLocalScale(scaled);
        });
    }

    private void spawnKind(String kind) {
        glView.queueEvent(() -> {
            Scene scene = currentScene();
            if (scene == null) {
                return;
            }
            GameObject spawned = DemoSceneFactory.spawnPrimitive(scene, kind);
            if (spawned != null) {
                InMemoryLog.append("I/Editor: spawned " + spawned.getName());
            }
        });
        pumpHandler.postDelayed(this::refreshHierarchy, 350);
    }

    private void duplicateSelected() {
        GameObject obj = selected;
        if (obj == null) {
            return;
        }
        if (obj.getTransform().getParent() != null) {
            InMemoryLog.append("W/Editor: only root objects can be duplicated");
            return;
        }
        glView.queueEvent(() -> {
            Scene scene = currentScene();
            if (scene == null) {
                return;
            }
            GameObject copy = GameObject.instantiate(obj);
            copy.setName(uniqueName(scene, obj.getName()));
            copy.getTransform().setPosition(obj.getTransform().getPosition()
                    .plus(new Vector3(1.3f, 0f, 0.9f)));
            scene.addObject(copy);
            InMemoryLog.append("I/Editor: duplicated as " + copy.getName());
        });
        pumpHandler.postDelayed(this::refreshHierarchy, 350);
    }

    private void deleteSelected() {
        GameObject obj = selected;
        if (obj == null) {
            return;
        }
        String name = obj.getName();
        glView.queueEvent(() -> {
            obj.getTransform().setParent(null);
            Scene scene = currentScene();
            if (scene != null) {
                scene.removeObject(obj);
            }
            InMemoryLog.append("I/Editor: deleted " + name);
        });
        selected = null;
        textSelection.setVisibility(View.GONE);
        pumpHandler.postDelayed(() -> {
            refreshHierarchy();
            refreshInspector();
        }, 350);
    }

    private void setSimulationPaused(boolean paused) {
        simulationPaused = paused;
        glView.queueEvent(() -> {
            EngineGlRenderer renderer = glView.getEngineRenderer();
            if (renderer != null) {
                renderer.setSimulationPaused(paused);
            }
        });
        buttonPauseResume.setText(paused ? "PLAY" : "PAUSE");
        InMemoryLog.append(paused ? "I/Editor: simulation paused" : "I/Editor: simulation playing");
    }

    // ------------------------------------------------------------------
    // Selection / picking
    // ------------------------------------------------------------------

    private void select(GameObject obj) {
        selected = obj;
        if (obj != null) {
            textSelection.setText("◈ " + obj.getName());
            textSelection.setVisibility(View.VISIBLE);
        } else {
            textSelection.setVisibility(View.GONE);
        }
        refreshHierarchy();
        refreshInspector();
    }

    private void pickAt(float x, float y) {
        DemoScene demo = demoOrNull();
        if (demo == null) {
            return;
        }
        Scene scene = demo.scene;
        Camera camera = scene.getMainCamera();
        int width = glView.getWidth();
        int height = glView.getHeight();
        if (camera == null || width <= 0 || height <= 0) {
            return;
        }
        float aspect = (float) width / (float) height;
        float ndcX = (2f * x / width) - 1f;
        float ndcY = 1f - (2f * y / height);

        float[] inverse = camera.getViewProjectionMatrix(aspect).invert().toFloatArray();
        Vector3 nearPoint = unproject(inverse, ndcX, ndcY, -1f);
        Vector3 farPoint = unproject(inverse, ndcX, ndcY, 1f);
        Ray3 ray = new Ray3(nearPoint, farPoint.minus(nearPoint));

        GameObject[] best = {null};
        float[] bestDistance = {Float.POSITIVE_INFINITY};
        scene.walk(obj -> {
            if (!obj.isActiveInHierarchy()) {
                return;
            }
            MeshRenderer renderer = obj.getComponent(MeshRenderer.class);
            if (renderer == null || renderer.getMesh() == null) {
                return;
            }
            Material material = renderer.getMaterial();
            if (material != null && material.getFloat("uAlphaBlend", 0f) > 0.5f) {
                return; // Skip transparent decals (blob shadows).
            }
            BoundingBox local = renderer.getMesh().getBounds();
            if (local == null || local.isEmpty()) {
                return;
            }
            BoundingBox world = worldBounds(local, obj.getTransform().getWorldMatrix());
            float hit = ray.intersectAabb(world);
            if (hit >= 0f && hit < bestDistance[0]) {
                bestDistance[0] = hit;
                best[0] = obj;
            }
        });

        GameObject picked = best[0];
        if (picked != null) {
            InMemoryLog.append("I/Editor: selected " + picked.getName());
        }
        select(picked);
    }

    private static Vector3 unproject(float[] inverse, float x, float y, float z) {
        float px = inverse[0] * x + inverse[4] * y + inverse[8] * z + inverse[12];
        float py = inverse[1] * x + inverse[5] * y + inverse[9] * z + inverse[13];
        float pz = inverse[2] * x + inverse[6] * y + inverse[10] * z + inverse[14];
        float pw = inverse[3] * x + inverse[7] * y + inverse[11] * z + inverse[15];
        if (Math.abs(pw) > 1e-8f) {
            px /= pw;
            py /= pw;
            pz /= pw;
        }
        return new Vector3(px, py, pz);
    }

    private static BoundingBox worldBounds(BoundingBox local, Matrix4 world) {
        float[] a = world.toFloatArray();
        float[] cornersX = {local.min.x, local.max.x};
        float[] cornersY = {local.min.y, local.max.y};
        float[] cornersZ = {local.min.z, local.max.z};
        float minX = Float.POSITIVE_INFINITY, minY = Float.POSITIVE_INFINITY, minZ = Float.POSITIVE_INFINITY;
        float maxX = Float.NEGATIVE_INFINITY, maxY = Float.NEGATIVE_INFINITY, maxZ = Float.NEGATIVE_INFINITY;
        for (float cx : cornersX) {
            for (float cy : cornersY) {
                for (float cz : cornersZ) {
                    float px = a[0] * cx + a[4] * cy + a[8] * cz + a[12];
                    float py = a[1] * cx + a[5] * cy + a[9] * cz + a[13];
                    float pz = a[2] * cx + a[6] * cy + a[10] * cz + a[14];
                    minX = Math.min(minX, px);
                    minY = Math.min(minY, py);
                    minZ = Math.min(minZ, pz);
                    maxX = Math.max(maxX, px);
                    maxY = Math.max(maxY, py);
                    maxZ = Math.max(maxZ, pz);
                }
            }
        }
        return new BoundingBox(new Vector3(minX, minY, minZ), new Vector3(maxX, maxY, maxZ));
    }

    // ------------------------------------------------------------------
    // Panel refresh
    // ------------------------------------------------------------------

    private void refreshHierarchy() {
        hierarchyRows.clear();
        Scene scene = currentScene();
        if (scene != null) {
            for (GameObject root : scene.getRootObjects()) {
                appendRows(root, 0);
            }
        }
        hierarchyAdapter.notifyDataSetChanged();
    }

    private void appendRows(GameObject obj, int depth) {
        hierarchyRows.add(new HierRow(obj, labelFor(obj, depth), depth));
        for (com.unitymobile.engine.scene.Transform child : obj.getTransform().getChildren()) {
            appendRows(child.getGameObject(), depth + 1);
        }
    }

    private String labelFor(GameObject obj, int depth) {
        String suffix = "";
        if (obj.getComponent(Camera.class) != null) {
            suffix = "  CAM";
        } else if (obj.getComponent(PhysicsWorld.class) != null) {
            suffix = "  SIM";
        } else if (obj.getComponent(Light.class) != null) {
            suffix = "  LIGHT";
        } else if (obj.getComponent(RigidBody3D.class) != null) {
            suffix = "  BODY";
        }
        return obj.getName() + suffix;
    }

    private void refreshInspector() {
        GameObject obj = selected;
        boolean has = obj != null;
        setEditorControlsEnabled(has);
        if (!has) {
            inspectorName.setText(R.string.editor_selection_none);
            inspectorPosition.setText("—");
            inspectorRotation.setText("—");
            inspectorScale.setText("—");
            inspectorComponents.setText("—");
            suppressActiveCallback = true;
            inspectorActive.setChecked(false);
            suppressActiveCallback = false;
            return;
        }
        inspectorName.setText(obj.getName());
        suppressActiveCallback = true;
        inspectorActive.setChecked(obj.isActiveSelf());
        suppressActiveCallback = false;

        Vector3 position = obj.getTransform().getPosition();
        Vector3 rotation = obj.getTransform().getLocalEulerAngles();
        Vector3 scale = obj.getTransform().getLocalScale();
        inspectorPosition.setText(String.format(Locale.US,
                "POS  %+.2f  %+.2f  %+.2f", position.x, position.y, position.z));
        inspectorRotation.setText(String.format(Locale.US,
                "ROT  %+.1f°  %+.1f°  %+.1f°", rotation.x, rotation.y, rotation.z));
        inspectorScale.setText(String.format(Locale.US,
                "SCALE  %.2f  %.2f  %.2f", scale.x, scale.y, scale.z));
        inspectorComponents.setText(describeComponents(obj));
        updateSwatchFromMaterial(obj);
    }

    private String describeComponents(GameObject obj) {
        StringBuilder sb = new StringBuilder();
        for (Component component : obj.getComponents()) {
            if (component instanceof MeshRenderer) {
                MeshRenderer renderer = (MeshRenderer) component;
                Mesh mesh = renderer.getMesh();
                sb.append("• MeshRenderer — ")
                        .append(mesh != null ? mesh.getTriangleCount() + " tris" : "no mesh")
                        .append('\n');
            } else if (component instanceof Camera) {
                sb.append("• Camera — FOV ")
                        .append(String.format(Locale.US, "%.0f°", ((Camera) component).getFieldOfView()))
                        .append('\n');
            } else if (component instanceof Light) {
                Light light = (Light) component;
                sb.append("• Light — ").append(light.getType())
                        .append("  i=").append(String.format(Locale.US, "%.1f", light.getIntensity()))
                        .append('\n');
            } else if (component instanceof RigidBody3D) {
                RigidBody3D body = (RigidBody3D) component;
                sb.append("• RigidBody3D — m=").append(String.format(Locale.US, "%.1f", body.getMass()))
                        .append("  r=").append(String.format(Locale.US, "%.2f", body.getRadius()))
                        .append(body.isStatic() ? "  STATIC" : "")
                        .append('\n');
            } else if (component instanceof PhysicsWorld) {
                sb.append("• PhysicsWorld — ")
                        .append(((PhysicsWorld) component).getActiveBodyCount())
                        .append(" bodies\n");
            } else {
                sb.append("• ").append(component.getClass().getSimpleName()).append('\n');
            }
        }
        if (sb.length() > 0 && sb.charAt(sb.length() - 1) == '\n') {
            sb.deleteCharAt(sb.length() - 1);
        }
        return sb.toString();
    }

    private void updateSwatchFromMaterial(GameObject obj) {
        MeshRenderer renderer = obj.getComponent(MeshRenderer.class);
        Material material = renderer != null ? renderer.getMaterial() : null;
        if (material != null && material.hasColor("uAlbedoColor")) {
            com.unitymobile.engine.math.Color color =
                    material.getColor("uAlbedoColor", com.unitymobile.engine.math.Color.WHITE);
            int argb = android.graphics.Color.rgb(
                    clampColor(color.r), clampColor(color.g), clampColor(color.b));
            updateSwatch(argb);
        } else {
            updateSwatch(0xFF3A3D45);
        }
    }

    private void updateSwatch(int argb) {
        GradientDrawable swatch = new GradientDrawable();
        swatch.setShape(GradientDrawable.OVAL);
        swatch.setColor(argb);
        swatch.setStroke(dp(1), 0xFF45474F);
        materialSwatch.setBackground(swatch);
    }

    private void refreshConsole() {
        List<String> snapshot = InMemoryLog.snapshot();
        consoleLines.clear();
        consoleLines.addAll(snapshot);
        consoleAdapter.notifyDataSetChanged();
        consoleCount.setText(snapshot.size() + " lines");
        if (!snapshot.isEmpty()) {
            listConsole.setSelection(snapshot.size() - 1);
        }
    }

    private void setEditorControlsEnabled(boolean enabled) {
        int[] ids = {
                R.id.inspectorActive,
                R.id.buttonMoveNX, R.id.buttonMovePX, R.id.buttonMoveNY,
                R.id.buttonMovePY, R.id.buttonMoveNZ, R.id.buttonMovePZ,
                R.id.buttonRotateY, R.id.buttonScaleDown, R.id.buttonScaleUp,
                R.id.buttonColorCycle, R.id.buttonDuplicate, R.id.buttonDelete,
        };
        for (int id : ids) {
            findViewById(id).setEnabled(enabled);
        }
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    private DemoScene demoOrNull() {
        return glView != null ? glView.getEngineRenderer().getDemo() : null;
    }

    private Scene currentScene() {
        DemoScene demo = demoOrNull();
        return demo != null ? demo.scene : null;
    }

    private String uniqueName(Scene scene, String base) {
        String stripped = base.replaceAll("( Copy)?( \\d+)?$", "").trim();
        String candidate = stripped + " Copy";
        int counter = 2;
        while (scene.find(candidate) != null) {
            candidate = stripped + " Copy " + counter;
            counter++;
        }
        return candidate;
    }

    private static float clampScale(float value) {
        return Math.min(8f, Math.max(0.05f, value));
    }

    private static int clampColor(float channel) {
        return Math.min(255, Math.max(0, Math.round(channel * 255f)));
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private static final class HierRow {
        final GameObject object;
        final String label;
        final int depth;

        HierRow(GameObject object, String label, int depth) {
            this.object = object;
            this.label = label;
            this.depth = depth;
        }
    }

    private void applyImmersiveMode() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            android.view.WindowInsetsController controller = getWindow().getDecorView().getWindowInsetsController();
            if (controller != null) {
                controller.hide(android.view.WindowInsets.Type.systemBars());
                controller.setSystemBarsBehavior(
                        android.view.WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            }
            return;
        }
        //noinspection deprecation
        getWindow().getDecorView().setSystemUiVisibility(
                android.view.View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | android.view.View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        | android.view.View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | android.view.View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | android.view.View.SYSTEM_UI_FLAG_FULLSCREEN
                        | android.view.View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (glView != null) {
            glView.onResume();
        }
    }

    @Override
    protected void onPause() {
        if (glView != null) {
            glView.onPause();
        }
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        pumpHandler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
