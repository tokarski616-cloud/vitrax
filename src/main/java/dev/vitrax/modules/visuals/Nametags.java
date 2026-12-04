package dev.vitrax.modules.visuals;

import dev.vitrax.core.ColorUtil;
import dev.vitrax.modules.Category;
import dev.vitrax.modules.Module;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.debug.gizmo.GizmoDrawing;
import net.minecraft.world.debug.gizmo.TextGizmo;

/**
 * Nametags: readable floating names with a health line, drawn through the
 * gizmo pipeline so they sit above the plasma and stay legible.
 */
public class Nametags extends Module {
    public Nametags() {
        super("nametags", "Nametags", "Crisp floating names above players and mobs.", Category.VISUALS);
    }

    @Override
    protected boolean defaultEnabled() { return true; }

    public boolean health() { return bool("health", true); }
    public boolean distance() { return bool("distance", true); }
    public boolean mobs() { return bool("mobs", false); }
    public float scale() { return num("scale", 1f); }

    @Override
    public void render(MatrixStack matrices, float tickDelta) {
        if (mc.player == null || mc.world == null) return;

        for (net.minecraft.entity.Entity entity : mc.world.getEntities()) {
            if (!(entity instanceof LivingEntity living) || living == mc.player || !living.isAlive()) continue;

            boolean isPlayer = living instanceof PlayerEntity;
            if (!isPlayer && !mobs()) continue;
            if (!isPlayer && living instanceof net.minecraft.entity.mob.Monster == false && !mobs()) continue;

            Box box = living.getBoundingBox();
            double distance = mc.player.distanceTo(living);
            if (distance > 64) continue;

            String name = living.getName().getString();
            StringBuilder line = new StringBuilder(name);
            if (health()) {
                line.append("  ").append(Math.round(living.getHealth())).append("hp");
            }
            if (distance()) {
                line.append("  ").append(String.format("%.1fm", distance));
            }

            float textScale = 0.032f * scale();
            int color = isPlayer ? theme().accent() : 0xFFFFB0B0;
            Vec3d anchor = new Vec3d((box.minX + box.maxX) / 2, box.maxY + 0.45, (box.minZ + box.maxZ) / 2);

            GizmoDrawing.text(line.toString(),
                    anchor,
                    TextGizmo.Style.centered(ColorUtil.withAlpha(color, 230)).scaled(textScale))
                    .ignoreOcclusion();
        }
    }
}
