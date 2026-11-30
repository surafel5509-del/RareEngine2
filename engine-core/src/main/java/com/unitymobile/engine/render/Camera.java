package com.unitymobile.engine.render;

import com.unitymobile.engine.math.Color;
import com.unitymobile.engine.math.Matrix4;
import com.unitymobile.engine.math.Quaternion;
import com.unitymobile.engine.math.Vector3;
import com.unitymobile.engine.scene.Component;

/**
 * Scene camera. Placed on a GameObject; looks down its local −Z axis with Y up
 * (right-handed, OpenGL-compatible view convention).
 */
public class Camera extends Component {

    public enum ProjectionType {
        PERSPECTIVE,
        ORTHOGRAPHIC
    }

    private ProjectionType projectionType = ProjectionType.PERSPECTIVE;

    /** Vertical field of view in degrees (perspective). */
    private float fieldOfView = 60f;

    /** Half-height of the orthographic frustum in world units (orthographic). */
    private float orthographicSize = 5f;

    private float nearClipPlane = 0.1f;
    private float farClipPlane = 1000f;

    /** Solid clear color (used when the scene's skybox is disabled). */
    private Color backgroundColor = new Color(0.055f, 0.063f, 0.078f, 1f);

    /** Depth in the camera stack — higher renders on top. */
    private int depth = 0;

    public ProjectionType getProjectionType() {
        return projectionType;
    }

    public void setProjectionType(ProjectionType type) {
        this.projectionType = type != null ? type : ProjectionType.PERSPECTIVE;
    }

    public float getFieldOfView() {
        return fieldOfView;
    }

    /** Vertical FOV in degrees (clamped to 1..179). */
    public void setFieldOfView(float degrees) {
        this.fieldOfView = Math.min(179f, Math.max(1f, degrees));
    }

    public float getOrthographicSize() {
        return orthographicSize;
    }

    public void setOrthographicSize(float size) {
        this.orthographicSize = Math.max(0.01f, size);
    }

    public float getNearClipPlane() {
        return nearClipPlane;
    }

    public void setNearClipPlane(float near) {
        this.nearClipPlane = Math.max(0.001f, near);
    }

    public float getFarClipPlane() {
        return farClipPlane;
    }

    public void setFarClipPlane(float far) {
        this.farClipPlane = Math.max(this.nearClipPlane + 0.001f, far);
    }

    public Color getBackgroundColor() {
        return backgroundColor;
    }

    public void setBackgroundColor(Color color) {
        if (color != null) {
            this.backgroundColor = color;
        }
    }

    public int getDepth() {
        return depth;
    }

    public void setDepth(int depth) {
        this.depth = depth;
    }

    /** View matrix (world → camera); camera looks down its local −Z. */
    public Matrix4 getViewMatrix() {
        // Build an OpenGL-style lookAt from the camera's forward/up, then mirror z so
        // the projection's −Z convention holds for the default camera clip space.
        Vector3 eye = getTransform().getPosition();
        Vector3 forward = getTransform().getForward();
        Vector3 up = getTransform().getUp();
        return Matrix4.lookAt(eye, eye.plus(forward), up);
    }

    /** Projection matrix for the given viewport aspect ratio (width / height). */
    public Matrix4 getProjectionMatrix(float aspect) {
        if (projectionType == ProjectionType.ORTHOGRAPHIC) {
            float halfH = orthographicSize;
            float halfW = halfH * aspect;
            return Matrix4.orthographic(-halfW, halfW, -halfH, halfH, nearClipPlane, farClipPlane);
        }
        return Matrix4.perspective(fieldOfView, aspect, nearClipPlane, farClipPlane);
    }

    /** Combined view-projection matrix. */
    public Matrix4 getViewProjectionMatrix(float aspect) {
        return getProjectionMatrix(aspect).multiply(getViewMatrix());
    }
}
