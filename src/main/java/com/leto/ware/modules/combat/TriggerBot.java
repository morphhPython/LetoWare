package com.leto.ware.modules.combat;

import com.leto.ware.bypass.Bypass;
import com.leto.ware.bypass.Clicker;
import com.leto.ware.bypass.Reach;
import com.leto.ware.bypass.ServerProfile;
import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.EnumSetting;
import com.leto.ware.setting.MultiSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.util.EntityCache;
import com.leto.ware.util.Friends;
import com.leto.ware.util.Packets;
import com.leto.ware.util.PlayerUtil;
import com.leto.ware.util.Timer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.passive.AnimalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/**
 * Attacks the entity under the crosshair (or the nearest one on the crosshair
 * ray when the tick missed it).
 *
 * <p>Ports the mcgui TriggerBot settings: attack mode, target mode, hit
 * conditions, weapon-only gate, reach, through-entities, custom cooldown
 * percentage, TPS sync, combo lunge, and the release/re-press state machine.
 * The original LetoWare 1.8/1.9 cadence, Clicker, profile caps, friends/NPC
 * filters and critical packet path stay underneath.
 */
public class TriggerBot extends Module {

    /** Combat ruleset the server runs. */
    public enum Mode {
        V1_8("1.8"),
        V1_9("1.9+");

        private final String label;

