package com.unitymobile.engine.graphics;

import com.unitymobile.engine.math.Vector3;

import java.util.ArrayList;
import java.util.List;

/**
 * Built-in procedural primitives — zero external assets required.
 *
 * <p>All meshes are indexed triangles with correct outward winding (counter-clockwise),
 * smooth normals and 0..1 UVs.</p>
 */
public final class PrimitiveFactory {

    private PrimitiveFactory() {
        // Static factory.
    }

    /** Axis-aligned unit cube (side length 1) centered on the origin. */
    public static Mesh createCube() {
        MeshBuilder b = new MeshBuilder();
        float h = 0.5f;
        // face: (normal, corners CCW looking from outside)
        float[][] faceNormals = {
                {0f, 0f, 1f}, {0f, 0f, -1f}, {0f, 1f, 0f}, {0f, -1f, 0f}, {1f, 0f, 0f}, {-1f, 0f, 0f}};
        float[][] faceCorners = {
                {-h, -h, h}, {h, -h, h}, {h, h, h}, {-h, h, h},          // +Z
                {h, -h, -h}, {-h, -h, -h}, {-h, h, -h}, {h, h, -h},      // -Z
                {-h, h, h}, {h, h, h}, {h, h, -h}, {-h, h, -h},          // +Y
                {-h, -h, -h}, {h, -h, -h}, {h, -h, h}, {-h, -h, h},      // -Y
                {h, -h, h}, {h, -h, -h}, {h, h, -h}, {h, h, h},          // +X
                {-h, -h, -h}, {-h, -h, h}, {-h, h, h}, {-h, h, -h}};     // -X
        float[][] uvs = {{0f, 0f}, {1f, 0f}, {1f, 1f}, {0f, 1f}};
        for (int f = 0; f < 6; f++) {
            int base = b.vertexCount();
            for (int c = 0; c < 4; c++) {
                b.vertex(faceCorners[f * 4 + c]);
                b.normal(faceNormals[f]);
                b.uv(uvs[c]);
            }
            b.triangle(base, base + 1, base + 2);
            b.triangle(base, base + 2, base + 3);
        }
        return b.build();
    }

    /** Flat quad facing +Z, unit size, centered at origin. */
    public static Mesh createQuad() {
        MeshBuilder b = new MeshBuilder();
        b.vertex(-0.5f, -0.5f, 0f); b.normal(0f, 0f, 1f); b.uv(0f, 0f);
        b.vertex(0.5f, -0.5f, 0f);  b.normal(0f, 0f, 1f); b.uv(1f, 0f);
        b.vertex(0.5f, 0.5f, 0f);   b.normal(0f, 0f, 1f); b.uv(1f, 1f);
        b.vertex(-0.5f, 0.5f, 0f);  b.normal(0f, 0f, 1f); b.uv(0f, 1f);
        b.triangle(0, 1, 2);
        b.triangle(0, 2, 3);
        return b.build();
    }

    /** XZ-plane grid (unit size) facing +Y. {@code segments} per side, minimum 1. */
    public static Mesh createPlane(int segments) {
        int n = Math.max(1, segments);
        MeshBuilder b = new MeshBuilder();
        for (int zRow = 0; zRow <= n; zRow++) {
            for (int xCol = 0; xCol <= n; xCol++) {
                float u = xCol / (float) n;
                float v = zRow / (float) n;
                b.vertex(u - 0.5f, 0f, v - 0.5f);
                b.normal(0f, 1f, 0f);
                b.uv(u, v);
            }
        }
        int row = n + 1;
        for (int zRow = 0; zRow < n; zRow++) {
            for (int xCol = 0; xCol < n; xCol++) {
                int i = zRow * row + xCol;
                // Winding for +Y facing (CCW seen from above).
                b.triangle(i, i + row, i + 1);
                b.triangle(i + 1, i + row, i + row + 1);
            }
        }
        return b.build();
    }

