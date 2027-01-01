package com.leto.ware.modules.combat;

import com.leto.ware.bypass.Bypass;
import com.leto.ware.bypass.GcdFix;
import com.leto.ware.bypass.Reach;
import com.leto.ware.bypass.ServerProfile;
import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.EnumSetting;
import com.leto.ware.setting.MultiSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.util.PlayerUtil;
import com.leto.ware.util.Rotations;
import com.leto.ware.util.SmoothAim;
import com.leto.ware.util.Timer;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/**
 * Mouse-level aim assist: it only bends the client camera, never attacks.
 *
 * The point it aims at is chosen once per target - a fixed spot on the body -
 * and then tracked in box space, so a player strafing does not drag the aim
 * around the hitbox. The turn itself is {@link SmoothAim}: one velocity that
 * ramps up, caps at a degrees-per-tick ceiling and bleeds off as the crosshair
 * arrives. No per-tick noise, no repeated flick overshoot, no micro corrections
 * once it is on the spot.
 */
public class LegitAura extends Module {

    private enum Priority {Distance, Angle, Health}

    /** Where on the body the crosshair is parked. */
    public enum Point {
        Head(0.88, 0.5),
        Body(0.62, 0.5),
        Feet(0.14, 0.5);

        private final double height;
        private final double horizontal;

        Point(double height, double horizontal) {
            this.height = height;
            this.horizontal = horizontal;
        }
    }

    private final MultiSetting<Target> targets = multi("Targets", "What to aim at.", Target.PLAYERS);
    private final NumberSetting range = number("Range", "Aim range.", 4.2, 1.0, 6.0, 0.05);
    private final NumberSetting fov = number("FOV", "Cone in degrees.", 120, 10, 360, 1);
    private final NumberSetting speed = number("Speed", "Maximum turn, degrees per tick.", 11.0, 1.0, 40.0, 0.5, " deg");
    private final NumberSetting smoothing = number("Smoothing", "Higher ramps the turn in and out longer.", 5.0, 0.0, 10.0, 0.1);
    private final NumberSetting spread = number("Spread", "Aim point spread inside the hitbox.", 0.3, 0.0, 1.0, 0.05);

    private final NumberSetting reactionMin = number("Reaction min", "Delay before the aim starts, ms.", 90, 0, 400, 5, "ms");
    private final NumberSetting reactionMax = number("Reaction max", "Upper reaction delay, ms.", 180, 0, 400, 5, "ms");

    private final EnumSetting<Priority> priority = mode("Priority", "Target selection.", Priority.Angle);
    private final EnumSetting<Point> point = mode("Aim point", "Fixed spot on the body the crosshair is held on.", Point.Body);
    private final EnumSetting<ServerProfile> profile = mode("Profile", "Anticheat limits. Auto reads the server address.", ServerProfile.AUTO);

    private final BoolSetting onlyWeapon = bool("Only weapon", "Aim only while holding a weapon.", true);
    private final BoolSetting vertical = bool("Vertical", "Also correct pitch.", true);
    private final BoolSetting checkVisibility = bool("Visible only", "Require line of sight.", true);
    private final BoolSetting onClick = bool("On click", "Aim only while attacking.", false);
    private final BoolSetting gcd = bool("GCD", "Quantise to the sensitivity grid.", true);
    private final BoolSetting multipoint = bool("Multipoint",
            "Shift the aim point between legs, chest and head every 120-300 ms so the crosshair never freezes.", true);

    private final SmoothAim aim = new SmoothAim();
    private final GcdFix gcdFix = new GcdFix();
    private final Timer reaction = new Timer();

    private LivingEntity target;
    private LivingEntity lastTarget;
    private Vec3d spot;
    private long nextPointAt;

    public LegitAura() {
        super("LegitAura", "Smooth aim assist held on one point of the body.", Category.COMBAT);
    }

    private ServerProfile server() {
        ServerProfile chosen = profile.get();
        return chosen == ServerProfile.AUTO ? Bypass.profile() : chosen;
    }

    @Override
    public void onDisable() {
        aim.release();
        target = null;
        lastTarget = null;
    }