        Mode(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    public enum AttackMode {
        Normal("Обычный");

        private final String label;

        AttackMode(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    public enum TargetMode {
        Invisible("Невидимых"),
        PlayersOnly("Только игроки");

        private final String label;

        TargetMode(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    public enum HitCondition {
        CritsOnly("Только криты"),
        ThroughGrass("Через траву");

        private final String label;

        HitCondition(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private static final int RELEASE_TICKS = 10;

    private final EnumSetting<Mode> mode = mode("Mode",
            "1.8 = no attack cooldown, CPS only. 1.9+ = wait for the sword charge.", Mode.V1_9);

    private final MultiSetting<Target> targets = multi("Targets", "What the crosshair may hit.",
            Target.PLAYERS, Target.MOBS);

    private final NumberSetting cps = number("CPS", "Clicks per second (1.8 mode).", 12, 1, 20, 0.5);
    private final NumberSetting range = number("Range", "Maximum attack range.", 4.0, 2.0, 6.0, 0.05);
    private final NumberSetting chargeMin = number("Charge", "1.9 mode: minimum attack cooldown to swing.", 0.93, 0.5, 1.0, 0.01);

    private final NumberSetting reactionMin = number("Reaction min", "Delay before the first hit, ms.", 120, 0, 500, 5, "ms");
    private final NumberSetting reactionMax = number("Reaction max", "Upper reaction delay, ms.", 220, 0, 500, 5, "ms");

    private final EnumSetting<ServerProfile> profile = mode("Profile", "Anticheat limits. Auto reads the server address.", ServerProfile.AUTO);

    private final BoolSetting onlyWeapon = bool("Weapon only", "Fire only with a weapon.", true);
    private final BoolSetting pauseOnScreen = bool("Pause in GUI", "Do nothing while a screen is open.", true);
    private final BoolSetting friends = bool("Hit friends", "Allow attacking friends.", false);
    private final BoolSetting ignoreNpcs = bool("Ignore NPC", "Skip shop and tab-list-missing players.", true);
    private final BoolSetting cooldownGate = bool("Cooldown gate", "1.8 mode: never click below the plugin floor.", true);
    private final BoolSetting crits = bool("Crits", "1.9 mode: force a critical on every swing.", true);
    private final BoolSetting sprintReset = bool("Sprint reset", "Send the stop-sprint packet servers expect.", true);
    private final BoolSetting releaseUse = bool("Release use", "Stop using an item before the swing.", true);
    private final BoolSetting swing = bool("Swing", "Client-side swing animation.", true);

    // ---- mcgui TriggerBot settings -----------------------------------------
    private final EnumSetting<AttackMode> attackMode = mode("Attack mode", "mcgui attack_mode.", AttackMode.Normal);
    private final EnumSetting<TargetMode> targetMode = mode("Target mode", "mcgui target_mode.", TargetMode.Invisible);
    private final EnumSetting<HitCondition> hitConditions = mode("Hit conditions", "mcgui hit_conditions.", HitCondition.ThroughGrass);
    private final NumberSetting reach = number("Reach", "mcgui reach cap, blocks.", 3.0, 1.0, 6.0, 0.05, "m");
    private final BoolSetting throughEntities = bool("Through entities", "Allow hitting a target behind another entity.", false);
    private final BoolSetting customCooldown = bool("Custom cooldown", "Use custom_cooldown_percent instead of the full charge bar.", false);
    private final NumberSetting customCooldownPercent = number("Cooldown percent", "Fraction of the attack cooldown required.", 100.0, 0.0, 100.0, 1.0, "%");
    private final BoolSetting tpsSync = bool("TPS sync", "Scale cadence and charge by the measured server TPS.", false);
    private final BoolSetting comboLunge = bool("Combo lunge", "Jump-lunge into the hit for a critical chain.", false);

    private final Clicker clicker = new Clicker();
    private final Timer reaction = new Timer();

    private Entity lastTarget;
    private Entity lockedTarget;
    private Entity pendingTarget;
    private boolean resprint;
    private int attackCooldown;
    private int releaseTimer;
    private int rePressDelay;
    private int idleTicks;
    private boolean comboActive;
    private int lastFallTick = -1;
    private double lastFallY;
    private boolean fallStateValid;
    private boolean fallStateFlag;
    private long lastWorldTime = Long.MIN_VALUE;
    private int tpsClientTicks;
    private int tpsServerTicks;
    private double measuredTps = 20.0;
    private String status = "";

    public TriggerBot() {
        super("TriggerBot", "Attacks whatever the crosshair is on.", Category.COMBAT);
        clicker.reset();
        cps.visibleIf(() -> mode.is(Mode.V1_8));
        cooldownGate.visibleIf(() -> mode.is(Mode.V1_8));
        chargeMin.visibleIf(() -> mode.is(Mode.V1_9));
        crits.visibleIf(() -> mode.is(Mode.V1_9));
        customCooldownPercent.visibleIf(customCooldown::value);
    }

    private ServerProfile server() {
        ServerProfile chosen = profile.get();
        return chosen == ServerProfile.AUTO ? Bypass.profile() : chosen;
    }

    @Override
    public void onEnable() {
        clicker.reset();
        reaction.reset();
        lastTarget = null;
        resprint = false;
        attackCooldown = 0;
        releaseTimer = 0;
        rePressDelay = 0;
        idleTicks = 0;
        comboActive = false;
        pendingTarget = null;
        lockedTarget = null;
        lastFallTick = -1;
        lastFallY = 0.0;
        fallStateValid = false;
        fallStateFlag = false;
        lastWorldTime = Long.MIN_VALUE;
        tpsClientTicks = 0;
        tpsServerTicks = 0;
        measuredTps = 20.0;
        status = "";
    }

    @Override
    public void onDisable() {
        clicker.reset();
        reaction.reset();
        lastTarget = null;
        lockedTarget = null;
        pendingTarget = null;
        resprint = false;
        attackCooldown = 0;
        releaseTimer = 0;
        rePressDelay = 0;
        comboActive = false;
        status = "";
    }

    @Override
    public String suffix() {
        return mode.get().label;
    }

    @Override
    public void onTick() {
        if (!inGame()) {
            return;
        }
        updateTps();
        updateFallState();

        if (attackCooldown > 0) {
            attackCooldown--;
        }
        if (releaseTimer > 0) {
            releaseTimer--;
        }
        if (rePressDelay > 0) {
            rePressDelay--;
        }

        // Sprint comes back on the next tick no matter what paused the trigger;
        // leaving it off would strand the player walking after a single hit.
        if (resprint) {
            resprint = false;
            mc.player.setSprinting(true);
            Packets.send(new ClientCommandC2SPacket(mc.player, ClientCommandC2SPacket.Mode.START_SPRINTING));
        }

        if (pauseOnScreen.value() && mc.currentScreen != null) {
            status = "a screen is open";
            return;
        }
        if (onlyWeapon.value() && !PlayerUtil.isHoldingWeapon()) {
            status = "no weapon in hand";
            return;
        }
        if (mc.player.isUsingItem() && releaseUse.value() && mc.interactionManager != null) {
            mc.interactionManager.stopUsingItem(mc.player);
        }

        // A combo lunge only lives while airborne; landing clears it even if
        // the swing never landed (target moved, screen opened, etc.).
        if (comboActive && mc.player.isOnGround()) {
            comboActive = false;
        }

        ServerProfile server = server();
        double cap = Math.min(Math.min(range.value(), reach.value()), server.reach());
        LivingEntity living = findTarget(cap);
        Entity entity = living;

        if (entity != lastTarget) {
            lastTarget = entity;
            reaction.reset();
            if (entity == null) {
                lockedTarget = null;
                pendingTarget = null;
                comboActive = false;
                status = "no target";
                return;
            }
        }
        if (!(entity instanceof LivingEntity)) {
            return;
        }
        if (!allowed(living)) {
            status = "invalid target";
            return;
        }
        if (!Reach.inReach(living, cap)) {
            status = "out of reach";
            return;
        }
        if (!Reach.angleHits(mc.player.getEyePos(), mc.player.getYaw(), mc.player.getPitch(),
                Reach.serverBox(living))) {
            status = "off angle";
            return;
        }

        idleTicks++;

        if (!hitConditionsAllow(living)) {
            status = "waiting for crit";
            return;
        }

        double low = Math.min(reactionMin.value(), reactionMax.value());
        double high = Math.max(reactionMin.value(), reactionMax.value());
        long needed = (long) (low + Math.random() * Math.max(0, high - low));
        if (!reaction.passed(needed)) {
            return;
        }

        float charge = mc.player.getAttackCooldownProgress(0.5f);
        boolean modern = mode.is(Mode.V1_9);
        double requiredCharge = chargeMin.value();
        if (customCooldown.value()) {
            requiredCharge = Math.min(1.0, requiredCharge * (customCooldownPercent.value() / 100.0));
        }
        if (tpsSync.value()) {
            double tpsScale = Math.max(0.5, Math.min(1.0, measuredTps / 20.0));
            requiredCharge = Math.min(1.0, requiredCharge / tpsScale);
        }

        // 1.9: the swing is worthless before the bar fills.
        if (modern && charge < requiredCharge) {
            status = "charging";
            return;
        }
        // Release/re-press cadence: after a swing the trigger releases for
        // RELEASE_TICKS and only re-presses once that window and the attack
        // cooldown have both elapsed.
        if (modern && (releaseTimer > 0 || rePressDelay > 0)) {
            status = "re-pressing";
            return;
        }

        long now = System.currentTimeMillis();
        if (!modern) {
            double effectiveCps = Math.min(cps.value(), server.cpsMax());
            if (tpsSync.value()) {
                effectiveCps *= Math.max(0.5, Math.min(1.0, measuredTps / 20.0));
            }
            if (!clicker.ready(now)) {
                return;
            }
            if (cooldownGate.value() && !clicker.cooldownAllows(charge, server)) {
                return;
            }
            // Combo lunge: hop into the hit when grounded, swing on the way up.
            if (comboLunge.value() && mc.player.isOnGround() && attackCooldown == 0) {
                startComboLunge(living);
                return;
            }
        } else if (attackCooldown > 0) {
            return;
        } else if (comboLunge.value() && mc.player.isOnGround() && charge >= requiredCharge * 0.9) {
            startComboLunge(living);
            return;
        }

        boolean crit = modern && crits.value();
        lockedTarget = living;
        status = "attacking";

        if (sprintReset.value() && server.sprintReset() && mc.player.isSprinting()
                && (crit || !server.keepSprint())) {
            mc.player.setSprinting(false);
            Packets.send(new ClientCommandC2SPacket(mc.player, ClientCommandC2SPacket.Mode.STOP_SPRINTING));
            resprint = true;
        }

        if (crit) {
            Criticals.force(living);
        }
        CombatUtil.attack(living, swing.value());
        idleTicks = 0;

        if (modern) {
            // Real attack speed instead of a hardcoded 10 ticks: sword 1.6 =>
            // ~12.5 ticks per full bar, scaled by the required charge fraction.
            float progressPerTick = mc.player.getAttackCooldownProgressPerTick();
            float ticksPerSwing = 1.0f / Math.max(0.05f, progressPerTick);
            attackCooldown = Math.max(1, (int) Math.ceil(ticksPerSwing * Math.max(0.5f, requiredCharge)));
            releaseTimer = RELEASE_TICKS;
            rePressDelay = 2;
        } else {
            releaseTimer = 0;
            rePressDelay = 0;
            clicker.click(now, Math.min(cps.value(), server.cpsMax()),
                    Math.min(cps.value(), server.cpsMax()), server);
        }
        comboActive = false;
    }

    private void updateTps() {
        if (mc.world == null) {
            return;
        }
        long time = mc.world.getTime();
        if (lastWorldTime == Long.MIN_VALUE) {
            lastWorldTime = time;
            return;
        }
        tpsClientTicks++;
        if (time != lastWorldTime) {
            tpsServerTicks++;
            lastWorldTime = time;
        }
        if (tpsClientTicks >= 20) {
            measuredTps = 20.0 * tpsServerTicks / tpsClientTicks;
            tpsClientTicks = 0;
            tpsServerTicks = 0;
        }
    }

    private void updateFallState() {
        int tick = mc.player.age;
        if (!fallStateValid || lastFallTick != tick - 1) {
            fallStateFlag = false;
        } else {
            fallStateFlag = lastFallY > mc.player.getY();
        }
        lastFallTick = tick;
        lastFallY = mc.player.getY();
        fallStateValid = true;
    }

    private boolean hitConditionsAllow(LivingEntity target) {
        if (hitConditions.get() == HitCondition.CritsOnly) {
            if (crits.value() && mode.is(Mode.V1_9)) {
                return true;
            }
            return PlayerUtil.isCritPossible() || fallStateFlag;
        }
        // Through grass: foliage has no collision shape, so a COLLIDER ray
        // still passes through grass/flowers while a solid wall blocks the hit.
        return hasLineOfSight(target);
    }

    private boolean hasLineOfSight(LivingEntity target) {
        if (mc.world == null || mc.player == null) {
            return false;
        }
        Vec3d eye = mc.player.getEyePos();
        Vec3d end = target.getBoundingBox().getCenter();
        var hit = mc.world.raycast(new net.minecraft.world.RaycastContext(
                eye, end, net.minecraft.world.RaycastContext.ShapeType.COLLIDER,
                net.minecraft.world.RaycastContext.FluidHandling.NONE, mc.player));
        return hit.getType() == net.minecraft.util.hit.HitResult.Type.MISS
                || hit.getPos().squaredDistanceTo(eye) >= end.squaredDistanceTo(eye) - 0.05;
    }

    private void startComboLunge(LivingEntity target) {
        Vec3d eye = mc.player.getEyePos();
        Vec3d delta = target.getEntityPos().subtract(mc.player.getEntityPos());
        double horizontal = Math.hypot(delta.x, delta.z);
        double boost = 0.18;
        double vx = mc.player.getVelocity().x;
        double vz = mc.player.getVelocity().z;
        if (horizontal > 1.0E-3) {
            vx += delta.x / horizontal * boost;
            vz += delta.z / horizontal * boost;
        }
        mc.player.setVelocity(vx, 0.42, vz);
        mc.player.setSprinting(true);
        Packets.send(new ClientCommandC2SPacket(mc.player, ClientCommandC2SPacket.Mode.START_SPRINTING));
        comboActive = true;
        status = "combo lunge";
        // Swing on the next airborne tick so the critical condition is live.
        attackCooldown = 0;
        releaseTimer = 0;
        rePressDelay = 0;
    }

    /**
     * Crosshair entity first, then nearest entity on the look ray within reach.
     * The second pass is mcgui's findNearestHit: the crosshair target is a tick
     * behind moving players, so the bot catches the tick the crosshair missed.
     */
    private LivingEntity findTarget(double cap) {
        if (mc.crosshairTarget instanceof EntityHitResult result
                && result.getEntity() instanceof LivingEntity crosshair
                && allowed(crosshair) && Reach.inReach(crosshair, cap)
                && !blockedByEntity(crosshair)) {
            return crosshair;
        }
        Vec3d eye = mc.player.getEyePos();
        float yaw = mc.player.getYaw();
        float pitch = mc.player.getPitch();
        LivingEntity best = null;
        double bestScore = Double.MAX_VALUE;
        for (Entity entity : EntityCache.entities()) {
            if (!(entity instanceof LivingEntity living) || !allowed(living)) {
                continue;
            }
            if (!Reach.inReach(living, cap)) {
                continue;
            }
            Box box = Reach.serverBox(living);
            if (!Reach.angleHits(eye, yaw, pitch, box)) {
                continue;
            }
            if (blockedByEntity(living)) {
                continue;
            }
            Vec3d point = box.getCenter();
            float[] angles = com.leto.ware.util.Rotations.toVec(eye, point);
            float angle = com.leto.ware.util.Rotations.fov(yaw, pitch, angles);
            double score = angle + mc.player.distanceTo(living) * 0.25;
            if (stickyMatch(living)) {
                score -= 8.0;
            }
            if (score < bestScore) {
                bestScore = score;
                best = living;
            }
        }
        return best;
    }

    private boolean stickyMatch(LivingEntity living) {
        return living == lockedTarget;
    }

    /** Another living entity on the segment before the target, unless throughEntities is on. */
    private boolean blockedByEntity(LivingEntity target) {
        if (throughEntities.value()) {
            return false;
        }
        Vec3d eye = mc.player.getEyePos();
        Vec3d end = target.getBoundingBox().getCenter();
        Vec3d dir = end.subtract(eye);
        double length = dir.length();
        if (length < 0.5) {
            return false;
        }
        for (Entity entity : EntityCache.entities()) {
            if (entity == target || !(entity instanceof LivingEntity other) || !other.isAlive()) {
                continue;
            }
            Box box = other.getBoundingBox().expand(0.05);
            var hit = box.raycast(eye, end);
            if (hit.isPresent() && eye.distanceTo(hit.get()) < length - 0.15) {
                return true;
            }
        }
        return false;
    }

    /**
     * Target rules before anything else touches the entity: the crosshair can
     * land on an armour stand, a shop NPC or a friend just as easily as on an
     * enemy, and every one of those swung at is a wasted packet.
     */
    private boolean allowed(LivingEntity living) {
        if (!living.isAlive() || living.getHealth() <= 0) {
            return false;
        }
        boolean invisibleMode = targetMode.get() == TargetMode.Invisible;
        boolean playersOnly = targetMode.get() == TargetMode.PlayersOnly;
        if (living.isInvisible() && !invisibleMode && !targets.has(Target.INVISIBLE)) {
            return false;
        }
        if (living instanceof PlayerEntity player) {
            if (!targets.has(Target.PLAYERS) || player.isSpectator()) {
                return false;
            }
            if (!friends.value() && Friends.isFriend(player.getName().getString())) {
                return false;
            }
            return !ignoreNpcs.value() || !CombatUtil.isNpc(living);
        }
        if (playersOnly) {
            return false;
        }
        if (living instanceof Monster) {
            return targets.has(Target.MOBS);
        }
        if (living instanceof AnimalEntity) {
            return targets.has(Target.ANIMALS);
        }
        return targets.has(Target.MOBS);
    }

    public LivingEntity lockedTarget() {
        return lockedTarget instanceof LivingEntity living ? living : null;
    }

    public String status() {
        return status;
    }

    public boolean comboActive() {
        return comboActive;
    }

    public int idleTicks() {
        return idleTicks;
    }

    public int attackCooldown() {
        return attackCooldown;
    }

    public int releaseTimer() {
        return releaseTimer;
    }

    public int rePressDelay() {
        return rePressDelay;
    }

    public boolean fallStateValid() {
        return fallStateValid;
    }

    public boolean fallStateFlag() {
        return fallStateFlag;
    }
}
