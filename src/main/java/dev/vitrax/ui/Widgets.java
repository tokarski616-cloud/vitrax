package dev.vitrax.ui;

import java.util.function.Consumer;
import java.util.function.Supplier;

import dev.vitrax.core.ColorUtil;
import dev.vitrax.core.Theme;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import org.lwjgl.glfw.GLFW;

/**
 * Immediate-mode widgets styled to look like a native ImGui build: flat dark
 * surfaces, 1px hairlines, accent glows and tight typography.
 */
public final class Widgets {
    private final TextRenderer font;
    private final Theme theme;

    public Widgets(TextRenderer font, Theme theme) {
        this.font = font;
        this.theme = theme;
    }

    public TextRenderer font() { return font; }
    public Theme theme() { return theme; }

    // ---- toggle switch -----------------------------------------------------
    public boolean toggle(DrawContext ctx, UiContext ui, String id, float x, float y, boolean value) {
        float w = 26, h = 13;
        boolean hover = ui.hovered(x, y, w, h);
        boolean changed = false;
        if (hover) {
            ui.hotId = id;
            if (ui.leftDown && !id.equals(ui.dragId)) {
                ui.dragId = id;
                changed = true;
            }
        }
        if (!ui.leftDown && id.equals(ui.dragId)) ui.dragId = null;

        int trackOff = ColorUtil.lerp(theme.surfaceAlt(), theme.border(), hover ? 0.6f : 0.25f);
        int trackOn = theme.accent();
        int track = value ? trackOn : trackOff;

        Draw.roundedRect(ctx, x, y, w, h, h / 2f, track);
        if (value) {
            Draw.glow(ctx, x + w - h / 2f, y + h / 2f, 15f, theme.accent(90), 0.8f);
        }
        float knobX = value ? x + w - h + 2 : x + 2;
        Draw.circle(ctx, knobX + (h - 4) / 2f, y + h / 2f, (h - 4) / 2f, value ? 0xFFFFFFFF : theme.textDim());
        return value != (changed ? true : value) ? !value : value;
    }

    /** Toggle that reports the new value through the consumer. */
    public void toggle(DrawContext ctx, UiContext ui, String id, float x, float y, boolean value, Consumer<Boolean> setter) {
        boolean hover = ui.hovered(x, y, 26, 13);
        if (hover) {
            ui.hotId = id;
            if (ui.leftDown && !id.equals(ui.dragId)) {
                ui.dragId = id;
                setter.accept(!value);
            }
        }
        if (!ui.leftDown && id.equals(ui.dragId)) ui.dragId = null;

        float w = 26, h = 13;
        int track = value ? theme.accent() : ColorUtil.lerp(theme.surfaceAlt(), theme.border(), hover ? 0.6f : 0.25f);
        Draw.roundedRect(ctx, x, y, w, h, h / 2f, track);
        if (value) Draw.glow(ctx, x + w - h / 2f, y + h / 2f, 15f, theme.accent(90), 0.8f);
        float knobX = value ? x + w - h + 2 : x + 2;
        Draw.circle(ctx, knobX + (h - 4) / 2f, y + h / 2f, (h - 4) / 2f, value ? 0xFFFFFFFF : theme.textDim());
    }

    // ---- slider ------------------------------------------------------------
    public void slider(DrawContext ctx, UiContext ui, String id, float x, float y, float w,
                       float value, float min, float max, String label, String suffix,
                       Consumer<Float> setter) {
        float h = 30;
        boolean hover = ui.hovered(x, y, w, h);
        if (hover) {
            ui.hotId = id;
            if (ui.leftDown && ui.dragId == null) ui.beginDrag(id, value);
        }
        if (id.equals(ui.dragId)) {
            if (ui.leftDown) {
                float t = Math.max(0f, Math.min(1f, (ui.mouseX - x) / w));
                float next = min + (max - min) * t;
                setter.accept(next);
                value = next;
            } else {
                ui.dragId = null;
            }
        }

        float t = max - min <= 0.0001f ? 0f : (value - min) / (max - min);
        t = Math.max(0f, Math.min(1f, t));

        Draw.text(ctx, font, label, x, y, theme.text(), false);
        String shown = format(value) + suffix;
        Draw.textRight(ctx, font, shown, x + w, y, hover ? theme.accent() : theme.textDim(), false);

        float barY = y + 14;
        float barH = 5;
        Draw.roundedRect(ctx, x, barY, w, barH, barH / 2f, theme.surfaceAlt());
        Draw.roundedRect(ctx, x, barY, Math.max(barH, w * t), barH, barH / 2f, theme.accent());
        Draw.glow(ctx, x + w * t, barY + barH / 2f, 12f, theme.accent(80), 0.8f);

        float knobR = hover || id.equals(ui.dragId) ? 4.2f : 3.2f;
        Draw.circle(ctx, x + w * t, barY + barH / 2f, knobR, 0xFFFFFFFF);
    }

