package dev.vitrax.media;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

import dev.vitrax.core.Config;
import dev.vitrax.core.ConfigIO;
import dev.vitrax.modules.Modules;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Background now-playing reader.
 *
 * Polling happens off-thread on a daemon executor so a slow or hung player
 * never stalls the client. Artwork is downloaded, decoded to a 96x96 texture
 * and uploaded on the render thread only.
 */
public final class MediaService {
    private static final Logger LOGGER = LoggerFactory.getLogger("vitrax/media");

    /** How often the native layer is polled. */
    private static final long POLL_MS = 750;
    /** After this long with a frozen position while "Playing", we extrapolate locally. */
    private static final long DRIFT_GRACE_MS = 2500;

    private final Config config;
    private final Path artCacheDir;

    private volatile Track current = Track.NONE;
    private volatile Track pendingArtwork;
    private volatile boolean running = true;
    private Thread poller;

    private Identifier artTexture;

    /** Artwork keys are compared as strings so a repeat poll costs nothing. */
    private String appliedArtKey = "";
    private String requestedArtKey = "";
    private volatile String downloadedKey = "";
    private volatile BufferedImage downloadedImage;
    private volatile String failedKey = "";

    public MediaService(Config config) {
        this.config = config;
        this.artCacheDir = FabricLoader.getInstance().getGameDir().resolve("vitrax/cache/art");
        try {
            Files.createDirectories(artCacheDir);
        } catch (IOException ignored) {
        }
    }

    public boolean enabled() { return config.getBool("media.enabled", true); }
    public void setEnabled(boolean v) { config.setBool("media.enabled", v); ConfigIO.save(Modules.file(), config); }

    public Track current() { return current; }

    public void start() {
        if (!enabled() || !NativeLoader.ensureLoaded()) return;
        poller = new Thread(this::loop, "vitrax-media");
        poller.setDaemon(true);
        poller.start();
    }

    public void stop() {
        running = false;
        if (poller != null) poller.interrupt();
    }

    private void loop() {
        NativeTrack nativeTrack = new NativeTrack();
        while (running) {
            try {
                if (!enabled()) {
                    current = Track.NONE;
                    Thread.sleep(POLL_MS);
                    continue;
                }
                int ok = NativeMedia.nativePoll(nativeTrack);
                if (ok == 1 && nativeTrack.valid == 1) {
                    current = Track.from(nativeTrack, System.currentTimeMillis());
                } else {
                    current = Track.NONE;
                }
                Thread.sleep(POLL_MS);
            } catch (InterruptedException e) {
                return;
            } catch (Throwable t) {
                LOGGER.warn("media poll failed: {}", t.toString());
                try {
                    Thread.sleep(2000);
                } catch (InterruptedException ignored) {
                    return;
                }
            }
        }
    }

    // ---- texture handling -------------------------------------------------
    /**
     * Runs once per client tick, on the render thread.
     *
     * Downloads happen on a worker thread, but every GL/atlas call stays here:
     * building a {@code NativeImageBackedTexture} off-thread throws
     * "Rendersystem called from wrong thread" in 1.21.11.
     */
    public void tickTextures(MinecraftClient client) {
        String key = current.artUrl();
        if (key.isBlank() || key.equals(failedKey)) return;
        if (key.equals(appliedArtKey)) return;

        if (!key.equals(requestedArtKey)) {
            // new track: kick off exactly one download for this key
            requestedArtKey = key;
            downloadedImage = null;
            Thread worker = new Thread(() -> {
                BufferedImage image = loadArt(key);
                if (image == null) {
                    failedKey = key;
                    return;
                }
                downloadedKey = key;
                downloadedImage = image;
            }, "vitrax-art");
            worker.setDaemon(true);
            worker.start();
            return;
        }

        // download finished? upload it here, on the render thread
        BufferedImage image = downloadedImage;
        if (image == null || !key.equals(downloadedKey)) return;
        downloadedImage = null;
        if (upload(client, key, image)) {
            appliedArtKey = key;
        } else {
            failedKey = key;
        }
    }

    public Identifier artTexture() {
        return artTexture;
    }

