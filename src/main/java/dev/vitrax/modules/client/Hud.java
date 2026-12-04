package dev.vitrax.modules.client;

import dev.vitrax.modules.Category;
import dev.vitrax.modules.Module;

/** HUD master switch plus module list styling. */
public class Hud extends Module {
    public Hud() {
        super("hud", "HUD", "Draws the module list and media card in game.", Category.CLIENT);
    }

    @Override
    protected boolean defaultEnabled() { return true; }

    public boolean moduleList() { return bool("modulelist", true); }
    public boolean watermark() { return bool("watermark", true); }
    public boolean showCategories() { return bool("categories", true); }
    public boolean mediaCard() { return bool("media", true); }
    public float scale() { return num("scale", 1f); }
    public float listOffsetX() { return num("listx", 6f); }
    public float listOffsetY() { return num("listy", 6f); }
}
