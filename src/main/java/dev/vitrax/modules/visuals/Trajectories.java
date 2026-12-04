package dev.vitrax.modules.visuals;

import dev.vitrax.modules.Category;
import dev.vitrax.modules.Module;
import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.debug.gizmo.GizmoDrawing;

/**
 * Trajectories: predicts the arc of thrown and fired projectiles with the same
 * drag/gravity constants the game uses, so the preview matches reality.
 */
public class Trajectories extends Module {
    public Trajectories() {
        super("trajectories", "Trajectories", "Shows where your projectiles will land.", Category.VISUALS);
    }

    @Override
    protected boolean defaultEnabled() { return true; }

    public float thickness() { return num("thickness", 1.6f); }
    public boolean impactMarker() { return bool("impact", true); }

    @Override
    public void render(net.minecraft.client.util.math.MatrixStack matrices, float tickDelta) {
        if (mc.player == null || mc.world == null) return;

        for (Entity entity : mc.world.getEntities()) {
            if (!(entity instanceof ProjectileEntity projectile)) continue;
            if (projectile.getOwner() != mc.player) continue;
            if (!projectile.isAlive()) continue;

            Vec3d pos = new Vec3d(projectile.getX(), projectile.getY(), projectile.getZ());
            Vec3d velocity = projectile.getVelocity();
            double gravity = 0.03;
            double drag = 0.99;
            int color = theme().accent();

            Vec3d prev = pos;
            for (int step = 0; step < 160; step++) {
                velocity = velocity.multiply(drag).add(0, -gravity, 0);
                Vec3d next = prev.add(velocity);
                if (next.y < mc.world.getBottomY() - 8) break;
                if (!mc.world.isAir(net.minecraft.util.math.BlockPos.ofFloored(next))) {
                    if (impactMarker()) {
                        GizmoDrawing.circle(next, 0.35f, net.minecraft.client.render.DrawStyle.filled(0x55FFFFFF));
                    }
                    break;
                }
                GizmoDrawing.line(prev, next, color, thickness());
                prev = next;
                if (step > 24 && mc.player.getEyePos().distanceTo(prev) > 48) break;
            }
        }
    }
}
