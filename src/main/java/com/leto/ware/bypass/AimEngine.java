package com.leto.ware.bypass;

import com.leto.ware.util.Rotations;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.Random;

/**
 * Turns "point at that box" into a rotation stream a server will believe.
 *
 * What gets checked on the other side, and what this class does about it:
 *
 *  - constant angular velocity      -> speed falls off as the error shrinks (exp curve)
 *  - perfectly straight path        -> tremor on both axes, applied per tick
 *  - instant snap                   -> per-profile degrees/tick ceiling
 *  - aim glued to the hitbox centre -> entry-face point with spread, re-rolled per tick
 *  - rotation without mouse steps   -> every delta quantised by GcdFix
 *  - overshoot                      -> one intentional overshoot on big flicks, damped after
 *  - aim stops the tick before the hit -> the step keeps a floor while error is large
 */
public final class AimEngine {

    private static final Random RANDOM = new Random();

    private final GcdFix gcd = new GcdFix();

    private float yaw;
    private float pitch;
    private boolean seeded;

    private double tremorYaw;
    private double tremorPitch;
    private float overshootYaw;
    private float overshootPitch;
    private int settleTicks;

    public void seed(float yaw, float pitch) {
        this.yaw = yaw;
        this.pitch = pitch;
        this.seeded = true;
        this.tremorYaw = 0;
        this.tremorPitch = 0;
        this.overshootYaw = 0;
        this.overshootPitch = 0;
        this.gcd.reset();
    }

    public float[] angles() {
        return new float[]{yaw, pitch};
    }

    public boolean seeded() {
        return seeded;
    }

    /** Advances one tick toward the target and returns the rotation to send. */
    public float[] tick(LivingEntity target, Params params) {
        return tickAt(target, null, params);
    }

    /**
     * Same turn, but aimed at an explicit world point instead of the live hitbox.
     * Backtrack feeds the rewind origin here; the rotation stream stays single
     * source, so nothing else fights the aura for the outbound look packet.
     */
    public float[] tickAt(LivingEntity target, Vec3d pointOverride, Params params) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || target == null) {
            return angles();
        }
        if (!seeded) {
            seed(mc.player.getYaw(), mc.player.getPitch());
        }

        Vec3d eye = mc.player.getEyePos();
        Box box = target.getBoundingBox();
        Vec3d point = pointOverride != null
                ? pointOverride
                : Reach.aimPoint(eye, box, params.spread(), params.vertical());
        float[] want = Rotations.toVec(eye, point);

        gcd.refresh();

        double errorYaw = Rotations.delta(yaw, want[0]);
        double errorPitch = params.vertical() ? Rotations.delta(pitch, want[1]) : 0.0;
        double error = Math.sqrt(errorYaw * errorYaw + errorPitch * errorPitch);

        // Fast on a flick, slow and steady near the target: the shape of a hand.
        double k = 2.4 * (params.speed() / Math.max(1.0, params.smoothness()));
        double ramp = 0.35 + 0.65 * Math.min(1.0, error / 55.0);
        double gain = 1.0 - Math.exp(-k * ramp);
        gain = Math.max(0.04, Math.min(0.98, gain));

        double stepYaw = errorYaw * gain;
        double stepPitch = errorPitch * gain;

        // A hand does not stop dead: big flicks carry a little past the target,
        // then the next few ticks pull it back.
        if (params.overshoot() && error > 22.0 && settleTicks <= 0) {
            float push = (float) ((0.05 + RANDOM.nextDouble() * 0.045) * (1.0 + params.jitter()));
            overshootYaw = (float) (stepYaw * push);
            overshootPitch = (float) (stepPitch * push);
            settleTicks = 2 + RANDOM.nextInt(2);
        }
        stepYaw += overshootYaw;
        stepPitch += overshootPitch;
        overshootYaw *= 0.45f;
        overshootPitch *= 0.45f;
        if (settleTicks > 0) {
            settleTicks--;
        }

        // Tremor: a bounded random walk, not white noise. White noise averages out
        // in a variance check; a walk looks like a hand that is never perfectly still.
        double wobble = 0.06 + 0.22 * params.jitter();
        tremorYaw = tremorYaw * 0.78 + gauss() * wobble;
        tremorPitch = tremorPitch * 0.78 + gauss() * wobble * 0.6;
        stepYaw += tremorYaw;
        stepPitch += tremorPitch;

        float cap = params.profile().rotationCap();
        if (cap > 0) {
            stepYaw = clampMag(stepYaw, (double) cap);
            stepPitch = clampMag(stepPitch, (double) cap * 0.75);
        }

        float nextYaw = Rotations.wrap((float) (yaw + stepYaw));
        float nextPitch = (float) (pitch + stepPitch);

        if (params.gcd() && params.profile().gcdStrict()) {
            nextYaw = gcd.yaw(yaw, nextYaw);
            nextPitch = gcd.pitch(pitch, nextPitch);
        }

        yaw = Rotations.wrap(nextYaw);
        pitch = Math.max(-90f, Math.min(90f, nextPitch));

        // While the aim is still far off, keep the packet count honest by
        // reporting the true angle; the caller decides silent vs client-side.
        return new float[]{yaw, pitch};
    }

    /** Rotation to send when the target is gone - stops the stream mid-turn. */
    public void release() {
        seeded = false;
        overshootYaw = 0;
        overshootPitch = 0;
        settleTicks = 0;
    }

    public GcdFix gcdFix() {
        return gcd;
    }

    private static double clampMag(double value, double max) {
        if (Math.abs(value) <= max) {
            return value;
        }
        return Math.signum(value) * max;
    }

    private static double gauss() {
        return Math.max(-1.8, Math.min(1.8, RANDOM.nextGaussian()));
    }

    /**
     * @param speed      overall turn rate multiplier
     * @param smoothness higher is gentler
     * @param jitter     0..1 tremor and overshoot scale
     * @param spread     aim-point jitter inside the hitbox, 0..1
     * @param vertical   correct pitch
     * @param overshoot  allow the flick overshoot
     * @param gcd        quantise to the sensitivity grid
     */
    public record Params(double speed, double smoothness, double jitter, double spread,
                         boolean vertical, boolean overshoot, boolean gcd, ServerProfile profile) {
    }
}
