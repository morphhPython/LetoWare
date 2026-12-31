package com.leto.ware.modules.combat;

import com.leto.ware.bypass.Bypass;
import com.leto.ware.bypass.GcdFix;
import com.leto.ware.bypass.Reach;
import com.leto.ware.bypass.ServerProfile;
import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.EnumSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.util.EntityCache;
import com.leto.ware.util.Friends;
import com.leto.ware.util.PlayerUtil;
import com.leto.ware.util.Rotations;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Mouse-level aim assist ported from mcgui's AimAssist.
 *
 * <p>Settings mirror the original: rotation curve (Linear / Smooth / Instant),
 * speed, strength, vertical freedom, Legit / Rage behaviour, slow-threshold
 * reset delay, legit speed, randomize, priority, distance, FOV, sticky target,
 * last-hit-only, target class and conditions.
 *
 * <p>Legit behaviour bends the camera only and clamps to the server profile
 * rotation cap with optional GCD quantisation. Rage skips the profile ceiling
 * and turns fast enough to snap between targets. Neither behaviour attacks;
 * TriggerBot and KillAura stay separate so enabling one never fires a packet.
 */
public class AimAssist extends Module {

    public enum RotationMode {Linear, Smooth, Instant}
    public enum Behavior {Legit, Rage}
    public enum Priority {Distance, Health, Angle}
    public enum TargetType {Players, Mobs, All}
    public enum Condition {None, Visible, Weapon}

    private final EnumSetting<RotationMode> rotation = mode("Rotation", "Interpolation curve.", RotationMode.Linear);
    private final NumberSetting speed = number("Speed", "Turn rate 1-10.", 3.0, 1.0, 10.0, 0.1);
    private final NumberSetting strength = number("Strength", "Percent of the turn applied each tick.", 100.0, 0.0, 100.0, 1.0, "%");
    private final NumberSetting verticalFreedom = number("Vertical freedom", "Pitch bias added to the aim point, degrees.", 0.0, -90.0, 90.0, 1.0, " deg");
    private final EnumSetting<Behavior> behavior = mode("Behavior", "Legit obeys the server rotation cap, Rage does not.", Behavior.Legit);
    private final NumberSetting slowThreshold = number("Slow threshold", "Seconds before a lost target resets aim.", 0.4, 0.0, 3.0, 0.05, "s");
    private final NumberSetting legitSpeed = number("Legit speed", "Multiplier applied to the turn in Legit behaviour.", 1.0, 0.1, 5.0, 0.05);
    private final BoolSetting randomize = bool("Randomize", "Jitter the aim point inside the target box.", false);
    private final EnumSetting<Priority> priority = mode("Priority", "Target selection.", Priority.Distance);
    private final NumberSetting distance = number("Distance", "Maximum target distance.", 4.5, 1.0, 8.0, 0.1, "m");
    private final NumberSetting fov = number("FOV", "Maximum angular distance from the crosshair.", 90.0, 1.0, 360.0, 1.0, " deg");
    private final BoolSetting sticky = bool("Sticky", "Keep the current target and allow it through walls.", false);
    private final BoolSetting lastHitOnly = bool("Last hit only", "Only aim at the entity you hit last.", false);
    private final EnumSetting<TargetType> targets = mode("Targets", "What to aim at.", TargetType.Players);
    private final EnumSetting<Condition> conditions = mode("Conditions", "Extra requirement before aiming.", Condition.None);
    private final BoolSetting vertical = bool("Vertical", "Also steer pitch.", true);
    private final BoolSetting gcd = bool("GCD", "Quantise rotations to the sensitivity grid.", true);

    private final GcdFix gcdFix = new GcdFix();

    private LivingEntity cachedTarget;
    private long lastTargetAt;
    private long lastResetAt;
    private long lastSwitchAt;
    private float[] startAngles;
    private Vec3d cachedTargetPoint;

    public AimAssist() {
        super("AimAssist", "mcgui-style aim assist with Legit and Rage modes.", Category.COMBAT);
    }

