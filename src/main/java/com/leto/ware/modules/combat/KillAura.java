package com.leto.ware.modules.combat;

import com.leto.ware.bypass.Bypass;
import com.leto.ware.bypass.Clicker;
import com.leto.ware.bypass.GcdFix;
import com.leto.ware.bypass.NeuroAim;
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

    /** Rotation model: the original velocity ramp, or the neuro-style stream. */
    public enum AimStyle {Neuro, Smooth}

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
    private final NumberSetting chargeFloor = number("Charge", "1.9 mode: minimum attack cooldown before a swing.", 0.93, 0.5, 1.0, 0.01);
    private final NumberSetting spread = number("Spread", "Aim point spread inside the hitbox.", 0.35, 0.0, 1.0, 0.05);
    private final NumberSetting sway = number("Sway",
            "Neuro style: slow sine sway around the target while on it (deg/tick), defeats stationary-aim checks.",
            0.35, 0.0, 2.0, 0.05, " deg");
    private final BoolSetting multipoint = bool("Multipoint",
            "Move the aim point between legs, chest and head every 50-150 ms - MX reads a fixed point as an aura.", true);

    private final EnumSetting<Rotation> rotations = mode("Rotations", "How the aim is applied.", Rotation.Silent);
    private final EnumSetting<AimStyle> aimStyle = mode("Aim style",
            "Neuro: distance-scaled gain, breath tremor, GCD, MX 280 deg yaw cap. Smooth: constant ramp.", AimStyle.Neuro);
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
    private final BoolSetting pauseOnUse = bool("Pause on use",
            "Hold swings while eating, shielding or using any item - Grim cancels the use on every accepted hit.", true);
    private final BoolSetting releaseUse = bool("Release use",
            "Legacy alternative to Pause on use: stop using the item right before the swing.", false);
    private final BoolSetting sticky = bool("Sticky", "Keep the current target until a better one is clearly closer.", true);
    private final BoolSetting shieldBreaker = bool("Shield breaker",
            "Switch to the best axe when the target is blocking with a shield, then restore the slot.", true);
    private final BoolSetting wallAim = bool("Wall aim",
            "SpookyTime wall check: when the target is behind blocks, aim pitch halfway to -45 deg so the ray misses the wall.", false);
    private final BoolSetting smoothRelease = bool("Smooth release",
            "When the target is lost, walk the silent look back to the real crosshair instead of snapping.", true);
    private final NumberSetting hitHold = number("Hit hold",
            "Keep the look parked on the last target this long after it drops - FunAC flags an aura that snaps back the tick a hit lands.",
            120, 0, 600, 10, "ms");

    private final SmoothAim aim = new SmoothAim();
    private final NeuroAim neuro = new NeuroAim();
    private final GcdFix gcd = new GcdFix();
    private final Clicker clicker = new Clicker();

    /** Silent-look position last sent to the server, for the smooth release walk. */
    private float lastSentYaw = Float.NaN;
    private float lastSentPitch = Float.NaN;
    private boolean retreating;
    private float retreatYaw;
    private float retreatPitch;
    private long lastTargetSeen;

    private LivingEntity target;
    private LivingEntity lastTarget;
    private long lastSwitch;
    private boolean resprint;
    private int shieldSavedSlot = -1;
    private int shieldAxeSlot = -1;
    /** Aim point on the current target, held in world space and clamped each tick. */
    private Vec3d spot;
    private long nextPointAt;

    private final com.leto.ware.util.Timer reaction = new com.leto.ware.util.Timer();
    private long reactionDelay;
    private long pauseUntil;
    private long nextPauseAt;

    public KillAura() {
        super("KillAura", "Automatic melee attacks with rotation control.", Category.COMBAT);
        wallsRange.visibleIf(() -> !throughWalls.value());
        crits.visibleIf(() -> pvp.is(Pvp.Modern));
        chargeFloor.visibleIf(() -> pvp.is(Pvp.Modern));
        cooldownGate.visibleIf(() -> pvp.is(Pvp.Classic));
    }

    @Override
    public void onEnable() {
        if (player() != null) {
            aim.seed(player().getYaw(), player().getPitch());
            neuro.seed(player().getYaw(), player().getPitch());
        }
        lastSentYaw = Float.NaN;
        lastSentPitch = Float.NaN;
        retreating = false;
        clicker.reset();
    }

    @Override
    public void onDisable() {
        target = null;
        spot = null;
        aim.release();
        neuro.release();
        retreating = false;
        lastSentYaw = Float.NaN;
        lastSentPitch = Float.NaN;
        clicker.reset();
        restoreShieldSlot();
        if (mc.options.useKey.isPressed()) {
            mc.options.useKey.setPressed(false);
        }
    }

    private void restoreShieldSlot() {
        if (shieldAxeSlot >= 0 && shieldSavedSlot >= 0 && player() != null
                && player().getInventory().getSelectedSlot() == shieldAxeSlot) {
            Packets.selectSlot(shieldSavedSlot);
        }
        shieldSavedSlot = -1;
        shieldAxeSlot = -1;
    }

    /** Highest-tier axe in the hotbar, or -1 when there is none. */
    private int bestAxeSlot() {
        if (player() == null) {
            return -1;
        }
        net.minecraft.item.Item[] axes = {
                net.minecraft.item.Items.NETHERITE_AXE, net.minecraft.item.Items.DIAMOND_AXE,
                net.minecraft.item.Items.IRON_AXE, net.minecraft.item.Items.STONE_AXE,
                net.minecraft.item.Items.GOLDEN_AXE, net.minecraft.item.Items.WOODEN_AXE
        };
        for (net.minecraft.item.Item axe : axes) {
            for (int slot = 0; slot < 9; slot++) {
                if (player().getInventory().getStack(slot).isOf(axe)) {
                    return slot;
                }
            }
        }
        return -1;
    }

    private static boolean isShieldBlocking(LivingEntity entity) {
        return entity.isBlocking() && entity.getActiveItem().isOf(net.minecraft.item.Items.SHIELD);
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
            restoreShieldSlot();
            return;
        }

        ServerProfile server = server();
        // Aura range and the Reach module both contribute; the anti-cheat
        // profile is the final ceiling. Weapon-specific range (spear, mace) is
        // applied by those modules through getAttackRange().
        double reachCap = Math.min(Math.max(range.value(),
                com.leto.ware.modules.combat.Reach.entityReach()), server.reach());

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
            spot = null;
            if (System.currentTimeMillis() - lastTargetSeen < hitHold.value()) {
                return;
            }
            tickRetreat(server);
            restoreShieldSlot();
            if (autoBlock.value() && mc.options.useKey.isPressed()) {
                mc.options.useKey.setPressed(false);
            }
            return;
        }

        if (retreating) {
            // Re-acquired mid-walk: continue the rotation stream from where the
            // server last saw the crosshair instead of jumping back to the
            // player's real yaw.
            aim.seed(retreatYaw, retreatPitch);
            neuro.seed(retreatYaw, retreatPitch);
            retreating = false;
        }

        target = choose(candidates);
        long now = System.currentTimeMillis();
        lastTargetSeen = now;

        Human human = new Human(humanizer.get());

        float[] sent;
        if (rotations.is(Rotation.None)) {
            aim.release();
            neuro.release();
            retreating = false;
            sent = new float[]{player().getYaw(), player().getPitch()};
        } else {
            double turn = aimSpeed.value();
            float rotationCap = server.rotationCap();
            if (rotationCap > 0f) {
                turn = Math.min(turn, rotationCap);
            }
            if (aimStyle.is(AimStyle.Neuro)) {
                if (!neuro.seeded()) {
                    neuro.seed(player().getYaw(), player().getPitch());
                }
                float yawCap = switch (server) {
                    case SPOOKYTIME -> 280f;
                    case FUNTIME, DEXLAND, POLAR, GRIM -> 300f;
                    default -> 320f;
                };
                float jitter = (float) Math.max(0.0, Math.min(1.0, smoothing.value() / 6.0));
                sent = neuro.step(target, bodyPoint(target), (float) turn, yawCap,
                        (float) (rotationCap > 0f ? rotationCap : 0f), jitter, sway.floatValue(), gcdFix.value());
            } else {
                if (!aim.seeded()) {
                    aim.seed(player().getYaw(), player().getPitch());
                }
                float[] want = anglesTo(target);
                sent = aim.step(want[0], want[1], turn, smoothing.value(),
                        true, gcd, gcdFix.value());
            }

            if (wallAim.value() && !CombatUtil.canSee(target)) {
                // Midpoint pull toward a downward pitch: the server-side ray
                // stops reading the occluding wall while the packet still
                // comes from the same yaw (SpookyTime wall bypass, March 2026).
                sent[1] = (float) Math.max(-90f, Math.min(90f, sent[1] + (-45f - sent[1]) * 0.5f));
            }

            if (rotations.is(Rotation.Silent)) {
                Packets.sendLook(sent[0], sent[1], player().isOnGround());
                lastSentYaw = sent[0];
                lastSentPitch = sent[1];
            } else {
                player().setYaw(sent[0]);
                player().setPitch(sent[1]);
            }
        }

        // Shield breaker: the axe must be in hand before the swing, and the
        // slot swap gets its own tick so no interaction packet shares a tick
        // with the select packet. The normal charge/rotation gates below stay
        // in force for the axe swing as well.
        if (shieldBreaker.value()) {
            int axeSlot = isShieldBlocking(target) ? bestAxeSlot() : -1;
            if (axeSlot >= 0) {
                if (player().getInventory().getSelectedSlot() != axeSlot) {
                    if (shieldSavedSlot < 0) {
                        shieldSavedSlot = player().getInventory().getSelectedSlot();
                    }
                    shieldAxeSlot = axeSlot;
                    Packets.selectSlot(axeSlot);
                    return;
                }
            } else {
                boolean hadAxe = shieldAxeSlot >= 0;
                restoreShieldSlot();
                if (hadAxe) {
                    return;
                }
            }
        } else if (shieldAxeSlot >= 0) {
            restoreShieldSlot();
            return;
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

        if (pauseOnUse.value() && player().isUsingItem()) {
            return;
        }

        boolean modern = pvp.is(Pvp.Modern);
        float charge = player().getAttackCooldownProgress(0.5f);

        if (modern) {
            // 1.9: the sword charge is the damage, so every swing waits for it.
            if (charge < chargeFloor.value()) {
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

        // Attacking while the use key is held leaves the server's interaction
        // state on "using item" while the arm is swinging - Grim's interaction
        // order check reads that as an impossible sequence. Releasing first is
        // also what the vanilla client does on a manual click.
        if (releaseUse.value() && player().isUsingItem() && mc.interactionManager != null) {
            mc.interactionManager.stopUsingItem(player());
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
     * Smooth release: after the last target is gone the server still has the
     * silent look on the old body. Walking it back to the real crosshair over a
     * few ticks avoids the single-tick snap that an AimModulo360 / rotation
     * check reads as an aura turning off.
     */
    private void tickRetreat(ServerProfile server) {
        if (!rotations.is(Rotation.Silent) || !smoothRelease.value()
                || Float.isNaN(lastSentYaw) || player() == null) {
            retreating = false;
            aim.release();
            neuro.release();
            lastSentYaw = Float.NaN;
            lastSentPitch = Float.NaN;
            return;
        }
        if (!retreating) {
            retreating = true;
            retreatYaw = lastSentYaw;
            retreatPitch = lastSentPitch;
        }

        float wantYaw = player().getYaw();
        float wantPitch = player().getPitch();
        double dYaw = Rotations.delta(retreatYaw, wantYaw);
        double dPitch = Rotations.delta(retreatPitch, wantPitch);
        double err = Math.sqrt(dYaw * dYaw + dPitch * dPitch);
        if (err < 0.75 || rotProjectionStale()) {
            retreating = false;
            aim.release();
            neuro.release();
            lastSentYaw = Float.NaN;
            lastSentPitch = Float.NaN;
            return;
        }

        float cap = server.rotationCap();
        double maxStep = cap > 0f ? Math.min(cap, 9.0) : 9.0;
        double step = Math.min(maxStep, Math.max(0.8, err * 0.30));
        double f = Math.min(1.0, step / err);
        float nextYaw = Rotations.wrap((float) (retreatYaw + dYaw * f));
        float nextPitch = (float) Math.max(-90f, Math.min(90f, retreatPitch + dPitch * f));
        if (gcdFix.value()) {
            gcd.refresh();
            nextYaw = gcd.yaw(retreatYaw, nextYaw);
            nextPitch = gcd.pitch(retreatPitch, nextPitch);
        }
        retreatYaw = nextYaw;
        retreatPitch = nextPitch;
        Packets.sendLook(retreatYaw, retreatPitch, player().isOnGround());
        lastSentYaw = retreatYaw;
        lastSentPitch = retreatPitch;
    }

    /** The player moved the real mouse far enough that a slow walk is pointless. */
    private boolean rotProjectionStale() {
        return player() == null || player().isDead();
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
                // A new body needs a new point: the old one belongs to the old box.
                // The rotation stream keeps running so the turn between targets
                // stays continuous instead of snapping back to the player yaw.
                spot = null;
            }
            lastSwitch = now;
            lastTarget = target;
        }
        return best;
    }

    /** The single point on the body the aura holds, in world space. */
    private Vec3d bodyPoint(LivingEntity entity) {
        Box box = Reach.serverBox(entity);
        long now = System.currentTimeMillis();
        if (multipoint.value() && now >= nextPointAt) {
            spot = null;
            nextPointAt = now + 50L + (long) (Math.random() * 100L);
        }
        if (spot == null) {
            // Entry face of the box plus spread, picked once per point window.
            // Aiming at the geometric centre every tick is the oldest aura
            // signature there is, and it also wastes hits on a moving player.
            Vec3d entry = Reach.aimPoint(player().getEyePos(), box, spread.value(), true);
            double height;
            if (multipoint.value()) {
                int part = (int) (Math.random() * 3);
                height = part == 0 ? 0.2 : part == 1 ? 0.55 : 0.85;
            } else {
                height = point.get().height;
            }
            double y = box.minY + (box.maxY - box.minY) * height;
            spot = new Vec3d(entry.x, y, entry.z);
        }
        return Reach.clampInto(spot, box);
    }

    private float[] anglesTo(LivingEntity entity) {
        return Rotations.toVec(player().getEyePos(), bodyPoint(entity));
    }

    /** True when the rotation the server will see puts the crosshair on the box. */
    private boolean aimHits(LivingEntity entity, float[] sent) {
        if (rotations.is(Rotation.None)) {
            sent = new float[]{player().getYaw(), player().getPitch()};
        }
        return Reach.angleHits(player().getEyePos(), sent[0], sent[1], Reach.serverBox(entity));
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
        neuro.onAttack();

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
