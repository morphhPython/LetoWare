package com.leto.ware.modules.movement;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.util.Packets;
import com.leto.ware.util.Rotations;
import net.minecraft.block.BlockState;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

/**
 * Water bucket clutch. While falling towards solid ground with no water below,
 * the helper swaps to a water bucket, looks at the top face of the landing
 * block and places it. The slot is restored on the following tick.
 *
 * <p>Only fires when the landing block is actually within placement reach and
 * the space above it is open, so it never wastes a bucket through a wall.
 * Elytra, water, lava and ladder states are skipped - the player is not going
 * to take fall damage from those.
 */
public class AutoMLG extends Module {

    private final NumberSetting minFall = number("Min fall", "Minimum fall distance before acting.", 2.5, 0.5, 12.0, 0.5);
    private final NumberSetting maxDistance = number("Max distance", "Deepest landing block worth scanning.", 4.0, 1.0, 6.0, 0.5);
    private final NumberSetting height = number("Height", "Preferred landing height below the feet.", 2.0, 0.5, 5.0, 0.5);
    private final BoolSetting restore = bool("Restore slot", "Return to the original slot after placing.", true);
    private final BoolSetting swing = bool("Swing", "Swing the hand on placement.", true);

    private int savedSlot = -1;
    private int restoreAtTick = -1;
    private int tickCounter;

    public AutoMLG() {
        super("AutoMLG", "Water bucket clutch on fall.", Category.MOVEMENT);
    }

    @Override
    public void onEnable() {
        savedSlot = -1;
        restoreAtTick = -1;
    }

    @Override
    public void onDisable() {
        restore();
    }

    private void restore() {
        if (savedSlot >= 0 && mc.player != null) {
            Packets.selectSlot(savedSlot);
        }
        savedSlot = -1;
        restoreAtTick = -1;
    }

    private boolean holdingWater() {
        return mc.player != null && mc.player.getMainHandStack().isOf(Items.WATER_BUCKET);
    }

    private int waterSlot() {
        for (int slot = 0; slot < 9; slot++) {
            if (mc.player.getInventory().getStack(slot).isOf(Items.WATER_BUCKET)) {
                return slot;
            }
        }
        return -1;
    }

    private boolean unsafeFall() {
        var p = mc.player;
        if (p == null || mc.world == null) {
            return false;
        }
        if (p.isOnGround() || p.isTouchingWater() || p.isInLava() || p.isClimbing() || p.isGliding()) {
            return false;
        }
        if (p.hasVehicle() || p.getAbilities().flying) {
            return false;
        }
        if (p.fallDistance < minFall.value()) {
            return false;
        }
        // Water or a hay bale / slime already below means the landing is safe.
        Vec3d feet = p.getEntityPos();
        BlockPos cursor = BlockPos.ofFloored(feet.x, feet.y - 0.1, feet.z);
        for (int i = 0; i < 8; i++) {
            BlockState state = mc.world.getBlockState(cursor);
            if (!state.isAir()) {
                if (state.getFluidState().isStill() && !state.getFluidState().isEmpty()) {
                    return false;
                }
                break;
            }
            cursor = cursor.down();
        }
        return true;
    }

    /** Top face of the nearest solid block under the player within range. */
    private BlockPos landingBlock() {
        var p = mc.player;
        BlockPos start = BlockPos.ofFloored(p.getX(), p.getY() - 0.2, p.getZ());
        int limit = Math.max(1, (int) Math.ceil(Math.max(maxDistance.value(), height.value())));
        for (int i = 0; i <= limit; i++) {
            BlockPos pos = start.down(i);
            BlockState state = mc.world.getBlockState(pos);
            if (state.isAir()) {
                continue;
            }
            if (state.getCollisionShape(mc.world, pos).isEmpty()) {
                continue;
            }
            if (!state.getFluidState().isEmpty()) {
                return null;
            }
            BlockPos above = pos.up();
            BlockPos above2 = above.up();
            if (!mc.world.getBlockState(above).isAir()
                    && !mc.world.getBlockState(above).getCollisionShape(mc.world, above).isEmpty()) {
                return null;
            }
            if (!mc.world.getBlockState(above2).getCollisionShape(mc.world, above2).isEmpty()) {
                return null;
            }
            if (mc.player.getEyePos().squaredDistanceTo(Vec3d.ofCenter(pos).add(0, 0.5, 0))
                    > 4.6 * 4.6) {
                continue;
            }
            return pos;
        }
        return null;
    }

    @Override
    public void onTick() {
        tickCounter++;
        if (!inGame() || mc.player == null || mc.world == null || mc.interactionManager == null) {
            return;
        }
        if (restoreAtTick >= 0 && tickCounter >= restoreAtTick) {
            restore();
        }
        if (mc.currentScreen != null) {
            return;
        }
        if (!unsafeFall()) {
            return;
        }

        // Already holding a water bucket from a previous attempt that has not
        // been placed yet: keep trying the landing spot.
        int slot = waterSlot();
        if (slot < 0 && !holdingWater()) {
            return;
        }

        BlockPos ground = landingBlock();
        if (ground == null) {
            return;
        }
        // Only place when the ground is close enough to matter; avoids burning a
        // bucket at the start of every long fall.
        double feetToGround = mc.player.getY() - (ground.getY() + 1.0);
        if (feetToGround > Math.max(maxDistance.value(), height.value()) + 0.5) {
            return;
        }

        if (!holdingWater()) {
            if (savedSlot < 0) {
                savedSlot = mc.player.getInventory().getSelectedSlot();
            }
            Packets.selectSlot(slot);
        }

        Vec3d hit = Vec3d.ofCenter(ground).add(0, 0.5, 0);
        float[] angles = Rotations.toVec(mc.player.getEyePos(), hit);
        Packets.sendLook(angles[0], angles[1], mc.player.isOnGround());
        mc.player.setYaw(angles[0]);
        mc.player.setPitch(angles[1]);

        BlockHitResult result = new BlockHitResult(hit, Direction.UP, ground, false);
        var action = mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, result);
        if (action.isAccepted()) {
            if (swing.value()) {
                mc.player.swingHand(Hand.MAIN_HAND);
            }
            if (restore.value()) {
                restoreAtTick = tickCounter + 1;
            }
        }
    }

    @Override
    public String suffix() {
        return String.format("%.1f", minFall.value());
    }
}