    @Override
    public void onDisable() {
        cachedTarget = null;
        cachedTargetPoint = null;
        lastResetAt = 0;
    }

    public LivingEntity target() {
        return cachedTarget;
    }

    @Override
    public String suffix() {
        return behavior.get().name();
    }

    @Override
    public void onTick() {
        if (!inGame() || mc.player == null) {
            return;
        }
        if (mc.currentScreen != null) {
            resetAim();
            return;
        }
        long now = System.currentTimeMillis();
        boolean weaponOk = conditions.get() != Condition.Weapon || PlayerUtil.isHoldingWeapon();
        if (!weaponOk) {
            return;
        }

        LivingEntity target = findTarget();
        if (target == null) {
            long delay = (long) (slowThreshold.value() * 1000.0);
            if (delay <= 0 || cachedTarget == null || now - lastTargetAt >= delay) {
                if (cachedTarget != null && now - lastResetAt >= delay) {
                    resetAim();
                }
            }
            return;
        }

        Vec3d point = aimPoint(target);
        boolean switched = cachedTarget != target;
        if (switched) {
            cachedTarget = target;
            lastSwitchAt = now;
            startAngles = new float[]{mc.player.getYaw(), mc.player.getPitch()};
            cachedTargetPoint = point;
        }
        lastTargetAt = now;

        long delay = (long) (slowThreshold.value() * 1000.0);
        if (switched && delay > 0 && now - lastSwitchAt < delay) {
            return;
        }

        float[] want = Rotations.toVec(mc.player.getEyePos(), point);
        want[1] = MathHelper.clamp(want[1] + (float) verticalFreedom.value(), -90f, 90f);

        float currentYaw = mc.player.getYaw();
        float currentPitch = mc.player.getPitch();
        float deltaYaw = Rotations.delta(currentYaw, want[0]);
        float deltaPitch = vertical.value() ? Rotations.delta(currentPitch, want[1]) : 0f;

        double multiplier = strength.value() / 100.0;
        if (multiplier <= 0.0) {
            return;
        }
        float maxTurn = maxTurnPerTick();
        ServerProfile profile = Bypass.profile();
        if (behavior.get() == Behavior.Legit) {
            maxTurn = (float) Math.min(maxTurn, profile.rotationCap() > 0f ? profile.rotationCap() : maxTurn);
            maxTurn *= (float) legitSpeed.value();
        }

        float stepYaw;
        float stepPitch;
        switch (rotation.get()) {
            case Instant -> {
                stepYaw = deltaYaw;
                stepPitch = deltaPitch;
            }
            case Smooth -> {
                double gain = 1.0 - Math.exp(-0.18 * speed.value() * (behavior.get() == Behavior.Legit ? legitSpeed.value() : 1.4));
                stepYaw = (float) (deltaYaw * gain);
                stepPitch = (float) (deltaPitch * gain * 0.85);
                stepYaw = cap(stepYaw, maxTurn);
                stepPitch = cap(stepPitch, maxTurn * 0.8f);
            }
            default -> {
                stepYaw = cap(deltaYaw, maxTurn);
                stepPitch = cap(deltaPitch, maxTurn * 0.8f);
            }
        }
        stepYaw *= (float) multiplier;
        stepPitch *= (float) multiplier;

        float nextYaw = Rotations.wrap(currentYaw + stepYaw);
        float nextPitch = MathHelper.clamp(currentPitch + stepPitch, -90f, 90f);
        if (gcd.value()) {
            gcdFix.refresh();
            nextYaw = gcdFix.yaw(currentYaw, nextYaw);
            nextPitch = gcdFix.pitch(currentPitch, nextPitch);
        }
        if (Math.abs(stepYaw) < 0.0005f && Math.abs(stepPitch) < 0.0005f) {
            return;
        }
        mc.player.setYaw(nextYaw);
        if (vertical.value()) {
            mc.player.setPitch(MathHelper.clamp(nextPitch, -90f, 90f));
        }
    }

    private float maxTurnPerTick() {
        double s = speed.value();
        if (behavior.get() == Behavior.Rage) {
            return (float) (10.0 + s * 9.0);
        }
        return (float) (2.0 + s * 3.0);
    }

