package com.leto.ware.bypass;

import com.leto.ware.util.Rotations;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.Random;

/**
 * Rotation stream shaped after the SpookyTime / MX KillAura write-ups posted
 * on yougame.biz in 2026.
 *
 * <p>The server-side checks it is built around:
 * <ul>
 *   <li>MX / Grim's AimModulo360 rejects single-tick yaw deltas near 360 deg -
 *       the delta itself is clamped below 280..300 deg before it is applied;</li>
 *   <li>constant angular speed is an aura signature - the gain depends on
 *       distance and on the current error, slowing inside 3 blocks and when
 *       the crosshair is nearly on target;</li>
 *   <li>pitch moving as fast as yaw reads as a bot - pitch is scaled at 0.5x;</li>
 *   <li>a perfectly straight path gets a rare hand tremor through a sine
 *       breath plus an occasional overshoot when the flick is large;</li>
 *   <li>every look delta is quantised by the sensitivity grid (GCD).</li>
 * </ul>
 */
public final class NeuroAim {

    private final Random random = new Random();
    private final GcdFix gcd = new GcdFix();

    private float yaw;
    private float pitch;
    private boolean seeded;
    /** Ticks left in the post-hit jitter window (SpookyTime rotation source). */
    private int attackTicks;

    public void seed(float yaw, float pitch) {
        this.yaw = yaw;
        this.pitch = pitch;
        this.seeded = true;
        this.gcd.reset();
    }

    public boolean seeded() {
        return seeded;
    }

    public float[] angles() {
        return new float[]{yaw, pitch};
    }

    public void release() {
        seeded = false;
        attackTicks = 0;
    }

    /** Call on every accepted swing: opens a short random-shift window. */
    public void onAttack() {
        attackTicks = 4;
    }

    /**
     * One tick toward {@code point} on {@code target}.
     *
     * @param aimSpeed   user aim-speed scale; 14 is the neutral value
     * @param yawCap     largest yaw delta the server's aim check tolerates
     * @param maxStep    hard per-tick ceiling (0 = uncapped)
     * @param jitter     0..1 scale for tremor and overshoot
     * @param quantise   route the delta through the sensitivity GCD grid
     */
    public float[] step(LivingEntity target, Vec3d point, float aimSpeed, float yawCap,
                        float maxStep, float jitter, float sway, boolean quantise) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || target == null || point == null) {
            return angles();
        }
        if (!seeded) {
            seed(mc.player.getYaw(), mc.player.getPitch());
        }

        Vec3d eyes = mc.player.getEyePos();
        float dist = (float) eyes.distanceTo(point);
        float[] want = Rotations.toVec(eyes, point);

        float r1 = random.nextFloat();
        float r2 = random.nextFloat();
        float r3 = random.nextFloat();
        float r4 = random.nextFloat();

        // Distance-dependent velocity curve from the published rotation: slow
        // very close, faster at mid range, slower again at long range.
        float distanceFactor;
        if (dist < 2.0f) {
            distanceFactor = 0.8f + r1 * 0.4f;
        } else if (dist < 4.0f) {
            distanceFactor = 1.2f + r2 * 0.6f;
        } else {
            distanceFactor = 0.9f + r3 * 0.5f;
        }

        float baseSpeed = MathHelper.clamp(dist * 0.25f, 0.8f, 3.0f) * distanceFactor;
        float speedScale = MathHelper.clamp(aimSpeed / 14.0f, 0.25f, 3.0f);

        float yawDiff = Rotations.delta(yaw, want[0]);
        float pitchDiff = MathHelper.clamp(Rotations.delta(pitch, want[1]), -90f, 90f);

        // AimModulo360 gate: never emit a delta the server would read as a
        // near-full turn in one tick.
        if (yawCap > 0f && Math.abs(yawDiff) > yawCap) {
            yawDiff = MathHelper.clamp(yawDiff, -yawCap, yawCap);
        }

        float smoothFactor;
        if (dist < 3.0f && Math.abs(yawDiff) < 10.0f) {
            smoothFactor = 0.08f + r2 * 0.06f;
        } else if (dist > 5.0f || Math.abs(yawDiff) > 30.0f) {
            smoothFactor = 0.18f + r3 * 0.12f;
        } else {
            smoothFactor = 0.12f + r1 * 0.08f;
        }

        float stepYaw = yawDiff * smoothFactor * (baseSpeed * 0.7f) * speedScale;
        float stepPitch = pitchDiff * smoothFactor * (baseSpeed * 0.5f) * speedScale;

        // Post-hit window: for four ticks after a swing the aim carries a small
        // random shift, mirroring the attack-shift pattern used against the
        // SpookyTime rotation check.
        if (attackTicks > 0) {
            attackTicks--;
            float shift = (random.nextFloat() - 0.5f) * 4.0f * jitter;
            stepYaw += shift;
            stepPitch += shift * 0.5f;
        }

        // FunAC / Polar pattern: a slow sine sway around the target, only while
        // the crosshair is already on it. A perfectly stationary aim over a
        // target is itself a signature.
        if (sway > 0.01f && Math.abs(yawDiff) < 12.0f) {
            long t = System.currentTimeMillis();
            stepYaw += (float) (Math.sin(t / 85.0) * sway);
            stepPitch += (float) (Math.sin(t / 137.0) * sway * 0.4);
        }

        // Rare hand twitch - white noise is averaged out by variance checks, so
        // it stays a rare event rather than a per-tick value.
        if (r4 < 0.02f) {
            stepYaw += (random.nextFloat() - 0.5f) * 1.2f * jitter;
            stepPitch += (random.nextFloat() - 0.5f) * 0.8f * jitter;
        }

        float breathX = (float) Math.sin(System.currentTimeMillis() / 300.0) * 0.03f * jitter;
        float breathY = (float) Math.cos(System.currentTimeMillis() / 500.0) * 0.02f * jitter;
        stepYaw += breathX;
        stepPitch += breathY;

        // Occasional overshoot on a real flick; the next tick pulls it back.
        if (random.nextFloat() < 0.05f && Math.abs(yawDiff) > 5.0f) {
            float overshoot = 1.1f + random.nextFloat() * 0.3f;
            stepYaw *= overshoot;
        }

        if (maxStep > 0f) {
            stepYaw = clampMag(stepYaw, maxStep);
            stepPitch = clampMag(stepPitch, maxStep * 0.75f);
        }

        float nextYaw = Rotations.wrap(yaw + stepYaw);
        float nextPitch = MathHelper.clamp(pitch + stepPitch, -90f, 90f);

        if (quantise) {
            gcd.refresh();
            nextYaw = gcd.yaw(yaw, nextYaw);
            nextPitch = gcd.pitch(pitch, nextPitch);
        }

        // Sub-hundredth of a degree is below anything the server distinguishes;
        // holding the old value avoids a stream of near-zero look packets.
        if (Math.abs(nextYaw - yaw) < 0.01f && Math.abs(nextPitch - pitch) < 0.01f) {
            nextYaw = yaw;
            nextPitch = pitch;
        }

        yaw = Rotations.wrap(nextYaw);
        pitch = MathHelper.clamp(nextPitch, -90f, 90f);
        return new float[]{yaw, pitch};
    }

    public GcdFix gcdFix() {
        return gcd;
    }

    private static float clampMag(float value, float max) {
        if (value > max) {
            return max;
        }
        if (value < -max) {
            return -max;
        }
        return value;
    }
}
