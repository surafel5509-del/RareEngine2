package com.unitymobile.engine.graphics;

import java.util.ArrayList;
import java.util.List;

/**
 * Minimal Wavefront OBJ loader — positions, normals and UVs, triangulated.
 *
 * <p>Supports {@code v}, {@code vt}, {@code vn} and {@code f} (polygons are fanned into
 * triangles; negative indices are resolved relative to the current vertex count).
 * Materials ({@code usemtl}) are parsed as sub-mesh draw ranges when they reference a
 * material name — map them through {@link Material} on the renderer. Comments and
 * unsupported directives are ignored. Missing normals are computed via
 * {@link Mesh#recalculateNormals()}.</p>
 */
public final class ObjLoader {

    private ObjLoader() {
        // Static loader.
    }

    /** Parsed model: one mesh plus the material-name order encountered ({@code null} entries = default). */
    public static final class Result {
        public final Mesh mesh;
        /** Material name per input {@code usemtl} block, in file order (may be empty). */
        public final List<String> materialNames;

        Result(Mesh mesh, List<String> materialNames) {
            this.mesh = mesh;
            this.materialNames = java.util.Collections.unmodifiableList(materialNames);
        }
    }

    /** Load an OBJ document from text. Never returns null; throws on empty input. */
    public static Mesh load(String objText) {
        return loadModel(objText).mesh;
    }

    /** Load an OBJ document, retaining material-name ordering for sub-mesh mapping. */
    public static Result loadModel(String objText) {
        if (objText == null || objText.trim().isEmpty()) {
            throw new IllegalArgumentException("OBJ input is empty");
        }

        List<float[]> positions = new ArrayList<>();
        List<float[]> texCoords = new ArrayList<>();
        List<float[]> normals = new ArrayList<>();

        List<Float> outVertices = new ArrayList<>();
        List<Float> outNormals = new ArrayList<>();
        List<Float> outUvs = new ArrayList<>();
        List<Integer> outIndices = new ArrayList<>();
        List<Mesh.SubMesh> subMeshes = new ArrayList<>();
        List<String> materialNames = new ArrayList<>();

        int currentSubMeshStart = 0;
        String currentMaterial = null;
        int materialSlot = -1;
        int emittedVertexCount = 0;

        // Dedupe identical (v, vt, vn) triples to keep vertex counts sane.
        java.util.HashMap<String, Integer> dedupe = new java.util.HashMap<>();

        String[] lines = objText.split("\\r?\\n");
        for (String rawLine : lines) {
            String line = rawLine.trim();
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            if (line.startsWith("v ")) {
                positions.add(parseFloats(line, 3));
            } else if (line.startsWith("vt ")) {
                texCoords.add(parseFloats(line, 2));
            } else if (line.startsWith("vn ")) {
                normals.add(parseFloats(line, 3));
            } else if (line.startsWith("usemtl ")) {
                flushSubMesh(outIndices, subMeshes, materialNames, currentMaterial, materialSlot, currentSubMeshStart);
                currentSubMeshStart = outIndices.size();
                currentMaterial = line.substring("usemtl ".length()).trim();
                materialSlot = materialNames.size();
                materialNames.add(currentMaterial);
            } else if (line.startsWith("f ")) {
                String[] tokens = line.substring(2).trim().split("\\s+");
                List<Integer> face = new ArrayList<>();
                for (String token : tokens) {
                    int[] idx = parseFaceToken(token, positions.size(), texCoords.size(), normals.size());
                    String key = idx[0] + "/" + idx[1] + "/" + idx[2];
                    Integer existing = dedupe.get(key);
                    if (existing != null) {
                        face.add(existing);
                        continue;
                    }
                    int assigned = emittedVertexCount++;
                    emitVertex(positions, texCoords, normals, idx, outVertices, outUvs, outNormals);
                    dedupe.put(key, assigned);
                    face.add(assigned);
                }
                // Fan triangulation: (0, i, i+1).
                for (int i = 1; i + 1 < face.size(); i++) {
                    outIndices.add(face.get(0));
                    outIndices.add(face.get(i));
                    outIndices.add(face.get(i + 1));
                }
            }
            // Other directives (o, g, s, mtllib, ...) are accepted and ignored.
        }
        flushSubMesh(outIndices, subMeshes, materialNames, currentMaterial, materialSlot, currentSubMeshStart);

        Mesh mesh = new Mesh();
        mesh.setVertices(toFloatArray(outVertices));
        if (!outNormals.isEmpty() && outNormals.size() == outVertices.size()) {
            mesh.setNormals(toFloatArray(outNormals));
        }
        if (!outUvs.isEmpty() && outUvs.size() == (outVertices.size() / 3) * 2) {
            mesh.setUvs(toFloatArray(outUvs));
        }
        mesh.setIndices(toIntArray(outIndices));
        if (mesh.getNormals().length == 0) {
            mesh.recalculateNormals();
        }
        if (subMeshes.isEmpty() && !outIndices.isEmpty()) {
            mesh.setSingleSubMesh();
        } else {
            mesh.setSubMeshes(subMeshes);
        }
        mesh.recalculateBounds();
        return new Result(mesh, materialNames);
    }

