package com.unitymobile.engine.animation;

/** How a curve/clip behaves outside its keyed time range. */
public enum WrapMode {
    /** Hold the first/last key value forever. */
    CLAMP_FOREVER,
    /** Play once, hold the final value (alias of CLAMP_FOREVER for sampling). */
    ONCE,
    /** Repeat from the start. */
    LOOP,
    /** Repeat, alternating direction each cycle. */
    PING_PONG
}