    // ---- segmented control ------------------------------------------------
    public void segmented(DrawContext ctx, UiContext ui, String id, float x, float y, float w,
                          String[] options, int selected, Consumer<Integer> setter) {
        float h = 20;
        float seg = w / options.length;
        Draw.roundedRect(ctx, x, y, w, h, 6f, theme.surfaceAlt());
        for (int i = 0; i < options.length; i++) {
            float sx = x + seg * i;
            boolean hover = ui.hovered(sx, y, seg, h);
            boolean active = i == selected;
            if (hover && ui.leftDown && !id.equals(ui.dragId)) {
                ui.dragId = id;
                ui.hotId = id;
                setter.accept(i);
            }
            if (active) {
                Draw.roundedRect(ctx, sx + 1, y + 1, seg - 2, h - 2, 5f, theme.accent());
            }
            int color = active ? 0xFF10131C : (hover ? theme.text() : theme.textDim());
            Draw.textCentered(ctx, font, options[i], sx + seg / 2f, y + 6, color, false);
        }
        if (!ui.leftDown && id.equals(ui.dragId)) ui.dragId = null;
    }

    // ---- text input --------------------------------------------------------
    public void textField(DrawContext ctx, UiContext ui, String id, float x, float y, float w,
                          String value, Consumer<String> setter) {
        float h = 20;
        boolean hover = ui.hovered(x, y, w, h);
        if (hover) {
            ui.hotId = id;
            if (ui.leftDown && !id.equals(ui.dragId)) {
                ui.dragId = id;
                ui.focusId = id;
                ui.textBuffer = new StringBuilder(value);
            }
        }
        if (!ui.leftDown && id.equals(ui.dragId)) ui.dragId = null;
        boolean focused = id.equals(ui.focusId);

        Draw.roundedRect(ctx, x, y, w, h, 6f, theme.surfaceAlt());
        Draw.roundedOutline(ctx, x + 0.5f, y + 0.5f, w - 1, h - 1, 6f,
                focused ? theme.accent() : theme.border(), 1f);

        String shown = value;
        int width = (int) w - 12;
        if (font.getWidth(shown) > width) {
            shown = shown.substring(Math.max(0, shown.length() - 24));
        }
        Draw.text(ctx, font, shown, x + 6, y + 6, theme.text(), false);
        if (focused && (ui.frameMs / 500) % 2 == 0) {
            ctx.fill((int) (x + 6 + font.getWidth(shown) + 1), (int) (y + 5), (int) (x + 7 + font.getWidth(shown) + 1), (int) (y + h - 5), theme.accent());
        }
    }

    // ---- colour swatch -----------------------------------------------------
    public void colorSwatch(DrawContext ctx, UiContext ui, String id, float x, float y,
                            int color, Consumer<Integer> picker) {
        float size = 14;
        boolean hover = ui.hovered(x, y, size, size);
        if (hover && ui.leftDown && !id.equals(ui.dragId)) {
            ui.dragId = id;
            ui.hotId = id;
            picker.accept(color);
        }
        if (!ui.leftDown && id.equals(ui.dragId)) ui.dragId = null;

        Draw.roundedRect(ctx, x, y, size, size, 4f, color);
        Draw.roundedOutline(ctx, x, y, size, size, 4f, hover ? theme.accent() : theme.border(), 1f);
    }

