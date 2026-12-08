package com.leto.ware.modules.combat;

import com.leto.ware.bypass.Bypass;
import com.leto.ware.bypass.Clicker;
import com.leto.ware.bypass.GcdFix;
import com.leto.ware.bypass.Reach;
import com.leto.ware.bypass.ServerProfile;
import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.EnumSetting;
import com.leto.ware.setting.MultiSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.util.Packets;
import com.leto.ware.util.PlayerUtil;
import com.leto.ware.util.Rotations;
import com.leto.ware.util.SmoothAim;
import net.minecraft.entity.LivingEntity;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.List;

/**
 * Melee aura.
 *
 * Aim: one fixed point on the body (head / chest / feet), tracked in box space,
 * driven by {@link SmoothAim} - a single velocity that ramps, caps at a
 * degrees-per-tick ceiling and settles without overshoot. The swing only goes
 * out once the sent rotation actually touches the hitbox, so the server never
 * sees a hit from a crosshair that was still travelling.
 *
 * Timing: 1.8 mode spams clicks on a humanised interval, 1.9 mode waits for the
 * sword charge; the crit path is packet-forced only in 1.9.
 */
public class KillAura extends Module {

    public enum Rotation {Silent, Client, None}

    private enum Sort {Distance, Health, Angle}

    public enum Humanizer {Off, Light, Normal, Heavy}

    /** Combat ruleset the server actually runs. */
    public enum Pvp {Classic, Modern}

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

    /**
     * Human timing only - the aim curve no longer reads from here, because a
     * hand does not jitter on purpose while it is already on target.
     */
    private record Human(Humanizer level) {
        long reactionMin() {
            return switch (level) {
                case Off -> 0;
                case Light -> 40;
                case Normal -> 90;
                case Heavy -> 150;
            };
        }

        long reactionMax() {
            return switch (level) {
                case Off -> 0;
                case Light -> 90;
                case Normal -> 180;
                case Heavy -> 320;
            };
        }

        double pauseChance() {
            return switch (level) {
                case Off, Light -> 0.0;
                case Normal -> 1.0;
                case Heavy -> 2.5;
            };
        }

        long pauseMs() {
            return switch (level) {
                case Off, Light -> 0;
                case Normal -> 260;
                case Heavy -> 520;
            };
        }
    }

    private final MultiSetting<Target> targets = multi("Targets", "Target type filter.",
            Target.PLAYERS, Target.MOBS);

    private final NumberSetting range = number("Range", "Attack range in blocks.", 3.0, 2.0, 6.0, 0.05);
    private final NumberSetting wallsRange = number("Walls range", "Range through walls.", 3.0, 0.0, 6.0, 0.05);

    private final NumberSetting cpsMin = number("CPS min", "Minimum clicks per second.", 8, 1, 20, 0.5);
    private final NumberSetting cpsMax = number("CPS max", "Maximum clicks per second.", 13, 1, 20, 0.5);
    private final NumberSetting fov = number("FOV", "Target capture field of view.", 360, 30, 360, 5);
    private final NumberSetting switchDelay = number("Switch delay", "Milliseconds between target swaps.", 150, 0, 1000, 10, "ms");
    private final NumberSetting aimSpeed = number("Aim speed", "Maximum turn, degrees per tick.", 14.0, 1.0, 40.0, 0.5, " deg");
    private final NumberSetting smoothing = number("Smoothing", "Higher ramps the turn in and out longer.", 4.0, 0.0, 10.0, 0.1);

    private final EnumSetting<Rotation> rotations = mode("Rotations", "How the aim is applied.", Rotation.Silent);
    private final EnumSetting<Sort> sort = mode("Priority", "Target ordering.", Sort.Distance);
    private final EnumSetting<Point> point = mode("Aim point", "Fixed spot on the body the aura holds.", Point.Body);
    private final EnumSetting<Humanizer> humanizer = mode("Humanizer", "Reaction and dropped swings.", Humanizer.Normal);
    private final EnumSetting<Pvp> pvp = mode("PvP", "Classic spams clicks, Modern waits for the sword charge.", Pvp.Modern);
    private final EnumSetting<ServerProfile> profile = mode("Profile", "Anticheat limits. Auto reads the server address.", ServerProfile.AUTO);

