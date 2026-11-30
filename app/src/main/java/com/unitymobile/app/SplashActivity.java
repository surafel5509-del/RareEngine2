package com.unitymobile.app;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.TextView;

import com.unitymobile.app.R;

/**
 * Branded cold-start surface: shows the Unity Mobile mark, wordmark and tagline while
 * a lightweight engine warm-up runs off the main thread, then routes to the hub.
 */
public class SplashActivity extends Activity {

    private static final long MIN_SHOW_MS = 1250L;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable routeToMenu = new Runnable() {
        @Override
        public void run() {
            Intent intent = new Intent(SplashActivity.this, MainMenuActivity.class);
            startActivity(intent);
            overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
            finish();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash);

        // Real (tiny) engine warm-up: touch the Engine facade & describe it. This also
        // preloads the engine classes so the first demo starts faster.
        Thread warmUp = new Thread(() -> {
            try {
                com.unitymobile.engine.util.Log.d("Splash", com.unitymobile.engine.Engine.describe());
                Class.forName("com.unitymobile.engine.scene.SceneManager");
                Class.forName("com.unitymobile.engine.animation.Animator");
                Class.forName("com.unitymobile.engine.graphics.PrimitiveFactory");
            } catch (Throwable ignored) {
                // Warm-up is best-effort; failures never block startup.
            }
        }, "um-engine-warmup");
        warmUp.setDaemon(true);
        warmUp.start();

        TextView status = findViewById(R.id.splashStatus);
        status.setText(R.string.splash_starting);

        handler.postDelayed(routeToMenu, MIN_SHOW_MS);
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(routeToMenu);
        super.onDestroy();
    }
}
