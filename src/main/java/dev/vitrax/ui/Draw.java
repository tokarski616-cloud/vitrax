package dev.vitrax.ui;

import dev.vitrax.core.ColorUtil;
import dev.vitrax.core.Theme;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.util.Identifier;

/**
 * Drawing primitives for the Vitrax menu.
 *
 * Minecraft 1.21.11 only offers axis-aligned fills, so rounded corners and
 * soft glow are built from per-scanline spans. That keeps the look smooth at
 * any scaling factor without extra render pipelines or shaders.
 */
public final class Draw {
    private Draw() {}

    /** Alpha of a rounded rect at an inset from its edge, for a corner radius r. */
    private static float cornerCoverage(float x, float y, float w, float h, float radius) {
        if (radius <= 0.01f) return 1f;
        float r = Math.min(radius, Math.min(w, h) * 0.5f);
        float cx = Math.min(Math.max(x, r), w - r);
        float cy = Math.min(Math.max(y, r), h - r);
        float dx = x - cx;
        float dy = y - cy;
        float dist = (float) Math.sqrt(dx * dx + dy * dy);
        // 1px feather around the arc edge.
        return Math.max(0f, Math.min(1f, r - dist + 0.5f));
    }

    /**
     * Filled rounded rectangle. Rounded corners are approximated by insetting
     * the top/bottom rows, which matches a circular corner within a pixel.
     */
    public static void roundedRect(DrawContext ctx, float x, float y, float w, float h,
                                   float radius, int color) {
        if (w <= 0 || h <= 0) return;
        int baseAlpha = ColorUtil.alpha(color);
        if (baseAlpha <= 0) return;
        float r = Math.min(radius, Math.min(w, h) * 0.5f);
        int rows = Math.max(1, Math.round(h));
        int whole = (int) Math.floor(y);
        for (int i = 0; i < rows; i++) {
            float rowY = y + i + 0.5f;
            float inset = 0f;
            if (rowY < y + r) {
                float dy = (y + r) - rowY;
                inset = r - (float) Math.sqrt(Math.max(0f, r * r - dy * dy));
            } else if (rowY > y + h - r) {
                float dy = rowY - (y + h - r);
                inset = r - (float) Math.sqrt(Math.max(0f, r * r - dy * dy));
            }
            int alpha = baseAlpha;
            if (inset > 0.05f) {
                // soften the very edge of the arc
                alpha = Math.round(baseAlpha * Math.max(0.35f, 1f - inset / Math.max(1f, r)));
            }
            int px = (int) Math.floor(x + inset);
            int pw = (int) Math.ceil(w - inset * 2f);
            if (pw > 0) ctx.fill(px, whole + i, px + pw, whole + i + 1, ColorUtil.withAlpha(color, alpha));
        }
    }

    public static void roundedRect(DrawContext ctx, float x, float y, float w, float h, float radius) {
        roundedRect(ctx, x, y, w, h, radius, 0xFFFFFFFF);
    }

    /** 1px outline following the same corner geometry. */
    public static void roundedOutline(DrawContext ctx, float x, float y, float w, float h,
                                      float radius, int color, float thickness) {
        int t = Math.max(1, Math.round(thickness));
        roundedRect(ctx, x, y, w, h, radius, color);
        // punch the interior by drawing the inside in "transparent" is not possible
        // without blending maths, so instead draw four edge spans.
        // Top and bottom bars with corner insets:
        float r = Math.min(radius, Math.min(w, h) * 0.5f);
        // left/right vertical spans
        ctx.fill((int) x, (int) (y + r), (int) Math.ceil(x + t), (int) (y + h - r), color);
        ctx.fill((int) Math.ceil(x + w - t), (int) (y + r), (int) Math.ceil(x + w), (int) (y + h - r), color);
        ctx.fill((int) (x + r), (int) y, (int) (x + w - r), (int) y + t, color);
        ctx.fill((int) (x + r), (int) Math.ceil(y + h - t), (int) (x + w - r), (int) Math.ceil(y + h), color);
        // corner arcs
        drawArc(ctx, x + r, y + r, r, (float) Math.PI, (float) (Math.PI * 1.5f), color, thickness);
        drawArc(ctx, x + w - r, y + r, r, (float) (Math.PI * 1.5f), (float) (Math.PI * 2f), color, thickness);
        drawArc(ctx, x + r, y + h - r, r, (float) (Math.PI * 0.5f), (float) Math.PI, color, thickness);
        drawArc(ctx, x + w - r, y + h - r, r, 0f, (float) (Math.PI * 0.5f), color, thickness);
    }

