package dev.vitrax.modules.visuals;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import dev.vitrax.core.Noise;
import dev.vitrax.modules.Category;
import dev.vitrax.modules.Module;
import dev.vitrax.modules.Modules;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.debug.gizmo.GizmoDrawing;

/**
 * Plasma ESP.
 *
 * Instead of a flat box the target is wrapped by two counter-rotating strands
 * of light that climb from the feet to the head, with a soft core ribbon so it
 * reads as a plasma column rather than a wireframe. Optional boxes, tracers and
 * a health bar can be layered around it.
 *
 * Drawn through the game's own gizmo pipeline, so it is correctly depth-tested
 * against terrain and needs no custom shader.
 */
public class Esp extends Module {
    private static Esp instance;

    private final List<Pulse> pulses = new ArrayList<>();
    private final Map<Integer, Float> fadeIn = new HashMap<>();

    public Esp() {
        super("esp", "Plasma ESP", "Wraps players in a rising plasma column.", Category.VISUALS);
        instance = this;
    }

    public static Esp get() { return instance; }

    public boolean players() { return bool("players", true); }
    public boolean mobs() { return bool("mobs", false); }
    public boolean box() { return bool("box", false); }
    public boolean healthBar() { return bool("health", true); }
    public boolean tracer() { return bool("tracer", false); }
    public boolean throughWalls() { return bool("throughwalls", false); }
    public float density() { return num("density", 1f); }
    public float speed() { return num("speed", 1f); }
    public float thickness() { return num("thickness", 2.4f); }
    public int strands() { return intOpt("strands", 2); }
    public int colorMode() { return intOpt("color", 0); } // 0 accent, 1 white, 2 rainbow, 3 health
    public float range() { return num("range", 96f); }

    public record Pulse(Vec3d center, long startMs, int color) {}

    /** Visual ping used by Kill Aura and hit markers. */
    public void spawnPulse(Entity entity) {
        spawnPulse(entity.getBoundingBox().getCenter(), Modules.theme().accent());
    }

    public void spawnPulse(Vec3d center, int color) {
        pulses.add(new Pulse(center, System.currentTimeMillis(), color));
        if (pulses.size() > 24) pulses.remove(0);
    }

    public List<Pulse> pulses() { return pulses; }

    public void frame(float deltaMs) {
        long now = System.currentTimeMillis();
        pulses.removeIf(p -> now - p.startMs() > 900);
    }

    /**
     * Emits the plasma geometry. Called from the world render event; all
     * coordinates are absolute world positions because the gizmo pipeline
     * subtracts the camera itself.
     */
    public void render(MatrixStack matrices, float tickDelta) {
        if (mc.player == null || mc.world == null) return;

        long now = System.currentTimeMillis();
        double maxDistance = range() * range();
        int strandCount = Math.max(1, strands());
        float time = (now % 100000L) * 0.001f * speed();

        for (Entity entity : mc.world.getEntities()) {
            if (entity == mc.player) continue;
            if (!(entity instanceof LivingEntity living) || !living.isAlive()) continue;
            if (living.squaredDistanceTo(mc.player) > maxDistance) continue;
            if (!isTarget(living)) continue;

            Box box = living.getBoundingBox();
            renderColumn(matrices, box, living, time, now, strandCount);

            if (box()) {
                int boxColor = entityColor(living, now);
                var outline = GizmoDrawing.box(box.expand(0.04),
                        net.minecraft.client.render.DrawStyle.stroked(boxColor, 1.1f));
                if (throughWalls()) outline.ignoreOcclusion();
            }
            if (healthBar()) {
                renderHealth(box, living);
            }
            if (tracer()) {
                Vec3d from = mc.player.getEyePos().add(
                        mc.player.getRotationVec(tickDelta).multiply(0.4));
                Vec3d to = box.getCenter();
                emitLine(from, to, entityColor(living, now), 1.2f);
            }
        }

        for (Pulse pulse : pulses) {
            renderPulse(pulse, now);
        }
    }


    /**
     * Single emit point so the "through walls" option applies consistently to
     * every plasma primitive instead of being forgotten on one of them.
     */
    private void emitLine(Vec3d from, Vec3d to, int color, float width) {
        var line = GizmoDrawing.line(from, to, color, width);
        if (throughWalls()) line.ignoreOcclusion();
    }

    private boolean isTarget(LivingEntity living) {
        if (living instanceof AbstractClientPlayerEntity) return players();
        if (living instanceof PlayerEntity) return players();
        if (living instanceof Monster) return mobs();
        return mobs() && !(living instanceof net.minecraft.entity.mob.AmbientEntity);
    }

    private int entityColor(LivingEntity entity, long now) {
        return switch (colorMode()) {
            case 1 -> 0xFFFFFFFF;
            case 2 -> dev.vitrax.core.ColorUtil.hsv((now % 6000L) / 6000f, 0.55f, 1f, 235);
            case 3 -> {
                float health = entity.getMaxHealth() <= 0 ? 1f
                        : MathHelper.clamp(entity.getHealth() / entity.getMaxHealth(), 0f, 1f);
                yield dev.vitrax.core.ColorUtil.lerp(0xFFFF4D4D, 0xFF5BFF8B, health);
            }
            default -> theme().accent();
        };
    }

