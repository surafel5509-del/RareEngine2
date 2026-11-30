package com.unitymobile.engine.graphics;

import com.unitymobile.engine.math.Color;

import java.util.Arrays;

/**
 * CPU-side texture asset: RGBA8 pixels plus sampling state and an optional mip chain.
 *
 * <p>Hosts upload {@link #getPixels()} and {@link #getMipmapLevels()} to the GPU.
 * Generate mipmaps (recommended for anything minified) with {@link #generateMipmaps()}.</p>
 */
public class Texture2D {

    public enum FilterMode { Point, Bilinear, Trilinear }

    public enum WrapMode { Repeat, Clamp, Mirror }

    /** Mip levels below the base image (level 0 = base, stored separately). */
    private byte[][] mipLevels = new byte[0][];

    private byte[] pixels;
    private int width;
    private int height;
    private FilterMode filterMode = FilterMode.Trilinear;
    private WrapMode wrapMode = WrapMode.Repeat;
    private int anisotropicLevel = 1;

    public Texture2D(int width, int height) {
        if (width <= 0 || height <= 0) {
            throw new IllegalArgumentException("Texture dimensions must be positive, got " + width + "x" + height);
        }
        this.width = width;
        this.height = height;
        this.pixels = new byte[width * height * 4];
    }

    // ------------------------------------------------------------------
    // Pixel access
    // ------------------------------------------------------------------

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    /** Defensive copy of the base-level RGBA8 pixels. */
    public byte[] getPixels() {
        return pixels.clone();
    }

    /** Replace base-level pixels (must be exactly width*height*4 bytes). Clears mipmaps. */
    public void setPixels(byte[] rgba) {
        if (rgba == null || rgba.length != width * height * 4) {
            throw new IllegalArgumentException("Pixel buffer must be exactly width*height*4 bytes");
        }
        System.arraycopy(rgba, 0, this.pixels, 0, rgba.length);
        this.mipLevels = new byte[0][];
    }

    /** Fill a solid color (all pixels). */
    public void fill(Color color) {
        int r = Math.round(Mathf2.clamp01(color.r) * 255f);
        int g = Math.round(Mathf2.clamp01(color.g) * 255f);
        int b = Math.round(Mathf2.clamp01(color.b) * 255f);
        int a = Math.round(Mathf2.clamp01(color.a) * 255f);
        for (int i = 0; i < pixels.length; i += 4) {
            pixels[i] = (byte) r;
            pixels[i + 1] = (byte) g;
            pixels[i + 2] = (byte) b;
            pixels[i + 3] = (byte) a;
        }
        mipLevels = new byte[0][];
    }

    public void setPixel(int x, int y, Color color) {
        if (x < 0 || y < 0 || x >= width || y >= height) {
            return;
        }
        int i = (y * width + x) * 4;
        pixels[i] = (byte) Math.round(Mathf2.clamp01(color.r) * 255f);
        pixels[i + 1] = (byte) Math.round(Mathf2.clamp01(color.g) * 255f);
        pixels[i + 2] = (byte) Math.round(Mathf2.clamp01(color.b) * 255f);
        pixels[i + 3] = (byte) Math.round(Mathf2.clamp01(color.a) * 255f);
    }

    // ------------------------------------------------------------------
    // Mipmaps
    // ------------------------------------------------------------------

    /** Generate a full mip chain (box filter) down to 1×1. */
    public void generateMipmaps() {
        this.mipLevels = MipmapGenerator.generateChain(width, height, pixels, 0);
    }

    /** Generate at most {@code levels} mip levels (0 = full chain). */
    public void generateMipmaps(int levels) {
        this.mipLevels = MipmapGenerator.generateChain(width, height, pixels, levels);
    }

    /** Mip levels below the base level. */
    public byte[][] getMipmapLevels() {
        return Arrays.copyOf(mipLevels, mipLevels.length);
    }

    /** Total levels including the base image (1 when no mips were generated). */
    public int getMipmapCount() {
        return 1 + mipLevels.length;
    }

    public boolean hasMipmaps() {
        return mipLevels.length > 0;
    }

    // ------------------------------------------------------------------
    // Sampling state
    // ------------------------------------------------------------------

    public FilterMode getFilterMode() {
        return filterMode;
    }

    public void setFilterMode(FilterMode mode) {
        if (mode != null) {
            this.filterMode = mode;
        }
    }

    public WrapMode getWrapMode() {
        return wrapMode;
    }

    public void setWrapMode(WrapMode mode) {
        if (mode != null) {
            this.wrapMode = mode;
        }
    }