    private final BoolSetting multi = bool("Multi", "Attack every valid target in range.", false);
    private final BoolSetting throughWalls = bool("Through walls", "Ignore line of sight.", false);
    private final BoolSetting autoBlock = bool("Auto block", "Hold use while a target is close.", false);
    private final BoolSetting crits = bool("Crits", "Force a critical hit in 1.9 mode.", true);
    private final BoolSetting keepSprint = bool("Keep sprint", "Do not cancel sprint on hit.", true);
    private final BoolSetting swing = bool("Swing", "Client-side swing animation.", true);
    private final BoolSetting ignoreFriends = bool("Ignore friends", "Skip names from friends.txt.", true);
    private final BoolSetting healthWeight = bool("Health priority", "Weight low hp targets first.", false);
    private final BoolSetting gcdFix = bool("GCD fix", "Snap look deltas to the sensitivity grid.", true);
    private final BoolSetting cooldownGate = bool("Cooldown gate", "1.8 mode: never swing below the server floor.", true);
    private final BoolSetting sprintReset = bool("Sprint reset", "Send the stop-sprint packet a server expects.", true);
    private final BoolSetting angleCheck = bool("Look check", "Only hit when the sent rotation touches the box.", true);
    private final BoolSetting sticky = bool("Sticky", "Keep the current target until a better one is clearly closer.", true);

    private final SmoothAim aim = new SmoothAim();
    private final GcdFix gcd = new GcdFix();
    private final Clicker clicker = new Clicker();

    private LivingEntity target;
    private LivingEntity lastTarget;
    private long lastSwitch;
    private boolean resprint;

    private final com.leto.ware.util.Timer reaction = new com.leto.ware.util.Timer();
    private long reactionDelay;
    private long pauseUntil;
    private long nextPauseAt;

    public KillAura() {
        super("KillAura", "Automatic melee attacks with rotation control.", Category.COMBAT);
        wallsRange.visibleIf(() -> !throughWalls.value());
        crits.visibleIf(() -> pvp.is(Pvp.Modern));
        cooldownGate.visibleIf(() -> pvp.is(Pvp.Classic));
    }

    @Override
    public void onEnable() {
        if (player() != null) {
            aim.seed(player().getYaw(), player().getPitch());
        }
        clicker.reset();
    }

    @Override
    public void onDisable() {
        target = null;
        aim.release();
        clicker.reset();
        if (mc.options.useKey.isPressed()) {
            mc.options.useKey.setPressed(false);
        }
    }

    @Override
    public String suffix() {
        return target == null ? "" : target.getName().getString();
    }

    public LivingEntity currentTarget() {
        return target;
    }

    private ServerProfile server() {
        ServerProfile chosen = profile.get();
        return chosen == ServerProfile.AUTO ? Bypass.profile() : chosen;
    }

    @Override
    public void onTick() {
        if (!inGame() || mc.currentScreen != null) {
            return;
        }

        ServerProfile server = server();
        double reachCap = Math.min(range.value(), server.reach());

        // Sprint comes back on the tick after a stop-sprint hit.
        if (resprint) {
            resprint = false;
            player().setSprinting(true);
        }

        List<LivingEntity> candidates = CombatUtil.find(targets, reachCap, fov.floatValue());
        if (!throughWalls.value()) {
            candidates.removeIf(e -> !CombatUtil.canSee(e)
                    && Reach.distanceTo(e) > Math.min(wallsRange.value(), reachCap));
        }
        if (ignoreFriends.value()) {
            candidates.removeIf(e -> com.leto.ware.util.Friends.isFriend(e.getName().getString()));
        }

        if (candidates.size() > 1) {
            if (sort.is(Sort.Health) || healthWeight.value()) {
                candidates.sort((a, b) -> Double.compare(CombatUtil.hp(a), CombatUtil.hp(b)));
            } else if (sort.is(Sort.Angle)) {
                candidates.sort((a, b) -> Float.compare(
                        Rotations.fov(player().getYaw(), player().getPitch(), anglesTo(a)),
                        Rotations.fov(player().getYaw(), player().getPitch(), anglesTo(b))));
            }
        }

        if (candidates.isEmpty()) {
            target = null;
            aim.release();
            if (autoBlock.value() && mc.options.useKey.isPressed()) {
                mc.options.useKey.setPressed(false);
            }
            return;
        }

        target = choose(candidates);
        long now = System.currentTimeMillis();

        Human human = new Human(humanizer.get());

        float[] sent;
        if (rotations.is(Rotation.None)) {
            aim.release();
            sent = new float[]{player().getYaw(), player().getPitch()};
        } else {
            if (!aim.seeded()) {
                aim.seed(player().getYaw(), player().getPitch());
            }
            float[] want = anglesTo(target);
            sent = aim.step(want[0], want[1], aimSpeed.value(), smoothing.value(),
                    true, gcd, gcdFix.value());

            if (rotations.is(Rotation.Silent)) {
                Packets.sendLook(sent[0], sent[1], player().isOnGround());
            } else {
                player().setYaw(sent[0]);
                player().setPitch(sent[1]);
            }
        }

        if (autoBlock.value()) {
            mc.options.useKey.setPressed(player().distanceTo(target) < 4.0);
        }

        // Reaction window: the first swing after acquisition waits like a hand.
        if (reactionDelay > 0 && !reaction.passed(reactionDelay)) {
            return;
        }

        if (now < pauseUntil) {
            return;
        }
        if (human.pauseChance() > 0 && now >= nextPauseAt) {
            if (Math.random() * 100.0 < human.pauseChance()) {
                pauseUntil = now + 90L + (long) (Math.random() * human.pauseMs());
            }
            nextPauseAt = now + 3500L + (long) (Math.random() * 5500);
        }

        if (!clicker.ready(now)) {
            return;
        }

        boolean modern = pvp.is(Pvp.Modern);
        float charge = player().getAttackCooldownProgress(0.5f);

        if (modern) {
            // 1.9: the sword charge is the damage, so every swing waits for it.
            if (charge < 0.93f) {
                return;
            }
        } else if (cooldownGate.value() && !clicker.cooldownAllows(charge, server)) {
            // 1.8 servers with a cooldown plugin still expect the swing to be
            // legal; vanilla 1.8 has no gate and the profile reports 0.
            return;
        }

        if (!Reach.inReach(target, reachCap)) {
            return;
        }
        if (angleCheck.value() && !aimHits(target, sent)) {
            return;
        }

        boolean wantCrit = modern && crits.value();

        if (multi.value()) {
            for (LivingEntity entity : candidates) {
                if (Reach.inReach(entity, reachCap)) {
                    hit(entity, server, wantCrit);
                }
            }
        } else {
            hit(target, server, wantCrit);
        }

        clicker.click(now, Math.min(cpsMin.value(), server.cpsMax()),
                Math.min(cpsMax.value(), server.cpsMax()), server);
    }

