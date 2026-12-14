package com.leto.ware.modules.combat;

import com.leto.ware.bypass.Reach;
import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.EnumSetting;
import com.leto.ware.setting.MultiSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.util.Packets;
import com.leto.ware.util.Rotations;
import com.leto.ware.util.Timer;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec3d;

/**
 * Spear ram: accelerate on an elytra, hold the spear use-key down, and fly
 * through the target over and over until it dies.
 *
 * <p>1.21.11 spears are kinetic weapons. Holding use runs
 * {@code KineticWeaponComponent.usageTick} every tick; once the hold passes
 * {@code delayTicks}, every contact inside the spear's attack range deals damage
 * multiplied by the movement along the look vector. That contact has its own
 * {@code contactCooldownTicks}, so a single hold that keeps re-entering the body
 * deals damage again every cooldown - which is exactly the shape this module
 * flies: not one pass, a loop of passes.
 *
 * <p>Steering is written as velocity, never as look input. An elytra steered by
 * look gives the server the direction and lets it pick the speed, so the pass
 * arrives wherever it arrives; writing the velocity keeps the intercept under
 * our control and lets the module aim past the target instead of at it. Aiming
 * past is the whole trick - a flight vector that ends on the body stops inside
 * it, a vector that ends behind the body drives through it and repeats.
 *
 * <p>The use key is never released while a target is up. Re-sending
 * {@code interactItem} every tick would restart the hold and the {@code delayTicks}
 * gate would never open, so the module only re-sends when the use state died on
 * its own.
 */
public class AutoSpear extends Module {

    public enum Mode {
        GROUND("ground"),
        ELYTRA("elytra"),
        HYBRID("hybrid");

        private final String label;

