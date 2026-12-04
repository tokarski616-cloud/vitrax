package dev.vitrax.media;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;

import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Loads the platform JNI library that ships inside the jar.
 *
 * One jar, three operating systems: the correct library is copied out of
 * {@code /native/<os>/} into the game directory and loaded with an absolute
 * path so it never collides with another mod's copy.
 */
public final class NativeLoader {
    private static final Logger LOGGER = LoggerFactory.getLogger("vitrax/native");

    private static boolean attempted;
    private static boolean loaded;
    private static String backend = "none";

    private NativeLoader() {}

    public static synchronized boolean ensureLoaded() {
        if (attempted) return loaded;
        attempted = true;

        String os = osFolder();
        String libName = libraryName(os);
        if (os == null || libName == null) {
            LOGGER.warn("No media backend for this platform; Spotify card stays empty.");
            return false;
        }

        String resource = "/native/" + os + "/" + libName;
        try {
            Path dir = FabricLoader.getInstance().getGameDir().resolve("vitrax/native").resolve(os);
            Files.createDirectories(dir);
            Path target = dir.resolve(libName);

            try (InputStream in = NativeLoader.class.getResourceAsStream(resource)) {
                if (in == null) {
                    LOGGER.warn("Missing packaged library {}", resource);
                    return false;
                }
                Path tmp = dir.resolve(libName + ".tmp");
                Files.copy(in, tmp, StandardCopyOption.REPLACE_EXISTING);
                Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
            }
            target.toFile().setExecutable(true);

            System.load(target.toAbsolutePath().toString());
            backend = NativeMedia.nativeBackend();
            loaded = true;
            LOGGER.info("Media backend '{}' ready ({})", backend, os);
        } catch (IOException | UnsatisfiedLinkError e) {
            LOGGER.warn("Could not load media backend: {}", e.toString());
        }
        return loaded;
    }

    public static boolean isLoaded() { return loaded; }
    public static String backend() { return backend; }

    private static String osFolder() {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        if (os.contains("win")) return "windows";
        if (os.contains("mac") || os.contains("darwin")) return "macos";
        if (os.contains("linux")) return "linux";
        return null;
    }

    private static String libraryName(String os) {
        return switch (os) {
            case "windows" -> "vitrax_media.dll";
            case "macos" -> "libvitrax_media.dylib";
            case "linux" -> "libvitrax_media.so";
            default -> null;
        };
    }
}
