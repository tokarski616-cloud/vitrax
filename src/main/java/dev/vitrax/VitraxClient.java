package dev.vitrax;

import dev.vitrax.modules.Modules;
import dev.vitrax.ui.VitraxScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

/**
 * Entry point. Wires the module registry, keybinds, HUD layer and world
 * rendering without touching the native media bridge's lifetime.
 */
public class VitraxClient implements ClientModInitializer {
    public static final String MOD_ID = "vitrax";

    private static KeyBinding menuKey;
    private static long lastFrameNanos;

    @Override
    public void onInitializeClient() {
        Modules.init();
        Modules.media().start();

        menuKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.vitrax.menu",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_RIGHT_SHIFT,
                KeyBinding.Category.MISC));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (SelfDestructRuntime.unloaded()) return;

            // Always drain the queue: an unread press while the menu is open
            // would otherwise fire the moment it closes and reopen the screen.
            while (menuKey.wasPressed()) {
                if (!(client.currentScreen instanceof VitraxScreen)) {
                    client.setScreen(new VitraxScreen());
                }
            }

            // user-chosen module keys, polled straight from GLFW
            Keybinds.tick(client);

            Modules.tick();
            Modules.media().tickTextures(client);
        });

        // Smooth world visuals: call frame() at the real display framerate
        // rather than a fixed 16ms, so animations stay smooth on high-Hz screens.
        WorldRenderEvents.AFTER_ENTITIES.register(context -> {
            if (SelfDestructRuntime.unloaded()) return;
            long now = System.nanoTime();
            float deltaMs = lastFrameNanos == 0 ? 16f
                    : Math.min(64f, (now - lastFrameNanos) / 1_000_000f);
            lastFrameNanos = now;
            Modules.frame(deltaMs);
            float tickDelta = client().getRenderTickCounter().getTickProgress(true);
            for (var module : Modules.all()) {
                if (!module.enabled()) continue;
                if (module instanceof dev.vitrax.modules.visuals.Esp esp) esp.render(context.matrices(), tickDelta);
                else if (module instanceof dev.vitrax.modules.visuals.Nametags tags) tags.render(context.matrices(), tickDelta);
                else if (module instanceof dev.vitrax.modules.visuals.Trajectories traj) traj.render(context.matrices(), tickDelta);
            }
        });

        // Screen-space HUD: module list, watermark, Spotify card, hit marker.
        HudElementRegistry.addLast(Identifier.of(MOD_ID, "hud"), (context, tickCounter) -> {
            if (SelfDestructRuntime.unloaded()) return;
            HudRenderer.render(context, tickCounter);
        });

        // Keep the menu key from firing while a screen is open.
        ClientTickEvents.START_CLIENT_TICK.register(client -> {
            if (client.currentScreen == null) return;
            while (menuKey.wasPressed()) {
                // consumed by the screen instead
            }
        });
    }

    private static net.minecraft.client.MinecraftClient client() {
        return net.minecraft.client.MinecraftClient.getInstance();
    }
}