        Mode(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private final MultiSetting<Target> targets = multi("Targets", "Who to run down.", Target.PLAYERS, Target.MOBS);
    private final EnumSetting<Mode> mode = mode("Mode",
            "Ground sprints, elytra flies, hybrid picks by what is worn.", Mode.HYBRID);

    private final NumberSetting range = number("Range", "Search radius.", 32.0, 6.0, 96.0, 1.0, "m");
    private final NumberSetting ramAt = number("Ram at", "Distance where the dive starts.", 14.0, 3.0, 40.0, 0.5, "m");
    private final NumberSetting topSpeed = number("Speed", "Max flight speed, blocks per tick.", 2.4, 0.6, 4.0, 0.05);
    private final NumberSetting accel = number("Accel", "Speed gained per tick while charging.", 0.09, 0.02, 0.4, 0.01);
    private final NumberSetting contact = number("Contact", "Distance kept while ramming so the hit repeats.",
            1.8, 0.6, 4.0, 0.1, "m");

    private final BoolSetting swap = bool("Auto swap", "Select the spear from the hotbar.", true);
    private final BoolSetting holdUse = bool("Hold use", "Keep the kinetic charge running.", true);
    private final BoolSetting rotate = bool("Rotate", "Send the look packet before the hit.", true);
    private final BoolSetting bodyYaw = bool("Body yaw", "Turn the client body with the aim.", true);
    private final BoolSetting attack = bool("Attack", "Swing the normal attack in weapon range.", true);
    private final NumberSetting cps = number("CPS", "Normal attack cadence.", 12.0, 1.0, 20.0, 0.5);

    private final BoolSetting autoStart = bool("Auto start", "Deploy the elytra when airborne.", true);
    private final BoolSetting firework = bool("Firework", "Boost with an offhand firework.", true);
    private final NumberSetting boostDelay = number("Boost delay", "Ticks between fireworks.", 8, 4, 40, 1, "t");
    private final NumberSetting boostBelow = number("Boost under", "Boost below this share of top speed.",
            0.75, 0.2, 1.0, 0.05);

    private final BoolSetting ground = bool("Ground ram", "Sprint-hop when not gliding.", true);

    private final Timer attackTimer = new Timer();
    private int boostCooldown;
    private boolean keysHeld;
    private LivingEntity lastTarget;
    private double builtSpeed;
    /** Counts completed passes, shown in the module suffix. */
    private int passes;
    private boolean wasBehind;

    public AutoSpear() {
        super("AutoSpear", "Elytra ram with a held spear until the target dies.", Category.COMBAT);
    }

    @Override
    public void onDisable() {
        releaseKeys();
        endUse();
        boostCooldown = 0;
        builtSpeed = 0.0;
        passes = 0;
        wasBehind = false;
        lastTarget = null;
        attackTimer.reset();
    }

    @Override
    public String suffix() {
        if (mc.player == null) {
            return "";
        }
        Vec3d velocity = mc.player.getVelocity();
        double horizontal = Math.sqrt(velocity.x * velocity.x + velocity.z * velocity.z) * 20.0;
        if (lastTarget == null || !lastTarget.isAlive()) {
            return String.format("%.1f m/s", horizontal);
        }
        return String.format("%.1f m/s  %dx", horizontal, passes);
    }

    @Override
    public void onTick() {
        if (!inGame() || mc.currentScreen != null) {
            releaseKeys();
            endUse();
            return;
        }

        LivingEntity target = CombatUtil.best(targets, range.value(), 360, false);
        if (target == null || target.getHealth() <= 0) {
            releaseKeys();
            endUse();
            lastTarget = null;
            builtSpeed = 0.0;
            wasBehind = false;
            return;
        }
        if (target != lastTarget) {
            lastTarget = target;
            attackTimer.reset();
            builtSpeed = 0.0;
            wasBehind = false;
        }

        int slot = spearSlot();
        if (swap.value() && slot != -1 && mc.player.getInventory().getSelectedSlot() != slot) {
            Packets.selectSlot(slot);
        }

        boolean holdingSpear = isSpear(mc.player.getMainHandStack());
        double distance = Reach.serverDistanceTo(target);
        boolean gliding = mc.player.isGliding();
        boolean canFly = mode.get() != Mode.GROUND;

        Vec3d eye = mc.player.getEyePos();
        Vec3d aim = aimPoint(target, distance);
        float[] angles = Rotations.toVec(eye, aim);

        if (rotate.value()) {
            Packets.sendLook(angles[0], angles[1], mc.player.isOnGround());
        }
        if (bodyYaw.value()) {
            mc.player.setYaw(angles[0]);
            mc.player.setPitch(angles[1]);
        }

        if (canFly && (gliding || (!ground.value() && attemptStart()))) {
            fly(target, angles, distance);
        } else if (ground.value()) {
            sprint(target, distance);
        }

        // Use key: held for as long as a target exists. The vanilla tick runs the
        // kinetic charge and the contact damage from here.
        if (holdUse.value() && holdingSpear) {
            keepUse();
        } else if (!holdUse.value()) {
            endUse();
        }

        if (attack.value() && holdingSpear && mc.player.getAttackCooldownProgress(0.5f) > 0.9f
                && attackTimer.passed(1000.0 / Math.max(1.0, cps.value()))) {
            double weaponRange = mc.player.getAttackRange().getEffectiveMaxRange(target);
            if (distance <= weaponRange + 0.35
                    && Reach.angleHits(eye, angles[0], angles[1], Reach.serverBox(target))) {
                CombatUtil.attack(target, true);
                attackTimer.reset();
            }
        }
    }

    /** Hotbar scan for anything in {@code minecraft:spears}. */
    private int spearSlot() {
        for (int slot = 0; slot < 9; slot++) {
            if (isSpear(mc.player.getInventory().getStack(slot))) {
                return slot;
            }
        }
        return -1;
    }

    private static boolean isSpear(ItemStack stack) {
        return !stack.isEmpty() && stack.isIn(ItemTags.SPEARS);
    }

    /**
     * Aim point carries the target's motion: a ram is an intercept, and the body
     * keeps moving while our flight vector is being written.
     */
    private Vec3d aimPoint(LivingEntity target, double distance) {
        Vec3d point = Reach.aimPoint(mc.player.getEyePos(), Reach.serverBox(target), 0.12, true);
        double lead = Math.min(1.2, distance / 20.0);
        return point.add(target.getVelocity().multiply(lead));
    }

    // ------------------------------------------------------------------ flight

    /**
     * Velocity steering, not look steering. The vector is aimed at a point past
     * the target so the pass goes through the body, then a small tangential term
     * keeps the loop turning instead of stalling nose-first into it.
     */
    private void fly(LivingEntity target, float[] angles, double distance) {
        keysHeld = true;
        mc.player.setSprinting(true);
        mc.options.forwardKey.setPressed(true);

        Vec3d centre = target.getBoundingBox().getCenter();
        Vec3d from = mc.player.getEntityPos();
        Vec3d delta = centre.subtract(from);
        double horizontal = Math.sqrt(delta.x * delta.x + delta.z * delta.z);
        if (horizontal < 0.08) {
            return;
        }

        // Passed the body this tick? Count it, and keep going - the loop does not
        // brake on the way out, it turns and comes back.
        Vec3d look = delta.multiply(1.0 / Math.max(0.001, delta.length()));
        Vec3d velocity = mc.player.getVelocity();
        boolean behind = velocity.dotProduct(look) < 0.0 && distance < ramAt.value();
        if (behind && !wasBehind) {
            passes++;
        }
        wasBehind = behind;

        double cap = topSpeed.value();
        builtSpeed = Math.min(cap, Math.max(builtSpeed, currentSpeed()) + accel.value());
        if (!behind) {
            // Charging: aim past the body, which is what turns a pass into a ram.
            double overshoot = distance < ramAt.value() ? contact.value() + 1.2 : 0.0;
            Vec3d aim = aimPoint(target, distance).add(look.multiply(overshoot));
            Vec3d dir = aim.subtract(from);
            double length = Math.sqrt(dir.x * dir.x + dir.z * dir.z);
            if (length > 0.001) {
                // Steeper dives than climbs: a target below us dies faster than one above.
                double pitchScale = dir.y < 0 ? 0.55 : 0.32;
                double dy = Math.max(-0.85, Math.min(0.6, (dir.y / Math.max(0.5, length)) * pitchScale));
                mc.player.setVelocity(dir.x / length * builtSpeed, dy, dir.z / length * builtSpeed);
            }
        } else {
            // Recovering from the pass: turn hard and re-dive. The tangential term
            // widens the turn so the next pass has room to build speed.
            double sideX = -look.z;
            double sideZ = look.x;
            double turn = distance < contact.value() * 3.0 ? 0.85 : 0.45;
            mc.player.setVelocity(look.x * builtSpeed * 0.35 + sideX * builtSpeed * turn,
                    0.12,
                    look.z * builtSpeed * 0.35 + sideZ * builtSpeed * turn);
        }

        mc.player.setPitch(angles[1] * 0.6f);

        if (mc.player.getY() - floorBelow() < 2.5 && mc.player.getVelocity().y < 0) {
            mc.player.setVelocity(mc.player.getVelocity().x, 0.22, mc.player.getVelocity().z);
        }

        firework();
    }

    /**
     * Elytra deploy. A single jump keypress in the air opens the wings through
     * vanilla, and the key must be released on the next tick or the player jumps
     * again the moment they land.
     */
    private boolean attemptStart() {
        if (!autoStart.value()) {
            return false;
        }
        if (mc.player.isOnGround() || mc.player.getEquippedStack(EquipmentSlot.CHEST).getItem() != Items.ELYTRA) {
            return false;
        }
        if (mc.player.getVelocity().y > -0.08) {
            // Vanilla only deploys while falling; a rising player just gets the jump.
            return false;
        }
        mc.options.jumpKey.setPressed(true);
        mc.options.jumpKey.setPressed(false);
        return true;
    }

    private double currentSpeed() {
        Vec3d velocity = mc.player.getVelocity();
        return Math.sqrt(velocity.x * velocity.x + velocity.z * velocity.z);
    }

    private void firework() {
        if (!firework.value()) {
            return;
        }
        if (boostCooldown > 0) {
            boostCooldown--;
            return;
        }
        if (currentSpeed() >= topSpeed.value() * boostBelow.value()) {
            return;
        }
        ItemStack offhand = mc.player.getOffHandStack();
        if (offhand.isEmpty() || !offhand.isOf(Items.FIREWORK_ROCKET)) {
            return;
        }
        Packets.useItem(Hand.OFF_HAND);
        boostCooldown = (int) boostDelay.value();
    }

    /** Ground fallback: sprint-hop into the body and let the spear tick do the rest. */
    private void sprint(LivingEntity target, double distance) {
        keysHeld = true;
        mc.options.forwardKey.setPressed(true);
        mc.player.setSprinting(true);
        if (mc.player.isOnGround() && distance < ramAt.value()) {
            mc.options.jumpKey.setPressed(true);
            mc.player.jump();
        }
    }

    /** First solid block under the player, capped so the scan cannot run away. */
    private double floorBelow() {
        if (mc.world == null) {
            return mc.player.getY();
        }
        int x = (int) Math.floor(mc.player.getX());
        int z = (int) Math.floor(mc.player.getZ());
        for (int y = (int) Math.floor(mc.player.getY()); y > mc.world.getBottomY(); y--) {
            if (!mc.world.getBlockState(new net.minecraft.util.math.BlockPos(x, y, z)).isAir()) {
                return y + 1.0;
            }
        }
        return mc.world.getBottomY();
    }

    // ------------------------------------------------------------------ use key

    /**
     * Re-sends the interact only when the use state has died. Sending it every
     * tick restarts the hold, and the kinetic {@code delayTicks} gate then never
     * opens - which is what a held key is supposed to avoid.
     */
    private void keepUse() {
        if (mc.player.isUsingItem()) {
            if (isSpear(mc.player.getActiveItem())) {
                return;
            }
            if (mc.interactionManager != null) {
                mc.interactionManager.stopUsingItem(mc.player);
            }
            return;
        }
        if (mc.interactionManager != null) {
            mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
        }
    }

    private void endUse() {
        if (mc.player != null && mc.player.isUsingItem() && mc.interactionManager != null
                && isSpear(mc.player.getActiveItem())) {
            mc.interactionManager.stopUsingItem(mc.player);
        }
    }

    private void releaseKeys() {
        if (!keysHeld) {
            return;
        }
        keysHeld = false;
        mc.options.forwardKey.setPressed(false);
        mc.options.jumpKey.setPressed(false);
        if (mc.player instanceof PlayerEntity) {
            mc.player.setSprinting(false);
        }
    }
}
