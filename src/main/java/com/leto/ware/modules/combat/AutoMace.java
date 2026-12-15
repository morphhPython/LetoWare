package com.leto.ware.modules.combat;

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
import com.leto.ware.util.ArmorSwap;
import com.leto.ware.util.Packets;
import com.leto.ware.util.Rotations;
import com.leto.ware.util.SmoothAim;
import com.leto.ware.util.Timer;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/**
 * Mace smash automation.
 *
 * <p>The smash bonus only exists while the server sees a fall longer than 1.5
 * blocks and the attacker not gliding. Hitting at 1.0 dealt base mace damage,
 * burned the 0.6-attack-speed cooldown, and the real smash window was gone.
 * Every hit now waits for the fall threshold, the full attack charge, reach
 * inside the profile ceiling and a rotation that actually intersects the
 * target box.
 *
 * <p>Rotations go through {@link SmoothAim} + {@link GcdFix} with the profile's
 * per-tick cap, so the server receives a sensitivity-legal turn instead of a
 * raw centre-snap look packet. Wind charge is used once per airtime through
 * the sequenced interaction path (a hand-built packet with sequence 0 is an
 * interaction-order flag) after the view has smoothly pitched down.
 */
public class AutoMace extends Module {

    public enum Rotation {Client, Silent, None}

    private final MultiSetting<Target> targets = multi("Targets", "Who to smash.", Target.PLAYERS);
    private final NumberSetting range = number("Range", "Attack range in blocks.", 3.0, 2.0, 6.0, 0.05);
    private final NumberSetting fall = number("Min fall", "Blocks fallen before swinging (>1.5 for the mace bonus).",
            1.6, 1.5, 8.0, 0.1);
    private final NumberSetting aimSpeed = number("Aim speed", "Maximum turn, degrees per tick.", 14.0, 1.0, 40.0, 0.5, " deg");
    private final NumberSetting smoothing = number("Smoothing", "Higher ramps the turn in and out longer.", 3.0, 0.0, 10.0, 0.1);
    private final NumberSetting chargeFloor = number("Charge", "Minimum attack cooldown before swinging.", 0.93, 0.5, 1.0, 0.01);
    private final NumberSetting cps = number("CPS", "Clicks per second ceiling.", 12, 1, 20, 0.5);

    private final BoolSetting windCharge = bool("Wind charge", "Use a wind charge for extra height.", true);
    private final BoolSetting autoJump = bool("Auto jump", "Jump when on the ground.", true);
    private final BoolSetting swap = bool("Auto swap", "Switch to the mace automatically.", true);
    private final EnumSetting<Rotation> rotation = mode("Rotations", "How the aim is applied.", Rotation.Client);
    private final BoolSetting predict = bool("Predict", "Lead the target inside its hitbox.", true);
    private final BoolSetting armor = bool("Elytra swap", "Chestplate for the smash, elytra when grounded.", true);
    private final NumberSetting armorDelay = number("Armor delay", "Ticks between armour clicks.", 3, 1, 20, 1, "t");

    private final SmoothAim aim = new SmoothAim();
    private final GcdFix gcd = new GcdFix();
    private final Clicker clicker = new Clicker();
    private final Timer armorTimer = new Timer();

    private LivingEntity trackedTarget;
    private Vec3d spot;
    private boolean jumpHeld;
    private boolean windUsed;
    private int originalSlot = -1;
    private int swappedSlot = -1;

    public AutoMace() {
        super("AutoMace", "Mace smash automation with wind charge support.", Category.COMBAT);
        withBypass();
    }

    private void releaseJump() {
        if (jumpHeld) {
            jumpHeld = false;
            mc.options.jumpKey.setPressed(false);
        }
    }

    private void restoreSlot() {
        if (swappedSlot >= 0 && originalSlot >= 0 && mc.player != null) {
            if (mc.player.getInventory().getSelectedSlot() == swappedSlot) {
                Packets.selectSlot(originalSlot);
            }
        }
        originalSlot = -1;
        swappedSlot = -1;
    }

    @Override
    public void onEnable() {
        if (mc.player != null) {
            aim.seed(mc.player.getYaw(), mc.player.getPitch());
        }
        clicker.reset();
    }

    @Override
    public void onDisable() {
        releaseJump();
        restoreSlot();
        aim.release();
        clicker.reset();
        trackedTarget = null;
        spot = null;
        windUsed = false;
    }

    private LivingEntity pickTarget(double reachCap) {
        for (LivingEntity candidate : CombatUtil.find(targets, reachCap, 360f)) {
            if (CombatUtil.canSee(candidate)) {
                return candidate;
            }
        }
        return null;
    }

