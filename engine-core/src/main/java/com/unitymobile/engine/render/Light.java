package com.unitymobile.engine.render;

import com.unitymobile.engine.math.Color;
import com.unitymobile.engine.scene.Component;

/**
 * Scene light. Supports directional (sun/moon) and point sources.
 * The renderer consumes the highest-intensity directional light as the key light
 * and the first point light as the accent light (multi-light shading roadmap).
 */
public class Light extends Component {

    public enum LightType {
        DIRECTIONAL,
        POINT
    }

    private LightType type = LightType.DIRECTIONAL;
    private Color color = Color.WHITE;
    private float intensity = 1.0f;
    /** Point lights only — falloff radius in world units. */
    private float range = 10f;

    public LightType getType() {
        return type;
    }

    public void setType(LightType type) {
        this.type = type != null ? type : LightType.DIRECTIONAL;
    }

    public Color getColor() {
        return color;
    }

    public void setColor(Color color) {
        if (color != null) {
            this.color = color;
        }
    }

    public float getIntensity() {
        return intensity;
    }

    public void setIntensity(float intensity) {
        this.intensity = Math.max(0f, intensity);
    }

    public float getRange() {
        return range;
    }

    public void setRange(float range) {
        this.range = Math.max(0.01f, range);
    }
}