    /**
     * The plasma column: several helical strands plus a faint inner glow.
     * Each strand's radius is modulated by noise so the tube breathes.
     */
    private void renderColumn(MatrixStack matrices, Box box, LivingEntity entity,
                              float time, long now, int strandCount) {
        float height = (float) box.getLengthY();
        float radius = (float) Math.max(box.getLengthX(), box.getLengthZ()) * 0.5f + 0.16f;
        int baseColor = entityColor(entity, now);

        double baseX = (box.minX + box.maxX) * 0.5;
        double baseZ = (box.minZ + box.maxZ) * 0.5;
        double baseY = box.minY;

        int steps = MathHelper.clamp((int) (16 * density()), 8, 64);
        int seed = entity.getId();

        for (int s = 0; s < strandCount; s++) {
            double phase = (Math.PI * 2.0 / strandCount) * s + time * 1.6;
            double lastX = 0, lastY = 0, lastZ = 0;
            for (int i = 0; i <= steps; i++) {
                float t = i / (float) steps;
                double angle = phase + t * Math.PI * 2.6 + time * 0.9;
                float wobble = Noise.value(seed * 0.7f + t * 3.1f + time * 0.6f);
                double r = radius * (1.0 + wobble * 0.16) * (1.0 - t * 0.18);

                double x = baseX + Math.cos(angle) * r;
                double z = baseZ + Math.sin(angle) * r;
                double y = baseY + t * height;

                if (i > 0) {
                    float fade = 1f - t * 0.25f;
                    int color = dev.vitrax.core.ColorUtil.withAlpha(baseColor, Math.round(210 * fade));
                    float width = thickness() * (0.55f + 0.45f * (float) Math.sin(t * Math.PI));
                    emitLine(new Vec3d(lastX, lastY, lastZ), new Vec3d(x, y, z), color, width);
                }
                lastX = x;
                lastY = y;
                lastZ = z;
            }
        }

        // Soft inner core so the column reads as light, not wire.
        int coreColor = dev.vitrax.core.ColorUtil.withAlpha(
                dev.vitrax.core.ColorUtil.lerp(baseColor, 0xFFFFFFFF, 0.55f), 70);
        double cx = baseX, cz = baseZ;
        for (int i = 0; i < steps; i += 2) {
            float t0 = i / (float) steps;
            float t1 = Math.min(1f, (i + 2) / (float) steps);
            float spin = time * 2.2f + t0 * 6f;
            double ox0 = Math.cos(spin) * radius * 0.28;
            double oz0 = Math.sin(spin) * radius * 0.28;
            double ox1 = Math.cos(spin + 0.9) * radius * 0.28;
            double oz1 = Math.sin(spin + 0.9) * radius * 0.28;
            emitLine(
                    new Vec3d(cx + ox0, baseY + t0 * height, cz + oz0),
                    new Vec3d(cx + ox1, baseY + t1 * height, cz + oz1),
                    coreColor, thickness() * 1.8f);
        }
    }

    private void renderHealth(Box box, LivingEntity entity) {
        if (entity.getMaxHealth() <= 0) return;
        float ratio = MathHelper.clamp(entity.getHealth() / entity.getMaxHealth(), 0f, 1f);
        double x = box.maxX + 0.16;
        double z = (box.minZ + box.maxZ) * 0.5;
        double top = box.maxY;
        double bottom = box.minY;
        double filled = bottom + (top - bottom) * ratio;

        int bg = 0x80000000;
        int fg = dev.vitrax.core.ColorUtil.lerp(0xFFFF4D4D, 0xFF5BFF8B, ratio);
        emitLine(new Vec3d(x, bottom, z), new Vec3d(x, top, z), bg, 2.6f);
        emitLine(new Vec3d(x, bottom, z), new Vec3d(x, filled, z), fg, 2.6f);
    }

    /** Expanding ring when something is hit or acquired. */
    private void renderPulse(Pulse pulse, long now) {
        float age = (now - pulse.startMs()) / 900f;
        if (age > 1f) return;
        float radius = 0.4f + age * 1.6f;
        int alpha = Math.round(200 * (1f - age));
        int color = dev.vitrax.core.ColorUtil.withAlpha(pulse.color(), alpha);
        Vec3d c = pulse.center();
        int segments = 20;
        for (int i = 0; i < segments; i++) {
            double a0 = (Math.PI * 2 / segments) * i;
            double a1 = (Math.PI * 2 / segments) * (i + 1);
            emitLine(
                    new Vec3d(c.x + Math.cos(a0) * radius, c.y, c.z + Math.sin(a0) * radius),
                    new Vec3d(c.x + Math.cos(a1) * radius, c.y, c.z + Math.sin(a1) * radius),
                    color, 2f);
        }
    }
}
