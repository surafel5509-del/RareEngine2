package com.unitymobile.app.demos;

import com.unitymobile.engine.scene.Scene;

import java.util.function.Supplier;

/**
 * Everything the demo shell needs to run a scene: the built scene, the initial orbit
 * rig, an optional tap handler and an optional dynamic HUD label supplier.
 */
public final class DemoScene {

    public final String id;
    public final String title;
    public final String subtitle;
    public final Scene scene;
    public final OrbitCamera orbit;

    /** Invoked on a tap in the GL view (may be null). */
    public Runnable onTap;

    /** Dynamic line for the HUD (e.g. current robot mode). May be null → static hint shown. */
    public Supplier<String> hudLabel;

    public DemoScene(String id, String title, String subtitle, Scene scene, OrbitCamera orbit) {
        this.id = id;
        this.title = title;
        this.subtitle = subtitle;
        this.scene = scene;
        this.orbit = orbit;
    }
}
