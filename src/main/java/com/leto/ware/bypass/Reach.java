package com.leto.ware.bypass;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.Optional;
import java.util.Random;

/**
 * Server-accurate reach and aim-point maths.
 *
 * Two rules matter to an anti-cheat:
 *  1. the distance it measures is eye-to-hitbox, not centre-to-centre;
 *  2. the rotation that was sent has to actually intersect that hitbox.
 *
 * Both are checked here before a hit is allowed, so a module cannot fire a hit
 * that the server will reject for reach or for "attacked without looking".
 */
public final class Reach {

    private Reach() {
    }

    private static final Random RANDOM = new Random();

    /** Closest distance from the eye to the box surface, in blocks. */
    public static double distance(Vec3d eye, Box box) {
        double dx = Math.max(Math.max(box.minX - eye.x, 0.0), eye.x - box.maxX);
        double dy = Math.max(Math.max(box.minY - eye.y, 0.0), eye.y - box.maxY);
        double dz = Math.max(Math.max(box.minZ - eye.z, 0.0), eye.z - box.maxZ);
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    public static double distanceTo(LivingEntity entity) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) {
            return Double.MAX_VALUE;
        }
        return distance(mc.player.getEyePos(), entity.getBoundingBox());
    }

    /**
     * The hitbox the server has, not the one the client is drawing.
     *
     * <p>HitBox expands X and Z on the client only. Every reach or look check
     * that used the expanded box was measuring against a shape the server does
     * not have, so an aura could fire a hit that was out of range or off-target
     * on the other side. Undoing the expansion here keeps the two numbers equal.
     */
    public static Box serverBox(LivingEntity entity) {
        Box box = entity.getBoundingBox();
        float factor = com.leto.ware.modules.combat.HitBox.scaleFor(entity);
        if (factor <= 1.0001f) {
            return box;
        }
        Vec3d center = box.getCenter();
        double halfX = (box.maxX - box.minX) * 0.5 / factor;
        double halfZ = (box.maxZ - box.minZ) * 0.5 / factor;
        return new Box(center.x - halfX, box.minY, center.z - halfZ,
                center.x + halfX, box.maxY, center.z + halfZ);
    }

    /** Eye-to-hitbox distance the way the server computes it. */
    public static double serverDistanceTo(LivingEntity entity) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) {
            return Double.MAX_VALUE;
        }
        return distance(mc.player.getEyePos(), serverBox(entity));
    }

    public static boolean inReach(LivingEntity entity, double max) {
        return serverDistanceTo(entity) <= max;
    }

    /**
     * The distance the server accepts, in its own units.
     *
     * <p>{@code AttackRangeComponent.isWithinRange} allows max range plus the
     * component's hitbox margin, measured from the eye to the target box. A
     * client that compares against the bare max is always stricter than the
     * server and drops hits it was allowed to send - the spear noticed first
     * because its component carries a large margin.
     */
    public static double serverRange(LivingEntity attacker, LivingEntity target) {
        if (attacker == null || target == null) {
            return 3.0;
        }
        try {
            var component = attacker.getAttackRange();
            return component.getEffectiveMaxRange(target) + component.hitboxMargin();
        } catch (RuntimeException e) {
            return 3.0;
        }
    }

    /** Server acceptance test using the component's own margin. */
    public static boolean serverAccepts(LivingEntity attacker, LivingEntity target) {
        return distance(attacker.getEyePos(), serverBox(target)) <= serverRange(attacker, target);
    }

    /**
     * Aim point inside the box.
     *
     * Uses the entry face of the box along the eye ray, then walks a fraction of
     * the way toward the centre. Aiming at dead centre every tick is the single
     * easiest "this is a bot" signature, and it also loses hits on moving players,
     * so the point is jittered inside the entry region instead.
     */
    public static Vec3d aimPoint(Vec3d eye, Box box, double spread, boolean vertical) {
        Vec3d center = box.getCenter();
        Vec3d entry = entryPoint(eye, box).orElse(center);

        double sx = (box.maxX - box.minX) * 0.5 * spread;
        double sy = (box.maxY - box.minY) * 0.5 * spread;
        double sz = (box.maxZ - box.minZ) * 0.5 * spread;

        double x = clamp(entry.x + gauss() * sx, box.minX, box.maxX);
        double y = vertical ? clamp(entry.y + gauss() * sy, box.minY, box.maxY) : entry.y;
        double z = clamp(entry.z + gauss() * sz, box.minZ, box.maxZ);
        return new Vec3d(x, y, z);
    }

    /**
     * Keeps a held aim point inside the live box without moving it to the
     * centre. A point chosen on acquisition stays on the same spot of the body
     * as the target strafes and crouches; only the component that would leave
     * the box gets pulled back.
     */
    public static Vec3d clampInto(Vec3d point, Box box) {
        double x = clamp(point.x, box.minX + 1.0E-4, box.maxX - 1.0E-4);
        double y = clamp(point.y, box.minY + 1.0E-4, box.maxY - 1.0E-4);
        double z = clamp(point.z, box.minZ + 1.0E-4, box.maxZ - 1.0E-4);
        return new Vec3d(x, y, z);
    }

    /** Where the eye ray first touches the box, if it touches it at all. */
    public static Optional<Vec3d> entryPoint(Vec3d eye, Box box) {        Vec3d center = box.getCenter();
        Vec3d dir = center.subtract(eye);
        double length = dir.length();
        if (length < 1.0E-4) {
            return Optional.of(center);
        }
        Vec3d end = eye.add(dir.multiply(Math.max(1.0, length + 1.0) / length));
        return box.raycast(eye, end);
    }

    /** True when the given rotation would put the crosshair on the box. */
    public static boolean angleHits(Vec3d eye, float yaw, float pitch, Box box) {
        Vec3d dir = direction(yaw, pitch);
        Vec3d end = eye.add(dir.multiply(8.0));
        return box.raycast(eye, end).isPresent();
    }

    public static Vec3d direction(float yaw, float pitch) {
        double yawRad = Math.toRadians(yaw);
        double pitchRad = Math.toRadians(pitch);
        double cosPitch = Math.cos(pitchRad);
        return new Vec3d(-Math.sin(yawRad) * cosPitch, -Math.sin(pitchRad), Math.cos(yawRad) * cosPitch);
    }

    /** Angular size of the box as seen from the eye - used to decide if a flick is needed. */
    public static float angularSize(Vec3d eye, Box box) {
        double distance = Math.max(0.05, distance(eye, box));
        double radius = Math.max(box.maxX - box.minX, Math.max(box.maxY - box.minY, box.maxZ - box.minZ)) * 0.5;
        return (float) Math.toDegrees(2.0 * Math.atan(radius / distance));
    }

    private static double gauss() {
        return MathHelper.clamp(RANDOM.nextGaussian(), -1.6, 1.6);
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
