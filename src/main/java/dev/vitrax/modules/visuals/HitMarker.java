package dev.vitrax.modules.visuals;

import dev.vitrax.core.ColorUtil;
import dev.vitrax.modules.Category;
import dev.vitrax.modules.Module;
import dev.vitrax.ui.Draw;
import net.minecraft.client.gui.DrawContext;

/**
 * Hit Marker: a short four-blade flash plus a spray of sparks when you land
 * an attack. Duration and colour follow the accent.
 */
public class HitMarker extends Module {
    private long startMs = -1;

    public HitMarker() {
        super("hitmarker", "Hit Marker", "Flash and sparks when your attacks connect.", Category.VISUALS);
    }

    @Override
    protected boolean defaultEnabled() { return true; }

    public float duration() { return num("duration", 260f); }
    public float size() { return num("size", 1f); }
    public boolean sparks() { return bool("sparks", true); }

    /** Called by the attack hooks; safe to call repeatedly. */
    public void trigger() {
        startMs = System.currentTimeMillis();
    }

    @Override
    public void render(DrawContext ctx, int screenWidth, int screenHeight, float timeMs) {
        if (startMs < 0 || mc.options.hudHidden) return;
        float elapsed = (System.currentTimeMillis() - startMs) / duration();
        if (elapsed >= 1f) return;

        float cx = screenWidth / 2f;
        float cy = screenHeight / 2f;
        float ease = 1f - (1f - elapsed) * (1f - elapsed);
        float alpha = 1f - elapsed;
        float reach = (5f + ease * 6f) * size();
        int color = ColorUtil.withAlpha(theme().accent(), Math.round(225 * alpha));

        for (int i = 0; i < 4; i++) {
            double angle = Math.PI / 4 + i * Math.PI / 2;
            float x0 = cx + (float) Math.cos(angle) * (reach * 0.45f);
            float y0 = cy + (float) Math.sin(angle) * (reach * 0.45f);
            float x1 = cx + (float) Math.cos(angle) * reach;
            float y1 = cy + (float) Math.sin(angle) * reach;
            Draw.line(ctx, x0, y0, x1, y1, color, 1.6f);
        }

        if (sparks()) {
            int count = 10;
            for (int i = 0; i < count; i++) {
                double angle = (Math.PI * 2 / count) * i + elapsed * 1.4;
                float dist = reach * (1.2f + ease * 1.5f);
                float x = cx + (float) Math.cos(angle) * dist;
                float y = cy + (float) Math.sin(angle) * dist;
                int sparkAlpha = Math.round(200 * Math.max(0f, alpha - 0.25f));
                Draw.circle(ctx, x, y, 1.2f * alpha, ColorUtil.withAlpha(theme().accentAlt(), sparkAlpha));
            }
        }
    }
}
