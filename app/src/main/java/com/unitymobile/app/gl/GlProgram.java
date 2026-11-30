package com.unitymobile.app.gl;

import android.opengl.GLES30;
import android.util.Log;

/**
 * Compiles and links a GLSL ES 3.00 program and caches uniform locations
 * (uniform lookups are expensive — never do them per frame).
 */
public final class GlProgram {

    private static final String TAG = "GlProgram";

    private final int program;
    private final java.util.Map<String, Integer> uniformCache = new java.util.HashMap<>();

    private GlProgram(int program) {
        this.program = program;
    }

    public static GlProgram fromSource(String vertexSource, String fragmentSource) {
        int vertex = compile(GLES30.GL_VERTEX_SHADER, vertexSource, "vertex");
        int fragment = compile(GLES30.GL_FRAGMENT_SHADER, fragmentSource, "fragment");

        int program = GLES30.glCreateProgram();
        GLES30.glAttachShader(program, vertex);
        GLES30.glAttachShader(program, fragment);
        GLES30.glLinkProgram(program);

        int[] status = new int[1];
        GLES30.glGetProgramiv(program, GLES30.GL_LINK_STATUS, status, 0);
        if (status[0] != GLES30.GL_TRUE) {
            String log = GLES30.glGetProgramInfoLog(program);
            GLES30.glDeleteProgram(program);
            GLES30.glDeleteShader(vertex);
            GLES30.glDeleteShader(fragment);
            throw new IllegalStateException("Shader link failed:\n" + log);
        }
        // Shaders are baked into the program now.
        GLES30.glDeleteShader(vertex);
        GLES30.glDeleteShader(fragment);
        return new GlProgram(program);
    }

    private static int compile(int type, String source, String label) {
        int shader = GLES30.glCreateShader(type);
        GLES30.glShaderSource(shader, source);
        GLES30.glCompileShader(shader);
        int[] status = new int[1];
        GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, status, 0);
        if (status[0] != GLES30.GL_TRUE) {
            String log = GLES30.glGetShaderInfoLog(shader);
            StringBuilder numbered = new StringBuilder();
            String[] lines = source.split("\n");
            for (int i = 0; i < lines.length; i++) {
                numbered.append(String.format("%3d | %s\n", i + 1, lines[i]));
            }
            GLES30.glDeleteShader(shader);
            throw new IllegalStateException(label + " shader compile failed:\n" + log + "\nSource:\n" + numbered);
        }
        return shader;
    }

    public void use() {
        GLES30.glUseProgram(program);
    }

    public void delete() {
        uniformCache.clear();
        GLES30.glDeleteProgram(program);
    }

    public int getHandle() {
        return program;
    }

    public int uniform(String name) {
        Integer cached = uniformCache.get(name);
        if (cached != null) {
            return cached;
        }
        int location = GLES30.glGetUniformLocation(program, name);
        if (location == -1) {
            Log.v(TAG, "Uniform '" + name + "' not active in program " + program + " (optimized out?)");
        }
        uniformCache.put(name, location);
        return location;
    }

    public void setMatrix4(String name, float[] matrix16) {
        int location = uniform(name);
        if (location >= 0) {
            GLES30.glUniformMatrix4fv(location, 1, false, matrix16, 0);
        }
    }

    public void setMatrix3(String name, float[] matrix9) {
        int location = uniform(name);
        if (location >= 0) {
            GLES30.glUniformMatrix3fv(location, 1, false, matrix9, 0);
        }
    }

    public void setVec3(String name, float x, float y, float z) {
        int location = uniform(name);
        if (location >= 0) {
            GLES30.glUniform3f(location, x, y, z);
        }
    }

    public void setVec4(String name, float x, float y, float z, float w) {
        int location = uniform(name);
        if (location >= 0) {
            GLES30.glUniform4f(location, x, y, z, w);
        }
    }

    public void setColor(String name, com.unitymobile.engine.math.Color color) {
        setVec4(name, color.r, color.g, color.b, color.a);
    }

    public void setFloat(String name, float value) {
        int location = uniform(name);
        if (location >= 0) {
            GLES30.glUniform1f(location, value);
        }
    }

    public void setInt(String name, int value) {
        int location = uniform(name);
        if (location >= 0) {
            GLES30.glUniform1i(location, value);
        }
    }

    /** Bind a texture unit to a sampler uniform. */
    public void setTexture(String name, int unit) {
        setInt(name, unit);
    }
}
