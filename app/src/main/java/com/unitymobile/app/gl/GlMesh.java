package com.unitymobile.app.gl;

import android.opengl.GLES30;
import com.unitymobile.engine.graphics.Mesh;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;

/**
 * GPU-resident mesh. Buffers are uploaded once at creation and reused every frame;
 * {@code delete()} must be called from the GL thread when the mesh is unloaded.
 */
public final class GlMesh {

    private final int vbo;
    private final int nbo;
    private final int uvo;
    private final int ibo;
    private final int boneIndicesVbo;
    private final int boneWeightsVbo;
    private final int indexCount;
    private final int vertexCount;
    private final boolean skinned;
    private final java.util.List<Mesh.SubMesh> subMeshes;

    private GlMesh(int vbo, int nbo, int uvo, int ibo, int boneIndicesVbo, int boneWeightsVbo,
                   int indexCount, int vertexCount, boolean skinned,
                   java.util.List<Mesh.SubMesh> subMeshes) {
        this.vbo = vbo;
        this.nbo = nbo;
        this.uvo = uvo;
        this.ibo = ibo;
        this.boneIndicesVbo = boneIndicesVbo;
        this.boneWeightsVbo = boneWeightsVbo;
        this.indexCount = indexCount;
        this.vertexCount = vertexCount;
        this.skinned = skinned;
        this.subMeshes = new java.util.ArrayList<>(subMeshes);
    }

    public static GlMesh upload(Mesh mesh) {
        float[] positions = mesh.getVertices();
        float[] normals = mesh.getNormals();
        float[] uvs = mesh.getUvs();
        int[] indices = mesh.getIndices();
        int vertexCount = mesh.getVertexCount();

        int vbo = uploadFloatBuffer(GLES30.GL_ARRAY_BUFFER, positions);

        int nbo;
        if (normals.length == positions.length) {
            nbo = uploadFloatBuffer(GLES30.GL_ARRAY_BUFFER, normals);
        } else {
            // Renderer tolerates missing normals by uploading up-vectors.
            float[] fallback = new float[vertexCount * 3];
            for (int i = 0; i < vertexCount; i++) {
                fallback[i * 3 + 1] = 1f;
            }
            nbo = uploadFloatBuffer(GLES30.GL_ARRAY_BUFFER, fallback);
        }

        int uvo;
        if (uvs.length == vertexCount * 2) {
            uvo = uploadFloatBuffer(GLES30.GL_ARRAY_BUFFER, uvs);
        } else {
            // Skinned/flat meshes without UVs still need a bound attribute — upload zeros.
            uvo = uploadFloatBuffer(GLES30.GL_ARRAY_BUFFER, new float[vertexCount * 2]);
        }

        int ibo = uploadIndexBuffer(indices);

        boolean skinned = mesh.hasSkinningData();
        int boneIndicesVbo = 0;
        int boneWeightsVbo = 0;
        if (skinned) {
            boneIndicesVbo = uploadFloatBuffer(GLES30.GL_ARRAY_BUFFER, intsToFloats(mesh.getBoneIndices()));
            boneWeightsVbo = uploadFloatBuffer(GLES30.GL_ARRAY_BUFFER, mesh.getBoneWeights());
        }

        java.util.List<Mesh.SubMesh> subMeshes = mesh.getSubMeshes();
        if (subMeshes == null || subMeshes.isEmpty()) {
            subMeshes = java.util.Collections.singletonList(new Mesh.SubMesh(0, 0, indices.length));
        }
        return new GlMesh(vbo, nbo, uvo, ibo, boneIndicesVbo, boneWeightsVbo,
                indices.length, vertexCount, skinned, subMeshes);
    }

    private static FloatBuffer floatBuffer(float[] data) {
        ByteBuffer bb = ByteBuffer.allocateDirect(data.length * 4).order(ByteOrder.nativeOrder());
        FloatBuffer buffer = bb.asFloatBuffer();
        buffer.put(data);
        buffer.position(0);
        return buffer;
    }