    /** Draws a circular arc as small line segments. */
    public static void drawArc(DrawContext ctx, float cx, float cy, float radius,
                               float startAngle, float endAngle, int color, float thickness) {
        int steps = Math.max(6, (int) (radius * 2.2f));
        float prevX = cx + (float) Math.cos(startAngle) * radius;
        float prevY = cy + (float) Math.sin(startAngle) * radius;
        for (int i = 1; i <= steps; i++) {
            float a = startAngle + (endAngle - startAngle) * (i / (float) steps);
            float x = cx + (float) Math.cos(a) * radius;
            float y = cy + (float) Math.sin(a) * radius;
            line(ctx, prevX, prevY, x, y, color, thickness);
            prevX = x;
            prevY = y;
        }
    }

    /** Thick line as a quad, without relying on GL line widths. */
    public static void line(DrawContext ctx, float x1, float y1, float x2, float y2, int color, float thickness) {
        float dx = x2 - x1;
        float dy = y2 - y1;
        float len = (float) Math.sqrt(dx * dx + dy * dy);
        if (len < 0.0001f) return;
        float nx = -dy / len * thickness * 0.5f;
        float ny = dx / len * thickness * 0.5f;
        quad(ctx,
                x1 + nx, y1 + ny,
                x2 + nx, y2 + ny,
                x2 - nx, y2 - ny,
                x1 - nx, y1 - ny,
                color);
    }

    /**
     * Fills an arbitrary quad. Guards against self-intersection by splitting
     * into two triangles; both are drawn as horizontal spans so no custom
     * pipeline is needed.
     */
    public static void quad(DrawContext ctx,
                            float ax, float ay, float bx, float by,
                            float cx, float cy, float dx, float dy, int color) {
        triangle(ctx, ax, ay, bx, by, cx, cy, color);
        triangle(ctx, ax, ay, cx, cy, dx, dy, color);
    }

    public static void triangle(DrawContext ctx,
                                float ax, float ay, float bx, float by,
                                float cx, float cy, int color) {
        int minY = (int) Math.floor(Math.min(ay, Math.min(by, cy)));
        int maxY = (int) Math.ceil(Math.max(ay, Math.max(by, cy)));
        if (maxY - minY > 4000) return;
        for (int y = minY; y < maxY; y++) {
            float sy = y + 0.5f;
            float[] xs = new float[3];
            int n = 0;
            if (crosses(ay, by, sy)) xs[n++] = ax + (sy - ay) / (by - ay) * (bx - ax);
            if (crosses(by, cy, sy)) xs[n++] = bx + (sy - by) / (cy - by) * (cx - bx);
            if (crosses(cy, ay, sy)) xs[n++] = cx + (sy - cy) / (ay - cy) * (ax - cx);
            if (n < 2) continue;
            float left = Math.min(xs[0], xs[1]);
            float right = Math.max(xs[0], xs[1]);
            int x0 = (int) Math.floor(left);
            int x1 = (int) Math.ceil(right);
            if (x1 > x0) ctx.fill(x0, y, x1, y + 1, color);
        }
    }

    private static boolean crosses(float y0, float y1, float y) {
        return (y0 <= y && y1 > y) || (y1 <= y && y0 > y);
    }

    /** Soft radial glow, built from stacked translucent circles. */
    public static void glow(DrawContext ctx, float cx, float cy, float radius, int color, float strength) {
        int layers = 14;
        for (int i = layers; i >= 1; i--) {
            float t = i / (float) layers;
            float r = radius * t;
            int a = Math.round(ColorUtil.alpha(color) * strength * (1f - t) * 0.55f);
            if (a <= 1) continue;
            circle(ctx, cx, cy, r, ColorUtil.withAlpha(color, a));
        }
    }

    public static void circle(DrawContext ctx, float cx, float cy, float radius, int color) {
        int minY = (int) Math.floor(cy - radius);
        int maxY = (int) Math.ceil(cy + radius);
        for (int y = minY; y < maxY; y++) {
            float dy = (y + 0.5f) - cy;
            float sq = radius * radius - dy * dy;
            if (sq <= 0) continue;
            float half = (float) Math.sqrt(sq);
            int x0 = (int) Math.floor(cx - half);
            int x1 = (int) Math.ceil(cx + half);
            if (x1 > x0) ctx.fill(x0, y, x1, y + 1, color);
        }
    }

    /** Ring with adjustable inner radius, used for the crosshair plasma. */
    public static void ring(DrawContext ctx, float cx, float cy, float outer, float inner, int color) {
        circle(ctx, cx, cy, outer, color);
        if (inner > 0.2f) {
            // erase by blending: not possible; instead draw spans between radii
            // handled by caller via blended draw order. This fallback draws annulus.
            ringSpans(ctx, cx, cy, outer, inner, color);
        }
    }

