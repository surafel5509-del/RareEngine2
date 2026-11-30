package com.unitymobile.engine.graphics;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Shelf-packing texture atlas builder. Packs named rectangles into a single
 * power-of-two canvas (best-effort, tallest-first heuristics) — ideal for UI icons
 * and tile sets baked at build time by the host tools.
 */
public final class TextureAtlas {

    private TextureAtlas() {
        // Static tool.
    }

    /** A rectangle to pack into the atlas. */
    public static final class Region {
        public final String name;
        public final int width;
        public final int height;

        public Region(String name, int width, int height) {
            if (name == null || name.isEmpty()) {
                throw new IllegalArgumentException("Region name required");
            }
            if (width <= 0 || height <= 0) {
                throw new IllegalArgumentException("Region dimensions must be positive: " + name);
            }
            this.name = name;
            this.width = width;
            this.height = height;
        }
    }

    /** Placement result for one region. */
    public static final class Entry {
        public final String name;
        public final int x;
        public final int y;
        public final int width;
        public final int height;

        Entry(String name, int x, int y, int width, int height) {
            this.name = name;
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
        }

        /** Normalized UV sub-rectangle (u0, v0, u1, v1). */
        public float[] uvRect(int atlasWidth, int atlasHeight) {
            return new float[]{
                    x / (float) atlasWidth,
                    y / (float) atlasHeight,
                    (x + width) / (float) atlasWidth,
                    (y + height) / (float) atlasHeight};
        }
    }

    /** Result of a pack operation. */
    public static final class PackResult {
        public final int width;
        public final int height;
        /** name → placement. */
        public final Map<String, Entry> entries;

        PackResult(int width, int height, Map<String, Entry> entries) {
            this.width = width;
            this.height = height;
            this.entries = java.util.Collections.unmodifiableMap(entries);
        }
    }

    /**
     * Pack {@code regions} into a power-of-two square no larger than {@code maxSize}.
     * Padding (transparent border) of {@code padding} pixels is added around each region
     * to fight bilinear bleeding; pass 0 for tight packing.
     *
     * @throws IllegalArgumentException when the regions cannot fit within {@code maxSize}
     */
    public static PackResult pack(List<Region> regions, int maxSize, int padding) {
        if (regions == null || regions.isEmpty()) {
            throw new IllegalArgumentException("Nothing to pack");
        }
        int pad = Math.max(0, padding);

        List<Region> sorted = new ArrayList<>(regions);
        sorted.sort(Comparator.comparingInt((Region r) -> r.height).reversed());

        for (int canvas = 64; canvas <= maxSize; canvas <<= 1) {
            Map<String, Entry> placed = tryPack(sorted, canvas, canvas, pad);
            if (placed != null) {
                return new PackResult(canvas, canvas, placed);
            }
        }
        throw new IllegalArgumentException(
                "Atlas regions do not fit in " + maxSize + "x" + maxSize + " (" + regions.size() + " regions)");
    }

    /** Convenience: pack with default 2px padding and 2048px cap. */
    public static PackResult pack(List<Region> regions) {
        return pack(regions, 2048, 2);
    }

    private static Map<String, Entry> tryPack(List<Region> sortedByHeightDesc, int canvasW, int canvasH, int pad) {
        Map<String, Entry> placed = new HashMap<>();
        int shelfX = 0, shelfY = 0, shelfHeight = 0;

        for (Region region : sortedByHeightDesc) {
            int w = region.width + pad * 2;
            int h = region.height + pad * 2;

            if (w > canvasW || h > canvasH) {
                return null; // Never fits this canvas.
            }

            if (shelfX + w > canvasW) {
                // Next shelf.
                shelfY += shelfHeight;
                shelfX = 0;
                shelfHeight = 0;
            }
            if (shelfY + h > canvasH) {
                return null; // Out of vertical room.
            }

            placed.put(region.name, new Entry(region.name, shelfX + pad, shelfY + pad, region.width, region.height));
            shelfX += w;
            shelfHeight = Math.max(shelfHeight, h);
        }
        return placed;
    }
}
