package com.leto.ware.modules.render;

import com.leto.ware.LetoWare;
import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.modules.combat.AimAssist;
import com.leto.ware.modules.combat.LegitAura;
import com.leto.ware.modules.combat.TriggerBot;
import com.leto.ware.render.Render3D;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.ColorSetting;
import com.leto.ware.setting.EnumSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.util.EntityCache;
import com.leto.ware.util.Visibility;
import net.minecraft.client.render.Camera;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/**
 * mcgui TargetESP: world-space target indicator with eight effect styles.
 * Reads the active combat target (AimAssist / LegitAura / TriggerBot), or the
 * living entity closest to the crosshair when none is held.
 */
public class TargetESP extends Module {

    public enum Effect {
        Ring, Triangle, Lightning, Helix, Orbit, Embers, Runes, Pulse
    }

    private static final int MAX_POINTS = 96;

    private final EnumSetting<Effect> effect = mode("Effect", "Indicator style.", Effect.Triangle);
    private final BoolSetting shape = bool("Shape", "Draw the base outline.", true);
    private final NumberSetting radius = number("Radius", "Effect radius in blocks.", 0.7, 0.4, 1.6, 0.05);
    private final NumberSetting pointSize = number("Point size", "Marker size.", 0.17, 0.04, 0.4, 0.01);
    private final NumberSetting density = number("Density", "Point/segment density.", 220, 30, 220, 2);
    private final NumberSetting trail = number("Trail", "Trail length.", 6, 0, 12, 1);
    private final BoolSetting look = bool("Look", "Orient geometry to the target facing.", true);
    private final NumberSetting distortion = number("Distortion", "Radial wobble percent.", 0, 0, 100, 5, "%");
    private final NumberSetting speed = number("Speed", "Animation speed.", 0.7, 0.1, 2.0, 0.1);
    private final NumberSetting hold = number("Hold", "Pulse hold time.", 2.3, 0.3, 10.0, 0.1, "s");
    private final BoolSetting occlude = bool("Occlude", "Hide while the target is behind blocks.", false);
    private final ColorSetting color = new ColorSetting("Color", "Indicator colour.", 0xFFEF4B84);

    public TargetESP() {
        super("TargetESP", "Target indicator with eight animated effects.", Category.RENDER);
        settings.add(color);
    }

