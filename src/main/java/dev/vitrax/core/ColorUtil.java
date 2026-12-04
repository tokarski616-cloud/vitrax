package dev.vitrax.core;

import java.util.Locale;

/** ARGB colour helpers plus HSV and gradient utilities used across the UI. */
public final class ColorUtil {
    private ColorUtil() {}

    public static int rgba(int r, int g, int b, int a) {
        return (a & 0xFF) << 24 | (r & 0xFF) << 16 | (g & 0xFF) << 8 | (b & 0xFF);
    }

    public static int argb(int a, int r, int g, int b) {
        return rgba(r, g, b, a);
    }

    public static int red(int c)   { return (c >> 16) & 0xFF; }
    public static int green(int c) { return (c >> 8) & 0xFF; }
    public static int blue(int c)  { return c & 0xFF; }
    public static int alpha(int c) { return (c >>> 24) & 0xFF; }

    public static int withAlpha(int c, int a) {
        return (c & 0x00FFFFFF) | ((a & 0xFF) << 24);
    }

    /** Linear blend of two ARGB colours; {@code t} is clamped to [0,1]. */
    public static int lerp(int from, int to, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int a = Math.round(alpha(from) + (alpha(to) - alpha(from)) * t);
        int r = Math.round(red(from) + (red(to) - red(from)) * t);
        int g = Math.round(green(from) + (green(to) - green(from)) * t);
        int b = Math.round(blue(from) + (blue(to) - blue(from)) * t);
        return rgba(r, g, b, a);
    }

    public static int hsv(float hue, float sat, float val) {
        return hsv(hue, sat, val, 255);
    }

    /** {@code hue} in turns (0..1). */
    public static int hsv(float hue, float sat, float val, int a) {
        hue = hue - (float) Math.floor(hue);
        sat = Math.max(0f, Math.min(1f, sat));
        val = Math.max(0f, Math.min(1f, val));
        int i = (int) (hue * 6f);
        float f = hue * 6f - i;
        int p = Math.round(val * (1 - sat) * 255f);
        int q = Math.round(val * (1 - sat * f) * 255f);
        int t = Math.round(val * (1 - sat * (1 - f)) * 255f);
        int v = Math.round(val * 255f);
        return switch (i % 6) {
            case 0 -> rgba(v, t, p, a);
            case 1 -> rgba(q, v, p, a);
            case 2 -> rgba(p, v, t, a);
            case 3 -> rgba(p, q, v, a);
            case 4 -> rgba(t, p, v, a);
            default -> rgba(v, p, q, a);
        };
    }

    /** Shift a colour's hue by {@code turns} while keeping saturation/value. */
    public static int rotateHue(int color, float turns) {
        float[] hsv = toHsv(color);
        return hsv(hsv[0] + turns, hsv[1], hsv[2], alpha(color));
    }

    public static float[] toHsv(int color) {
        float r = red(color) / 255f, g = green(color) / 255f, b = blue(color) / 255f;
        float max = Math.max(r, Math.max(g, b));
        float min = Math.min(r, Math.min(g, b));
        float d = max - min;
        float h = 0f;
        if (d > 1e-5f) {
            if (max == r) h = ((g - b) / d) % 6f;
            else if (max == g) h = (b - r) / d + 2f;
            else h = (r - g) / d + 4f;
            h /= 6f;
            if (h < 0) h += 1f;
        }
        float s = max <= 1e-5f ? 0f : d / max;
        return new float[]{h, s, max};
    }

    public static int fromHex(String hex, int fallback) {
        if (hex == null) return fallback;
        String s = hex.trim();
        if (s.startsWith("#")) s = s.substring(1);
        try {
            if (s.length() == 6) return 0xFF000000 | Integer.parseInt(s, 16);
            if (s.length() == 8) return (int) Long.parseLong(s, 16);
        } catch (NumberFormatException ignored) {
        }
        return fallback;
    }

    public static String toHex(int color) {
        return String.format(Locale.ROOT, "#%06X", color & 0xFFFFFF);
    }
}
