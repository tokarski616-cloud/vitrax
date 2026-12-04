package dev.vitrax.modules.visuals;

import dev.vitrax.core.ColorUtil;
import dev.vitrax.core.ConfigIO;
import dev.vitrax.modules.Category;
import dev.vitrax.modules.Module;
import dev.vitrax.modules.Modules;
import net.minecraft.client.util.math.MatrixStack;

/**
 * Custom Sky: replaces the vanilla sky gradient, and can tint fog and the
 * lightmap accent to match, so the whole world carries the chosen palette.
 *
 * The sky colours are stored as a vertical gradient; the renderer is a mixin on
 * SkyRendering that samples {@link #skyColor} instead of the dimension default.
 */
public class CustomSky extends Module {
    public static final int[] PRESETS = {
            0xFF0B1026, // midnight
            0xFF1B0E2E, // violet dusk
            0xFF071A1F, // deep teal
            0xFF2A0A12, // ember
            0xFF101014, // void
    };

    public CustomSky() {
        super("customsky", "Custom Sky", "Replace the sky with your own gradient.", Category.VISUALS);
    }

    @Override
    protected boolean defaultEnabled() { return true; }

    public int preset() { return intOpt("preset", 0); }
    public boolean tintFog() { return bool("fog", true); }
    public boolean accentSunset() { return bool("sunset", true); }
    public boolean stars() { return bool("stars", true); }
    public float intensity() { return num("intensity", 1f); }

    /** Top of the sky dome. */
    public int topColor() {
        int custom = Modules.config().getColor("sky.top", 0);
        int base = custom != 0 ? custom : PRESETS[Math.max(0, Math.min(PRESETS.length - 1, preset()))];
        int accent = theme().accent();
        return ColorUtil.lerp(base, accent, 0.22f * intensity());
    }

    /** Horizon glow, usually a brighter mix of accent + accentAlt. */
    public int horizonColor() {
        int custom = Modules.config().getColor("sky.horizon", 0);
        int base = custom != 0 ? custom : 0xFF0A0D1A;
        int blend = ColorUtil.lerp(theme().accent(), theme().accentAlt(), 0.5f);
        return ColorUtil.lerp(base, blend, 0.55f * intensity());
    }

    public void setTop(int argb) {
        Modules.config().setColor("sky.top", argb);
        ConfigIO.save(Modules.file(), Modules.config());
    }

    public void setHorizon(int argb) {
        Modules.config().setColor("sky.horizon", argb);
        ConfigIO.save(Modules.file(), Modules.config());
    }

    /** Colour used by the fog mixin. */
    public int fogColor() {
        return ColorUtil.lerp(horizonColor(), theme().accent(), 0.15f);
    }

    @Override
    public void render(MatrixStack matrices, float tickDelta) {}
}
