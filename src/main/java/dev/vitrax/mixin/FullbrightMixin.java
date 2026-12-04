package dev.vitrax.mixin;

import dev.vitrax.modules.Modules;
import dev.vitrax.modules.visuals.Fullbright;
import net.minecraft.client.render.LightmapTextureManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Fullbright, applied at the lightmap's brightness factor.
 *
 * <p>Previous approaches are both wrong on 1.21.11 and were replaced here:
 *
 * <ul>
 *   <li>Writing a large value into the vanilla gamma option. Gamma is a
 *       {@code SimpleOption} whose callbacks reject anything outside 0..1, so
 *       values like {@code 16.0} are dropped, spamming
 *       "Illegal option value ... for Brightness" every tick while changing
 *       nothing. Brightness above 1 is not expressible through that option.</li>
 *   <li>Forcing {@code GameRenderer.getNightVisionStrength} to 1. That call
 *       only happens inside a {@code hasStatusEffect(NIGHT_VISION)} branch, so
 *       it never fires without the effect, and hooking the method itself also
 *       affects fog rendering.</li>
 * </ul>
 *
 * <p>{@code LightmapTextureManager.update} computes the brightness factor as
 * {@code max(0, gamma - darknessScale)} and writes it into the lightmap UBO.
 * That {@code Math.max} is the single place where the user's brightness turns
 * into what the shader calls {@code BrightnessFactor}, so redirecting it to 1
 * saturates the lightmap exactly the way the shader expects. Because it is the
 * same value vanilla writes, it composes correctly with skylight, block light
 * and night vision instead of overriding the shader output.
 */
@Mixin(LightmapTextureManager.class)
public class FullbrightMixin {
    @Redirect(
            method = "update",
            at = @At(value = "INVOKE", target = "Ljava/lang/Math;max(FF)F"))
    private float vitrax$brightnessFactor(float zero, float gammaMinusDarkness) {
        if (Modules.theme() != null) {
            Fullbright fullbright = Modules.get("fullbright") instanceof Fullbright f ? f : null;
            if (fullbright != null && fullbright.enabled()) {
                return 1f;
            }
        }
        return Math.max(zero, gammaMinusDarkness);
    }
}
