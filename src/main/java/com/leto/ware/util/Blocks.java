package com.leto.ware.util;

import net.minecraft.client.MinecraftClient;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

/** Block placement and breaking helpers shared by every world module. */
public final class Blocks {

    private Blocks() {
    }

    private static MinecraftClient mc() {
        return MinecraftClient.getInstance();
    }

    public static int findBlockSlot() {
        if (mc().player == null) {
            return -1;
        }
        for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = mc().player.getInventory().getStack(slot);
            if (stack.getItem() instanceof BlockItem) {
                return slot;
            }
        }
        return -1;
    }

    public static int findSlot(net.minecraft.item.Item item) {
        if (mc().player == null) {
            return -1;
        }
        for (int slot = 0; slot < 9; slot++) {
            if (mc().player.getInventory().getStack(slot).isOf(item)) {
                return slot;
            }
        }
        return -1;
    }

    public static boolean place(BlockPos pos, Direction side, Vec3d hit, boolean rotate) {
        if (mc().player == null || mc().interactionManager == null) {
            return false;
        }
        if (rotate) {
            float[] angles = Rotations.toVec(mc().player.getEyePos(), hit);
            Packets.sendLook(angles[0], angles[1], mc().player.isOnGround());
        }
        BlockHitResult result = new BlockHitResult(hit, side, pos, false);
        var action = mc().interactionManager.interactBlock(mc().player, Hand.MAIN_HAND, result);
        if (action.isAccepted()) {
            mc().player.swingHand(Hand.MAIN_HAND);
        }
        return action.isAccepted();
    }

    public static void placeOn(BlockPos support, boolean rotate) {
        Vec3d hit = new Vec3d(support.getX() + 0.5, support.getY() + 0.5, support.getZ() + 0.5);
        place(support, Direction.UP, hit, rotate);
    }

    /**
     * Fills one empty position by clicking whichever neighbour is solid.
     *
     * Surround, the trap modules and the city breaker all need this: the client
     * only ever sends a face, so the support block has to be resolved first. The
     * hit point sits on that face rather than at the block centre, which is what
     * makes the server accept a placement against a side.
     */
    public static boolean placeAt(BlockPos pos, boolean rotate) {
        if (!isReplaceable(pos)) {
            return false;
        }
        for (Direction side : Direction.values()) {
            BlockPos support = pos.offset(side);
            if (!solid(support)) {
                continue;
            }
            // support sits on the `side` of pos, so the face that touches pos is
            // the opposite one. Clicking `side` put the block on the far side of
            // the support - two blocks away from the requested position - which is
            // why the trap rings landed in the wrong places and never sealed.
            Direction face = side.getOpposite();
            Vec3d hit = new Vec3d(
                    support.getX() + 0.5 + face.getOffsetX() * 0.5,
                    support.getY() + 0.5 + face.getOffsetY() * 0.5,
                    support.getZ() + 0.5 + face.getOffsetZ() * 0.5);
            if (place(support, face, hit, rotate)) {
                return true;
            }
        }
        return false;
    }

    public static boolean isAir(BlockPos pos) {
        return mc().world != null && mc().world.getBlockState(pos).isAir();
    }

    public static boolean isReplaceable(BlockPos pos) {
        return mc().world != null && mc().world.getBlockState(pos).isReplaceable();
    }

    public static boolean solid(BlockPos pos) {
        return mc().world != null && mc().world.getBlockState(pos).isSolidBlock(mc().world, pos);
    }

    public static void swapTo(int slot) {
        if (mc().player == null) {
            return;
        }
        if (slot < 0 || slot > 8) {
            return;
        }
        mc().player.getInventory().setSelectedSlot(slot);
        Packets.send(new net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket(slot));
    }

    public static void silentSwap(int slot) {
        swapTo(slot);
    }

    /**
     * Break packets carry a world-update sequence in 1.21+, so they are built by
     * the interaction manager instead of by hand: a hand-built packet with a stale
     * sequence is rejected by the server and flags the client.
     */
    public static void attackBlock(BlockPos pos, Direction side) {
        if (mc().interactionManager == null) {
            return;
        }
        mc().interactionManager.attackBlock(pos, side);
    }

    /** Single hit followed by a cancel - only correct for creative-style breaks. */
    public static void breakBlock(BlockPos pos, Direction side) {
        if (mc().interactionManager == null) {
            return;
        }
        mc().interactionManager.attackBlock(pos, side);
        mc().interactionManager.cancelBlockBreaking();
    }

    /**
     * Holds a break on one block until it turns to air.
     *
     * Vanilla cracks a block over several ticks: a single attackBlock only starts
     * the break (or destroys it instantly in creative). Survival servers need
     * updateBlockBreakingProgress every tick with the same position, which is why
     * Nuker and AutoTunnel "hit once and stopped". The caller must keep asking for
     * the same position until this returns false.
     *
     * @return true while the block still exists and progress was sent
     */
    public static boolean mine(BlockPos pos, Direction side, boolean rotate) {
        if (mc().interactionManager == null || mc().world == null || mc().player == null) {
            return false;
        }
        if (mc().world.getBlockState(pos).isAir()) {
            mc().interactionManager.cancelBlockBreaking();
            return false;
        }
        if (rotate) {
            Vec3d hit = new Vec3d(
                    pos.getX() + 0.5 + side.getOffsetX() * 0.5,
                    pos.getY() + 0.5 + side.getOffsetY() * 0.5,
                    pos.getZ() + 0.5 + side.getOffsetZ() * 0.5);
            float[] angles = Rotations.toVec(mc().player.getEyePos(), hit);
            Packets.sendLook(angles[0], angles[1], mc().player.isOnGround());
        }
        if (!mc().interactionManager.isBreakingBlock()) {
            mc().interactionManager.attackBlock(pos, side);
            mc().player.swingHand(Hand.MAIN_HAND);
        }
        mc().interactionManager.updateBlockBreakingProgress(pos, side);
        return true;
    }

    /** Stops any break in progress; call from onDisable. */
    public static void cancelMining() {
        if (mc().interactionManager != null && mc().interactionManager.isBreakingBlock()) {
            mc().interactionManager.cancelBlockBreaking();
        }
    }

    /** Face that points from the block toward the player, used for rotations. */
    public static Direction sideToward(BlockPos pos) {
        if (mc().player == null) {
            return Direction.UP;
        }
        Vec3d eye = mc().player.getEyePos();
        Vec3d center = Vec3d.ofCenter(pos);
        double dx = eye.x - center.x;
        double dy = eye.y - center.y;
        double dz = eye.z - center.z;
        if (Math.abs(dy) > Math.abs(dx) && Math.abs(dy) > Math.abs(dz)) {
            return dy > 0 ? Direction.UP : Direction.DOWN;
        }
        if (Math.abs(dx) > Math.abs(dz)) {
            return dx > 0 ? Direction.EAST : Direction.WEST;
        }
        return dz > 0 ? Direction.SOUTH : Direction.NORTH;
    }
}
