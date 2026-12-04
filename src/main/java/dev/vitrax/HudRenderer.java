package dev.vitrax;

import dev.vitrax.core.ColorUtil;
import dev.vitrax.core.Ease;
import dev.vitrax.media.MediaService;
import dev.vitrax.modules.Module;
import dev.vitrax.modules.Modules;
import dev.vitrax.modules.client.Hud;
import dev.vitrax.modules.media.MediaHud;
import dev.vitrax.modules.visuals.CrosshairPlasma;
import dev.vitrax.modules.visuals.HitMarker;
import dev.vitrax.ui.Draw;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;

/**
 * In-game HUD. Drawn as a Fabric HUD layer so it respects F1 and GUI scale,
 * and kept intentionally sparse: watermark, module list, media card, plus the
 * screen-space visuals that are not part of the crosshair.
 */
public final class HudRenderer {
    private static float intro;
    private static long lastFrameNanos;

    private HudRenderer() {}

    public static void render(DrawContext ctx, RenderTickCounter tickCounter) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.options == null || mc.options.hudHidden) return;
        if (Modules.theme() == null) return;

        long now = System.currentTimeMillis();
        float delta = lastFrameNanos == 0 ? 16f
                : Math.min(64f, (System.nanoTime() - lastFrameNanos) / 1_000_000f);
        lastFrameNanos = System.nanoTime();
        intro = Ease.approach(intro, 1f, 0.32f, delta);
        CrosshairPlasma plasma = Modules.get("crosshairplasma") instanceof CrosshairPlasma p ? p : null;
        HitMarker hitMarker = Modules.get("hitmarker") instanceof HitMarker h ? h : null;

        Hud hud = Modules.of(Hud.class);
        float scale = hud.scale();
        var matrices = ctx.getMatrices();
        matrices.pushMatrix();
        matrices.scale(scale, scale);

        int screenW = (int) (ctx.getScaledWindowWidth() / scale);
        int screenH = (int) (ctx.getScaledWindowHeight() / scale);

        if (hud.watermark()) drawWatermark(ctx, screenW, screenH, now);
        if (hud.moduleList()) drawModuleList(ctx, screenW, screenH, now);
        if (hud.mediaCard()) drawMediaCard(ctx, screenW, screenH, now);

        matrices.popMatrix();

        if (hitMarker != null && hitMarker.enabled()) {
            hitMarker.render(ctx, ctx.getScaledWindowWidth(), ctx.getScaledWindowHeight(), now);
        }
    }

    private static void drawWatermark(DrawContext ctx, int w, int h, long now) {
        var theme = Modules.theme();
        String label = "VITRAX";
        float x = 8;
        float y = 8;
        float pillW = MinecraftClient.getInstance().textRenderer.getWidth(label) + 26;
        Draw.roundedRect(ctx, x, y, pillW, 18, 6f, ColorUtil.withAlpha(theme.surface(), 190));
        Draw.glow(ctx, x + 12, y + 9, 14f, theme.accent(110), 0.9f);
        Draw.circle(ctx, x + 10, y + 9, 3f, theme.accent());
        Draw.text(ctx, MinecraftClient.getInstance().textRenderer, label, x + 17, y + 5, theme.text(), false);

        String sub = dev.vitrax.media.NativeLoader.backend();
        if (!sub.isEmpty() && !"none".equals(sub)) {
            Draw.text(ctx, MinecraftClient.getInstance().textRenderer, sub.toUpperCase(), x + pillW + 6, y + 5, theme.textDim(), false);
        }
    }

    private static void drawModuleList(DrawContext ctx, int w, int h, long now) {
        var theme = Modules.theme();
        Hud hud = Modules.of(Hud.class);
        float x = w - 8;
        float y = 10;
        var font = MinecraftClient.getInstance().textRenderer;

        for (Module module : Modules.all()) {
            if (!module.enabled() || !module.defaultVisible()) continue;
            String text = module.name;
            int tw = font.getWidth(text);
            float pillW = tw + 22;

            Draw.roundedRect(ctx, x - pillW, y, pillW, 16, 5f, ColorUtil.withAlpha(theme.surface(), 175));
            ctx.fill((int) (x - pillW), (int) y + 3, (int) (x - pillW + 2), (int) y + 13, theme.accent());
            Draw.circle(ctx, x - pillW + 7, y + 8, 1.8f, theme.accent());
            Draw.text(ctx, font, text, x - pillW + 12, y + 4, theme.text(), false);

            // animated accent underline
            float pulse = 0.6f + 0.4f * (float) Math.sin(now * 0.004 + module.name.hashCode() * 0.1);
            ctx.fill((int) (x - pillW + 12), (int) y + 15,
                    (int) (x - pillW + 12 + (pillW - 16) * pulse), (int) y + 16,
                    theme.accent(120));
            y += 19;
        }
    }

    private static void drawMediaCard(DrawContext ctx, int w, int h, long now) {
        MediaService media = Modules.media();
        if (media == null) return;
        var track = media.current();
        MediaHud settings = Modules.of(MediaHud.class);

        var theme = Modules.theme();
        var font = MinecraftClient.getInstance().textRenderer;
        float cardW = settings.width();
        float cardH = 74;
        float x = w - cardW - 8;
        float y = h - cardH - 8;

        // glass card
        Draw.roundedRect(ctx, x + 1, y + 3, cardW, cardH, 10f, 0x55000000);
        Draw.roundedRect(ctx, x, y, cardW, cardH, 10f, ColorUtil.withAlpha(theme.surface(), 205));
        Draw.roundedOutline(ctx, x + 0.5f, y + 0.5f, cardW - 1, cardH - 1, 10f, theme.border(), 1f);

        float artSize = 54;
        float artX = x + 9;
        float artY = y + 10;
        var art = media.artTexture();
        if (settings.showArtwork() && art != null) {
            Draw.texture(ctx, art, artX, artY, artSize, artSize, 1f);
        } else {
            Draw.artworkPlaceholder(ctx, artX, artY, artSize, theme, now * 0.001f);
        }

        float textX = artX + artSize + 9;
        float textW = cardW - (textX - x) - 9;

        if (!track.present()) {
            Draw.text(ctx, font, "Nothing playing", textX, y + 14, theme.text(), false);
            Draw.text(ctx, font, "open a player to begin", textX, y + 26, theme.textDim(), false);
            Draw.text(ctx, font, "media bridge: " + dev.vitrax.media.NativeLoader.backend(),
                    textX, y + 48, theme.textDim(), false);
            return;
        }

        Draw.text(ctx, font, Draw.trim(font, track.title(), (int) textW), textX, y + 11, theme.text(), false);
        Draw.text(ctx, font, Draw.trim(font, track.artist(), (int) textW), textX, y + 22, theme.textDim(), false);
        if (settings.showAlbum() && !track.album().isBlank()) {
            Draw.text(ctx, font, Draw.trim(font, track.album(), (int) textW), textX, y + 33, theme.textDim(), false);
        }

        float barY = y + cardH - 22;
        if (settings.showProgress()) {
            float progress = track.progress(now);
            Draw.roundedRect(ctx, textX, barY, textW, 3, 1.5f, theme.border());
            Draw.roundedRect(ctx, textX, barY, Math.max(3, textW * progress), 3, 1.5f, theme.accent());
            Draw.glow(ctx, textX + textW * progress, barY + 1.5f, 8f, theme.accent(90), 0.9f);

            String left = formatTime(track.position(now));
            String right = track.lengthMs() > 0 ? formatTime(track.lengthMs()) : "--:--";
            Draw.text(ctx, font, left, textX, barY + 6, theme.textDim(), false);
            Draw.textRight(ctx, font, right, textX + textW, barY + 6, theme.textDim(), false);
        } else {
            Draw.text(ctx, font, track.playing() ? "NOW PLAYING" : "PAUSED",
                    textX, barY - 2, theme.accent(), false);
        }

        // app badge
        String app = track.app().isBlank() ? "media" : track.app();
        int appW = font.getWidth(app) + 12;
        Draw.roundedRect(ctx, x + cardW - appW - 8, y + 8, appW, 14, 4f, ColorUtil.withAlpha(theme.accent(), 40));
        Draw.text(ctx, font, app, x + cardW - appW - 2, y + 11, theme.accent(), false);
    }

    private static String formatTime(long millis) {
        if (millis < 0) millis = 0;
        long total = millis / 1000;
        long minutes = total / 60;
        long seconds = total % 60;
        return String.format(java.util.Locale.ROOT, "%d:%02d", minutes, seconds);
    }
}