    public int getAnisotropicLevel() {
        return anisotropicLevel;
    }

    /** Anisotropic filtering clamp (host applies what the GPU supports). */
    public void setAnisotropicLevel(int level) {
        this.anisotropicLevel = Math.max(1, Math.min(16, level));
    }

    public boolean isPowerOfTwo() {
        return Mathf2.isPowerOfTwo(width) && Mathf2.isPowerOfTwo(height);
    }

    // ------------------------------------------------------------------
    // Procedural factories — always return power-of-two, generate no mips yet.
    // ------------------------------------------------------------------

    /** Checkerboard with {@code cells}×{@code cells} squares. */
    public static Texture2D checkerboard(int size, int cells, Color a, Color b) {
        Texture2D tex = new Texture2D(size, size);
        int squares = Math.max(1, cells);
        int cell = Math.max(1, size / squares);
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                boolean odd = (((x / cell) + (y / cell)) & 1) == 1;
                tex.setPixel(x, y, odd ? b : a);
            }
        }
        return tex;
    }

    /** Fine grid lines on a background — good for sci-fi panels and debug visuals. */
    public static Texture2D grid(int size, int cells, Color background, Color line, int lineWidth) {
        Texture2D tex = new Texture2D(size, size);
        tex.fill(background != null ? background : Color.BLACK);
        int squares = Math.max(1, cells);
        int cell = Math.max(1, size / squares);
        int w = Math.max(1, lineWidth);
        Color lineColor = line != null ? line : Color.WHITE;
        for (int i = 0; i <= squares; i++) {
            int at = Math.min(size - 1, i * cell);
            for (int k = 0; k < w; k++) {
                int o = at + k;
                if (o >= size) {
                    break;
                }
                for (int p = 0; p < size; p++) {
                    tex.setPixel(o, p, lineColor);
                    tex.setPixel(p, o, lineColor);
                }
            }
        }
        return tex;
    }

    /** Smooth gradient from {@code center} to {@code edge} (radial). */
    public static Texture2D radialGradient(int size, Color center, Color edge) {
        Texture2D tex = new Texture2D(size, size);
        float cx = (size - 1) * 0.5f;
        float cy = (size - 1) * 0.5f;
        float maxDist = (float) Math.sqrt(cx * cx + cy * cy);
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                float dx = x - cx, dy = y - cy;
                float t = Math.min(1f, (float) Math.sqrt(dx * dx + dy * dy) / maxDist);
                tex.setPixel(x, y, Color.lerp(center, edge, t));
            }
        }
        return tex;
    }

    /** Deterministic value noise (unit square lattice, bilinear) tinted between dark/light. */
    public static Texture2D noise(int size, long seed, Color dark, Color light, int cells) {
        Texture2D tex = new Texture2D(size, size);
        int lattice = Math.max(2, cells);
        java.util.Random rng = new java.util.Random(seed);
        float[][] grid = new float[lattice + 1][lattice + 1];
        for (int j = 0; j <= lattice; j++) {
            for (int i = 0; i <= lattice; i++) {
                grid[j][i] = rng.nextFloat();
            }
        }
        Color lo = dark != null ? dark : Color.BLACK;
        Color hi = light != null ? light : Color.WHITE;
        for (int y = 0; y < size; y++) {
            float gy = y * lattice / (float) size;
            int y0 = (int) gy;
            int y1 = Math.min(lattice, y0 + 1);
            float fy = smooth(gy - y0);
            for (int x = 0; x < size; x++) {
                float gx = x * lattice / (float) size;
                int x0 = (int) gx;
                int x1 = Math.min(lattice, x0 + 1);
                float fx = smooth(gx - x0);
                float v00 = grid[y0][x0], v10 = grid[y0][x1], v01 = grid[y1][x0], v11 = grid[y1][x1];
                float vx0 = v00 + (v10 - v00) * fx;
                float vx1 = v01 + (v11 - v01) * fx;
                float v = vx0 + (vx1 - vx0) * fy;
                tex.setPixel(x, y, Color.lerp(lo, hi, v));
            }
        }
        return tex;
    }

    private static float smooth(float t) {
        return t * t * (3f - 2f * t);
    }

    /** Internal clamp/power-of-two helpers (avoids leaking math into the public API surface). */
    static final class Mathf2 {
        static float clamp01(float v) {
            return Math.max(0f, Math.min(1f, v));
        }

        static boolean isPowerOfTwo(int v) {
            return v > 0 && (v & (v - 1)) == 0;
        }

        private Mathf2() {
        }
    }
}
