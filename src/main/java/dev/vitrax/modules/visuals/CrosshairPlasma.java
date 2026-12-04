package dev.vitrax.modules.visuals;

import dev.vitrax.core.ColorUtil;
import dev.vitrax.core.Noise;
import dev.vitrax.modules.Category;
import dev.vitrax.modules.Module;
import dev.vitrax.modules.Modules;
import dev.vitrax.modules.combat.KillAura;
import dev.vitrax.ui.Draw;
import net.minecraft.client.gui.DrawContext;

/**
 * Crosshair Plasma.
 *
 * Two fluid blobs orbit the crosshair in opposite directions. When Kill Aura
 * is active they tighten, brighten and drag a comb-like wake across the
 * crosshair, so the aura state is readable without looking at the menu.
 */
public class CrosshairPlasma extends Module {
    public CrosshairPlasma() {
        super("crosshairplasma", "Crosshair Plasma", "Twin plasma blobs orbiting your crosshair.", Category.VISUALS);
    }

    @Override
    protected boolean defaultEnabled() { return true; }

    public float size() { return num("size", 1f); }
    public float orbit() { return num("orbit", 1f); }
    public float speed() { return num("speed", 1f); }
    public boolean hideVanilla() { return bool("hidevanilla", true); }
    public boolean trail() { return bool("trail", true); }
    public float auraBoost() { return num("boost", 1f); }

    @Override
    public void render(DrawContext ctx, int screenWidth, int screenHeight, float timeMs) {
        if (mc.options.hudHidden) return;
        if (!mc.options.getPerspective().isFirstPerson()) return;

        KillAura aura = Modules.of(KillAura.class);
        boolean auraActive = aura.enabled() && aura.target() != null;

        float cx = screenWidth / 2f;
        float cy = screenHeight / 2f;
        float time = timeMs * 0.001f * speed();
        float boost = auraActive ? (1f + 0.35f * auraBoost()) : 1f;

        float orbitRadius = (7.5f + 2.5f * (float) Math.sin(time * 1.7f)) * orbit() / boost;
        float blobSize = 3.4f * size() * (auraActive ? 1.25f : 1f);
        int accent = theme().accent();
        int accentAlt = theme().accentAlt();

        // soft halo behind the crosshair
        Draw.glow(ctx, cx, cy, 15f * orbit(), ColorUtil.withAlpha(accent, auraActive ? 110 : 55), 0.9f);

        if (trail() && auraActive) {
            drawWake(ctx, cx, cy, orbitRadius, time, accent, accentAlt);
        }

        for (int i = 0; i < 2; i++) {
            double baseAngle = time * 2.1 * (i == 0 ? 1 : -1) + i * Math.PI;
            float wobble = Noise.value(time * 2.3f + i * 9.1f);
            double angle = baseAngle + wobble * 0.22;
            float r = orbitRadius + wobble * 1.6f;

            float bx = cx + (float) Math.cos(angle) * r;
            float by = cy + (float) Math.sin(angle) * r;

            int tint = ColorUtil.lerp(accent, accentAlt, 0.5f + 0.5f * (float) Math.sin(time * 1.3f + i));
            if (auraActive) tint = ColorUtil.lerp(tint, 0xFFFFFFFF, 0.35f);

            // outer bloom then solid core
            Draw.glow(ctx, bx, by, blobSize * 3.2f, tint, 1.0f);
            Draw.circle(ctx, bx, by, blobSize * 0.72f, ColorUtil.withAlpha(tint, 235));
            Draw.circle(ctx, bx, by, blobSize * 0.34f, 0xFFFFFFFF);
        }

        // faint center dot keeps aim reference clear
        Draw.circle(ctx, cx, cy, 1.0f, ColorUtil.withAlpha(theme().text(), 170));

        if (auraActive) {
            float ring = 9f + 1.6f * (float) Math.sin(time * 5f);
            Draw.ring(ctx, cx, cy, ring + 0.8f, ring - 0.8f, ColorUtil.withAlpha(accent, 150));
        }
    }

    /** Short comet wake behind each blob while Kill Aura is engaged. */
    private void drawWake(DrawContext ctx, float cx, float cy, float radius, float time,
                          int accent, int accentAlt) {
        int points = 26;
        for (int i = points; i > 0; i--) {
            float t = i / (float) points;
            double angle = time * 2.1 + t * 1.25;
            float r = radius + (1f - t) * 2.2f;
            float x = cx + (float) Math.cos(angle) * r;
            float y = cy + (float) Math.sin(angle) * r;
            int alpha = (int) Math.round(110.0 * Math.pow(1f - t, 2.2));
            if (alpha < 4) continue;
            float sz = 1.7f * (1f - t) + 0.25f;
            Draw.circle(ctx, x, y, sz, ColorUtil.withAlpha(
                    ColorUtil.lerp(accent, accentAlt, t), alpha));
        }
        int pointsBack = 18;
        for (int i = pointsBack; i > 0; i--) {
            float t = i / (float) pointsBack;
            double angle = -time * 2.1 - t * 1.1;
            float r = radius + (1f - t) * 1.6f;
            float x = cx + (float) Math.cos(angle) * r;
            float y = cy + (float) Math.sin(angle) * r;
            int alpha = (int) Math.round(90.0 * Math.pow(1f - t, 2.4));
            if (alpha < 4) continue;
            Draw.circle(ctx, x, y, 1.4f * (1f - t) + 0.2f,
                    ColorUtil.withAlpha(ColorUtil.lerp(accentAlt, accent, t), alpha));
        }
    }

    public boolean shouldHideVanilla() { return enabled() && hideVanilla(); }
}