    private static int uploadFloatBuffer(int target, float[] data) {
        int[] id = {0};
        GLES30.glGenBuffers(1, id, 0);
        GLES30.glBindBuffer(target, id[0]);
        FloatBuffer buffer = floatBuffer(data);
        GLES30.glBufferData(target, buffer.remaining() * 4, buffer, GLES30.GL_STATIC_DRAW);
        GLES30.glBindBuffer(target, 0);
        return id[0];
    }

    private static float[] intsToFloats(int[] data) {
        float[] out = new float[data.length];
        for (int i = 0; i < data.length; i++) {
            out[i] = data[i];
        }
        return out;
    }

    private static IntBuffer intBuffer(int[] data) {
        ByteBuffer bb = ByteBuffer.allocateDirect(data.length * 4).order(ByteOrder.nativeOrder());
        IntBuffer buffer = bb.asIntBuffer();
        buffer.put(data);
        buffer.position(0);
        return buffer;
    }

    private static int uploadIndexBuffer(int[] data) {
        int[] id = {0};
        GLES30.glGenBuffers(1, id, 0);
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, id[0]);
        IntBuffer buffer = intBuffer(data);
        GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, buffer.remaining() * 4, buffer, GLES30.GL_STATIC_DRAW);
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, 0);
        return id[0];
    }

    /** Bind attributes (locations 0..4) for drawing. */
    public void bindAttributes() {
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo);
        GLES30.glEnableVertexAttribArray(0);
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 0, 0);

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, nbo);
        GLES30.glEnableVertexAttribArray(1);
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, 0, 0);

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, uvo);
        GLES30.glEnableVertexAttribArray(2);
        GLES30.glVertexAttribPointer(2, 2, GLES30.GL_FLOAT, false, 0, 0);

        if (skinned) {
            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, boneIndicesVbo);
            GLES30.glEnableVertexAttribArray(3);
            GLES30.glVertexAttribPointer(3, 4, GLES30.GL_FLOAT, false, 0, 0);

            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, boneWeightsVbo);
            GLES30.glEnableVertexAttribArray(4);
            GLES30.glVertexAttribPointer(4, 4, GLES30.GL_FLOAT, false, 0, 0);
        } else {
            GLES30.glDisableVertexAttribArray(3);
            GLES30.glDisableVertexAttribArray(4);
        }

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0);
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, ibo);
    }

    public java.util.List<Mesh.SubMesh> getSubMeshes() {
        return subMeshes;
    }

    public int getIndexCount() {
        return indexCount;
    }

    public int getVertexCount() {
        return vertexCount;
    }

    public boolean isSkinned() {
        return skinned;
    }

    public int getTriangleCount() {
        return indexCount / 3;
    }

    /** Draws all sub-meshes; {@code materialFor(slot)} resolves the material for each. */
    public int draw(SubMeshMaterialBinder binder) {
        int drawCalls = 0;
        for (Mesh.SubMesh subMesh : subMeshes) {
            if (subMesh.indexCount <= 0) {
                continue;
            }
            binder.bindMaterial(subMesh.materialIndex);
            GLES30.glDrawElements(GLES30.GL_TRIANGLES, subMesh.indexCount, GLES30.GL_UNSIGNED_INT,
                    subMesh.indexStart * 4);
            drawCalls++;
        }
        return drawCalls;
    }

    /** Functional callback so the renderer can bind materials per sub-mesh slot. */
    public interface SubMeshMaterialBinder {
        void bindMaterial(int materialIndex);
    }

    public void delete() {
        GLES30.glDeleteBuffers(1, new int[]{vbo}, 0);
        GLES30.glDeleteBuffers(1, new int[]{nbo}, 0);
        GLES30.glDeleteBuffers(1, new int[]{uvo}, 0);
        GLES30.glDeleteBuffers(1, new int[]{ibo}, 0);
        if (boneIndicesVbo != 0) {
            GLES30.glDeleteBuffers(1, new int[]{boneIndicesVbo}, 0);
        }
        if (boneWeightsVbo != 0) {
            GLES30.glDeleteBuffers(1, new int[]{boneWeightsVbo}, 0);
        }
    }
}
