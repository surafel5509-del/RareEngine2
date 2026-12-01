package com.unitymobile.engine.render;

import com.unitymobile.engine.graphics.Material;
import com.unitymobile.engine.graphics.Mesh;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Draws a {@link Mesh} with one or more {@link Material}s.
 *
 * <p>Materials map to the mesh's sub-mesh ranges by index; meshes without sub-mesh
 * data draw once with the first material. {@code sortingOrder} breaks ties for
 * transparent objects (higher draws later).</p>
 */
public class MeshRenderer extends Renderer {

    private Mesh mesh;
    private final List<Material> materials = new ArrayList<>();
    private int sortingOrder = 0;

    public Mesh getMesh() {
        return mesh;
    }

    public void setMesh(Mesh mesh) {
        this.mesh = mesh;
    }

    /** Replace the material list. */
    public void setMaterials(List<Material> materials) {
        this.materials.clear();
        if (materials != null) {
            this.materials.addAll(materials);
        }
    }

    public void setMaterial(Material material) {
        this.materials.clear();
        if (material != null) {
            this.materials.add(material);
        }
    }

    public void addMaterial(Material material) {
        if (material != null) {
            this.materials.add(material);
        }
    }

    /** Material at {@code index}, falling back to the first material (never null when materials exist). */
    public Material getMaterial(int index) {
        if (materials.isEmpty()) {
            return null;
        }
        return materials.get(Math.min(index, materials.size() - 1));
    }

    public Material getMaterial() {
        return getMaterial(0);
    }

    public List<Material> getMaterials() {
        return Collections.unmodifiableList(materials);
    }

    public int getSortingOrder() {
        return sortingOrder;
    }

    public void setSortingOrder(int sortingOrder) {
        this.sortingOrder = sortingOrder;
    }

    public boolean hasRenderable() {
        return mesh != null && !materials.isEmpty();
    }
}