    @Override
    public void onTick() {
        if (!inGame() || mc.currentScreen != null) {
            releaseJump();
            return;
        }
        ServerProfile server = profile();
        double reachCap = Math.min(range.value(), server.reach());
        LivingEntity target = pickTarget(reachCap);
        if (target == null) {
            releaseJump();
            restoreSlot();
            aim.release();
            trackedTarget = null;
            spot = null;
            if (mc.player.isOnGround()) {
                windUsed = false;
            }
            return;
        }
        if (target != trackedTarget) {
            trackedTarget = target;
            spot = null;
            aim.release();
        }
        double threshold = Math.max(fall.value(), 1.5);

        boolean airborne = !mc.player.isOnGround();
        if (armor.value() && armorTimer.passed(Timer.ticks(armorDelay.value()))) {
            if (swapArmor(airborne, threshold)) {
                armorTimer.reset();
                return;
            }
        }
        if (!airborne) {
            // The smash is over the moment the feet touch: keeping the mace in
            // hand while walking hides the axe, the blocks or the totem the
            // player actually wanted.
            restoreSlot();
            windUsed = false;
            if (autoJump.value()) {
                mc.options.jumpKey.setPressed(true);
                jumpHeld = true;
            }
            return;
        }
        releaseJump();

        float turn = (float) aimSpeed.value();
        float cap = server.rotationCap();
        if (cap > 0f) {
            turn = Math.min(turn, cap);
        }

        // One boost per airtime, thrown once the view is genuinely pitched down.
        // In silent mode the interact packet carries the real client pitch, so
        // the view is moved together with the sent rotation to keep them equal.
        if (windCharge.value() && !windUsed && mc.player.getOffHandStack().isOf(Items.WIND_CHARGE)
                && mc.player.getVelocity().y <= 0.08
                && mc.player.fallDistance < 0.75) {
            if (!aim.seeded()) {
                aim.seed(mc.player.getYaw(), mc.player.getPitch());
            }
            float[] down = aim.step(mc.player.getYaw(), 88.0f, turn, smoothing.value(),
                    true, gcd, true);
            if (rotation.is(Rotation.Silent)) {
                Packets.sendLook(down[0], down[1], mc.player.isOnGround());
            }
            mc.player.setYaw(down[0]);
            mc.player.setPitch(down[1]);
            if (down[1] >= 76.0f) {
                mc.interactionManager.interactItem(mc.player, Hand.OFF_HAND);
                windUsed = true;
            }
            return;
        }

        int maceSlot = -1;
        for (int slot = 0; slot < 9; slot++) {
            if (mc.player.getInventory().getStack(slot).isOf(Items.MACE)) {
                maceSlot = slot;
                break;
            }
        }
        if (swap.value() && maceSlot != -1) {
            if (mc.player.getInventory().getSelectedSlot() != maceSlot) {
                if (swappedSlot < 0) {
                    originalSlot = mc.player.getInventory().getSelectedSlot();
                }
                swappedSlot = maceSlot;
                Packets.selectSlot(maceSlot);
                return;
            }
        } else if (!mc.player.getMainHandStack().isOf(Items.MACE)) {
            return;
        }

        Box box = Reach.serverBox(target);
        Vec3d eye = mc.player.getEyePos();
        if (spot == null) {
            spot = Reach.aimPoint(eye, box, 0.35, true);
        }
        Vec3d point = Reach.clampInto(spot, box);
        if (predict.value()) {
            point = Reach.clampInto(point.add(target.getVelocity().multiply(0.5)), box);
        }

        float[] sent;
        if (rotation.is(Rotation.None)) {
            sent = new float[]{mc.player.getYaw(), mc.player.getPitch()};
        } else {
            if (!aim.seeded()) {
                aim.seed(mc.player.getYaw(), mc.player.getPitch());
            }
            float[] want = Rotations.toVec(eye, point);
            sent = aim.step(want[0], want[1], turn, smoothing.value(), true, gcd, true);
            if (rotation.is(Rotation.Silent)) {
                Packets.sendLook(sent[0], sent[1], mc.player.isOnGround());
            } else {
                mc.player.setYaw(sent[0]);
                mc.player.setPitch(sent[1]);
            }
        }

        boolean smash = !mc.player.isOnGround() && !mc.player.isGliding()
                && mc.player.fallDistance > threshold
                && mc.player.getVelocity().y < 0.0;
        if (!smash) {
            return;
        }
        if (!Reach.inReach(target, reachCap)) {
            return;
        }
        if (!Reach.angleHits(eye, sent[0], sent[1], box)) {
            return;
        }
        long now = System.currentTimeMillis();
        if (!clicker.ready(now)) {
            return;
        }
        float charge = mc.player.getAttackCooldownProgress(0.5f);
        if (charge < chargeFloor.value()) {
            return;
        }
        if (!clicker.cooldownAllows(charge, server)) {
            return;
        }
        if (mc.player.isUsingItem() && mc.interactionManager != null) {
            mc.interactionManager.stopUsingItem(mc.player);
        }
        if (rotation.is(Rotation.Client)) {
            Packets.sendLook(sent[0], sent[1], mc.player.isOnGround());
        }
        CombatUtil.attack(target, true);
        double low = Math.min(cps.value(), server.cpsMax()) * 0.85;
        double high = Math.min(cps.value(), server.cpsMax());
        clicker.click(now, Math.max(1.0, low), Math.max(1.0, high), server);
    }

    @Override
    public String suffix() {
        return mc.player != null && mc.player.getMainHandStack().isOf(Items.MACE)
                ? String.format("%.1f", mc.player.fallDistance) : "";
    }

    /**
     * Elytra while travelling, chestplate while falling for the smash.
     *
     * One click per call: the armour slot lives on the server, and firing both
     * halves in the same tick pushes the item into the cursor stack instead of
     * the slot.
     */
    private boolean swapArmor(boolean airborne, double threshold) {
        if (airborne && mc.player.fallDistance >= threshold * 0.5) {
            if (ArmorSwap.wearingElytra()) {
                net.minecraft.item.Item chest = ArmorSwap.bestChestplate();
                if (chest != null) {
                    ArmorSwap.equip(chest);
                    return true;
                }
            }
            return false;
        }
        if (!airborne && !ArmorSwap.wearingElytra() && ArmorSwap.hasElytra()) {
            ArmorSwap.equip(Items.ELYTRA);
            return true;
        }
        return false;
    }

    public double fallDistance() {
        return mc.player == null ? 0 : mc.player.fallDistance;
    }
}
