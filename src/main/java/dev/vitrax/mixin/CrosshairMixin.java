package dev.vitrax.mixin;

import dev.vitrax.modules.Modules;
import dev.vitrax.modules.visuals.CrosshairPlasma;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hides the vanilla crosshair when the plasma replaces it, then draws the
 * plasma in the same slot. Cancelling at HEAD is safe here because the plasma
 * guarantees its own aim reference dot.
 */
@Mixin(InGameHud.class)
public class CrosshairMixin {
    @Inject(method = "renderCrosshair", at = @At("HEAD"), cancellable = true)
    private void vitrax$replaceCrosshair(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        if (Modules.theme() == null) return;
        CrosshairPlasma plasma = Modules.get("crosshairplasma") instanceof CrosshairPlasma p ? p : null;
        if (plasma == null || !plasma.shouldHideVanilla()) return;
        if (!plasma.enabled()) return;

        float partial = tickCounter.getTickProgress(true);
        float timeMs = (System.currentTimeMillis() % 1_000_000L) + partial;
        plasma.render(context,
                context.getScaledWindowWidth(),
                context.getScaledWindowHeight(),
                timeMs);
        ci.cancel();
    }
}