    private static void flushSubMesh(List<Integer> outIndices, List<Mesh.SubMesh> subMeshes,
                                     List<String> materialNames, String material, int slot, int start) {
        int count = outIndices.size() - start;
        if (count > 0) {
            subMeshes.add(new Mesh.SubMesh(Math.max(0, slot), start, count));
        }
    }

    private static void emitVertex(List<float[]> positions, List<float[]> texCoords, List<float[]> normals,
                                   int[] idx, List<Float> outVertices, List<Float> outUvs, List<Float> outNormals) {
        float[] p = positions.get(idx[0]);
        outVertices.add(p[0]);
        outVertices.add(p[1]);
        outVertices.add(p[2]);

        if (!texCoords.isEmpty()) {
            float[] uv = idx[1] >= 0 && idx[1] < texCoords.size() ? texCoords.get(idx[1]) : new float[]{0f, 0f};
            outUvs.add(uv[0]);
            outUvs.add(uv.length > 1 ? uv[1] : 0f);
        }
        if (!normals.isEmpty()) {
            float[] n = idx[2] >= 0 && idx[2] < normals.size() ? normals.get(idx[2]) : new float[]{0f, 1f, 0f};
            outNormals.add(n[0]);
            outNormals.add(n.length > 1 ? n[1] : 0f);
            outNormals.add(n.length > 2 ? n[2] : 0f);
        }
    }

    private static float[] parseFloats(String line, int components) {
        String[] parts = line.trim().split("\\s+");
        float[] out = new float[parts.length - 1];
        for (int i = 1; i < parts.length; i++) {
            out[i - 1] = Float.parseFloat(parts[i]);
        }
        if (out.length < components) {
            float[] extended = new float[components];
            System.arraycopy(out, 0, extended, 0, out.length);
            return extended;
        }
        return out;
    }

    /** @return {vIndex, vtIndex, vnIndex} — 0-based, or -1 when absent. */
    private static int[] parseFaceToken(String token, int vCount, int vtCount, int vnCount) {
        String[] parts = token.split("/", -1);
        int v = resolveIndex(parts[0], vCount);
        int t = (parts.length > 1 && !parts[1].isEmpty()) ? resolveIndex(parts[1], vtCount) : -1;
        int n = (parts.length > 2 && !parts[2].isEmpty()) ? resolveIndex(parts[2], vnCount) : -1;
        return new int[]{v, t, n};
    }

    private static int resolveIndex(String raw, int count) {
        int idx = Integer.parseInt(raw.trim());
        if (idx < 0) {
            idx = count + idx; // Negative indices are relative to end.
        } else {
            idx = idx - 1; // OBJ is 1-based.
        }
        if (idx < 0 || idx >= count) {
            throw new IllegalArgumentException("OBJ index out of range: " + raw);
        }
        return idx;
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
