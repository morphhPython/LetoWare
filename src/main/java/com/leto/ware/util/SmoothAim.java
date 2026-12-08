package com.leto.ware.util;

import com.leto.ware.bypass.GcdFix;

/**
 * Aim controller with a persistent velocity.
 *
 * The old aim re-rolled a point inside the hitbox every tick and added a random
 * walk on top, so the rotation target moved while the crosshair was chasing it -
 * that is the shake you see as "epileptic". Here the target stays a single fixed
 * point on the body and only the rotation moves: velocity ramps up, caps at a
 * degrees-per-tick ceiling, then bleeds off as the error shrinks. The result is
 * one continuous arc per turn instead of twenty independent jumps per second.
 */
public final class SmoothAim {

    /** Below this error the aim is considered arrived and stops touching it. */
    private static final double SETTLE_DEGREES = 0.35;

    private float yaw;
    private float pitch;
    private double velocityYaw;
    private double velocityPitch;
    private boolean seeded;

    public void seed(float yaw, float pitch) {
        this.yaw = yaw;
        this.pitch = pitch;
        this.velocityYaw = 0.0;
        this.velocityPitch = 0.0;
        this.seeded = true;
    }

    public boolean seeded() {
        return seeded;
    }

    public float[] angles() {
        return new float[]{yaw, pitch};
    }

    public void release() {
        seeded = false;
        velocityYaw = 0.0;
        velocityPitch = 0.0;
    }

    /**
     * One tick of movement toward the requested angles.
     *
     * @param wantYaw  absolute yaw to converge on
     * @param wantPitch absolute pitch to converge on
     * @param maxStep  hard ceiling in degrees per tick
     * @param softness 0 = instant velocity, 10 = long soft ramp
     * @param vertical also steer pitch
     * @param gcd      sensitivity quantiser, may be null
     * @param quantise route the delta through the quantiser
     */
    public float[] step(float wantYaw, float wantPitch, double maxStep, double softness,
                        boolean vertical, GcdFix gcd, boolean quantise) {
        if (!seeded) {
            seed(wantYaw, wantPitch);
            return angles();
        }

        double limit = Math.max(0.05, maxStep);
        // Ramp: one tick of acceleration is a fraction of the gap to the wanted
        // velocity, so the first tick of a flick never jumps the full cap.
        double ramp = 1.0 / (1.0 + Math.max(0.0, softness) * 0.55);
        // Proportional gain: the last few degrees are walked, not jumped.
        double pull = 0.55;

        double errYaw = Rotations.delta(yaw, wantYaw);
        double errPitch = vertical ? Rotations.delta(pitch, wantPitch) : 0.0;

        double desiredYaw = clamp(errYaw * pull, limit);
        double desiredPitch = clamp(errPitch * pull, limit * 0.7);
        velocityYaw += (desiredYaw - velocityYaw) * ramp;
        velocityPitch += (desiredPitch - velocityPitch) * ramp;

        // No overshoot: a spring that walks past the target would show up as a
        // correction tick in the opposite direction, which is the other half of
        // the shake this class exists to remove.
        if (errYaw != 0.0 && Math.signum(velocityYaw) != Math.signum(errYaw)) {
            velocityYaw = 0.0;
        }
        if (errPitch != 0.0 && Math.signum(velocityPitch) != Math.signum(errPitch)) {
            velocityPitch = 0.0;
        }
        if (Math.abs(velocityYaw) > Math.abs(errYaw)) {
            velocityYaw = errYaw;
        }
        if (Math.abs(velocityPitch) > Math.abs(errPitch)) {
            velocityPitch = errPitch;
        }

        float nextYaw = Rotations.wrap((float) (yaw + velocityYaw));
        float nextPitch = (float) (pitch + velocityPitch);

        if (quantise && gcd != null) {
            gcd.refresh();
            nextYaw = gcd.yaw(yaw, nextYaw);
            nextPitch = gcd.pitch(pitch, nextPitch);
        }

        yaw = Rotations.wrap(nextYaw);
        pitch = Math.max(-90f, Math.min(90f, nextPitch));

        // Arrived: kill the residual velocity so the aim sits still instead of
        // shivering around the point.
        if (Math.abs(errYaw) < SETTLE_DEGREES && Math.abs(errPitch) < SETTLE_DEGREES) {
            velocityYaw = 0.0;
            velocityPitch = 0.0;
        }
        return angles();
    }

    private static double clamp(double value, double max) {
        if (value > max) {
            return max;
        }
        if (value < -max) {
            return -max;
        }
        return value;
    }
}
