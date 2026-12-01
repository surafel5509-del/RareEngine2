package com.unitymobile.app.gl;

import android.opengl.GLES30;
import com.unitymobile.engine.graphics.Texture2D;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * Uploads engine {@link Texture2D} assets to the GPU. Mip chains produced by the engine
 * ({@link Texture2D#generateMipmaps()}) are uploaded level by level.
 */
public final class GlTexture {

    private GlTexture() {
        // Static helpers.
    }

    /** Create a GPU texture for the given engine texture. Caller owns the handle. */
    public static int upload(Texture2D texture) {
        int[] id = {0};
        GLES30.glGenTextures(1, id, 0);
        int handle = id[0];
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, handle);

        // Base level.
        byte[] base = texture.getPixels();
        ByteBuffer baseBuffer = ByteBuffer.allocateDirect(base.length).order(ByteOrder.nativeOrder());
        baseBuffer.put(base);
        baseBuffer.position(0);
        GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA,
                texture.getWidth(), texture.getHeight(), 0,
                GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, baseBuffer);

        // Mip levels (level i+1 = first array entry).
        byte[][] mips = texture.getMipmapLevels();
        int level = 1;
        int width = Math.max(1, texture.getWidth());
        int height = Math.max(1, texture.getHeight());
        for (byte[] mip : mips) {
            width = Math.max(1, width / 2);
            height = Math.max(1, height / 2);
            ByteBuffer mipBuffer = ByteBuffer.allocateDirect(mip.length).order(ByteOrder.nativeOrder());
            mipBuffer.put(mip);
            mipBuffer.position(0);
            GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, level, GLES30.GL_RGBA,
                    width, height, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, mipBuffer);
            level++;
        }

        boolean hasMips = mips.length > 0;
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, minFilter(texture, hasMips));
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER,
                texture.getFilterMode() == Texture2D.FilterMode.Point ? GLES30.GL_NEAREST : GLES30.GL_LINEAR);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, wrap(texture.getWrapMode()));
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, wrap(texture.getWrapMode()));

        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0);
        return handle;
    }

    private static int minFilter(Texture2D texture, boolean hasMips) {
        switch (texture.getFilterMode()) {
            case Point:
                return GLES30.GL_NEAREST;
            case Bilinear:
                return GLES30.GL_LINEAR;
            case Trilinear:
            default:
                return hasMips ? GLES30.GL_LINEAR_MIPMAP_LINEAR : GLES30.GL_LINEAR;
        }
    }

    private static int wrap(Texture2D.WrapMode mode) {
        switch (mode) {
            case Clamp:
                return GLES30.GL_CLAMP_TO_EDGE;
            case Mirror:
                return GLES30.GL_MIRRORED_REPEAT;
            case Repeat:
            default:
                return GLES30.GL_REPEAT;
        }
    }

    public static void delete(int handle) {
        if (handle != 0) {
            GLES30.glDeleteTextures(1, new int[]{handle}, 0);
        }
    }
}
