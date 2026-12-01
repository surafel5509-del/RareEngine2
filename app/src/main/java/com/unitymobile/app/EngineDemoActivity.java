package com.unitymobile.app;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Bundle;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.TextView;

import com.unitymobile.app.R;
import com.unitymobile.app.demos.DemoScene;
import com.unitymobile.app.gl.EngineGlRenderer;
import com.unitymobile.app.gl.GlEngineView;

/**
 * Fullscreen demo viewport. Hosts the GLES 3 engine view with a Unity-editor-style HUD:
 * close button, scene title, reset-camera action, perf overlay and a dynamic mode chip.
 */
public class EngineDemoActivity extends Activity {

    /** Intent extra carrying the demo id ({@code showcase} / {@code materials} / {@code robot}). */
    public static final String EXTRA_DEMO_ID = "com.unitymobile.app.EXTRA_DEMO_ID";

    private GlEngineView glView;
    private TextView textStats;
    private TextView textHud;
    private boolean showFps;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setContentView(R.layout.activity_engine_demo);
        applyImmersiveMode();

        SharedPreferences prefs = getSharedPreferences(Prefs.NAME, MODE_PRIVATE);
        boolean msaa = prefs.getBoolean(Prefs.MSAA, true);
        showFps = prefs.getBoolean(Prefs.SHOW_FPS, true);
        boolean invertOrbit = prefs.getBoolean(Prefs.INVERT_ORBIT, false);

        String demoId = getIntent().getStringExtra(EXTRA_DEMO_ID);
        if (demoId == null) {
            demoId = com.unitymobile.app.demos.DemoSceneFactory.SHOWCASE;
        }

        FrameLayout container = findViewById(R.id.glContainer);
        glView = new GlEngineView(this, demoId, msaa);
        container.addView(glView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));

        TextView title = findViewById(R.id.textSceneTitle);
        TextView subtitle = findViewById(R.id.textSceneSubtitle);
        textStats = findViewById(R.id.textStats);
        textHud = findViewById(R.id.textHud);
        textStats.setVisibility(showFps ? TextView.VISIBLE : TextView.GONE);

        // Stats arrive on the GL thread — UI updates must be posted to the main looper.
        glView.setOnStatsListener((fps, drawCalls, triangles) -> runOnUiThread(() -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            if (showFps) {
                textStats.setText(String.format(java.util.Locale.US,
                        getString(R.string.demo_fps_format), Math.round(fps), drawCalls, triangles));
            }
            DemoScene demo = glView != null ? glView.getEngineRenderer().getDemo() : null;
            if (demo != null) {
                if (title.getText().length() == 0 || !title.getText().equals(demo.title)) {
                    title.setText(demo.title);
                    subtitle.setText(demo.subtitle);
                }
                if (demo.hudLabel != null) {
                    String label = demo.hudLabel.get();
                    if (label != null && label.length() > 0) {
                        textHud.setText(label);
                        textHud.setVisibility(TextView.VISIBLE);
                    } else {
                        textHud.setVisibility(TextView.GONE);
                    }
                } else {
                    textHud.setVisibility(TextView.GONE);
                }
            }
        }));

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
                DemoScene demo = demoOrNull();
                if (demo != null && demo.onTap != null) {
                    demo.onTap.run();
                }
            }
        });

        findViewById(R.id.buttonClose).setOnClickListener(v -> finish());
        findViewById(R.id.buttonResetCamera).setOnClickListener(v -> {
            DemoScene demo = demoOrNull();
            if (demo != null) {
                demo.orbit.resetToInitial();
            }
        });
    }

    private DemoScene demoOrNull() {
        EngineGlRenderer renderer = glView != null ? glView.getEngineRenderer() : null;
        return renderer != null ? renderer.getDemo() : null;
    }

    private void applyImmersiveMode() {
        // Sticky immersive: hide bars; a swipe reveals them transiently.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            // Prefer the controller API when available.
            androidx_Compat();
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

    private void androidx_Compat() {
        // No AndroidX in this project; replicate the controller call reflectively-free via decor flags.
        // On R+ the deprecated path is ignored, so use WindowInsetsController through the platform API.
        android.view.WindowInsetsController controller = getWindow().getDecorView().getWindowInsetsController();
        if (controller != null) {
            controller.hide(android.view.WindowInsets.Type.systemBars());
            controller.setSystemBarsBehavior(
                    android.view.WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        }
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
}
