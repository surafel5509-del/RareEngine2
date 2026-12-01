package com.unitymobile.app;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;

import com.unitymobile.app.R;
import com.unitymobile.app.demos.DemoSceneFactory;

/**
 * Unity Mobile hub — the editor-style launcher. Cards open the bundled demo scenes
 * in the fullscreen GL shell; bottom bar routes to Settings and About.
 */
public class MainMenuActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        View cardShowcase = findViewById(R.id.cardShowcase);
        View cardMaterials = findViewById(R.id.cardMaterials);
        View cardRobot = findViewById(R.id.cardRobot);
        View cardEditor = findViewById(R.id.cardEditor);

        cardEditor.setOnClickListener(v -> startActivity(new Intent(this, EditorActivity.class)));
        cardShowcase.setOnClickListener(v -> openDemo(DemoSceneFactory.SHOWCASE));
        cardMaterials.setOnClickListener(v -> openDemo(DemoSceneFactory.MATERIALS));
        cardRobot.setOnClickListener(v -> openDemo(DemoSceneFactory.ROBOT));

        Button settings = findViewById(R.id.buttonSettings);
        settings.setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class)));

        Button about = findViewById(R.id.buttonAbout);
        about.setOnClickListener(v -> startActivity(new Intent(this, AboutActivity.class)));
    }

    private void openDemo(String demoId) {
        Intent intent = new Intent(this, EngineDemoActivity.class);
        intent.putExtra(EngineDemoActivity.EXTRA_DEMO_ID, demoId);
        startActivity(intent);
    }
}
