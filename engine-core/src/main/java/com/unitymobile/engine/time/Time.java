package com.unitymobile.engine.time;

/**
 * Frame-time clock driven by the host loop.
 *
 * <p>The platform shell calls {@link #tick(float)} once per frame with the real elapsed
 * time (clamped to {@link #MAXIMUM_DELTA_TIME}); the engine scales it by
 * {@link #getTimeScale()} to produce {@link #getDeltaTime()}.</p>
 */
public final class Time {

    /** Hard clamp applied to incoming frame deltas to avoid physics explosions after stalls. */
    public static final float MAXIMUM_DELTA_TIME = 0.1f;

    /** Fixed timestep used by fixed-update style systems (physics). */
    public static final float FIXED_DELTA_TIME = 1f / 60f;

    private static volatile float deltaTime = FIXED_DELTA_TIME;
    private static volatile float unscaledDeltaTime = FIXED_DELTA_TIME;
    private static volatile float time = 0f;
    private static volatile float unscaledTime = 0f;
    private static volatile float timeScale = 1f;
    private static volatile long frameCount = 0L;

    private Time() {
        // Static clock.
    }

    /** Advance the clock. Called once per frame by the host runtime. */
    public static void tick(float realDeltaSeconds) {
        float raw = Float.isFinite(realDeltaSeconds) ? realDeltaSeconds : FIXED_DELTA_TIME;
        float clamped = Math.min(Math.max(raw, 0f), MAXIMUM_DELTA_TIME);
        unscaledDeltaTime = clamped;
        unscaledTime += clamped;
        deltaTime = clamped * timeScale;
        time += deltaTime;
        frameCount++;
    }

    /** Scaled frame delta (affected by {@link #setTimeScale(float)}). */
    public static float getDeltaTime() {
        return deltaTime;
    }

    /** Real frame delta, unaffected by time scale. */
    public static float getUnscaledDeltaTime() {
        return unscaledDeltaTime;
    }

    /** Scaled elapsed engine time in seconds. */
    public static float getTime() {
        return time;
    }

    /** Real elapsed time in seconds. */
    public static float getUnscaledTime() {
        return unscaledTime;
    }

    /** Number of completed frames since the engine started. */
    public static long getFrameCount() {
        return frameCount;
    }

    public static float getTimeScale() {
        return timeScale;
    }

    public static void setTimeScale(float scale) {
        timeScale = Math.max(0f, scale);
    }

    /** Reset the clock — used by tests and when tearing down the runtime. */
    public static void reset() {
        deltaTime = FIXED_DELTA_TIME;
        unscaledDeltaTime = FIXED_DELTA_TIME;
        time = 0f;
        unscaledTime = 0f;
        timeScale = 1f;
        frameCount = 0L;
    }
}
