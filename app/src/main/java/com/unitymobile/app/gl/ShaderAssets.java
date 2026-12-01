package com.unitymobile.app.gl;

import android.content.Context;
import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

/** Loads GLSL source text from the APK's assets directory. */
public final class ShaderAssets {

    private static final String TAG = "ShaderAssets";
    private static final String SHADER_DIR = "shaders/";

    private ShaderAssets() {
        // Static helper.
    }

    /** Read {@code assets/shaders/<name>} as a UTF-8 string. */
    public static String load(Context context, String name) {
        try (InputStream stream = context.getAssets().open(SHADER_DIR + name)) {
            ByteArrayOutputStream buffer = new ByteArrayOutputStream(4096);
            byte[] chunk = new byte[2048];
            int read;
            while ((read = stream.read(chunk)) != -1) {
                buffer.write(chunk, 0, read);
            }
            return buffer.toString(StandardCharsets.UTF_8.name());
        } catch (IOException e) {
            // Fail fast with context — a missing shader is an unrecoverable build bug.
            throw new UncheckedIOException("Missing shader asset: " + SHADER_DIR + name, e);
        }
    }

    /** Non-fatal existence probe used by the diagnostics screen. */
    public static boolean exists(Context context, String name) {
        try (InputStream stream = context.getAssets().open(SHADER_DIR + name)) {
            return stream.available() > 0;
        } catch (IOException e) {
            Log.w(TAG, "Shader not found: " + SHADER_DIR + name, e);
            return false;
        }
    }
}
