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

    public static boolean inReach(LivingEntity entity, double max) {
        return distanceTo(entity) <= max;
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

    /** Where the eye ray first touches the box, if it touches it at all. */
    public static Optional<Vec3d> entryPoint(Vec3d eye, Box box) {
        Vec3d center = box.getCenter();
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
