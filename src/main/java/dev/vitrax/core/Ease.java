package dev.vitrax.core;

/**
 * Frame-rate independent smoothing helpers.
 *
 * <p>All of the menu's motion goes through these instead of a fixed per-frame
 * step, so a 30fps machine and a 240fps machine animate at the same speed. The
 * {@code rate} is expressed as "fraction of the remaining distance per 100ms".
 */
public final class Ease {
    private Ease() {}

    /**
     * Frame-rate independent exponential approach from {@code current} toward
     * {@code target}. The result is never overshooting and is stable for any
     * frame time.
     */
    public static float approach(float current, float target, float ratePer100ms, float deltaMs) {
        if (deltaMs <= 0f) return current;
        // 1 - (1 - k)^(dt/100ms) keeps the speed constant regardless of framerate
        double k = Math.max(0.0001, Math.min(1.0, ratePer100ms));
        double factor = 1.0 - Math.pow(1.0 - k, deltaMs / 100.0);
        float next = current + (target - current) * (float) factor;
        return Math.abs(target - next) < 0.0005f ? target : next;
    }

    /**
     * Exponential approach with an explicit "close enough" snap threshold, used
     * where a value must land exactly (e.g. scroll offsets).
     */
    public static float approachSnap(float current, float target, float ratePer100ms,
                                     float deltaMs, float snap) {
        float next = approach(current, target, ratePer100ms, deltaMs);
        return Math.abs(target - next) <= snap ? target : next;
    }

    /** Ease-out cubic for one-shot transitions. {@code t} in [0,1]. */
    public static float outCubic(float t) {
        float c = clamp01(t) - 1f;
        return c * c * c + 1f;
    }

    /** Ease-in-out cubic for one-shot transitions. {@code t} in [0,1]. */
    public static float inOutCubic(float t) {
        float x = clamp01(t);
        return x < 0.5f ? 4f * x * x * x : 1f - (float) Math.pow(-2f * x + 2f, 3f) / 2f;
    }

    /** Ease-out back: overshoots slightly, then settles. Good for pop-in. */
    public static float outBack(float t) {
        float x = clamp01(t);
        float c1 = 1.70158f;
        float c3 = c1 + 1f;
        float p = x - 1f;
        return 1f + c3 * p * p * p + c1 * p * p;
    }

    /** Smoothstep, for interpolating between two arbitrary values. */
    public static float smoothstep(float t) {
        float x = clamp01(t);
        return x * x * (3f - 2f * x);
    }

    /** Smooth oscillation in [0,1] with the given period in ms. */
    public static float pulse(long timeMs, float periodMs) {
        if (periodMs <= 0f) return 0f;
        double phase = (timeMs % (long) periodMs) / periodMs;
        return (float) (0.5 - 0.5 * Math.cos(phase * Math.PI * 2.0));
    }

    public static float clamp01(float t) {
        return Math.max(0f, Math.min(1f, t));
    }

    public static float lerp(float a, float b, float t) {
        return a + (b - a) * clamp01(t);
    }
}
