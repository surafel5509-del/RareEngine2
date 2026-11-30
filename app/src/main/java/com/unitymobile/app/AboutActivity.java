package com.unitymobile.app;

import android.app.Activity;
import android.os.Bundle;
import android.widget.ImageButton;
import android.widget.TextView;

import com.unitymobile.app.R;

import java.util.Locale;

/**
 * About / diagnostics: engine identity, build facts, module map and licenses.
 */
public class AboutActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_about);

        ImageButton back = findViewById(R.id.buttonBack);
        back.setOnClickListener(v -> finish());

        TextView diagnostics = findViewById(R.id.textDiagnostics);
        diagnostics.setText(buildDiagnostics());
    }

    private String buildDiagnostics() {
        String describe = com.unitymobile.engine.Engine.describe();
        long freeMb = -1L;
        try {
            java.io.File external = getExternalCacheDir();
            if (external != null) {
                freeMb = external.getUsableSpace() / (1024 * 1024);
            }
        } catch (SecurityException ignored) {
            // best effort
        }
        StringBuilder sb = new StringBuilder();
        sb.append(describe).append('\n');
        sb.append(String.format(Locale.US,
                "API level %d · %s · modules: engine-core, app\n",
                com.unitymobile.engine.Engine.API_LEVEL,
                com.unitymobile.engine.Engine.RENDER_API));
        sb.append("GLSL profile: ES 3.00 · shaders: UnityMobile/Lit, LitSkinned, Unlit, Sky\n");
        sb.append(String.format(Locale.US, "Device: %s %s (sdk %d)\n",
                android.os.Build.MANUFACTURER, android.os.Build.MODEL, android.os.Build.VERSION.SDK_INT));
        if (freeMb >= 0) {
            sb.append(String.format(Locale.US, "External cache free: %d MB\n", freeMb));
        }
        sb.append("Scenes bundled: showcase · materials · robot");
        return sb.toString();
    }
}
