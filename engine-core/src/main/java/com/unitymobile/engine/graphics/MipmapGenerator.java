package com.unitymobile.engine.graphics;

import java.util.Arrays;

/**
 * Builds a full mip chain for an RGBA8 texture using a 2×2 box filter.
 * Input and output buffers are tightly packed (4 bytes per pixel).
 */
public final class MipmapGenerator {

    private MipmapGenerator() {
        // Static helpers.
    }

    /**
     * Downsample one level by half using a box filter (edge-clamped for odd sizes).
     *
     * @param width   source width in pixels (> 0)
     * @param height  source height in pixels (> 0)
     * @param rgba    source pixels, {@code width * height * 4} bytes
     * @return packed pixels of the next level, {@code max(1, width/2) * max(1, height/2) * 4} bytes
     */
    public static byte[] downsample(int width, int height, byte[] rgba) {
        if (width <= 0 || height <= 0 || rgba == null || rgba.length != width * height * 4) {
            throw new IllegalArgumentException("Invalid source buffer for " + width + "x" + height);
        }
        int newWidth = Math.max(1, width / 2);
        int newHeight = Math.max(1, height / 2);
        byte[] out = new byte[newWidth * newHeight * 4];
        for (int y = 0; y < newHeight; y++) {
            int srcY0 = Math.min(height - 1, y * 2);
            int srcY1 = Math.min(height - 1, y * 2 + 1);
            for (int x = 0; x < newWidth; x++) {
                int srcX0 = Math.min(width - 1, x * 2);
                int srcX1 = Math.min(width - 1, x * 2 + 1);
                int p00 = (srcY0 * width + srcX0) * 4;
                int p01 = (srcY0 * width + srcX1) * 4;
                int p10 = (srcY1 * width + srcX0) * 4;
                int p11 = (srcY1 * width + srcX1) * 4;
                int dst = (y * newWidth + x) * 4;
                for (int c = 0; c < 4; c++) {
                    int sum = (rgba[p00 + c] & 0xFF) + (rgba[p01 + c] & 0xFF)
                            + (rgba[p10 + c] & 0xFF) + (rgba[p11 + c] & 0xFF);
                    out[dst + c] = (byte) ((sum + 2) >> 2);
                }
            }
        }
        return out;
    }

    /**
     * Full chain of downsampled levels (level 0 = the source image itself is NOT
     * included). Chain ends at 1×1 or when {@code maxLevels} is reached; pass 0 for
     * "generate until 1×1".
     */
    public static byte[][] generateChain(int width, int height, byte[] rgba, int maxLevels) {
        byte[][] levels = new byte[0][];
        byte[] current = rgba;
        int w = width;
        int h = height;
        int generated = 0;
        while (w > 1 || h > 1) {
            if (maxLevels > 0 && generated >= maxLevels) {
                break;
            }
            byte[] next = downsample(w, h, current);
            levels = Arrays.copyOf(levels, levels.length + 1);
            levels[levels.length - 1] = next;
            current = next;
            w = Math.max(1, w / 2);
            h = Math.max(1, h / 2);
            generated++;
        }
        return levels;
    }
}