    /**
     * Sticky selection: the held target stays until it dies or leaves range,
     * and a switch only happens when the new one is meaningfully better.
     */
    private LivingEntity choose(List<LivingEntity> candidates) {
        long now = System.currentTimeMillis();
        LivingEntity best = candidates.get(0);

        if (sticky.value() && target != null && candidates.contains(target) && target != best) {
            if (now - lastSwitch < switchDelay.value()) {
                return target;
            }
            double bestDistance = mc.player.distanceTo(best);
            double heldDistance = mc.player.distanceTo(target);
            if (heldDistance <= bestDistance + 1.4) {
                return target;
            }
        }

        if (target != best) {
            if (target != best) {
                Human human = new Human(humanizer.get());
                long low = human.reactionMin();
                long high = Math.max(low, human.reactionMax());
                reactionDelay = low + (long) (Math.random() * (high - low));
                reaction.reset();
                aim.release();
            }
            lastSwitch = now;
            lastTarget = target;
        }
        return best;
    }

    /** The single point on the body the aura holds, in world space. */
    private Vec3d bodyPoint(LivingEntity entity) {
        Box box = entity.getBoundingBox();
        Point chosen = point.get();
        double y = box.minY + (box.maxY - box.minY) * chosen.height;
        double x = box.minX + (box.maxX - box.minX) * chosen.horizontal;
        double z = box.minZ + (box.maxZ - box.minZ) * chosen.horizontal;
        return new Vec3d(x, y, z);
    }

    private float[] anglesTo(LivingEntity entity) {
        return Rotations.toVec(player().getEyePos(), bodyPoint(entity));
    }

    /** True when the rotation the server will see puts the crosshair on the box. */
    private boolean aimHits(LivingEntity entity, float[] sent) {
        if (rotations.is(Rotation.None)) {
            sent = new float[]{player().getYaw(), player().getPitch()};
        }
        return Reach.angleHits(player().getEyePos(), sent[0], sent[1], entity.getBoundingBox());
    }

    private void hit(LivingEntity entity, ServerProfile server, boolean wantCrit) {
        boolean sprinting = player().isSprinting();
        boolean resetSprint = wantCrit || (sprintReset.value() && server.sprintReset());
        boolean keep = keepSprint.value() && server.keepSprint() && !resetSprint;

        if (resetSprint && sprinting) {
            player().setSprinting(false);
            Packets.send(new ClientCommandC2SPacket(player(), ClientCommandC2SPacket.Mode.STOP_SPRINTING));
            resprint = keepSprint.value() && !wantCrit;
        }

        if (wantCrit) {
            Criticals.force(entity);
        }
        CombatUtil.attack(entity, swing.value());

        if (!keep && sprinting && !server.keepSprint()) {
            player().setSprinting(false);
        }
    }

    /** Called by Surround/HoleFiller for a forced swing. */
    public void attackNow(LivingEntity entity) {
        CombatUtil.attack(entity, true);
    }

    public double rangeValue() {
        return Math.min(range.value(), server().reach());
    }

    public Vec3d targetPoint() {
        return target == null ? Vec3d.ZERO : target.getBoundingBox().getCenter();
    }

    public boolean holdingWeapon() {
        return player() != null && PlayerUtil.isHoldingWeapon();
    }

    public boolean autoBlock() {
        return autoBlock.value();
    }

    public Hand hand() {
        return Hand.MAIN_HAND;
    }
}
