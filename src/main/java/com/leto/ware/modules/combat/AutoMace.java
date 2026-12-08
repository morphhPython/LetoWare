package com.leto.ware.modules.combat;

import com.leto.ware.bypass.Reach;
import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.MultiSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.util.Packets;
import com.leto.ware.util.Rotations;
import com.leto.ware.util.Timer;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.Items;
import net.minecraft.util.math.Vec3d;

/**
 * Mace smash automation.
 *
 * The old version jumped, released the key, and then waited for a fall distance
 * of 1.5 blocks - a plain jump only produces about 1.2, so the swing never
 * happened. The threshold now defaults to 1.0 and the module does not require a
 * mace in the hotbar just to start the jump, so the ascent and the swap happen in
 * parallel. Wind charge is fired downward-facing once the apex is passed.
 */
public class AutoMace extends Module {

    private final MultiSetting<Target> targets = multi("Targets", "Who to smash.", Target.PLAYERS);
    private final NumberSetting range = number("Range", "Attack range.", 4.0, 2.0, 6.0, 0.05);
    private final NumberSetting fall = number("Min fall", "Blocks fallen before swinging.", 1.0, 0.5, 8.0, 0.1);
    private final NumberSetting cps = number("CPS", "Clicks per second.", 12, 1, 20, 0.5);

    private final BoolSetting windCharge = bool("Wind charge", "Use a wind charge for extra height.", true);
    private final BoolSetting autoJump = bool("Auto jump", "Jump when on the ground.", true);
    private final BoolSetting swap = bool("Auto swap", "Switch to the mace automatically.", true);
    private final BoolSetting rotate = bool("Rotate", "Send rotations before the hit.", true);
    private final BoolSetting predict = bool("Predict", "Lead the target slightly.", true);
    private final BoolSetting armor = bool("Elytra swap", "Chestplate for the smash, elytra when grounded.", true);
    private final NumberSetting armorDelay = number("Armor delay", "Ticks between armour clicks.", 3, 1, 20, 1, "t");

    private final Timer clickTimer = new Timer();
    private final Timer armorTimer = new Timer();
    private boolean jumpHeld;

    public AutoMace() {
        super("AutoMace", "Mace smash automation with wind charge support.", Category.COMBAT);
    }

    private void releaseJump() {
        if (jumpHeld) {
            jumpHeld = false;
            mc.options.jumpKey.setPressed(false);
        }
    }

    @Override
    public void onDisable() {
        releaseJump();
    }

    @Override
    public void onTick() {
        if (!inGame() || mc.currentScreen != null) {
            releaseJump();
            return;
        }
        LivingEntity target = CombatUtil.best(targets, range.value(), 360, false);
        if (target == null) {
            releaseJump();
            return;
        }

        int maceSlot = -1;
        for (int slot = 0; slot < 9; slot++) {
            if (mc.player.getInventory().getStack(slot).isOf(Items.MACE)) {
                maceSlot = slot;
                break;
            }
        }

        boolean airborne = !mc.player.isOnGround();
        if (armor.value() && armorTimer.passed(Timer.ticks(armorDelay.value()))) {
            if (swapArmor(airborne)) {
                armorTimer.reset();
                return;
            }
        }
        if (!airborne) {
            if (autoJump.value()) {
                mc.options.jumpKey.setPressed(true);
                jumpHeld = true;
            }
            return;
        }
        releaseJump();

        // Past the apex with the mace not in hand: boost instead of wasting the jump.
        if (windCharge.value() && mc.player.getVelocity().y < 0.0
                && mc.player.fallDistance < fall.value() * 0.5
                && mc.player.getOffHandStack().isOf(Items.WIND_CHARGE)) {
            Packets.useItem(net.minecraft.util.Hand.OFF_HAND);
        }

        if (maceSlot == -1) {
            return;
        }
        if (swap.value() && mc.player.getInventory().getSelectedSlot() != maceSlot) {
            Packets.selectSlot(maceSlot);
        }
        if (mc.player.fallDistance < fall.value()) {
            return;
        }
        if (!Reach.inReach(target, range.value())) {
            return;
        }
        if (!clickTimer.passed(1000.0 / Math.max(1.0, cps.value()))) {
            return;
        }

        Vec3d point = target.getBoundingBox().getCenter();
        if (predict.value()) {
            point = point.add(target.getVelocity().multiply(0.8));
        }
        if (rotate.value()) {
            float[] angles = Rotations.toVec(mc.player.getEyePos(), point);
            Packets.sendLook(angles[0], angles[1], mc.player.isOnGround());
        }
        CombatUtil.attack(target, true);
        clickTimer.reset();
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
    private boolean swapArmor(boolean airborne) {
        if (airborne && mc.player.fallDistance >= fall.value() * 0.5f) {
            if (com.leto.ware.util.ArmorSwap.wearingElytra()) {
                net.minecraft.item.Item chest = com.leto.ware.util.ArmorSwap.bestChestplate();
                if (chest != null) {
                    com.leto.ware.util.ArmorSwap.equip(chest);
                    return true;
                }
            }
            return false;
        }
        if (!airborne && !com.leto.ware.util.ArmorSwap.wearingElytra()
                && com.leto.ware.util.ArmorSwap.hasElytra()) {
            com.leto.ware.util.ArmorSwap.equip(Items.ELYTRA);
            return true;
        }
        return false;
    }

    public double fallDistance() {
        return mc.player == null ? 0 : mc.player.fallDistance;
    }
}