    private static void ringSpans(DrawContext ctx, float cx, float cy, float outer, float inner, int color) {
        int minY = (int) Math.floor(cy - outer);
        int maxY = (int) Math.ceil(cy + outer);
        for (int y = minY; y < maxY; y++) {
            float dy = (y + 0.5f) - cy;
            float outerSq = outer * outer - dy * dy;
            if (outerSq <= 0) continue;
            float outerHalf = (float) Math.sqrt(outerSq);
            float innerSq = inner * inner - dy * dy;
            float innerHalf = innerSq > 0 ? (float) Math.sqrt(innerSq) : 0f;
            int leftOuter = (int) Math.floor(cx - outerHalf);
            int rightOuter = (int) Math.ceil(cx + outerHalf);
            if (innerHalf <= 0.2f) {
                if (rightOuter > leftOuter) ctx.fill(leftOuter, y, rightOuter, y + 1, color);
            } else {
                int leftInner = (int) Math.ceil(cx - innerHalf);
                int rightInner = (int) Math.floor(cx + innerHalf);
                if (leftInner > leftOuter) ctx.fill(leftOuter, y, leftInner, y + 1, color);
                if (rightOuter > rightInner) ctx.fill(rightInner, y, rightOuter, y + 1, color);
            }
        }
    }

    /** Vertical two-tone gradient with corner rounding via clipping bands. */
    public static void gradientRect(DrawContext ctx, float x, float y, float w, float h,
                                    int top, int bottom) {
        int minY = (int) Math.floor(y);
        int maxY = (int) Math.ceil(y + h);
        for (int row = minY; row < maxY; row++) {
            float t = (row + 0.5f - y) / Math.max(0.001f, h);
            int c = ColorUtil.lerp(top, bottom, t);
            ctx.fill((int) x, row, (int) Math.ceil(x + w), row + 1, c);
        }
    }

    public static void horizontalLine(DrawContext ctx, float x, float y, float w, int color) {
        ctx.fill((int) x, (int) y, (int) Math.ceil(x + w), (int) y + 1, color);
    }

    // ---- text --------------------------------------------------------------
    public static void text(DrawContext ctx, TextRenderer font, String s, float x, float y, int color, boolean shadow) {
        ctx.drawText(font, s, Math.round(x), Math.round(y), color, shadow);
    }

    public static int textWidth(TextRenderer font, String s) {
        return font.getWidth(s);
    }

    public static void textCentered(DrawContext ctx, TextRenderer font, String s, float cx, float y, int color, boolean shadow) {
        text(ctx, font, s, cx - font.getWidth(s) / 2f, y, color, shadow);
    }

    public static void textRight(DrawContext ctx, TextRenderer font, String s, float right, float y, int color, boolean shadow) {
        text(ctx, font, s, right - font.getWidth(s), y, color, shadow);
    }

    /** Text clipped to a width with a trailing ellipsis. */
    public static String trim(TextRenderer font, String s, int maxWidth) {
        if (font.getWidth(s) <= maxWidth) return s;
        StringBuilder out = new StringBuilder();
        int limit = maxWidth - font.getWidth("...");
        for (char c : s.toCharArray()) {
            if (font.getWidth(out.toString() + c) > limit) break;
            out.append(c);
        }
        return out + "...";
    }

    /** Sprite blit helper for the media artwork. */
    public static void texture(DrawContext ctx, Identifier id, float x, float y, float w, float h, float alpha) {
        int a = Math.round(255 * Math.max(0f, Math.min(1f, alpha)));
        ctx.drawTexture(RenderPipelines.GUI_TEXTURED, id,
                Math.round(x), Math.round(y), 0f, 0f, Math.round(w), Math.round(h),
                Math.round(w), Math.round(h), ColorUtil.rgba(255, 255, 255, a));
    }

    /**
     * Placeholder artwork when no image is available or before it downloads:
     * a soft gradient tile with a vinyl hole, so the card never looks broken.
     */
    public static void artworkPlaceholder(DrawContext ctx, float x, float y, float size, Theme theme, float time) {
        int a = theme.accent(90);
        roundedRect(ctx, x, y, size, size, 12f, ColorUtil.withAlpha(theme.surfaceAlt(), 255));
        for (int row = 0; row < size; row++) {
            float t = row / size;
            int c = ColorUtil.lerp(ColorUtil.withAlpha(theme.accent(), 120), ColorUtil.withAlpha(theme.accentAlt(), 160), t);
            ctx.fill((int) x, (int) y + row, (int) (x + size), (int) y + row + 1, c);
        }
        float cx = x + size / 2f;
        float cy = y + size / 2f;
        circle(ctx, cx, cy, size * 0.30f, ColorUtil.rgba(12, 12, 16, 190));
        circle(ctx, cx, cy, size * 0.06f, ColorUtil.withAlpha(theme.accent(), 255));
        glow(ctx, cx, cy, size * 0.5f, theme.accent(70), 0.7f);
    }
}
