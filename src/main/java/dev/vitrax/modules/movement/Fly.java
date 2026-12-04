package dev.vitrax.modules.movement;

import dev.vitrax.modules.Category;
import dev.vitrax.modules.Module;
import net.minecraft.util.math.Vec3d;

/**
 * Fly.
 *
 * Rather than faking packets, this drives the player's own velocity each tick,
 * which the integrated server already accepts for the local player. Modes are
 * "Creative" (ability-based, exactly like vanilla creative flight) and "Glide"
 * (velocity-based, works in survival single player).
 */
public class Fly extends Module {
    private boolean wasFlying;

    public Fly() {
        super("fly", "Fly", "Fly in single player. Creative mode or graceful glide.", Category.MOVEMENT);
    }

    public String mode() { return str("mode", "Glide"); }
    public float speed() { return num("speed", 0.28f); }
    public float verticalSpeed() { return num("vertical", 0.24f); }

    @Override
    protected void onEnable() {
        if (mc.player != null) wasFlying = mc.player.getAbilities().flying;
    }

    @Override
    protected void onDisable() {
        if (mc.player == null) return;
        if ("Creative".equals(mode())) {
            var abilities = mc.player.getAbilities();
            abilities.flying = wasFlying && abilities.allowFlying;
            mc.player.setNoGravity(false);
        } else {
            mc.player.setNoGravity(false);
            Vec3d v = mc.player.getVelocity();
            mc.player.setVelocity(v.x * 0.1, Math.min(0, v.y), v.z * 0.1);
        }
    }

    @Override
    public void tick() {
        if (mc.player == null) return;

        if ("Creative".equals(mode())) {
            var abilities = mc.player.getAbilities();
            if (!abilities.allowFlying) abilities.allowFlying = true;
            abilities.setFlySpeed(Math.max(0.05f, speed() * 0.4f));
            abilities.flying = true;
            mc.player.setNoGravity(true);
            return;
        }

        // Glide: replace vertical velocity with a controlled climb/fall.
        Vec3d velocity = mc.player.getVelocity();
        double vertical = 0;
        if (mc.options.jumpKey.isPressed()) vertical = verticalSpeed();
        else if (mc.options.sneakKey.isPressed()) vertical = -verticalSpeed();

        double forward = 0;
        double strafe = 0;
        if (mc.options.forwardKey.isPressed()) forward += 1;
        if (mc.options.backKey.isPressed()) forward -= 1;
        if (mc.options.leftKey.isPressed()) strafe += 1;
        if (mc.options.rightKey.isPressed()) strafe -= 1;

        float yaw = mc.player.getYaw();
        double rad = Math.toRadians(yaw);
        double sin = Math.sin(rad);
        double cos = Math.cos(rad);

        double motionX = velocity.x * 0.4;
        double motionZ = velocity.z * 0.4;
        if (forward != 0 || strafe != 0) {
            double len = Math.sqrt(forward * forward + strafe * strafe);
            forward /= len;
            strafe /= len;
            double dirX = -sin * forward + cos * strafe;
            double dirZ = cos * forward + sin * strafe;
            motionX = dirX * speed();
            motionZ = dirZ * speed();
        }

        mc.player.setVelocity(motionX, vertical, motionZ);
        mc.player.fallDistance = 0f;
        mc.player.setNoGravity(vertical == 0 && mc.options.jumpKey.isPressed() == false && Math.abs(velocity.y) < 0.08);
    }
}
