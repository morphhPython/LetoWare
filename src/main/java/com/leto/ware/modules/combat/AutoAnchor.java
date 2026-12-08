package com.leto.ware.modules.combat;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.MultiSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.util.Blocks;
import com.leto.ware.util.Packets;
import com.leto.ware.util.Rotations;
import com.leto.ware.util.Timer;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

/**
 * Respawn anchor PvP.
 *
 * The old version charged the anchor and then right-clicked it while still
 * holding glowstone: a charged anchor with glowstone in hand takes another
 * charge instead of detonating, so the explosion never happened. The detonation
 * now always switches away from glowstone first, and the anchor is placed with
 * the same neighbour-face placement the trap modules use.
 */
public class AutoAnchor extends Module {

    private final MultiSetting<Target> targets = multi("Targets", "Damage targets.", Target.PLAYERS);
    private final NumberSetting range = number("Range", "Anchor reach.", 4.5, 1.0, 6.0, 0.05);
    private final NumberSetting minDamage = number("Min damage", "Minimum predicted damage.", 7.0, 0.0, 20.0, 0.5);
    private final NumberSetting maxSelf = number("Max self", "Self damage ceiling.", 8.0, 0.0, 20.0, 0.5);
    private final NumberSetting delay = number("Delay", "Ticks between actions.", 2, 0, 20, 1, "t");

    private final BoolSetting place = bool("Place", "Place the anchor first.", true);
    private final BoolSetting charge = bool("Charge", "Insert glowstone.", true);
    private final BoolSetting explode = bool("Explode", "Detonate when the target is close.", true);
    private final BoolSetting antiSuicide = bool("Anti suicide", "Skip lethal self damage.", true);
    private final BoolSetting rotate = bool("Rotate", "Send rotations.", true);

    private final Timer timer = new Timer();
    private int restoreSlot = -1;
    private int restoreIn;

    public AutoAnchor() {
        super("AutoAnchor", "Respawn anchor PvP automation.", Category.COMBAT);
    }

    @Override
    public void onTick() {
        if (!inGame() || mc.currentScreen != null) {
            return;
        }
        if (restoreSlot >= 0 && --restoreIn <= 0) {
            Blocks.swapTo(restoreSlot);
            restoreSlot = -1;
        }
        LivingEntity target = CombatUtil.best(targets, range.value(), 360, false);
        if (target == null) {
            return;
        }

        BlockPos anchorPos = findAnchor(target);
        if (anchorPos == null) {
            if (!place.value() || !timer.passed(Timer.ticks(delay.value()))) {
                return;
            }
            BlockPos spot = findSpot(target);
            if (spot == null) {
                return;
            }
            int slot = Blocks.findSlot(Items.RESPAWN_ANCHOR);
            if (slot == -1) {
                return;
            }
            Blocks.swapTo(slot);
            Blocks.placeAt(spot, rotate.value());
            timer.reset();
            return;
        }

        int chargeLevel = mc.world.getBlockState(anchorPos)
                .get(net.minecraft.block.RespawnAnchorBlock.CHARGES);

        if (charge.value() && chargeLevel == 0) {
            int glowstone = Blocks.findSlot(Items.GLOWSTONE);
            if (glowstone == -1 || !timer.passed(Timer.ticks(delay.value()))) {
                return;
            }
            int previous = mc.player.getInventory().getSelectedSlot();
            Blocks.swapTo(glowstone);
            interact(anchorPos, rotate.value());
            // Return to the previous item so the next click is a detonation, not
            // another charge. A charged anchor + glowstone just adds charges.
            if (previous != glowstone) {
                restoreSlot = previous;
                restoreIn = 2;
            }
            timer.reset();
            return;
        }

        if (!explode.value() || chargeLevel <= 0) {
            return;
        }
        // Pressing again with glowstone would charge it instead of firing it.
        if (mc.player.getMainHandStack().isOf(Items.GLOWSTONE)) {
            Blocks.swapTo(pickOffGlowstone());
            timer.reset();
            return;
        }
        double self = CombatUtil.crystalDamage(mc.player, Vec3d.ofCenter(anchorPos));
        if (antiSuicide.value() && self > maxSelf.value()) {
            return;
        }
        double damage = CombatUtil.crystalDamage(target, Vec3d.ofCenter(anchorPos));
        if (damage < minDamage.value() && target.getHealth() > 8.0) {
            return;
        }
        if (!timer.passed(Timer.ticks(delay.value()))) {
            return;
        }
        interact(anchorPos, rotate.value());
        timer.reset();
    }

    /** Air or a replaceable block next to a solid face, around the target. */
    private BlockPos findSpot(LivingEntity target) {
        BlockPos feet = target.getBlockPos();
        Vec3d eye = mc.player.getEyePos();
        double reach = range.value() * range.value();
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                for (int dy = -1; dy <= 2; dy++) {
                    BlockPos pos = feet.add(dx, dy, dz);
                    if (!Blocks.isReplaceable(pos)) {
                        continue;
                    }
                    if (eye.squaredDistanceTo(Vec3d.ofCenter(pos)) > reach) {
                        continue;
                    }
                    // Needs at least one solid neighbour to click against.
                    boolean supported = false;
                    for (Direction side : Direction.values()) {
                        if (Blocks.solid(pos.offset(side))) {
                            supported = true;
                            break;
                        }
                    }
                    if (!supported) {
                        continue;
                    }
                    double distance = eye.squaredDistanceTo(Vec3d.ofCenter(pos));
                    if (distance < bestDist) {
                        bestDist = distance;
                        best = pos;
                    }
                }
            }
        }
        return best;
    }

    private int pickOffGlowstone() {
        for (int slot = 0; slot < 9; slot++) {
            if (!mc.player.getInventory().getStack(slot).isOf(Items.GLOWSTONE)) {
                return slot;
            }
        }
        return mc.player.getInventory().getSelectedSlot();
    }

    private BlockPos findAnchor(LivingEntity target) {
        BlockPos origin = target.getBlockPos();
        for (int dx = -3; dx <= 3; dx++) {
            for (int dy = -1; dy <= 2; dy++) {
                for (int dz = -3; dz <= 3; dz++) {
                    BlockPos pos = origin.add(dx, dy, dz);
                    if (mc.player.getEyePos().squaredDistanceTo(Vec3d.ofCenter(pos)) > range.value() * range.value()) {
                        continue;
                    }
                    if (mc.world.getBlockState(pos).isOf(net.minecraft.block.Blocks.RESPAWN_ANCHOR)) {
                        return pos;
                    }
                }
            }
        }
        return null;
    }

    private void interact(BlockPos pos, boolean rotate) {
        Vec3d hit = Vec3d.ofCenter(pos);
        if (rotate) {
            float[] angles = Rotations.toVec(mc.player.getEyePos(), hit);
            Packets.sendLook(angles[0], angles[1], mc.player.isOnGround());
        }
        var result = new net.minecraft.util.hit.BlockHitResult(hit, Direction.UP, pos, false);
        var action = mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, result);
        if (action.isAccepted()) {
            mc.player.swingHand(Hand.MAIN_HAND);
        }
    }
}
