package dev.vitrax;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import dev.vitrax.media.MediaService;
import dev.vitrax.media.NativeLoader;
import dev.vitrax.modules.Module;
import dev.vitrax.modules.Modules;
import dev.vitrax.modules.client.SelfDestruct;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Self-destruct implementation.
 *
 * Deliberately conservative about what it deletes:
 *   - always: disables modules, restores vanilla state, stops polling
 *   - optionally: removes Vitrax's own settings and the extracted native lib
 *   - never: the jar/loader files of the running game
 *
 * The last point matters: on Windows the jar is memory-mapped by the JVM, so
 * deleting it mid-run either fails or corrupts the install. Instead we write an
 * uninstall script that runs after the game exits, and tell the player where
 * the jar is.
 */
public final class SelfDestructRuntime {
    private static final Logger LOGGER = LoggerFactory.getLogger("vitrax/selfdestruct");
    private static boolean unloaded;

    private SelfDestructRuntime() {}

    public static boolean unloaded() { return unloaded; }

    public static void run(SelfDestruct settings) {
        MinecraftClient client = MinecraftClient.getInstance();

        // 1. stop everything cleanly
        for (Module module : Modules.all()) {
            if (module.enabled()) module.setEnabled(false);
        }
        Modules.media().stop();
        unloaded = true;

        // 2. restore vanilla visuals
        if (client.options != null) {
            client.options.getGamma().setValue(1.0);
        }

        List<Path> removed = new ArrayList<>();

        // 3. optional: delete settings
        if (settings.deleteSettings()) {
            Path settingsFile = Modules.file();
            try {
                Files.deleteIfExists(settingsFile);
                removed.add(settingsFile);
            } catch (IOException e) {
                LOGGER.warn("could not delete settings: {}", e.toString());
            }
        }

        // 4. optional: native library + caches
        if (settings.deleteLoader()) {
            Path gameDir = FabricLoader.getInstance().getGameDir();
            deleteTree(gameDir.resolve("vitrax/native"), removed);
            deleteTree(gameDir.resolve("vitrax/cache"), removed);
            Path modJar = locateJar();
            if (modJar != null) {
                writeUninstallScript(gameDir.resolve("vitrax/uninstall-vitrax.txt"), modJar);
                removed.add(gameDir.resolve("vitrax/uninstall-vitrax.txt"));
            }
        }

        LOGGER.info("Vitrax unloaded. Removed: {}", removed);
        if (client.player != null) {
            String message = removed.isEmpty()
                    ? "Vitrax unloaded."
                    : "Vitrax unloaded and removed " + removed.size() + " file(s).";
            client.player.sendMessage(net.minecraft.text.Text.literal("[Vitrax] " + message), false);
        }
    }

    private static boolean deleteTree(Path root, List<Path> removed) {
        if (!Files.exists(root)) return true;
        try (var walk = Files.walk(root)) {
            walk.sorted(java.util.Comparator.reverseOrder()).forEach(path -> {
                try {
                    if (Files.deleteIfExists(path)) removed.add(path);
                } catch (IOException ignored) {
                }
            });
            return true;
        } catch (IOException e) {
            LOGGER.warn("could not delete {}: {}", root, e.toString());
            return false;
        }
    }

    private static Path locateJar() {
        try {
            var container = FabricLoader.getInstance().getModContainer("vitrax");
            if (container.isEmpty()) return null;
            return container.get().getOrigin().getPaths().stream().findFirst().orElse(null);
        } catch (Throwable t) {
            return null;
        }
    }

    /**
     * A plain instruction file, not an auto-executing script - the user decides
     * whether to delete the jar after the game closes.
     */
    private static void writeUninstallScript(Path out, Path jar) {
        String note = """
                Vitrax full removal
                ===================
                1. Close Minecraft completely.
                2. Delete this mod file:
                   %s
                3. Delete the folder:
                   %s
                4. Delete your settings, if still present:
                   %s

                Vitrax never deletes its own jar while the game is running;
                the JVM keeps it open, and doing so can corrupt the install.
                """.formatted(
                jar.toAbsolutePath(),
                FabricLoader.getInstance().getGameDir().resolve("vitrax").toAbsolutePath(),
                Modules.file().toAbsolutePath());
        try {
            Files.createDirectories(out.getParent());
            Files.writeString(out, note);
        } catch (IOException e) {
            LOGGER.warn("could not write uninstall note: {}", e.toString());
        }
    }
}
