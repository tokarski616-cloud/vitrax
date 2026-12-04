package dev.vitrax.modules.combat;

import dev.vitrax.core.ColorUtil;
import dev.vitrax.core.Ease;
import dev.vitrax.modules.Category;
import dev.vitrax.modules.Module;
import dev.vitrax.modules.Modules;
import dev.vitrax.modules.visuals.Esp;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Hand;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Kill Aura.
 *
 * <p>Attacks are gated on the <em>weapon's</em> charge, not a fixed tick delay:
 * in 1.21.11 every weapon has its own attack speed, so a sword, an axe and an
 * empty hand all reach full charge at different times. Reading
 * {@code getAttackCooldownProgress(0)} and firing at 1.0 means each hit lands
 * exactly when vanilla would have allowed the next full-damage swing.
 *
 * <p>Rotations are applied through the player's look vector rather than
 * packets, so it behaves identically in single player and never desyncs.
 */
public class KillAura extends Module {
    private static KillAura instance;

    private LivingEntity target;
    /** Ticks spent aiming at the current target, used to avoid attacking before we face it. */
    private int aimTicks;
    /** Player age at the last swing, for the optional extra delay. */
    private int lastSwingAge;
    private float swingProgress;

    public KillAura() {
        super("killaura", "Kill Aura", "Auto-attacks when your weapon finishes recharging.", Category.COMBAT);
        instance = this;
    }

    public static KillAura get() { return instance; }

    @Override
    protected boolean defaultEnabled() { return false; }

    public float range() { return num("range", 4.2f); }
    public float aimSpeed() { return num("aimspeed", 0.55f); }
    /**
     * Extra time to wait after the weapon reports full charge, in ticks.
     * 0 = swing the instant it is ready.
     */
    public int extraDelay() { return intOpt("delay", 0); }
    public boolean targetPlayers() { return bool("players", true); }
    public boolean targetMobs() { return bool("mobs", true); }
    public boolean onlyVisible() { return bool("visible", true); }
    public boolean throughWalls() { return bool("throughwalls", false); }
    public float rotationStrength() { return num("rotation", 1f); }

    public LivingEntity target() { return target; }

    @Override
    public void onDisable() {
        target = null;
        aimTicks = 0;
    }

    @Override
    public void tick() {
        if (mc.player == null || mc.world == null) return;
        if (mc.interactionManager == null) return;

        LivingEntity next = findTarget();
        if (next != target) {
            target = next;
            aimTicks = 0;
        }
        if (target == null) return;

        if (Math.random() < 0.08) Esp.get().spawnPulse(target);

        lookAt(target);
        aimTicks++;

        // ---- attack, gated on the weapon's own charge ----------------------
        if (!inRange(target)) return;
        if (!canAttackNow()) return;

        mc.interactionManager.attackEntity(mc.player, target);
        mc.player.swingHand(Hand.MAIN_HAND);
        swingProgress = 1f;
        lastSwingAge = mc.player.age;
    }

    /**
     * True when the held weapon is fully charged and we have finished turning
     * toward the target. A short aim grace stops the first hit of a new target
     * from going out sideways.
     */
    private boolean canAttackNow() {
        // vanilla charge of the held item, 0..1
        float charge = mc.player.getAttackCooldownProgress(0f);
        if (charge < 0.999f) return false;

        // don't fire before we're actually facing the target
        if (aimTicks < aimGraceTicks()) return false;

        // optional extra wait after the charge fills
        if (extraDelay() > 0 && !extraDelayElapsed()) return false;

        // vanilla refuses attacks it considers invalid; respect that
        return !mc.player.isUsingItem() || mc.player.getActiveHand() == Hand.MAIN_HAND;
    }

    private boolean extraDelayElapsed() {
        return mc.player.age - lastSwingAge >= extraDelay();
    }

    private int aimGraceTicks() {
        // one tick is enough for a near-instant snap; more when rotations are slow
        return Math.max(1, Math.round(2f * (1f - Ease.clamp01(rotationStrength() * aimSpeed()))));
    }

    @Override
    public void frame(float deltaMs) {
        swingProgress = Math.max(0f, swingProgress - deltaMs / 140f);
    }

    public float swing() { return swingProgress; }

    private boolean inRange(LivingEntity entity) {
        double distance = mc.player.getEyePos().distanceTo(entity.getBoundingBox().getCenter());
        // a little slack so the reach check matches vanilla's own hitbox test
        return distance <= range() + 0.4;
    }

    private LivingEntity findTarget() {
        LivingEntity best = null;
        double bestScore = Double.MAX_VALUE;
        Vec3d eye = mc.player.getEyePos();

        for (Entity entity : mc.world.getEntities()) {
            if (!(entity instanceof LivingEntity living)) continue;
            if (living == mc.player || !living.isAlive() || living.isRemoved()) continue;
            if (living instanceof PlayerEntity player) {
                if (!targetPlayers()) continue;
                if (player.isCreative() || player.isSpectator()) continue;
                if (player == mc.player) continue;
            } else if (living instanceof Monster || living instanceof HostileEntity) {
                if (!targetMobs()) continue;
            } else {
                continue;
            }

            double distance = eye.distanceTo(living.getBoundingBox().getCenter());
            if (distance > range()) continue;
            // "only visible" keeps the aura from reaching through walls; the
            // through-walls switch is the explicit opt-out of that check
            if (onlyVisible() && !throughWalls() && !mc.player.canSee(living)) continue;

            // prefer what we're already looking at, then the nearest
            float[] rot = rotationsTo(living);
            double angle = Math.abs(MathHelper.wrapDegrees(rot[0] - mc.player.getYaw()))
                    + Math.abs(MathHelper.wrapDegrees(rot[1] - mc.player.getPitch()));
            double score = distance + angle * 0.02;
            if (score < bestScore) {
                bestScore = score;
                best = living;
            }
        }
        return best;
    }

    /** Yaw/pitch that point the player's eyes at the target's chest. */
    public float[] rotationsTo(Entity entity) {
        Vec3d eye = mc.player.getEyePos();
        Vec3d point = entity.getBoundingBox().getCenter();
        double dx = point.x - eye.x;
        double dy = point.y - eye.y;
        double dz = point.z - eye.z;
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, horizontal));
        return new float[]{yaw, pitch};
    }

    private void lookAt(LivingEntity entity) {
        float[] rot = rotationsTo(entity);
        float strength = Math.max(0.05f, Math.min(1f, rotationStrength() * aimSpeed()));
        float yawDelta = MathHelper.wrapDegrees(rot[0] - mc.player.getYaw());
        float pitchDelta = MathHelper.wrapDegrees(rot[1] - mc.player.getPitch());
        mc.player.setYaw(mc.player.getYaw() + yawDelta * strength);
        mc.player.setPitch(mc.player.getPitch() + pitchDelta * strength);
    }

    /** Accent for the crosshair plasma, so aura state is visible at a glance. */
    public int auraColor(float time) {
        int base = Modules.theme().accent();
        return ColorUtil.lerp(base, 0xFFFFFFFF, 0.25f + 0.25f * (float) Math.sin(time * 0.004));
    }
}
