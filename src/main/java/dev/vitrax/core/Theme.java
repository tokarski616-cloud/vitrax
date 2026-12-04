package dev.vitrax.core;

import java.util.ArrayList;
import java.util.List;

/**
 * UI styling. The menu palette and the in-world accent are separate so the
 * HUD can glow one colour while the menu uses another.
 */
public final class Theme {
    public static final List<String> PALETTE_NAMES = List.of(
            "Midnight", "Blood Moon", "Aurora", "Cyber", "Sakura", "Monochrome", "Custom");

    public final Config config;

    private final List<Runnable> listeners = new ArrayList<>();

    public Theme(Config config) {
        this.config = config;
        applyPalette(getString("theme.palette", "Midnight"), false);
    }

    public void onChange(Runnable listener) { listeners.add(listener); }

    private void fire() { for (Runnable l : listeners) l.run(); }

    // ---- palette -----------------------------------------------------------
    public void applyPalette(String name, boolean save) {
        String n = name == null ? "Midnight" : name;
        switch (n) {
            case "Blood Moon" -> {
                set("menu.background", ColorUtil.rgba(16, 8, 10, 232));
                set("menu.surface", ColorUtil.rgba(28, 13, 16, 255));
                set("menu.surfaceAlt", ColorUtil.rgba(38, 18, 22, 255));
                set("menu.border", ColorUtil.rgba(74, 32, 38, 255));
                set("menu.text", ColorUtil.rgba(246, 231, 233, 255));
                set("menu.textDim", ColorUtil.rgba(146, 116, 120, 255));
                set("accent", ColorUtil.rgba(232, 46, 74, 255));
                set("accent.alt", ColorUtil.rgba(255, 138, 92, 255));
            }
            case "Aurora" -> {
                set("menu.background", ColorUtil.rgba(8, 13, 16, 232));
                set("menu.surface", ColorUtil.rgba(14, 22, 26, 255));
                set("menu.surfaceAlt", ColorUtil.rgba(20, 31, 36, 255));
                set("menu.border", ColorUtil.rgba(30, 52, 56, 255));
                set("menu.text", ColorUtil.rgba(229, 245, 242, 255));
                set("menu.textDim", ColorUtil.rgba(120, 148, 146, 255));
                set("accent", ColorUtil.rgba(64, 220, 176, 255));
                set("accent.alt", ColorUtil.rgba(88, 158, 255, 255));
            }
            case "Cyber" -> {
                set("menu.background", ColorUtil.rgba(9, 9, 16, 234));
                set("menu.surface", ColorUtil.rgba(17, 16, 28, 255));
                set("menu.surfaceAlt", ColorUtil.rgba(24, 23, 38, 255));
                set("menu.border", ColorUtil.rgba(44, 40, 72, 255));
                set("menu.text", ColorUtil.rgba(236, 234, 255, 255));
                set("menu.textDim", ColorUtil.rgba(133, 130, 168, 255));
                set("accent", ColorUtil.rgba(46, 224, 255, 255));
                set("accent.alt", ColorUtil.rgba(198, 92, 255, 255));
            }
            case "Sakura" -> {
                set("menu.background", ColorUtil.rgba(18, 14, 18, 232));
                set("menu.surface", ColorUtil.rgba(30, 24, 30, 255));
                set("menu.surfaceAlt", ColorUtil.rgba(41, 33, 41, 255));
                set("menu.border", ColorUtil.rgba(71, 56, 68, 255));
                set("menu.text", ColorUtil.rgba(252, 240, 246, 255));
                set("menu.textDim", ColorUtil.rgba(163, 141, 154, 255));
                set("accent", ColorUtil.rgba(255, 140, 190, 255));
                set("accent.alt", ColorUtil.rgba(178, 156, 255, 255));
            }
            case "Monochrome" -> {
                set("menu.background", ColorUtil.rgba(12, 12, 13, 234));
                set("menu.surface", ColorUtil.rgba(21, 21, 23, 255));
                set("menu.surfaceAlt", ColorUtil.rgba(29, 29, 32, 255));
                set("menu.border", ColorUtil.rgba(50, 50, 55, 255));
                set("menu.text", ColorUtil.rgba(244, 244, 246, 255));
                set("menu.textDim", ColorUtil.rgba(138, 138, 146, 255));
                set("accent", ColorUtil.rgba(238, 238, 242, 255));
                set("accent.alt", ColorUtil.rgba(154, 154, 164, 255));
            }
            default -> { // Midnight and Custom fallback
                set("menu.background", ColorUtil.rgba(10, 11, 18, 234));
                set("menu.surface", ColorUtil.rgba(17, 18, 29, 255));
                set("menu.surfaceAlt", ColorUtil.rgba(24, 26, 40, 255));
                set("menu.border", ColorUtil.rgba(40, 43, 66, 255));
                set("menu.text", ColorUtil.rgba(238, 240, 250, 255));
                set("menu.textDim", ColorUtil.rgba(130, 136, 162, 255));
                set("accent", ColorUtil.rgba(122, 140, 255, 255));
                set("accent.alt", ColorUtil.rgba(96, 226, 214, 255));
                n = "Midnight";
            }
        }
        if (save) {
            config.setString("theme.palette", n);
            fire();
        }
    }

    public String paletteName() { return getString("theme.palette", "Midnight"); }

    // ---- accessors ---------------------------------------------------------
    public int background() { return color("menu.background", ColorUtil.rgba(10, 11, 18, 234)); }
    public int surface() { return color("menu.surface", ColorUtil.rgba(17, 18, 29, 255)); }
    public int surfaceAlt() { return color("menu.surfaceAlt", ColorUtil.rgba(24, 26, 40, 255)); }
    public int border() { return color("menu.border", ColorUtil.rgba(40, 43, 66, 255)); }
    public int text() { return color("menu.text", ColorUtil.rgba(238, 240, 250, 255)); }
    public int textDim() { return color("menu.textDim", ColorUtil.rgba(130, 136, 162, 255)); }
    public int accent() { return color("accent", ColorUtil.rgba(122, 140, 255, 255)); }
    public int accentAlt() { return color("accent.alt", ColorUtil.rgba(96, 226, 214, 255)); }

    /** Accent with alpha, e.g. for glow fills. */
    public int accent(int alpha) { return ColorUtil.withAlpha(accent(), alpha); }

    /** Animated accent for gradients: slowly drifts between accent and accentAlt. */
    public int accentFlow(float time, float offset) {
        float t = 0.5f + 0.5f * (float) Math.sin(time * 0.0011f + offset * 3.0f);
        return ColorUtil.lerp(accent(), accentAlt(), t);
    }

    public boolean accentGame() { return config.getBool("accent.game", true); }
    public void setAccentGame(boolean v) { config.setBool("accent.game", v); fire(); }

    public int set(String key, int argb) {
        config.setColor(key, argb);
        return argb;
    }

    public void setColor(String key, int argb) {
        config.setColor(key, argb);
        config.setString("theme.palette", "Custom");
        fire();
    }

    private int color(String key, int def) { return config.getColor(key, def); }
    private String getString(String key, String def) { return config.getString(key, def); }
}
