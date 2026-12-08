package com.leto.ware.bypass;

import net.minecraft.client.MinecraftClient;

/**
 * Sensitivity quantisation.
 *
 * Minecraft converts mouse movement to rotation in fixed steps:
 *     f       = sensitivity * 0.6 + 0.2
 *     step    = f * f * f * 1.2      (degrees per mouse pixel)
 *
 * Every rotation a server receives has to be a whole number of those steps,
 * otherwise the packet could not have come from a mouse. Grim, Matrix and the
 * Russian platforms all run that check on each look packet, so the aim engine
 * routes every delta through here and keeps the leftover for the next tick.
 */
public final class GcdFix {

    private double gcd = 0.0096;
    private double residualYaw;
    private double residualPitch;

    public double gcd() {
        return gcd;
    }

    /** Re-reads the local sensitivity. Cheap enough to call once per tick. */
    public void refresh() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.options == null) {
            return;
        }
        double sensitivity = mc.options.getMouseSensitivity().getValue();
        double f = sensitivity * 0.6 + 0.2;
        gcd = Math.max(1.0E-5, f * f * f * 1.2);
    }

    public void reset() {
        residualYaw = 0;
        residualPitch = 0;
    }

    /**
     * Quantises the move from {@code from} to {@code to} onto the sensitivity grid.
     * The remainder is carried, so a slow aim still converges instead of stalling.
     */
    public float yaw(float from, float to) {
        return quantise(from, to, true);
    }

    public float pitch(float from, float to) {
        return quantise(from, to, false);
    }

    private float quantise(float from, float to, boolean yawAxis) {
        double delta = to - from;
        double carry = yawAxis ? residualYaw : residualPitch;
        double total = delta + carry;
        double steps = Math.round(total / gcd);
        double applied = steps * gcd;

        // Never emit a zero step while the aim still has somewhere to go: a
        // stalled look packet followed by a jump is its own flag.
        if (steps == 0 && Math.abs(total) > gcd * 0.5) {
            applied = Math.signum(total) * gcd;
        }

        double leftover = total - applied;
        if (yawAxis) {
            residualYaw = clampResidual(leftover);
        } else {
            residualPitch = clampResidual(leftover);
        }
        return (float) (from + applied);
    }

    private static double clampResidual(double leftover) {
        return Math.max(-0.5, Math.min(0.5, leftover));
    }
}