    @Override
    public void onTick() {
        if (!inGame() || mc.currentScreen != null) {
            target = null;
            lastTarget = null;
            aim.release();
            return;
        }
        if (onlyWeapon.value() && !PlayerUtil.isHoldingWeapon()) {
            return;
        }
        if (onClick.value() && !mc.options.attackKey.isPressed()) {
            return;
        }

        LivingEntity best = pick();

        if (best != lastTarget) {
            lastTarget = best;
            reaction.reset();
            aim.release();
            target = best;
            spot = null;
            if (best == null) {
                return;
            }
        }
        if (target == null) {
            return;
        }

        double low = Math.min(reactionMin.value(), reactionMax.value());
        double high = Math.max(reactionMin.value(), reactionMax.value());
        long needed = (long) (low + Math.random() * Math.max(0, high - low));
        if (!reaction.passed(needed)) {
            return;
        }

        if (!aim.seeded()) {
            aim.seed(mc.player.getYaw(), mc.player.getPitch());
        }

        Vec3d aimAt = bodyPoint(target);
        float[] want = Rotations.toVec(mc.player.getEyePos(), aimAt);
        // A turn above the profile ceiling is a rotation flag before the aim
        // quality even matters, so the setting cannot outrun the profile.
        double turn = speed.value();
        float rotationCap = server().rotationCap();
        if (rotationCap > 0f) {
            turn = Math.min(turn, rotationCap);
        }
        float[] next = aim.step(want[0], want[1], turn, smoothing.value(),
                vertical.value(), gcdFix, gcd.value());

        if (Math.abs(Rotations.delta(mc.player.getYaw(), next[0])) < 0.001f
                && Math.abs(Rotations.delta(mc.player.getPitch(), next[1])) < 0.001f) {
            return;
        }

        mc.player.setYaw(next[0]);
        if (vertical.value()) {
            mc.player.setPitch(Math.max(-90f, Math.min(90f, next[1])));
        }
    }

    private LivingEntity pick() {
        LivingEntity best = target;
        float bestScore = Float.MAX_VALUE;

        for (LivingEntity entity : CombatUtil.find(targets, range.value(), fov.floatValue())) {
            if (checkVisibility.value() && !CombatUtil.canSee(entity)) {
                continue;
            }
            if (!Reach.inReach(entity, Math.min(range.value(), server().reach()))) {
                continue;
            }
            float[] angles = Rotations.toVec(mc.player.getEyePos(), bodyPoint(entity));
            float score = switch (priority.get()) {
                case Distance -> (float) mc.player.distanceTo(entity);
                case Angle -> Rotations.fov(mc.player.getYaw(), mc.player.getPitch(), angles);
                case Health -> entity.getHealth();
            };
            // Sticky targeting: a new candidate has to be clearly better before
            // the aim leaves the player it is already holding.
            if (entity == best) {
                score -= 2.5f;
            }
            if (score < bestScore) {
                bestScore = score;
                best = entity;
            }
        }
        return best;
    }

    /**
     * The one point the crosshair is held on: entry face plus spread on
     * acquisition, then clamped into the live box. Fixed height on the body,
     * not the centre line - a crosshair parked on dead centre is the first
     * thing every aim check looks for.
     */
    private Vec3d bodyPoint(LivingEntity entity) {
        Box box = Reach.serverBox(entity);
        long now = System.currentTimeMillis();
        if (multipoint.value() && now >= nextPointAt) {
            spot = null;
            nextPointAt = now + 120L + (long) (Math.random() * 180L);
        }
        if (spot == null) {
            Vec3d entry = Reach.aimPoint(mc.player.getEyePos(), box, spread.value(), vertical.value());
            double height;
            if (multipoint.value()) {
                int part = (int) (Math.random() * 3);
                height = part == 0 ? 0.2 : part == 1 ? 0.55 : 0.88;
            } else {
                height = point.get().height;
            }
            double y = box.minY + (box.maxY - box.minY) * height;
            spot = new Vec3d(entry.x, y, entry.z);
        }
        return Reach.clampInto(spot, box);
    }

    public LivingEntity target() {
        return target;
    }

    @Override
    public String suffix() {
        return target == null ? "" : target.getName().getString();
    }
}
