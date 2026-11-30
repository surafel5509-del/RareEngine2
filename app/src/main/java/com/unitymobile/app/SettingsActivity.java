package com.unitymobile.app;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageButton;
import android.widget.Switch;
import android.widget.Toast;

import com.unitymobile.app.R;

import java.io.File;

/**
 * Settings surface: rendering quality, perf overlay, orbit direction, crash-log storage
 * and an engine info section. All toggles persist to {@link Prefs#NAME}.
 */
public class SettingsActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        SharedPreferences prefs = getSharedPreferences(Prefs.NAME, MODE_PRIVATE);

        ImageButton back = findViewById(R.id.buttonBack);
        back.setOnClickListener(v -> finish());

        Switch msaa = findViewById(R.id.switchMsaa);
        Switch fps = findViewById(R.id.switchFps);
        Switch invert = findViewById(R.id.switchInvert);

        msaa.setChecked(prefs.getBoolean(Prefs.MSAA, true));
        fps.setChecked(prefs.getBoolean(Prefs.SHOW_FPS, true));
        invert.setChecked(prefs.getBoolean(Prefs.INVERT_ORBIT, false));

        msaa.setOnCheckedChangeListener((button, checked) ->
                prefs.edit().putBoolean(Prefs.MSAA, checked).apply());
        fps.setOnCheckedChangeListener((button, checked) ->
                prefs.edit().putBoolean(Prefs.SHOW_FPS, checked).apply());
        invert.setOnCheckedChangeListener((button, checked) ->
                prefs.edit().putBoolean(Prefs.INVERT_ORBIT, checked).apply());

        View clearCrash = findViewById(R.id.rowClearCrash);
        clearCrash.setOnClickListener(v -> {
            int deleted = clearCrashLogs();
            Toast.makeText(this,
                    deleted > 0 ? getString(R.string.settings_clear_done) + " (" + deleted + ")"
                            : getString(R.string.settings_clear_done),
                    Toast.LENGTH_SHORT).show();
        });

        View about = findViewById(R.id.rowAbout);
        about.setOnClickListener(v -> startActivity(new Intent(this, AboutActivity.class)));
    }

    private int clearCrashLogs() {
        int count = 0;
        try {
            File external = getExternalCacheDir();
            if (external != null) {
                count += deleteDir(new File(external, "crash"));
            }
            count += deleteDir(new File(getCacheDir(), "crash"));
        } catch (SecurityException ignored) {
            // Best effort — a revoked storage grant simply skips deletion.
        }
        return count;
    }

    private static int deleteDir(File dir) {
        int count = 0;
        if (!dir.exists()) {
            return 0;
        }
        File[] files = dir.listFiles();
        if (files != null) {
            for (File file : files) {
                if (file.isDirectory()) {
                    count += deleteDir(file);
                } else if (file.delete()) {
                    count++;
                }
            }
        }
        //noinspection ResultOfMethodCallIgnored
        dir.delete();
        return count;
    }
}
