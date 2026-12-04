package dev.vitrax.mixin;

import dev.vitrax.modules.Modules;
import dev.vitrax.modules.visuals.CustomSky;
import net.minecraft.client.render.SkyRendering;
import net.minecraft.client.render.state.SkyRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Swaps the sky gradient for the configured colours.
 *
 * 1.21.11 builds a {@link SkyRenderState} each frame and draws the dome from
 * that; overriding {@code skyColor} here is enough to recolour the whole dome
 * (sunset band included) without touching the render pipelines.
 */
@Mixin(SkyRendering.class)
public class SkyMixin {
    @Inject(method = "updateRenderState", at = @At("TAIL"))
    private void vitrax$recolorSky(net.minecraft.client.world.ClientWorld world, float tickProgress,
                                   net.minecraft.client.render.Camera camera, SkyRenderState state,
                                   CallbackInfo ci) {
        if (Modules.theme() == null) return;
        CustomSky sky = Modules.get("customsky") instanceof CustomSky s ? s : null;
        if (sky == null || !sky.enabled()) return;

        state.skyColor = sky.topColor();
        if (sky.accentSunset()) {
            state.sunriseAndSunsetColor = sky.horizonColor();
        }
    }
}
