package dev.vitrax.modules;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import dev.vitrax.core.Config;
import dev.vitrax.core.ConfigIO;
import dev.vitrax.core.Theme;
import dev.vitrax.media.MediaService;
import dev.vitrax.modules.combat.AimAssist;
import dev.vitrax.modules.combat.AutoClicker;
import dev.vitrax.modules.combat.KillAura;
import dev.vitrax.modules.combat.TriggerBot;
import dev.vitrax.modules.client.Hud;
import dev.vitrax.modules.client.SelfDestruct;
import dev.vitrax.modules.media.MediaHud;
import dev.vitrax.modules.movement.Fly;
import dev.vitrax.modules.movement.NoSlow;
import dev.vitrax.modules.movement.Sprint;
import dev.vitrax.modules.visuals.CustomSky;
import dev.vitrax.modules.visuals.Esp;
import dev.vitrax.modules.visuals.CrosshairPlasma;
import dev.vitrax.modules.visuals.Fullbright;
import dev.vitrax.modules.visuals.HitMarker;
import dev.vitrax.modules.visuals.Nametags;
import dev.vitrax.modules.visuals.Trajectories;
import net.fabricmc.loader.api.FabricLoader;

/** Central registry: stable order keeps the menu layout predictable. */
public final class Modules {
    private static final List<Module> ALL = new ArrayList<>();
    private static final Map<String, Module> BY_ID = new LinkedHashMap<>();

    private static Config config;
    private static Theme theme;
    private static MediaService media;
    private static boolean initialized;

    private Modules() {}

    public static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("vitrax/settings.properties");
    }

    public static void init() {
        if (initialized) return;
        initialized = true;

        config = ConfigIO.load(file());
        theme = new Theme(config);
        media = new MediaService(config);

        // Combat
        register(new KillAura());
        register(new AimAssist());
        register(new TriggerBot());
        register(new AutoClicker());
        // Movement
        register(new Fly());
        register(new Sprint());
        register(new NoSlow());
        // Visuals
        register(new Esp());
        register(new CrosshairPlasma());
        register(new CustomSky());
        register(new Nametags());
        register(new Trajectories());
        register(new HitMarker());
        register(new Fullbright());
        // Media
        register(new MediaHud());
        // Client
        register(new Hud());
        register(new SelfDestruct());

        for (Module m : ALL) m.init();
    }

    private static void register(Module module) {
        ALL.add(module);
        BY_ID.put(module.id, module);
    }

    public static List<Module> all() { return ALL; }

    public static List<Module> byCategory(Category category) {
        List<Module> out = new ArrayList<>();
        for (Module m : ALL) if (m.category == category) out.add(m);
        return out;
    }

    public static Module get(String id) { return BY_ID.get(id); }

    @SuppressWarnings("unchecked")
    public static <T extends Module> T of(Class<T> type) {
        for (Module m : ALL) if (type.isInstance(m)) return (T) m;
        throw new IllegalStateException("Module not registered: " + type.getSimpleName());
    }

    public static Config config() { return config; }
    public static Theme theme() { return theme; }
    public static MediaService media() { return media; }

    public static void tick() {
        for (Module m : ALL) if (m.enabled()) m.tick();
    }

    public static void frame(float deltaMs) {
        for (Module m : ALL) if (m.enabled()) m.frame(deltaMs);
    }

    /** Called when any module or theme setting changes so saves stay current. */
    public static void onChanged() {
        if (config != null) ConfigIO.save(file(), config);
    }

    public static void saveAll() {
        if (config != null) ConfigIO.save(file(), config);
    }
}
