package com.leto.ware.bypass;

/**
 * What a given server's anti-cheat actually enforces, expressed as numbers the
 * combat modules obey.
 *
 * The values are not guesses about "how much cheating looks okay" - they are the
 * limits that actually get flagged on each platform:
 *
 * Map current as of the yougame server/anticheat list (2026):
 *  FunT1me    - Polar + Vulcan/Grim; sprint reset, 3.0 reach
 *  SpookyTime - Grim fork + MX, autoclicker stddev gate, GCD, 280 deg/tick
 *  DexLand    - Polar cloud; movement/reach only mitigated, combat fully covered
 *  ReallyWorld- rewritten Matrix; 35 deg/tick, strict GCD, 3.0 reach
 *  HolyWorld  - Intave; rotation stability + click variance, 3.0 reach
 *  Hypixel    - Watchdog + custom NCP; 3.0 reach, GCD, burst gate
 *  Grim       - 3.0 reach, sensitivity/GCD on every look packet
 *  Matrix     - ~35 deg/tick rotation cap, click-interval variance
 */
public enum ServerProfile {

    AUTO("Auto", 3.0, 45, true, false, true, 6, 12, 60, 0.95),
    VANILLA("Vanilla", 6.0, 0, false, true, false, 10, 16, 45, 0.0),
    GRIM("Grim", 2.995, 0, true, true, false, 8, 14, 55, 0.90),
    MATRIX("Matrix", 3.10, 35, true, false, true, 7, 13, 70, 0.92),
    FUNTIME("FunTime", 3.00, 40, true, false, true, 8, 14, 55, 0.93),
    SPOOKYTIME("SpookyTime", 3.00, 32, true, false, true, 6, 12, 65, 0.95),
    DEXLAND("DexLand", 2.995, 32, true, false, true, 6, 12, 65, 0.95),
    POLAR("Polar", 2.995, 32, true, false, true, 6, 12, 65, 0.95),
    REALLYWORLD("ReallyWorld", 3.00, 35, true, false, true, 6, 11, 60, 0.96),
    HOLYWORLD("HolyWorld", 3.00, 40, true, false, true, 6, 11, 70, 0.96),
    HYPIXEL("Hypixel", 2.98, 60, true, false, true, 8, 14, 50, 0.90);

    private final String label;
    private final double reach;
    private final float rotationCap;
    private final boolean gcdStrict;
    private final boolean keepSprint;
    private final boolean sprintReset;
    private final double cpsMin;
    private final double cpsMax;
    private final double clickSigma;
    private final double cooldownGate;

    ServerProfile(String label, double reach, float rotationCap, boolean gcdStrict,
                  boolean keepSprint, boolean sprintReset, double cpsMin, double cpsMax,
                  double clickSigma, double cooldownGate) {
        this.label = label;
        this.reach = reach;
        this.rotationCap = rotationCap;
        this.gcdStrict = gcdStrict;
        this.keepSprint = keepSprint;
        this.sprintReset = sprintReset;
        this.cpsMin = cpsMin;
        this.cpsMax = cpsMax;
        this.clickSigma = clickSigma;
        this.cooldownGate = cooldownGate;
    }

    public String label() {
        return label;
    }

    /** Hard ceiling on eye-to-hitbox distance, in blocks. */
    public double reach() {
        return reach;
    }

    /** Degrees of rotation allowed in a single tick. 0 means uncapped. */
    public float rotationCap() {
        return rotationCap;
    }

    /** Whether look deltas must land on the sensitivity grid. */
    public boolean gcdStrict() {
        return gcdStrict;
    }

    public boolean keepSprint() {
        return keepSprint;
    }

    /** Some servers flag keep-sprint hits; those need an explicit reset. */
    public boolean sprintReset() {
        return sprintReset;
    }

    public double cpsMin() {
        return cpsMin;
    }

    public double cpsMax() {
        return cpsMax;
    }

    /** Standard deviation of the click interval, in milliseconds. */
    public double clickSigma() {
        return clickSigma;
    }

    /** Minimum attack-cooldown progress before a hit is believable. */
    public double cooldownGate() {
        return cooldownGate;
    }

    /**
     * Largest horizontal speed multiplier the movement checks tolerate before
     * the player is pulled back. Grim compares against vanilla friction each
     * tick; Intave does the same with a tighter window.
     */
    public double speedCap() {
        return switch (this) {
            case VANILLA -> 3.0;
            case GRIM -> 1.12;
            case MATRIX -> 1.35;
            case FUNTIME -> 1.22;
            case SPOOKYTIME -> 1.18;
            case DEXLAND, POLAR -> 1.10;
            case REALLYWORLD -> 1.20;
            case HOLYWORLD -> 1.18;
            case HYPIXEL -> 1.15;
            default -> 1.20;
        };
    }

    /** Ceiling on client-side hitbox expansion; anything larger is a reach flag. */
    public double hitboxCap() {
        return switch (this) {
            case VANILLA -> 2.0;
            case GRIM -> 1.05;
            case MATRIX -> 1.35;
            case FUNTIME -> 1.25;
            case SPOOKYTIME -> 1.15;
            case DEXLAND, POLAR -> 1.05;
            case REALLYWORLD -> 1.20;
            case HOLYWORLD -> 1.20;
            case HYPIXEL -> 1.10;
            default -> 1.20;
        };
    }

    /** Fraction of knockback that has to survive or the hit looks weightless. */
    public double velocityKeep() {
        return switch (this) {
            case VANILLA -> 0.0;
            case GRIM -> 0.55;
            case MATRIX -> 0.35;
            case FUNTIME -> 0.30;
            case SPOOKYTIME -> 0.40;
            case DEXLAND, POLAR -> 0.50;
            case REALLYWORLD -> 0.35;
            case HOLYWORLD -> 0.40;
            case HYPIXEL -> 0.50;
            default -> 0.35;
        };
    }

    /** Vertical delta per tick that a wall climb can add without a jump flag. */
    public double spiderLift() {
        return switch (this) {
            case VANILLA -> 0.42;
            case GRIM -> 0.12;
            case MATRIX -> 0.20;
            case FUNTIME -> 0.17;
            case SPOOKYTIME -> 0.30; // MX/rich spider bypass reports 0.30 works on SpookyTime
            case DEXLAND, POLAR -> 0.10;
            case REALLYWORLD -> 0.16;
            case HOLYWORLD -> 0.15;
            case HYPIXEL -> 0.12;
            default -> 0.16;
        };
    }

    /** Timer multiplier that does not desync the tick counter. */
    public float timerCap() {
        return switch (this) {
            case VANILLA -> 1.30f;
            case GRIM -> 1.03f;
            case MATRIX -> 1.08f;
            case FUNTIME -> 1.06f;
            case SPOOKYTIME -> 1.05f;
            case DEXLAND, POLAR -> 1.03f;
            case REALLYWORLD -> 1.05f;
            case HOLYWORLD -> 1.04f;
            case HYPIXEL -> 1.03f;
            default -> 1.05f;
        };
    }

    /** Step height that matches the server's own collision walk. */
    public double stepCap() {
        return switch (this) {
            case VANILLA -> 2.5;
            case GRIM -> 0.65;
            case MATRIX -> 1.10;
            case FUNTIME -> 1.00;
            case SPOOKYTIME -> 0.65;
            case DEXLAND, POLAR -> 0.60;
            case REALLYWORLD -> 0.70;
            case HOLYWORLD -> 0.70;
            case HYPIXEL -> 1.00;
            default -> 1.00;
        };
    }

    @Override
    public String toString() {
        return label;
    }
}
