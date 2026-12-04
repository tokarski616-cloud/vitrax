package dev.vitrax.modules;

import dev.vitrax.core.Config;
import dev.vitrax.core.ConfigIO;
import dev.vitrax.core.Theme;
import net.minecraft.client.MinecraftClient;

/**
 * Base class for every toggleable feature.
 *
 * Modules are intentionally state-only: the game loop calls {@link #tick()} and
 * renderers read {@link #enabled()}. Nothing here touches native code, so a
 * module can never destabilise the JNI media bridge.
 */
public abstract class Module {
    protected final MinecraftClient mc = MinecraftClient.getInstance();

    public final String id;
    public final String name;
    public final String description;
    public final Category category;

    private boolean enabled;
    private int key;
    protected final Config config;

    protected Module(String id, String name, String description, Category category) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.category = category;
        this.config = Modules.config();
    }

    public void init() {
        enabled = config.getBool("module." + id, defaultEnabled());
        key = config.getInt("key." + id, 0);
        onLoad();
    }

    protected boolean defaultEnabled() { return false; }

    protected void onLoad() {}

    public boolean enabled() { return enabled; }

    public void setEnabled(boolean value) {
        if (enabled == value) return;
        enabled = value;
        config.setBool("module." + id, value);
        if (value) onEnable(); else onDisable();
        ConfigIO.save(Modules.file(), config);
        Modules.onChanged();
    }

    public void toggle() { setEnabled(!enabled); }

    public int key() { return key; }

    public void setKey(int keyCode) {
        key = keyCode;
        config.setNum("key." + id, keyCode);
        ConfigIO.save(Modules.file(), config);
    }

    protected void onEnable() {}
    protected void onDisable() {}

    /** Called every client tick while enabled. */
    public void tick() {}

    /** Called every rendered frame for smooth visuals (time in ms). */
    public void frame(float deltaMs) {}

    /** World-space render hook (plasma, nametags, trajectories). */
    public void render(net.minecraft.client.util.math.MatrixStack matrices, float tickDelta) {}

    /** Screen-space render hook (crosshair, hit marker). */
    public void render(net.minecraft.client.gui.DrawContext ctx, int screenWidth, int screenHeight, float timeMs) {}

    public boolean defaultVisible() { return true; }

    // ---- option access, shared by modules and the menu inspector ----------
    public final float num(String key, float def) { return config.getFloat("opt." + id + "." + key, def); }
    public final int intOpt(String key, int def) { return config.getInt("opt." + id + "." + key, def); }
    public final boolean bool(String key, boolean def) { return config.getBool("opt." + id + "." + key, def); }
    public final String str(String key, String def) { return config.getString("opt." + id + "." + key, def); }

    public final void opt(String key, float value) {
        config.setNum("opt." + id + "." + key, value);
        ConfigIO.save(Modules.file(), config);
    }

    public final void opt(String key, int value) { opt(key, (float) value); }

    public final void flag(String key, boolean value) {
        config.setBool("opt." + id + "." + key, value);
        ConfigIO.save(Modules.file(), config);
    }

    public final void text(String key, String value) {
        config.setString("opt." + id + "." + key, value);
        ConfigIO.save(Modules.file(), config);
    }

    protected Theme theme() { return Modules.theme(); }
}