    /** Render thread only. Returns true when the texture was registered. */
    private boolean upload(MinecraftClient client, String key, BufferedImage source) {
        try {
            int size = 96;
            BufferedImage scaled = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = scaled.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.drawImage(source, 0, 0, size, size, null);
            g.dispose();

            NativeImage nativeImage = new NativeImage(NativeImage.Format.RGBA, size, size, false);
            for (int y = 0; y < size; y++) {
                for (int x = 0; x < size; x++) {
                    int argb = scaled.getRGB(x, y);
                    int a = (argb >>> 24) & 0xFF;
                    int r = (argb >> 16) & 0xFF;
                    int gg = (argb >> 8) & 0xFF;
                    int b = argb & 0xFF;
                    nativeImage.setColorArgb(x, y, (a << 24) | (r << 16) | (gg << 8) | b);
                }
            }

            Identifier id = Identifier.of("vitrax", "media/artwork_" + Math.abs(key.hashCode()));
            NativeImageBackedTexture texture = new NativeImageBackedTexture(() -> "vitrax artwork", nativeImage);
            var manager = client.getTextureManager();
            Identifier previous = artTexture;
            manager.registerTexture(id, texture);
            artTexture = id;
            if (previous != null && !previous.equals(id)) manager.destroyTexture(previous);
            return true;
        } catch (Throwable t) {
            LOGGER.warn("artwork upload failed: {}", t.toString());
            return false;
        }
    }

    private BufferedImage loadArt(String url) {
        try {
            String key = Integer.toHexString(url.hashCode());
            Path cached = artCacheDir.resolve(key + ".img");
            if (Files.isRegularFile(cached)) {
                try (InputStream in = Files.newInputStream(cached)) {
                    return javax.imageio.ImageIO.read(in);
                }
            }
            if (url.startsWith("file://")) {
                try (InputStream in = Files.newInputStream(Path.of(URI.create(url)))) {
                    return javax.imageio.ImageIO.read(in);
                }
            }
            if (!url.startsWith("http://") && !url.startsWith("https://")) return null;

            HttpURLConnection connection = (HttpURLConnection) URI.create(url).toURL().openConnection();
            connection.setConnectTimeout(2000);
            connection.setReadTimeout(3000);
            connection.setRequestProperty("User-Agent", "Vitrax/1.0");
            try (InputStream in = connection.getInputStream()) {
                BufferedImage image = javax.imageio.ImageIO.read(in);
                if (image != null) {
                    try {
                        javax.imageio.ImageIO.write(image, "png", cached.toFile());
                    } catch (IOException ignored) {
                    }
                }
                return image;
            }
        } catch (Throwable t) {
            return null;
        }
    }

    /** Immutable snapshot of what is playing. */
    public record Track(String status, String app, String title, String artist, String album,
                        String artUrl, long positionMs, long lengthMs, long sampledAtMs) {

        public static final Track NONE = new Track("", "", "", "", "", "", 0, 0, 0);

        public static Track from(NativeTrack n, long now) {
            return new Track(
                    n.status == null ? "" : n.status,
                    n.app == null ? "" : n.app,
                    n.title == null ? "" : n.title,
                    n.artist == null ? "" : n.artist,
                    n.album == null ? "" : n.album,
                    n.artUrl == null ? "" : n.artUrl,
                    n.positionMs, n.lengthMs, now);
        }

        public boolean present() { return !title.isBlank(); }
        public boolean playing() { return status.equalsIgnoreCase("Playing"); }
        public boolean paused() { return status.equalsIgnoreCase("Stopped") || status.equalsIgnoreCase("Paused"); }

        /**
         * Interpolated position. Players update MPRIS position only every few
         * seconds, so we advance locally while playing and clamp at the end.
         */
        public long position(long now) {
            long base = positionMs;
            if (playing()) base += Math.max(0, now - sampledAtMs);
            if (lengthMs > 0) base = Math.min(base, lengthMs);
            return Math.max(0, base);
        }

        public float progress(long now) {
            if (lengthMs <= 0) return 0f;
            return Math.max(0f, Math.min(1f, position(now) / (float) lengthMs));
        }
    }
}
