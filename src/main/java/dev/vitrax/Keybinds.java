package dev.vitrax;

import dev.vitrax.modules.Module;
import dev.vitrax.modules.Modules;
import net.minecraft.client.MinecraftClient;
import org.lwjgl.glfw.GLFW;

import java.util.HashMap;
import java.util.Map;

/**
 * Module keybind polling.
 *
 * <p>The GLFW state is read directly instead of through {@code KeyBinding},
 * because module keys are user-chosen at runtime: {@code KeyBinding} needs its
 * {@code KEY_TO_BINDINGS} index rebuilt whenever a bound key changes, which is
 * easy to get subtly wrong and leaves the bind dead until a restart.
 *
 * <p>Edges are tracked per physical key, so holding a key toggles once. Keys
 * are ignored entirely while a screen is open, which keeps typing in chat and
 * the menu from firing modules.
 */
public final class Keybinds {
    private static final Map<Integer, Boolean> DOWN = new HashMap<>();

    private Keybinds() {}

    /** Called at the end of every client tick. */
    public static void tick(MinecraftClient client) {
        if (client == null || client.getWindow() == null) return;
        if (client.currentScreen != null) {
            // forget held state so a key pressed in a screen doesn't fire on close
            DOWN.clear();
            return;
        }

        long handle = client.getWindow().getHandle();
        for (Module module : Modules.all()) {
            int key = module.key();
            if (key <= 0) continue;

            boolean down = GLFW.glfwGetKey(handle, key) == GLFW.GLFW_PRESS;
            boolean was = Boolean.TRUE.equals(DOWN.get(key));
            if (down && !was) {
                module.toggle();
            }
            DOWN.put(key, down);
        }
    }

    /** True when the physical key is currently held (used by rebind UI). */
    public static boolean isDown(MinecraftClient client, int key) {
        if (client == null || client.getWindow() == null || key <= 0) return false;
        return GLFW.glfwGetKey(client.getWindow().getHandle(), key) == GLFW.GLFW_PRESS;
    }
}