    // ---- HSV picker --------------------------------------------------------
    /**
     * Compact picker: a hue bar plus a saturation/value square. Returns the
     * updated colour, which the caller persists when it changes.
     */
    public int colorPicker(DrawContext ctx, UiContext ui, String id, float x, float y, float w,
                           int color, Consumer<Integer> setter) {
        float square = w - 22;
        float[] hsv = ColorUtil.toHsv(color);
        int alpha = ColorUtil.alpha(color);

        // saturation / value square
        boolean hoverSq = ui.hovered(x, y, square, square);
        if (hoverSq && ui.leftDown && ui.dragId == null) ui.beginDrag(id + ".sv", hsv[0]);
        if ((id + ".sv").equals(ui.dragId)) {
            if (ui.leftDown) {
                float s = Math.max(0f, Math.min(1f, (ui.mouseX - x) / square));
                float v = 1f - Math.max(0f, Math.min(1f, (ui.mouseY - y) / square));
                hsv[1] = s;
                hsv[2] = v;
                int next = ColorUtil.hsv(hsv[0], s, v, alpha);
                setter.accept(next);
                color = next;
            } else {
                ui.dragId = null;
            }
        }

        // draw SV square: base hue, then white and black gradients
        Draw.roundedRect(ctx, x, y, square, square, 5f, ColorUtil.hsv(hsv[0], 1f, 1f, alpha));
        for (int i = 0; i < square; i++) {
            float t = i / square;
            ctx.fill((int) x, (int) y + i, (int) (x + square), (int) y + i + 1,
                    ColorUtil.rgba(255, 255, 255, Math.round(255 * (1f - t) * 0.95f)));
        }
        for (int i = 0; i < square; i++) {
            float t = i / (float) square;
            ctx.fill((int) x, (int) y + i, (int) (x + square), (int) y + i + 1,
                    ColorUtil.rgba(0, 0, 0, Math.round(255 * t * 0.98f)));
        }
        Draw.roundedOutline(ctx, x, y, square, square, 5f, theme.border(), 1f);
        Draw.circle(ctx, x + hsv[1] * square, y + (1f - hsv[2]) * square, 3.4f, 0xFFFFFFFF);

        // hue bar
        float barX = x + square + 8;
        float barW = 12;
        boolean hoverHue = ui.hovered(barX, y, barW, square);
        if (hoverHue && ui.leftDown && ui.dragId == null) ui.beginDrag(id + ".hue", hsv[0]);
        if ((id + ".hue").equals(ui.dragId)) {
            if (ui.leftDown) {
                float h = Math.max(0f, Math.min(0.9999f, (ui.mouseY - y) / square));
                hsv[0] = h;
                int next = ColorUtil.hsv(h, Math.max(hsv[1], 0.35f), Math.max(hsv[2], 0.35f), alpha);
                setter.accept(next);
                color = next;
            } else {
                ui.dragId = null;
            }
        }
        for (int i = 0; i < square; i++) {
            float h = i / square;
            ctx.fill((int) barX, (int) y + i, (int) (barX + barW), (int) y + i + 1, ColorUtil.hsv(h, 0.9f, 1f));
        }
        Draw.roundedOutline(ctx, barX, y, barW, square, 4f, theme.border(), 1f);
        Draw.circle(ctx, barX + barW / 2f, y + hsv[0] * square, 3.2f, 0xFFFFFFFF);

        Draw.text(ctx, font, ColorUtil.toHex(color).toUpperCase(), x, y + square + 6, theme.textDim(), false);
        return color;
    }

    // ---- keybind -----------------------------------------------------------
    public void keybind(DrawContext ctx, UiContext ui, String id, float x, float y, float w,
                        int key, boolean listening, Consumer<Integer> setter) {
        float h = 18;
        boolean hover = ui.hovered(x, y, w, h);
        if (hover) {
            ui.hotId = id;
            if (ui.leftDown && !id.equals(ui.dragId)) {
                ui.dragId = id;
                setter.accept(-1); // signals "start listening"
            }
        }
        if (!ui.leftDown && id.equals(ui.dragId)) ui.dragId = null;

        String label = listening ? "press a key..." : keyName(key);
        Draw.roundedRect(ctx, x, y, w, h, 5f, hover ? theme.surfaceAlt() : theme.surface());
        Draw.roundedOutline(ctx, x, y, w, h, 5f, listening ? theme.accent() : theme.border(), 1f);
        Draw.textCentered(ctx, font, label, x + w / 2f, y + 5,
                listening ? theme.accent() : theme.textDim(), false);
    }

    public static String keyName(int key) {
        if (key <= 0) return "NONE";
        String name = GLFW.glfwGetKeyName(key, 0);
        if (name != null && !name.isBlank()) return name.toUpperCase();
        return switch (key) {
            case GLFW.GLFW_KEY_LEFT_SHIFT -> "LSHIFT";
            case GLFW.GLFW_KEY_RIGHT_SHIFT -> "RSHIFT";
            case GLFW.GLFW_KEY_LEFT_CONTROL -> "LCTRL";
            case GLFW.GLFW_KEY_RIGHT_CONTROL -> "RCTRL";
            case GLFW.GLFW_KEY_LEFT_ALT -> "LALT";
            case GLFW.GLFW_KEY_RIGHT_ALT -> "RALT";
            case GLFW.GLFW_KEY_SPACE -> "SPACE";
            case GLFW.GLFW_KEY_TAB -> "TAB";
            case GLFW.GLFW_KEY_ENTER -> "ENTER";
            case GLFW.GLFW_KEY_BACKSPACE -> "BACKSPACE";
            case GLFW.GLFW_KEY_ESCAPE -> "ESC";
            default -> "KEY " + key;
        };
    }

    public static String format(float value) {
        if (Math.abs(value - Math.round(value)) < 0.001f) return Integer.toString(Math.round(value));
        return String.format(java.util.Locale.ROOT, "%.2f", value);
    }

    /** A labelled row with a control on the right. */
    public void row(DrawContext ctx, float x, float y, float w, String label, String hint) {
        Draw.text(ctx, font, label, x, y, theme.text(), false);
        if (hint != null && !hint.isBlank()) {
            Draw.textRight(ctx, font, hint, x + w, y, theme.textDim(), false);
        }
    }
}
