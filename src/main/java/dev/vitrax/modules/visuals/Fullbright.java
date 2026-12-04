package dev.vitrax.modules.visuals;

import dev.vitrax.modules.Category;
import dev.vitrax.modules.Module;
import net.minecraft.client.util.math.MatrixStack;

/**
 * Fullbright: lifts the world lightmap to full brightness.
 *
 * <p>This module is intentionally state-only. 1.21.11 validates the gamma
 * option to 0..1, so writing a raw brightness number into it is rejected and
 * spams "Illegal option value" errors, so the actual work is done by
 * {@code FullbrightMixin}, which forces the lightmap's night-vision factor to
 * 1 while this module is enabled. Keeping the effect in the renderer means it
 * applies instantly with no option churn and leaves the user's saved gamma
 * exactly as it was.
 */
public class Fullbright extends Module {
    public Fullbright() {
        super("fullbright", "Fullbright", "Removes darkness from caves and night.", Category.VISUALS);
    }

    @Override
    public void render(MatrixStack matrices, float tickDelta) {}
}
