package com.leto.ware.util;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/** Angle maths. All angles in degrees, yaw wrapped to [-180, 180]. */
public final class Rotations {

    private Rotations() {
    }

    public static float wrap(float yaw) {
        yaw = yaw % 360f;
        if (yaw >= 180f) {
            yaw -= 360f;
        }
        if (yaw < -180f) {
            yaw += 360f;
        }
        return yaw;
    }

    public static float[] toEntity(Vec3d eye, Entity target, Vec3d point) {
        double dx = point.x - eye.x;
        double dy = point.y - eye.y;
        double dz = point.z - eye.z;
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        float yaw = wrap((float) Math.toDegrees(Math.atan2(dz, dx)) - 90f);
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, horizontal));
        return new float[]{yaw, pitch};
    }

    public static float[] toVec(Vec3d from, Vec3d to) {
        double dx = to.x - from.x;
        double dy = to.y - from.y;
        double dz = to.z - from.z;
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        float yaw = wrap((float) Math.toDegrees(Math.atan2(dz, dx)) - 90f);
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, horizontal));
        return new float[]{yaw, pitch};
    }

    public static float[] silent(Entity target) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) {
            return new float[]{0, 0};
        }
        return toVec(mc.player.getEyePos(), target.getBoundingBox().getCenter());
    }

    /** Signed shortest delta from a to b. */
    public static float delta(float a, float b) {
        return wrap(b - a);
    }

    /** GCD-legal step: Minecraft snaps rotations to the mouse sensitivity grid. */
    public static float gcd() {
        MinecraftClient mc = MinecraftClient.getInstance();
        double sensitivity = mc.options.getMouseSensitivity().getValue();
        double f = sensitivity * 0.6 + 0.2;
        double step = f * f * f * 1.2;
        return (float) (step * 0.15);
    }

    public static float snap(float current, float target, float step) {
        float delta = delta(current, target);
        if (Math.abs(delta) <= step) {
            return target;
        }
        return wrap(current + Math.signum(delta) * step);
    }

    public static float snapYaw(float current, float target) {
        return snap(current, target, gcd());
    }

    public static float snapPitch(float current, float target) {
        return MathHelper.clamp(snap(current, target, gcd()), -90f, 90f);
    }

    public static float fov(float yaw, float pitch, float[] target) {
        float dy = Math.abs(delta(yaw, target[0]));
        float dp = Math.abs(delta(pitch, target[1]));
        return (float) Math.sqrt(dy * dy + dp * dp);
    }

    public static boolean inFov(Entity target, float fov) {
        MinecraftClient mc = MinecraftClient.getInstance();
        ClientPlayerEntity player = mc.player;
        if (player == null || target == null) {
            return false;
        }
        float[] angles = toVec(player.getEyePos(), target.getBoundingBox().getCenter());
        return fov(player.getYaw(), player.getPitch(), angles) <= fov;
    }

    public static float[] serverAngles(LivingEntity entity, float partial) {
        Vec3d eye = entity.getEyePos();
        Vec3d base = new Vec3d(entity.getX(), entity.getY(), entity.getZ());
        Vec3d offset = eye.subtract(base);
        return new float[]{entity.getYaw(partial), entity.getPitch(partial)};
    }
}
