package dev.vitrax.modules.combat;

import dev.vitrax.modules.Category;
import dev.vitrax.modules.Module;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Aim Assist: gently pulls the view toward whatever is closest to the
 * crosshair. Deliberately weaker than Kill Aura and only nudges the camera.
 */
public class AimAssist extends Module {
    public AimAssist() {
        super("aimassist", "Aim Assist", "Smoothly pulls your aim toward nearby targets.", Category.COMBAT);
    }

    public float range() { return num("range", 4.5f); }
    public float speed() { return num("speed", 0.14f); }
    public float fov() { return num("fov", 55f); }
    public boolean vertical() { return bool("vertical", true); }

    @Override
    public void tick() {
        if (mc.player == null || mc.world == null) return;

        Entity candidate = closestToCrosshair();
        if (candidate == null) return;

        Vec3d eye = mc.player.getEyePos();
        Vec3d point = candidate.getBoundingBox().getCenter();
        double dx = point.x - eye.x;
        double dy = point.y - eye.y;
        double dz = point.z - eye.z;
        double horizontal = Math.sqrt(dx * dx + dz * dz);

        float targetYaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        float targetPitch = (float) -Math.toDegrees(Math.atan2(dy, horizontal));

        float yawDelta = MathHelper.wrapDegrees(targetYaw - mc.player.getYaw());
        float pitchDelta = vertical() ? MathHelper.wrapDegrees(targetPitch - mc.player.getPitch()) : 0f;

        float s = speed();
        mc.player.setYaw(mc.player.getYaw() + yawDelta * s);
        if (vertical()) mc.player.setPitch(mc.player.getPitch() + pitchDelta * s);
    }

    private Entity closestToCrosshair() {
        Entity best = null;
        double bestAngle = fov() / 2.0;
        Vec3d eye = mc.player.getEyePos();
        float yaw = mc.player.getYaw();
        float pitch = mc.player.getPitch();

        for (Entity entity : mc.world.getEntities()) {
            if (!(entity instanceof LivingEntity living) || living == mc.player || !living.isAlive()) continue;
            if (living instanceof PlayerEntity p && (p.isCreative() || p.isSpectator())) continue;
            if (living instanceof Monster || living instanceof PlayerEntity) {
                // eligible
            } else {
                continue;
            }
            double distance = eye.distanceTo(living.getBoundingBox().getCenter());
            if (distance > range()) continue;

            Vec3d point = living.getBoundingBox().getCenter();
            double dx = point.x - eye.x;
            double dy = point.y - eye.y;
            double dz = point.z - eye.z;
            double horizontal = Math.sqrt(dx * dx + dz * dz);
            float targetYaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
            float targetPitch = (float) -Math.toDegrees(Math.atan2(dy, horizontal));

            double angle = Math.hypot(MathHelper.wrapDegrees(targetYaw - yaw), MathHelper.wrapDegrees(targetPitch - pitch));
            if (angle < bestAngle) {
                bestAngle = angle;
                best = living;
            }
        }
        return best;
    }
}