    private static float cap(float value, float max) {
        if (value > max) {
            return max;
        }
        if (value < -max) {
            return -max;
        }
        return value;
    }

    private void resetAim() {
        cachedTarget = null;
        cachedTargetPoint = null;
        startAngles = null;
        lastResetAt = System.currentTimeMillis();
    }

    private LivingEntity findTarget() {
        double range = distance.value();
        float maxFov = fov.floatValue();
        LivingEntity best = null;
        double bestScore = Double.MAX_VALUE;
        Vec3d eye = mc.player.getEyePos();
        Condition condition = conditions.get();
        LivingEntity lastHit = lastHitOnly.value() ? CombatUtil.lastAttacked() : null;
        boolean allowWalls = sticky.value();

        for (Entity entity : EntityCache.entities()) {
            if (!(entity instanceof LivingEntity living) || !allowed(living, range)) {
                continue;
            }
            if (lastHitOnly.value() && living != lastHit) {
                continue;
            }
            if (condition == Condition.Visible && !CombatUtil.canSee(living)) {
                continue;
            }
            Vec3d point = boxPoint(living);
            float[] angles = Rotations.toVec(eye, point);
            float angle = Rotations.fov(mc.player.getYaw(), mc.player.getPitch(), angles);
            if (maxFov < 360f && angle > maxFov * 0.5f && living != cachedTarget) {
                continue;
            }
            if (!allowWalls && condition != Condition.Visible && !canSeeEntity(living)) {
                // Sticky off means walls are not ignored; condition None still
                // prefers line of sight so the aim does not lock onto a wall.
                continue;
            }
            if (!allowWalls && condition == Condition.Visible && !canSeeEntity(living)) {
                continue;
            }
            double score = switch (priority.get()) {
                case Health -> living.getHealth() + living.getAbsorptionAmount();
                case Angle -> angle;
                default -> eye.squaredDistanceTo(entity.getEntityPos());
            };
            if (sticky.value() && living == cachedTarget) {
                score -= 1000.0;
            }
            if (score < bestScore) {
                bestScore = score;
                best = living;
            }
        }
        return best;
    }

    private boolean allowed(LivingEntity living, double range) {
        if (living == mc.player || !living.isAlive() || living.isDead() || living.getHealth() <= 0) {
            return false;
        }
        if (Friends.isFriend(living.getName().getString())) {
            return false;
        }
        if (mc.player.squaredDistanceTo(living) > range * range) {
            return false;
        }
        TargetType mode = targets.get();
        if (mode == TargetType.Players) {
            return living instanceof PlayerEntity && !living.isSpectator();
        }
        if (mode == TargetType.Mobs) {
            return !(living instanceof PlayerEntity);
        }
        return living instanceof PlayerEntity ? !living.isSpectator() : (living instanceof Monster || living.isAlive());
    }

    private boolean canSeeEntity(LivingEntity entity) {
        return com.leto.ware.util.Visibility.visible(entity);
    }

    private Vec3d aimPoint(LivingEntity entity) {
        if (cachedTarget == entity && cachedTargetPoint != null && randomize.value()) {
            return cachedTargetPoint;
        }
        Vec3d point = boxPoint(entity);
        if (randomize.value()) {
            Box box = Reach.serverBox(entity);
            point = new Vec3d(
                    point.x + (Math.random() - 0.5) * (box.maxX - box.minX) * 0.35,
                    point.y + (Math.random() - 0.5) * (box.maxY - box.minY) * 0.20,
                    point.z + (Math.random() - 0.5) * (box.maxZ - box.minZ) * 0.35);
        }
        cachedTargetPoint = point;
        return point;
    }

    private Vec3d boxPoint(LivingEntity entity) {
        Box box = Reach.serverBox(entity);
        return new Vec3d((box.minX + box.maxX) * 0.5,
                box.minY + (box.maxY - box.minY) * 0.72,
                (box.minZ + box.maxZ) * 0.5);
    }
}