    @Override
    public void onRender3D(MatrixStack matrices, Camera camera, float tickDelta) {
        if (!inGame() || mc.player == null) {
            return;
        }
        LivingEntity target = resolveTarget();
        if (target == null || target.isRemoved() || !target.isAlive()) {
            return;
        }
        if (occlude.value() && !Visibility.visible(target)) {
            return;
        }
        Vec3d pos = target.getLerpedPos(tickDelta);
        if (!Render3D.inRange(pos, 96)) {
            return;
        }
        Box box = target.getBoundingBox();
        double height = Math.max(0.6, box.maxY - box.minY);
        double midY = pos.y + height * 0.5;
        double time = (System.currentTimeMillis() % 3_600_000L) / 1000.0 * speed.value();
        int base = color.argb();
        float alpha = 0.9f;
        int line = Render3D.fade(base, alpha);
        int soft = Render3D.fade(base, 0.35f);
        double r = radius.value();
        double point = pointSize.value();
        int segs = (int) Math.max(16, Math.min(MAX_POINTS, Math.round(density.value() / 4.0)));
        double wobble = distortion.value() / 100.0;

        if (shape.value()) {
            drawRing(pos, r * 1.15, midY - height * 0.35, time, segs, soft, wobble);
            drawRing(pos, r * 0.85, pos.y + height + 0.05, time * 0.7, segs, Render3D.fade(base, 0.45f), wobble);
        }

        switch (effect.get()) {
            case Ring -> {
                double pulse = 0.5 + 0.5 * Math.sin(time * 2.4);
                drawRing(pos, r * (0.75 + pulse * 0.35), midY, time, segs, line, wobble);
                drawRing(pos, r * (0.55 + pulse * 0.2), midY, -time * 1.4, segs, soft, wobble);
            }
            case Triangle -> {
                double spin = time * 1.2;
                Vec3d prev = null;
                int corners = 3;
                for (int i = 0; i <= corners; i++) {
                    double a = spin + i * (Math.PI * 2.0 / corners);
                    Vec3d p = pos.add(Math.cos(a) * r, midY - pos.y + Math.sin(time * 1.7) * 0.05, Math.sin(a) * r);
                    if (prev != null) {
                        Render3D.line(prev, p, line);
                    }
                    prev = p;
                }
                // inner mirrored triangle
                prev = null;
                for (int i = 0; i <= corners; i++) {
                    double a = -spin * 0.8 + i * (Math.PI * 2.0 / corners);
                    Vec3d p = pos.add(Math.cos(a) * r * 0.55, midY - pos.y, Math.sin(a) * r * 0.55);
                    if (prev != null) {
                        Render3D.line(prev, p, soft);
                    }
                    prev = p;
                }
                // vertex markers
                for (int i = 0; i < corners; i++) {
                    double a = spin + i * (Math.PI * 2.0 / corners);
                    Vec3d p = pos.add(Math.cos(a) * r, midY - pos.y, Math.sin(a) * r);
                    drawMarker(p, point, line);
                }
            }
            case Lightning -> {
                int bolts = 3;
                for (int b = 0; b < bolts; b++) {
                    double baseAngle = time * 1.8 + b * (Math.PI * 2.0 / bolts);
                    Vec3d prev = null;
                    int steps = 10;
                    for (int i = 0; i <= steps; i++) {
                        double t = i / (double) steps;
                        double y = pos.y + t * (height + 0.3);
                        double jitter = (Math.sin(time * 13.0 + i * 2.3 + b) * 0.5 + 0.5) * 0.22 * r;
                        double a = baseAngle + jitter;
                        Vec3d p = pos.add(Math.cos(a) * (r + jitter), y, Math.sin(a) * (r + jitter));
                        if (prev != null) {
                            Render3D.line(prev, p, i % 2 == 0 ? line : soft);
                        }
                        prev = p;
                    }
                }
            }
            case Helix -> {
                int strands = 2;
                int steps = Math.min(MAX_POINTS, segs);
                for (int s = 0; s < strands; s++) {
                    Vec3d prev = null;
                    for (int i = 0; i <= steps; i++) {
                        double t = i / (double) steps;
                        double a = time * 2.2 + t * Math.PI * 4.0 + s * Math.PI;
                        double y = pos.y + t * (height + 0.1);
                        double rr = r * (0.55 + 0.25 * Math.sin(time + t * 6.0));
                        Vec3d p = pos.add(Math.cos(a) * rr, y, Math.sin(a) * rr);
                        if (prev != null) {
                            Render3D.line(prev, p, s == 0 ? line : soft);
                        }
                        prev = p;
                    }
                }
            }
            case Orbit -> {
                for (int o = 0; o < 3; o++) {
                    double phase = time * (1.1 + o * 0.25) + o * 2.1;
                    Vec3d prev = null;
                    int steps = Math.min(MAX_POINTS, segs);
                    for (int i = 0; i <= steps; i++) {
                        double a = phase + i * (Math.PI * 2.0 / steps);
                        double x = Math.cos(a) * r * 1.1;
                        double z = Math.sin(a) * r * 1.1;
                        double y = Math.sin(a + o * 1.3) * r * 0.45;
                        Vec3d p = pos.add(x, midY - pos.y + y, z);
                        if (prev != null) {
                            Render3D.line(prev, p, o == 0 ? line : soft);
                        }
                        prev = p;
                        if (o == 0 && i % Math.max(1, steps / 6) == 0) {
                            drawMarker(p, point * 0.5, line);
                        }
                    }
                }
            }
            case Embers -> {
                int count = 18;
                for (int i = 0; i < count; i++) {
                    double seed = i * 12.9898;
                    double life = (time * 0.6 + i * 0.137) % 1.0;
                    double a = seed + time * 0.4;
                    double rr = r * (0.3 + ((i * 37) % 10) / 10.0 * 0.9);
                    double y = pos.y + life * (height + 0.6);
                    double drift = Math.sin(time * 3.0 + i) * 0.08;
                    Vec3d p = pos.add(Math.cos(a) * rr + drift, y, Math.sin(a) * rr + drift);
                    int c = Render3D.fade(base, (float) (1.0 - life) * 0.85f);
                    drawMarker(p, point * (0.35 + 0.35 * (1.0 - life)), c);
                }
                drawRing(pos, r, midY, time * 0.8, segs, soft, wobble);
            }
            case Runes -> {
                double spin = time * 0.9;
                drawRing(pos, r * 1.05, midY, spin, segs, line, wobble);
                drawRing(pos, r * 0.82, midY, -spin * 1.3, segs, soft, wobble);
                int marks = 12;
                for (int i = 0; i < marks; i++) {
                    double a = spin + i * (Math.PI * 2.0 / marks);
                    double inner = r * (i % 2 == 0 ? 0.82 : 0.90);
                    double outer = r * 1.05;
                    Vec3d p1 = pos.add(Math.cos(a) * inner, midY - pos.y, Math.sin(a) * inner);
                    Vec3d p2 = pos.add(Math.cos(a) * outer, midY - pos.y + Math.sin(time * 2 + i) * 0.04, Math.sin(a) * outer);
                    Render3D.line(p1, p2, line);
                }
            }
            case Pulse -> {
                double period = Math.max(0.4, hold.value());
                double phase = (time % period) / period;
                for (int i = 0; i < 3; i++) {
                    double p = (phase + i * 0.33) % 1.0;
                    double rr = r * (0.45 + p * 1.05);
                    int c = Render3D.fade(base, (float) Math.max(0.0, 1.0 - p) * 0.95f);
                    drawRing(pos, rr, midY, time + i, segs, c, wobble);
                }
            }
        }
    }

