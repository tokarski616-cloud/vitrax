package dev.vitrax.core;

/**
 * A soft, smooth pseudo-random field. Everything visual in Vitrax (plasma
 * wobble, sky drift, star twinkle) samples this so the motion is organic but
 * fully deterministic per subject and frame.
 */
public final class Noise {
    private Noise() {}

    private static float hash(int x) {
        x = (x << 13) ^ x;
        return 1.0f - ((x * (x * x * 15731 + 789221) + 1376312589) & 0x7fffffff) / 1073741824.0f;
    }

    private static float hash2(int x, int y) {
        int h = x * 374761393 + y * 668265263;
        h = (h ^ (h >> 13)) * 1274126177;
        return ((h ^ (h >> 16)) & 0x7fffffff) / (float) 0x7fffffff;
    }

    private static float smooth(float t) {
        return t * t * (3f - 2f * t);
    }

    /** 1D value noise in [-1, 1]. */
    public static float value(float x) {
        int i = (int) Math.floor(x);
        float f = x - i;
        return lerp(hash(i), hash(i + 1), smooth(f));
    }

    /** 2D value noise in [0, 1]. */
    public static float value2(float x, float y) {
        int ix = (int) Math.floor(x);
        int iy = (int) Math.floor(y);
        float fx = smooth(x - ix);
        float fy = smooth(y - iy);
        float a = hash2(ix, iy);
        float b = hash2(ix + 1, iy);
        float c = hash2(ix, iy + 1);
        float d = hash2(ix + 1, iy + 1);
        return lerp(lerp(a, b, fx), lerp(c, d, fx), fy);
    }

    /** Smooth 2D noise centred on zero, in [-1, 1]. */
    public static float signed2(float x, float y) {
        return value2(x, y) * 2f - 1f;
    }

    public static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }
}