    /** Lat-long sphere. {@code radius} in world units. */
    public static Mesh createSphere(float radius, int rings, int segments) {
        int lat = Math.max(3, rings);
        int lon = Math.max(4, segments);
        MeshBuilder b = new MeshBuilder();
        for (int ring = 0; ring <= lat; ring++) {
            float phi = (float) (Math.PI * ring / lat); // 0..pi
            float sinPhi = (float) Math.sin(phi);
            float cosPhi = (float) Math.cos(phi);
            for (int seg = 0; seg <= lon; seg++) {
                float theta = (float) (2.0 * Math.PI * seg / lon);
                float x = sinPhi * (float) Math.cos(theta);
                float y = cosPhi;
                float z = sinPhi * (float) Math.sin(theta);
                b.vertex(x * radius, y * radius, z * radius);
                b.normal(x, y, z);
                b.uv(seg / (float) lon, ring / (float) lat);
            }
        }
        int row = lon + 1;
        for (int ring = 0; ring < lat; ring++) {
            for (int seg = 0; seg < lon; seg++) {
                int i = ring * row + seg;
                b.triangle(i, i + 1, i + row);
                b.triangle(i + 1, i + row + 1, i + row);
            }
        }
        return b.build();
    }

    /** UV sphere with sensible defaults (24×16). */
    public static Mesh createSphere(float radius) {
        return createSphere(radius, 16, 24);
    }

    /** Cylinder along Y, centered at origin. Includes top and bottom caps. */
    public static Mesh createCylinder(float radius, float height, int segments) {
        int n = Math.max(6, segments);
        float half = height * 0.5f;
        MeshBuilder b = new MeshBuilder();

        // Side wall — two vertices per ring end (duplicated for clean UVs).
        for (int i = 0; i <= n; i++) {
            float theta = (float) (2.0 * Math.PI * i / n);
            float x = (float) Math.cos(theta);
            float z = (float) Math.sin(theta);
            float u = i / (float) n;
            b.vertex(x * radius, -half, z * radius); b.normal(x, 0f, z); b.uv(u, 0f);
            b.vertex(x * radius, half, z * radius);  b.normal(x, 0f, z); b.uv(u, 1f);
        }
        for (int i = 0; i < n; i++) {
            int bottom = i * 2;
            int top = bottom + 1;
            int nextBottom = bottom + 2;
            int nextTop = bottom + 3;
            b.triangle(bottom, top, nextBottom);
            b.triangle(top, nextTop, nextBottom);
        }

        // Caps — fan around a center vertex.
        addCap(b, radius, half, n, true);
        addCap(b, radius, -half, n, false);
        return b.build();
    }

    /** Capsule along Y, centered at origin (cylinder + hemisphere ends). */
    public static Mesh createCapsule(float radius, float cylinderHeight, int ringsPerCap, int segments) {
        int lat = Math.max(2, ringsPerCap);
        int lon = Math.max(6, segments);
        float halfCyl = Math.max(0f, cylinderHeight) * 0.5f;
        MeshBuilder b = new MeshBuilder();

        // Surface profile, bottom pole -> top pole:
        //   1) bottom hemisphere (pole -> equator at y = -halfCyl)
        //   2) top hemisphere (equator at y = +halfCyl -> pole); the straight wall
        //      spans the two equator rings automatically as one quad strip.
        List<float[]> profile = new ArrayList<>(); // {y, ringRadius, normalY}
        for (int i = 0; i <= lat; i++) {
            double theta = (Math.PI / 2.0) * (i / (double) lat);
            float y = -halfCyl - radius * (float) Math.cos(theta);
            profile.add(new float[]{y, radius * (float) Math.sin(theta), -(float) Math.cos(theta)});
        }
        for (int i = 0; i <= lat; i++) {
            double theta = (Math.PI / 2.0) * (1.0 - i / (double) lat);
            float y = halfCyl + radius * (float) Math.cos(theta);
            profile.add(new float[]{y, radius * (float) Math.sin(theta), (float) Math.cos(theta)});
        }

        int totalRows = profile.size();
        for (int row = 0; row < totalRows; row++) {
            float[] rp = profile.get(row);
            float y = rp[0];
            float ringRadius = rp[1];
            float ny = rp[2];
            float xzFactor = (float) Math.sqrt(Math.max(0f, 1f - ny * ny)); // length of the XZ normal component
            for (int seg = 0; seg <= lon; seg++) {
                float theta = (float) (2.0 * Math.PI * seg / lon);
                float x = (float) Math.cos(theta);
                float z = (float) Math.sin(theta);
                b.vertex(x * ringRadius, y, z * ringRadius);
                if (ringRadius < 1e-6f) {
                    b.normal(0f, ny >= 0f ? 1f : -1f, 0f);
                } else {
                    b.normal(x * xzFactor, ny, z * xzFactor);
                }
                b.uv(seg / (float) lon, row / (float) (totalRows - 1));
            }
        }
        int rowStride = lon + 1;
        for (int row = 0; row < totalRows - 1; row++) {
            for (int seg = 0; seg < lon; seg++) {
                int i = row * rowStride + seg;
                b.triangle(i, i + 1, i + rowStride);
                b.triangle(i + 1, i + rowStride + 1, i + rowStride);
            }
        }
        return b.build();
    }

