package dev.vitrax.modules.combat;

import dev.vitrax.modules.Category;
import dev.vitrax.modules.Module;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.EntityHitResult;

/**
 * Auto Clicker: presses attack for you while you hold attack.
 *
 * <p>The CPS setting is a <em>ceiling</em>, not the hit rate. Vanilla refuses
 * attacks made before the held weapon reaches full charge, and any hit landed
 * early does reduced damage, so the module only fires once
 * {@code getAttackCooldownProgress(0)} is full. Holding left click on a sword
 * therefore produces one full-damage hit per sword recharge, which is the
 * fastest the game allows regardless of the CPS value.
 */
public class AutoClicker extends Module {
    /** Tick index of the next allowed swing, derived from the CPS ceiling. */
    private int cooldown;

    public AutoClicker() {
        super("autoclicker", "Auto Clicker", "Attacks for you as your weapon recharges.", Category.COMBAT);
    }

    /** Upper bound on clicks per second. The weapon's charge can still be slower. */
    public int cps() { return intOpt("cps", 12); }
    public boolean onlyWeapon() { return bool("onlyweapon", false); }

    @Override
    public void onDisable() {
        cooldown = 0;
    }

    @Override
    public void tick() {
        if (mc.player == null || mc.currentScreen != null) return;
        if (mc.options == null || !mc.options.attackKey.isPressed()) {
            cooldown = 0;
            return;
        }
        if (onlyWeapon() && !isWeapon()) return;
        if (mc.interactionManager == null) return;

        if (cooldown > 0) {
            cooldown--;
            return;
        }

        // never swing before the weapon is ready: early hits deal reduced damage
        if (mc.player.getAttackCooldownProgress(0f) < 0.999f) return;

        if (mc.crosshairTarget instanceof EntityHitResult hit
                && hit.getEntity() instanceof LivingEntity living
                && living.isAlive()
                && living != mc.player) {
            mc.interactionManager.attackEntity(mc.player, living);
        }
        mc.player.swingHand(Hand.MAIN_HAND);
        cooldown = Math.max(1, Math.round(20f / Math.max(1, cps())));
    }

    private boolean isWeapon() {
        String name = mc.player.getMainHandStack().getItem().toString();
        return name.contains("sword") || name.contains("axe") || name.contains("trident");
    }
}
