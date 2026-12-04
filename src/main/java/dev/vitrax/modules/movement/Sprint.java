package dev.vitrax.modules.movement;

import dev.vitrax.modules.Category;
import dev.vitrax.modules.Module;

/** Keeps sprint held whenever you move forward. */
public class Sprint extends Module {
    public Sprint() {
        super("sprint", "Sprint", "Always sprint while moving forward.", Category.MOVEMENT);
    }

    @Override
    protected boolean defaultEnabled() { return true; }

    public boolean omni() { return bool("omni", false); }

    @Override
    public void tick() {
        if (mc.player == null) return;
        boolean moving = omni()
                ? mc.player.input != null && mc.player.input.hasForwardMovement()
                : mc.options.forwardKey.isPressed();
        if (moving && !mc.player.isSneaking()) {
            mc.player.setSprinting(true);
        }
    }
}
