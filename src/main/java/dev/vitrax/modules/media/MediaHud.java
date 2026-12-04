package dev.vitrax.modules.media;

import dev.vitrax.modules.Category;
import dev.vitrax.modules.Module;
import dev.vitrax.media.MediaService;
import dev.vitrax.modules.Modules;
import net.minecraft.client.util.math.MatrixStack;

/**
 * Exposes the Spotify card. The card itself is drawn by the HUD so it can be
 * positioned with other elements; this module only gates and configures it.
 */
public class MediaHud extends Module {
    public MediaHud() {
        super("mediahud", "Spotify Card", "Now-playing card fed by the native media bridge.", Category.MEDIA);
    }

    @Override
    protected boolean defaultEnabled() { return true; }

    public boolean showProgress() { return bool("progress", true); }
    public boolean showArtwork() { return bool("artwork", true); }
    public boolean showAlbum() { return bool("album", false); }
    public float width() { return num("width", 208f); }

    public MediaService.Track track() {
        return Modules.media() == null ? MediaService.Track.NONE : Modules.media().current();
    }

    @Override
    public void render(MatrixStack matrices, float tickDelta) {}
}
