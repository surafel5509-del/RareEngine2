package com.unitymobile.engine.graphics;

import com.unitymobile.engine.math.Color;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * Rendering intent for a {@code MeshRenderer} draw call: which shader to use plus its
 * property set (floats, colors, textures). Equivalent to a Unity material asset.
 */
public class Material {

    private final String shaderName;
    private final Map<String, Float> floats = new HashMap<>();
    private final Map<String, Color> colors = new HashMap<>();
    private final Map<String, Texture2D> textures = new HashMap<>();

    public Material(String shaderName) {
        if (shaderName == null || shaderName.isEmpty()) {
            throw new IllegalArgumentException("shaderName must not be empty");
        }
        this.shaderName = shaderName;
    }

    public String getShaderName() {
        return shaderName;
    }

    // ------------------------------------------------------------------
    // Floats
    // ------------------------------------------------------------------

    public Material setFloat(String key, float value) {
        floats.put(key, value);
        return this;
    }

    public float getFloat(String key, float fallback) {
        Float v = floats.get(key);
        return v != null ? v : fallback;
    }

    public boolean hasFloat(String key) {
        return floats.containsKey(key);
    }

    // ------------------------------------------------------------------
    // Colors
    // ------------------------------------------------------------------

    public Material setColor(String key, Color value) {
        if (value != null) {
            colors.put(key, value);
        }
        return this;
    }

    public Color getColor(String key, Color fallback) {
        Color v = colors.get(key);
        return v != null ? v : fallback;
    }

    public boolean hasColor(String key) {
        return colors.containsKey(key);
    }

    // ------------------------------------------------------------------
    // Textures
    // ------------------------------------------------------------------

    public Material setTexture(String key, Texture2D texture) {
        if (texture != null) {
            textures.put(key, texture);
        }
        return this;
    }

    public Texture2D getTexture(String key) {
        return textures.get(key);
    }

    public boolean hasTexture(String key) {
        return textures.get(key) != null;
    }

    /** Texture-slot names in stable (sorted) order — used by the renderer for binding. */
    public Set<String> getTextureSlots() {
        return new java.util.TreeSet<>(textures.keySet());
    }

    /** Deep-ish copy — property maps are cloned, textures are shared. */
    public Material copy() {
        Material clone = new Material(shaderName);
        clone.floats.putAll(floats);
        clone.colors.putAll(colors);
        clone.textures.putAll(textures);
        return clone;
    }

    /** Standard lit material: white albedo, moderate shininess. */
    public static Material createLit(Color albedo) {
        return new Material(Shader.LIT)
                .setColor("uAlbedoColor", albedo != null ? albedo : Color.WHITE)
                .setFloat("uShininess", 48f)
                .setFloat("uSpecularStrength", 0.5f)
                .setFloat("uAmbientStrength", 1f);
    }

    /** Lit material bound to a base-color texture (uses the texture's albedo, tintable). */
    public static Material createLitTextured(Color tint, Texture2D albedo, float shininess) {
        return new Material(Shader.LIT)
                .setColor("uAlbedoColor", tint != null ? tint : Color.WHITE)
                .setTexture("uAlbedoTex", albedo)
                .setFloat("uShininess", shininess)
                .setFloat("uSpecularStrength", 0.4f)
                .setFloat("uUseAlbedoTexture", 1f)
                .setFloat("uAmbientStrength", 1f);
    }

    /** Unlit material — ignores lights, renders raw color/texture. */
    public static Material createUnlit(Color albedo) {
        return new Material(Shader.UNLIT)
                .setColor("uAlbedoColor", albedo != null ? albedo : Color.WHITE);
    }

    /** Transparent unlit material for UI-like geometry in 3D (e.g. contact shadow decals). */
    public static Material createUnlitTransparent(Texture2D texture) {
        return new Material(Shader.UNLIT)
                .setColor("uAlbedoColor", Color.WHITE)
                .setTexture("uAlbedoTex", texture)
                .setFloat("uUseAlbedoTexture", 1f)
                .setFloat("uAlphaBlend", 1f);
    }
}
