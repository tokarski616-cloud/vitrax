package dev.vitrax.modules.combat;

import dev.vitrax.modules.Category;
import dev.vitrax.modules.Module;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;

/**
 * Trigger Bot: hits whatever is under the crosshair the moment it is there.
 * Works only when a living entity is the current crosshair target, so it never
 * swings at air.
 *
 * <p>Like {@link KillAura}, the swing is gated on the held weapon's charge
 * rather than a fixed tick counter, so every hit lands at full damage and the
 * timing matches vanilla for swords, axes and fists alike.
 */
public class TriggerBot extends Module {
    /** Player age of the last swing, for the optional extra wait. */
    private int lastSwingAge;

    public TriggerBot() {
        super("triggerbot", "Trigger Bot", "Attacks the entity under your crosshair automatically.", Category.COMBAT);
    }

    /** Extra ticks to wait after the weapon reports full charge. 0 = swing immediately. */
    public int delay() { return intOpt("delay", 0); }
    public boolean playersOnly() { return bool("playersonly", false); }
    public float range() { return num("range", 3.6f); }

    @Override
    public void onDisable() {
        lastSwingAge = 0;
    }

    @Override
    public void tick() {
        if (mc.player == null || mc.world == null || mc.interactionManager == null) return;
        if (!(mc.crosshairTarget instanceof EntityHitResult hit)) return;
        if (hit.getType() != HitResult.Type.ENTITY) return;
        if (!(hit.getEntity() instanceof LivingEntity living) || !living.isAlive() || living.isRemoved()) return;
        if (living == mc.player) return;
        if (playersOnly() && !(living instanceof PlayerEntity)) return;
        if (mc.player.getEyePos().distanceTo(living.getBoundingBox().getCenter()) > range() + 0.4) return;

        // only swing when the held weapon is fully charged
        if (mc.player.getAttackCooldownProgress(0f) < 0.999f) return;
        if (delay() > 0 && mc.player.age - lastSwingAge < delay()) return;

        mc.interactionManager.attackEntity(mc.player, living);
        mc.player.swingHand(Hand.MAIN_HAND);
        lastSwingAge = mc.player.age;
    }
}
