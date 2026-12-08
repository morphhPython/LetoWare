package com.leto.ware.bypass;

import java.util.Random;

/**
 * Click timing that survives an autoclicker check.
 *
 * Detectors do not look at CPS, they look at the distribution of intervals:
 * a bot produces a low standard deviation and a smooth histogram, a person does
 * not. Intervals here are drawn from a normal distribution (sigma from the server
 * profile), with occasional skipped beats and short double-click bursts.
 */
public final class Clicker {

    private final Random random = new Random();

    private long nextClickAt;
    private int burstLeft;
    private long burstGapAt;
    private boolean primed;

    public void reset() {
        nextClickAt = 0;
        burstLeft = 0;
        burstGapAt = 0;
        primed = false;
    }

    /** Milliseconds until the next allowed click; 0 means click now. */
    public long waitLeft(long now) {
        long wait = nextClickAt - now;
        return Math.max(0, wait);
    }

    public boolean ready(long now) {
        return now >= nextClickAt;
    }

    /**
     * Consumes a click and schedules the next one.
     *
     * @param cpsMin  floor of the requested rate
     * @param cpsMax  ceiling of the requested rate
     * @param profile supplies the interval spread the target server tolerates
     */
    public void click(long now, double cpsMin, double cpsMax, ServerProfile profile) {
        double low = Math.min(cpsMin, cpsMax);
        double high = Math.max(cpsMin, cpsMax);

        // A burst is two clicks a few frames apart. Real players double-tap when
        // they are trading hits; a fixed-rate bot never does.
        if (burstLeft > 0 && now >= burstGapAt) {
            burstLeft--;
            nextClickAt = now + 30 + random.nextInt(26);
            return;
        }

        if (burstLeft == 0 && random.nextDouble() < 0.07) {
            burstLeft = 1;
            burstGapAt = 0;
        }

        double cps = low + random.nextDouble() * (high - low);
        double mean = 1000.0 / Math.max(1.0, cps);
        double sigma = Math.min(profile.clickSigma(), mean * 0.42);
        double interval = mean + random.nextGaussian() * sigma * 0.55;

        // Skipped beat: a person looks away, eats, misses a swing.
        if (random.nextDouble() < 0.035) {
            interval *= 1.7 + random.nextDouble() * 0.8;
        }

        interval = Math.max(42.0, Math.min(mean * 2.4, interval));
        nextClickAt = now + Math.round(interval);
    }

    /**
     * Cooldown gate. 1.9+ damage is computed client-side, so hitting below full
     * charge is legal - but doing it every single swing is the signature of a
     * client that ignores the sword cooldown. The caller passes the current
     * progress and the profile floor.
     */
    public boolean cooldownAllows(float progress, ServerProfile profile) {
        double gate = profile.cooldownGate();
        if (gate <= 0) {
            return true;
        }
        // Small random shortfall keeps the hit stream from being perfectly gated.
        return progress >= gate - random.nextDouble() * 0.04;
    }
}
