package com.unitymobile.app.gl;

import android.content.Context;
import android.opengl.EGL14;
import android.opengl.GLSurfaceView;
import android.view.MotionEvent;
import android.view.View;

import javax.microedition.khronos.egl.EGL10;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.egl.EGLDisplay;

/**
 * Fullscreen GL surface for demo scenes. Bridges touch gestures to the orbit rig:
 * drag = orbit, pinch = zoom, short tap = action.
 */
public class GlEngineView extends GLSurfaceView {

    /** Gesture callbacks delivered by the touch handler (values in degrees / ratios). */
    public interface GestureListener {
        void onOrbit(float deltaYawDegrees, float deltaPitchDegrees);

        void onZoom(float zoomFactor);

        /** Tap gesture; x/y are in view pixels (top-left origin). */
        void onTap(float x, float y);
    }

    public static final String PREF_MSAA = "msaa4x";
    public static final String PREF_SHOW_FPS = "show_fps";
    public static final String PREF_INVERT_ORBIT = "invert_orbit";

    private final EngineGlRenderer renderer;
    private GestureListener gestureListener;

    // Gesture state
    private float lastX;
    private float lastY;
    private float downX;
    private float downY;
    private long downTimeMs;
    private boolean dragging;
    private float pinchStartDistance;

    public GlEngineView(Context context, String demoId, boolean msaa) {
        super(context);
        setEGLContextClientVersion(3);
        setEGLConfigChooser(new Es3Chooser(msaa));
        renderer = new EngineGlRenderer(context, demoId);
        setRenderer(renderer);
        setRenderMode(GLSurfaceView.RENDERMODE_CONTINUOUSLY);
        setFocusable(true);
        setClickable(true);
    }

    public EngineGlRenderer getEngineRenderer() {
        return renderer;
    }

    public void setGestureListener(GestureListener listener) {
        this.gestureListener = listener;
    }

    public void setOnStatsListener(EngineGlRenderer.StatsListener listener) {
        renderer.setStatsListener(listener);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        GestureListener listener = gestureListener;
        if (listener == null) {
            return super.onTouchEvent(event);
        }
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                lastX = downX = event.getX();
                lastY = downY = event.getY();
                downTimeMs = event.getEventTime();
                dragging = true;
                pinchStartDistance = -1f;
                return true;

            case MotionEvent.ACTION_POINTER_DOWN:
                pinchStartDistance = pointerDistance(event);
                dragging = false;
                return true;

            case MotionEvent.ACTION_MOVE: {
                int pointers = event.getPointerCount();
                if (pointers >= 2) {
                    float dist = pointerDistance(event);
                    if (pinchStartDistance > 1f && dist > 1f) {
                        listener.onZoom(pinchStartDistance / dist);
                    }
                    pinchStartDistance = dist;
                    return true;
                }
                if (dragging) {
                    float dx = event.getX() - lastX;
                    float dy = event.getY() - lastY;
                    listener.onOrbit(dx * 0.32f, dy * 0.32f);
                }
                lastX = event.getX();
                lastY = event.getY();
                return true;
            }

            case MotionEvent.ACTION_POINTER_UP:
                pinchStartDistance = -1f;
                dragging = false;
                return true;

            case MotionEvent.ACTION_UP: {
                float totalMove = (float) Math.hypot(event.getX() - downX, event.getY() - downY);
                long elapsed = event.getEventTime() - downTimeMs;
                dragging = false;
                if (totalMove < 14f && elapsed < 280L) {
                    listener.onTap(event.getX(), event.getY());
                }
                return true;
            }

            case MotionEvent.ACTION_CANCEL:
                dragging = false;
                pinchStartDistance = -1f;
                return true;

            default:
                return super.onTouchEvent(event);
        }
    }

    private static float pointerDistance(MotionEvent event) {
        if (event.getPointerCount() < 2) {
            return -1f;
        }
        float dx = event.getX(0) - event.getX(1);
        float dy = event.getY(0) - event.getY(1);
        return (float) Math.hypot(dx, dy);
    }

    /**
     * ES 3.0-capable chooser: prefers an RGBA8 / depth16 / (optionally) 4× MSAA config,
     * falls back gracefully to non-MSAA, then to any ES3 config.
     */
    private static final class Es3Chooser implements GLSurfaceView.EGLConfigChooser {

        // EGL_OPENGL_ES3_BIT_KHR (0x00000040) is not exposed by android.opengl.EGL14,
        // so it is declared here (value fixed by the EGL extension registry).
        private static final int EGL_OPENGL_ES3_BIT_KHR = 0x00000040;

        private final boolean msaa;

        Es3Chooser(boolean msaa) {
            this.msaa = msaa;
        }

        @Override
        public EGLConfig chooseConfig(EGL10 egl, EGLDisplay display) {
            if (msaa) {
                EGLConfig config = choose(egl, display, new int[]{
                        EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8,
                        EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_ALPHA_SIZE, 8,
                        EGL14.EGL_DEPTH_SIZE, 16,
                        EGL14.EGL_SAMPLE_BUFFERS, 1, EGL14.EGL_SAMPLES, 4,
                        EGL14.EGL_RENDERABLE_TYPE, EGL_OPENGL_ES3_BIT_KHR,
                        EGL10.EGL_NONE});
                if (config != null) {
                    return config;
                }
            }
            EGLConfig config = choose(egl, display, new int[]{
                    EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8,
                    EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_ALPHA_SIZE, 8,
                    EGL14.EGL_DEPTH_SIZE, 16,
                    EGL14.EGL_RENDERABLE_TYPE, EGL_OPENGL_ES3_BIT_KHR,
                    EGL10.EGL_NONE});
            if (config != null) {
                return config;
            }
            // Last resort: any renderable ES3 config.
            return choose(egl, display, new int[]{
                    EGL14.EGL_RENDERABLE_TYPE, EGL_OPENGL_ES3_BIT_KHR,
                    EGL10.EGL_NONE});
        }

        private EGLConfig choose(EGL10 egl, EGLDisplay display, int[] attributes) {
            int[] count = new int[1];
            if (!egl.eglChooseConfig(display, attributes, null, 0, count) || count[0] <= 0) {
                return null;
            }
            EGLConfig[] configs = new EGLConfig[count[0]];
            if (!egl.eglChooseConfig(display, attributes, configs, count[0], count)) {
                return null;
            }
            return configs[0];
        }
    }
}
