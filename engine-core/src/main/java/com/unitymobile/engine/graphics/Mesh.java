package com.unitymobile.engine.graphics;

import com.unitymobile.engine.math.BoundingBox;
import com.unitymobile.engine.math.Vector3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Indexed triangle mesh with positions, normals, UVs, optional vertex colors and
 * optional skinning data (4 bone indices + 4 weights per vertex).
 *
 * <p>Buffers are stored as plain arrays; the host uploads them to the GPU on first
 * draw. {@link #recalculateNormals()} derives smooth normals from triangles when the
 * mesh was built without them (e.g. from an OBJ loader).</p>
 */
public class Mesh {

    /** Draw range within the index buffer, bound to one material slot. */
    public static final class SubMesh {
        public final int materialIndex;
        public final int indexStart;
        public final int indexCount;

        public SubMesh(int materialIndex, int indexStart, int indexCount) {
            this.materialIndex = materialIndex;
            this.indexStart = indexStart;
            this.indexCount = indexCount;
        }
    }

    private float[] vertices = new float[0];   // xyz, stride 3
    private float[] normals = new float[0];    // xyz, stride 3 (may be empty until recalc)
    private float[] uvs = new float[0];        // uv, stride 2 (optional)
    private float[] colors = new float[0];     // rgba, stride 4 (optional)
    private int[] indices = new int[0];        // unsigned short/int triangles
    private int[] boneIndices = new int[0];    // 4 per vertex (optional skinning)
    private float[] boneWeights = new float[0];// 4 per vertex (optional skinning)

    private final List<SubMesh> subMeshes = new ArrayList<>();
    private BoundingBox bounds = BoundingBox.empty();

    public Mesh() {
    }

    // ------------------------------------------------------------------
    // Buffers
    // ------------------------------------------------------------------

    public float[] getVertices() {
        return vertices.clone();
    }

    public float[] getNormals() {
        return normals.clone();
    }

    public float[] getUvs() {
        return uvs.clone();
    }

    public float[] getColors() {
        return colors.clone();
    }

    public int[] getIndices() {
        return indices.clone();
    }

    public int[] getBoneIndices() {
        return boneIndices.clone();
    }

    public float[] getBoneWeights() {
        return boneWeights.clone();
    }

    public int getVertexCount() {
        return vertices.length / 3;
    }

    public int getTriangleCount() {
        return indices.length / 3;
    }

    public void setVertices(float[] xyz) {
        if (xyz.length % 3 != 0) {
            throw new IllegalArgumentException("Vertex array must be tightly packed xyz, got " + xyz.length + " floats");
        }
        this.vertices = xyz.clone();
        recalculateBounds();
    }

    public void setVertices(List<Vector3> points) {
        float[] out = new float[points.size() * 3];
        for (int i = 0; i < points.size(); i++) {
            Vector3 p = points.get(i);
            out[i * 3] = p.x;
            out[i * 3 + 1] = p.y;
            out[i * 3 + 2] = p.z;
        }
        setVertices(out);
    }

    public void setNormals(float[] xyz) {
        if (xyz.length != vertices.length) {
            throw new IllegalArgumentException("Normal array must match vertex count");
        }
        this.normals = xyz.clone();
    }

    public void setUvs(float[] uv) {
        if (uv.length != getVertexCount() * 2) {
            throw new IllegalArgumentException("UV array must be 2 floats per vertex");
        }
        this.uvs = uv.clone();
    }

    public void setColors(float[] rgba) {
        if (rgba.length != getVertexCount() * 4) {
            throw new IllegalArgumentException("Color array must be 4 floats per vertex");
        }
        this.colors = rgba.clone();
    }

    public void setIndices(int[] triangles) {
        if (triangles.length % 3 != 0) {
            throw new IllegalArgumentException("Index array must be tightly packed triangles");
        }
        this.indices = triangles.clone();
    }

    /** Attach skinning data: 4 bone indices and 4 weights per vertex. Pass null to clear. */
    public void setSkinningData(int[] boneIndices, float[] boneWeights) {
        if (boneIndices == null || boneWeights == null) {
            this.boneIndices = new int[0];
            this.boneWeights = new float[0];
            return;
        }
        int expected = getVertexCount() * 4;
        if (boneIndices.length != expected || boneWeights.length != expected) {
            throw new IllegalArgumentException("Skinning buffers must be 4 elements per vertex");
        }
        for (int i = 0; i < boneWeights.length; i += 4) {
            float sum = boneWeights[i] + boneWeights[i + 1] + boneWeights[i + 2] + boneWeights[i + 3];
            if (sum <= 0f) {
                throw new IllegalArgumentException("Bone weight rows must sum to a positive value (row " + (i / 4) + ")");
            }
        }
        this.boneIndices = boneIndices.clone();
        this.boneWeights = boneWeights.clone();
    }

    public boolean hasSkinningData() {
        return boneIndices.length == boneWeights.length && boneIndices.length == getVertexCount() * 4 && boneIndices.length > 0;
    }

    // ------------------------------------------------------------------
    // Sub-meshes
    // ------------------------------------------------------------------

    public List<SubMesh> getSubMeshes() {
        return Collections.unmodifiableList(subMeshes);
    }

    /** Replace sub-mesh draw ranges. {@code indexStart}/{@code indexCount} address the index buffer. */
    public void setSubMeshes(List<SubMesh> ranges) {
        subMeshes.clear();
        if (ranges != null) {
            subMeshes.addAll(ranges);
        }
    }

    /** Convenience: one draw call covering the whole mesh with material slot 0. */
    public void setSingleSubMesh() {
        subMeshes.clear();
        if (indices.length > 0) {
            subMeshes.add(new SubMesh(0, 0, indices.length));
        }
    }

    // ------------------------------------------------------------------
    // Generated data
    // ------------------------------------------------------------------

    /** Smooth vertex normals accumulated per face. Requires positions + indices. */
    public void recalculateNormals() {
        normals = new float[vertices.length];
        for (int i = 0; i + 2 < indices.length; i += 3) {
            int a = indices[i], b = indices[i + 1], c = indices[i + 2];
            Vector3 pa = vertex(a), pb = vertex(b), pc = vertex(c);
            Vector3 faceNormal = pb.minus(pa).cross(pc.minus(pa));
            addNormal(a, faceNormal);
            addNormal(b, faceNormal);
            addNormal(c, faceNormal);
        }
        for (int i = 0; i < normals.length; i += 3) {
            Vector3 n = new Vector3(normals[i], normals[i + 1], normals[i + 2]);
            if (n.length() > 1e-12f) {
                Vector3 normalized = n.normalized();
                normals[i] = normalized.x;
                normals[i + 1] = normalized.y;
                normals[i + 2] = normalized.z;
            } else {
                normals[i + 1] = 1f; // Degenerate face — pick up-vector.
            }
        }
    }

    private Vector3 vertex(int index) {
        return new Vector3(vertices[index * 3], vertices[index * 3 + 1], vertices[index * 3 + 2]);
    }

    private void addNormal(int index, Vector3 n) {
        normals[index * 3] += n.x;
        normals[index * 3 + 1] += n.y;
        normals[index * 3 + 2] += n.z;
    }

    public void recalculateBounds() {
        BoundingBox box = BoundingBox.empty();
        for (int i = 0; i + 2 < vertices.length; i += 3) {
            box = box.extend(new Vector3(vertices[i], vertices[i + 1], vertices[i + 2]));
        }
        bounds = box.isEmpty() ? BoundingBox.empty() : box;
    }

    public BoundingBox getBounds() {
        return bounds;
    }
}
