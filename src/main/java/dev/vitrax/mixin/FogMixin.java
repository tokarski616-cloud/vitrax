package dev.vitrax.mixin;

import dev.vitrax.modules.Modules;
import dev.vitrax.modules.visuals.CustomSky;
import net.minecraft.block.enums.CameraSubmersionType;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.fog.FogRenderer;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Tints distance fog toward the custom sky horizon so the terrain melts into
 * the new sky instead of ending in a mismatched band.
 *
 * <p>Why {@code getFogColor} and not {@code applyFog}: in 1.21.11
 * {@code applyFog} has already written the colour into the fog UBO by the time
 * it returns, and the returned {@link Vector4f} is only a leftover. Patching
 * the return value therefore has no visible effect. {@code getFogColor} is the
 * method that produces the colour the buffer is filled with, so tinting here
 * changes what is actually drawn.
 *
 * <p>Fog is only replaced above water and when the sky module is on, so
 * underwater, lava, powder snow and portal fog keep their vanilla look.
 */
@Mixin(FogRenderer.class)
public class FogMixin {
    @Inject(method = "getFogColor", at = @At("RETURN"), cancellable = true)
    private void vitrax$tintFogColor(Camera camera, float tickProgress, ClientWorld world,
                                     int viewDistance, float skyDarkness,
                                     CallbackInfoReturnable<Vector4f> cir) {
        if (Modules.theme() == null) return;
        CustomSky sky = Modules.get("customsky") instanceof CustomSky s ? s : null;
        if (sky == null || !sky.enabled() || !sky.tintFog()) return;
        if (camera.getSubmersionType() != CameraSubmersionType.NONE) return;
        if (world == null) return;

        Entity focused = camera.getFocusedEntity();
        if (focused != null && focused.isSpectator()) return;

        Vector4f existing = cir.getReturnValue();
        if (existing == null) return;

        int target = sky.fogColor();
        float r = ((target >> 16) & 0xFF) / 255f;
        float g = ((target >> 8) & 0xFF) / 255f;
        float b = (target & 0xFF) / 255f;

        // Keep vanilla's fog factor (w) but move the colour most of the way to ours.
        float mix = 0.72f;
        cir.setReturnValue(new Vector4f(
                existing.x + (r - existing.x) * mix,
                existing.y + (g - existing.y) * mix,
                existing.z + (b - existing.z) * mix,
                existing.w));
    }
}