    private static void addCap(MeshBuilder b, float radius, float y, int segments, boolean top) {
        int n = segments;
        int center = b.vertexCount();
        b.vertex(0f, y, 0f);
        b.normal(0f, top ? 1f : -1f, 0f);
        b.uv(0.5f, 0.5f);
        int ringStart = b.vertexCount();
        for (int i = 0; i <= n; i++) {
            float theta = (float) (2.0 * Math.PI * i / n);
            float x = (float) Math.cos(theta);
            float z = (float) Math.sin(theta);
            b.vertex(x * radius, y, z * radius);
            b.normal(0f, top ? 1f : -1f, 0f);
            b.uv(0.5f + x * 0.5f, 0.5f + z * 0.5f);
        }
        for (int i = 0; i < n; i++) {
            if (top) {
                // CCW seen from +Y.
                b.triangle(center, ringStart + i + 1, ringStart + i);
            } else {
                b.triangle(center, ringStart + i, ringStart + i + 1);
            }
        }
    }

    /** Icosphere-style rounded rock, handy for environment dressing. */
    public static Mesh createRock(float radius, int seed) {
        Mesh mesh = createSphere(radius, 12, 18);
        java.util.Random rng = new java.util.Random(seed);
        float[] v = mesh.getVertices();
        for (int i = 0; i < v.length; i += 3) {
            float jitter = 0.85f + rng.nextFloat() * 0.3f;
            v[i] *= jitter;
            v[i + 1] *= jitter;
            v[i + 2] *= jitter;
        }
        mesh.setVertices(v);
        mesh.recalculateNormals();
        return mesh;
    }

    // ------------------------------------------------------------------
    // MeshBuilder
    // ------------------------------------------------------------------

    /** Small helper accumulator for indexed meshes. */
    public static final class MeshBuilder {
        private final List<Float> vertices = new ArrayList<>();
        private final List<Float> normals = new ArrayList<>();
        private final List<Float> uvs = new ArrayList<>();
        private final List<Integer> indices = new ArrayList<>();

        int vertexCount() {
            return vertices.size() / 3;
        }

        void vertex(float x, float y, float z) {
            vertices.add(x);
            vertices.add(y);
            vertices.add(z);
        }

        void vertex(float[] xyz) {
            vertex(xyz[0], xyz[1], xyz[2]);
        }

        void normal(float x, float y, float z) {
            normals.add(x);
            normals.add(y);
            normals.add(z);
        }

        void normal(float[] xyz) {
            normal(xyz[0], xyz[1], xyz[2]);
        }

        void uv(float u, float v) {
            uvs.add(u);
            uvs.add(v);
        }

        void uv(float[] uv) {
            uv(uv[0], uv[1]);
        }

        void triangle(int a, int b, int c) {
            indices.add(a);
            indices.add(b);
            indices.add(c);
        }

        public Mesh build() {
            Mesh mesh = new Mesh();
            mesh.setVertices(toFloatArray(vertices));
            if (!normals.isEmpty()) {
                mesh.setNormals(toFloatArray(normals));
            } else {
                mesh.recalculateNormals();
            }
            if (!uvs.isEmpty()) {
                mesh.setUvs(toFloatArray(uvs));
            }
            mesh.setIndices(toIntArray(indices));
            mesh.setSingleSubMesh();
            mesh.recalculateBounds();
            return mesh;
        }

        private static float[] toFloatArray(List<Float> list) {
            float[] out = new float[list.size()];
            for (int i = 0; i < list.size(); i++) {
                out[i] = list.get(i);
            }
            return out;
        }

        private static int[] toIntArray(List<Integer> list) {
            int[] out = new int[list.size()];
            for (int i = 0; i < list.size(); i++) {
                out[i] = list.get(i);
            }
            return out;
        }
    }
}
