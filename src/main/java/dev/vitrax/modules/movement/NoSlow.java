package dev.vitrax.modules.movement;

import dev.vitrax.modules.Category;
import dev.vitrax.modules.Module;

/**
 * No Slow: keeps full speed while using items (eating, drinking, blocking).
 * Vanilla multiplies movement input by 0.2 in that state, so we simply restore
 * the input multiplier for the local player.
 */
public class NoSlow extends Module {
    public NoSlow() {
        super("noslow", "No Slow", "No slowdown while eating, drinking or blocking.", Category.MOVEMENT);
    }

    @Override
    public void tick() {
        if (mc.player == null) return;
        if (mc.player.isUsingItem()) {
            // The movement input is already captured this tick, so nudge the
            // player forward at full speed when they are actively moving.
            var input = mc.player.input;
            if (input == null) return;
            var movement = input.getMovementInput();
            if (movement.lengthSquared() > 0.0001f) {
                mc.player.setVelocity(
                        mc.player.getVelocity().x + movement.x * 0.09,
                        mc.player.getVelocity().y,
                        mc.player.getVelocity().z + movement.y * 0.09);
            }
        }
    }
}