    private LivingEntity resolveTarget() {
        if (LetoWare.get() == null) {
            return null;
        }
        AimAssist aim = LetoWare.get().modules().get(AimAssist.class);
        if (aim != null && aim.enabled() && aim.target() != null) {
            return aim.target();
        }
        LegitAura legit = LetoWare.get().modules().get(LegitAura.class);
        if (legit != null && legit.enabled() && legit.target() != null) {
            return legit.target();
        }
        TriggerBot trigger = LetoWare.get().modules().get(TriggerBot.class);
        if (trigger != null && trigger.enabled() && trigger.lockedTarget() != null) {
            return trigger.lockedTarget();
        }
        LivingEntity best = null;
        double bestScore = Double.MAX_VALUE;
        Vec3d eye = mc.player.getEyePos();
        for (Entity entity : EntityCache.entities()) {
            if (!(entity instanceof LivingEntity living) || !living.isAlive() || living.isDead()) {
                continue;
            }
            double dist = mc.player.distanceTo(living);
            if (dist > 8.0) {
                continue;
            }
            Vec3d center = living.getBoundingBox().getCenter();
            float[] angles = com.leto.ware.util.Rotations.toVec(eye, center);
            double score = com.leto.ware.util.Rotations.fov(mc.player.getYaw(), mc.player.getPitch(), angles) + dist * 4.0;
            if (score < bestScore) {
                bestScore = score;
                best = living;
            }
        }
        return best;
    }

    private void drawRing(Vec3d pos, double r, double worldY, double time, int segments, int color, double wobble) {
        Vec3d prev = null;
        for (int i = 0; i <= segments; i++) {
            double a = i * (Math.PI * 2.0 / segments);
            double rr = r * (1.0 + Math.sin(a * 3.0 + time * 2.0) * wobble * 0.3);
            Vec3d p = new Vec3d(pos.x + Math.cos(a) * rr, worldY, pos.z + Math.sin(a) * rr);
            if (prev != null) {
                Render3D.line(prev, p, color);
            }
            prev = p;
        }
    }

    private void drawMarker(Vec3d p, double size, int color) {
        Render3D.line(p.add(-size, 0, 0), p.add(size, 0, 0), color);
        Render3D.line(p.add(0, -size, 0), p.add(0, size, 0), color);
        Render3D.line(p.add(0, 0, -size), p.add(0, 0, size), color);
    }
}
