package com.leto.ware.modules.misc;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.setting.StringSetting;
import com.leto.ware.util.Blocks;
import com.leto.ware.util.Timer;
import net.minecraft.block.BlockState;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

/**
 * Straight highway bore.
 *
 * <p>Direction is read from the player's own facing every tick and never
 * written, so a highway is steered by turning the mouse: face north, the bore
 * runs north; turn east at a corner, the next slice starts east. No scripted
 * turns, no pathing - the person is the steering.
 *
 * <p>One block action per delay tick, and a block under the pickaxe is held
 * until the world reports air. Sending one attack per position leaves every
 * block at one crack stage; that is the same failure AutoTunnel and Nuker had.
 *
 * <p>Floor goes below the walking level, walls go on the outermost columns of
 * the cleared slice, both from a hotbar slot picked by block id. Empty id means
 * "any block in the hotbar".
 */
public class HighwayBuilder extends Module {

    private final NumberSetting width = number("Width", "Inner tunnel width, 1 to 5.", 3, 1, 5, 1);
    private final NumberSetting height = number("Height", "Tunnel height in blocks.", 3, 2, 4, 1);
    private final NumberSetting reach = number("Reach", "Blocks kept clear ahead.", 4, 1, 6, 1);
    private final NumberSetting delay = number("Delay", "Ticks between block actions.", 1, 0, 10, 1, "t");

    private final BoolSetting dig = bool("Dig", "Clear the tunnel slice.", true);
    private final BoolSetting breakThrough = bool("Break through",
            "Keep boring when you walk into a wall, then resume the highway.", true);
    private final BoolSetting floor = bool("Floor", "Lay the floor.", true);
    private final BoolSetting walls = bool("Walls", "Line both side columns.", false);
    private final StringSetting floorBlock = string("Floor block", "Block id, empty = any hotbar block.", "obsidian");
    private final StringSetting wallBlock = string("Wall block", "Block id, empty = any hotbar block.", "obsidian");

    private final BoolSetting push = bool("Push forward", "Walk forward while the slice is clear.", true);
    private final NumberSetting pushDelay = number("Push delay", "Ticks between forward presses.", 8, 2, 40, 1, "t");

    private final Timer timer = new Timer();
    private final Timer pushTimer = new Timer();

    private BlockPos mining;
    private boolean pushing;

    public HighwayBuilder() {
        super("HighwayBuilder", "Bores a straight tunnel in the direction you face.", Category.MISC);
    }

    @Override
    public void onDisable() {
        releasePush();
        Blocks.cancelMining();
        mining = null;
    }

    private void releasePush() {
        if (pushing) {
            pushing = false;
            mc.options.forwardKey.setPressed(false);
        }
    }

    @Override
    public void onTick() {
        if (!inGame() || mc.currentScreen != null) {
            releasePush();
            return;
        }
        Direction facing = mc.player.getHorizontalFacing();
        if (facing.getAxis() == Direction.Axis.Y) {
            facing = Direction.NORTH;
        }
        Direction side = facing.rotateYClockwise();
        BlockPos base = mc.player.getBlockPos();

        if ((dig.value() || breakThrough.value()) && timer.passed(Timer.ticks(delay.value()))) {
            if (mineStep(base, facing, side)) {
                timer.reset();
                releasePush();
                return;
            }
        }
        if (timer.passed(Timer.ticks(delay.value()))) {
            if (floor.value() && placeFloor(base, facing, side, floorBlock.get())) {
                timer.reset();
                return;
            }
            if (walls.value() && width.intValue() > 1
                    && placeWalls(base, facing, side, wallBlock.get())) {
                timer.reset();
                return;
            }
        }

        if (push.value() && sliceClear(base, facing, side)
                && pushTimer.passed(Timer.ticks(pushDelay.value()))) {
            mc.options.forwardKey.setPressed(true);
            pushing = true;
            pushTimer.reset();
        }
    }

    // ------------------------------------------------------------------ mining

    private boolean mineStep(BlockPos base, Direction facing, Direction side) {
        if (mining != null) {
            if (Blocks.isAir(mining)) {
                mining = null;
            } else {
                Blocks.mine(mining, Blocks.sideToward(mining), false);
                return true;
            }
        }
        mining = nextDig(base, facing, side);
        if (mining == null) {
            return false;
        }
        Blocks.mine(mining, Blocks.sideToward(mining), false);
        return true;
    }

    private BlockPos nextDig(BlockPos base, Direction facing, Direction side) {
        // A wall the player actually walks into is mined first, even if it sits
        // outside the slice (corner clipping, a diagonal wall, a raised lip).
        // Once it is gone the normal slice scan resumes and floor laying picks up
        // where it stopped.
        if (breakThrough.value()) {
            BlockPos wall = wallInFront(base, facing);
            if (wall != null) {
                return wall;
            }
        }
        if (!dig.value()) {
            return null;
        }
        int half = (width.intValue() - 1) / 2;
        for (int depth = 1; depth <= reach.intValue(); depth++) {
            for (int w = -half; w <= half; w++) {
                for (int y = 0; y < height.intValue(); y++) {
                    BlockPos pos = base.offset(facing, depth).offset(side, w).up(y);
                    BlockState state = mc.world.getBlockState(pos);
                    if (state.isAir() || !state.getFluidState().isEmpty()) {
                        continue;
                    }
                    // Bedrock and barriers never break; holding them would stall
                    // the bore forever.
                    if (state.getHardness(mc.world, pos) < 0) {
                        continue;
                    }
                    return pos;
                }
            }
        }
        return null;
    }

    /**
     * First breakable block overlapping the space just ahead of the player's
     * own hitbox. This is the "walked into a wall" test: it uses the player box
     * rather than the slice, so a wall that is not aligned with the tunnel still
     * gets opened and the highway continues through it.
     */
    private BlockPos wallInFront(BlockPos base, Direction facing) {
        if (!mc.player.horizontalCollision) {
            return null;
        }
        Direction side = facing.rotateYClockwise();
        Vec3d eye = mc.player.getEyePos();
        for (int depth = 1; depth <= 2; depth++) {
            for (int w = -1; w <= 1; w++) {
                for (int y = 0; y < 2; y++) {
                    BlockPos pos = base.offset(facing, depth).offset(side, w).up(y);
                    BlockState state = mc.world.getBlockState(pos);
                    if (state.isAir() || !state.getFluidState().isEmpty()) {
                        continue;
                    }
                    if (state.getHardness(mc.world, pos) < 0) {
                        continue;
                    }
                    // Only blocks in front of the eyes - never the block the
                    // player is standing in.
                    if (pos.getY() + 0.5 < eye.y - 1.6) {
                        continue;
                    }
                    return pos;
                }
            }
        }
        return null;
    }

    /** Every slice position already air, so the player can step forward. */
    private boolean sliceClear(BlockPos base, Direction facing, Direction side) {
        int half = (width.intValue() - 1) / 2;
        for (int depth = 1; depth <= 2; depth++) {
            for (int w = -half; w <= half; w++) {
                for (int y = 0; y < Math.min(2, height.intValue()); y++) {
                    BlockPos pos = base.offset(facing, depth).offset(side, w).up(y);
                    if (!mc.world.getBlockState(pos).isAir()) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    // --------------------------------------------------------------- building

    private boolean placeFloor(BlockPos base, Direction facing, Direction side, String id) {
        int slot = slotFor(id);
        if (slot < 0) {
            return false;
        }
        int half = (width.intValue() - 1) / 2;
        for (int depth = 1; depth <= reach.intValue(); depth++) {
            for (int w = -half; w <= half; w++) {
                BlockPos pos = base.offset(facing, depth).offset(side, w).down();
                if (!Blocks.isReplaceable(pos)) {
                    continue;
                }
                Blocks.swapTo(slot);
                if (Blocks.placeAt(pos, false)) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean placeWalls(BlockPos base, Direction facing, Direction side, String id) {
        int slot = slotFor(id);
        if (slot < 0) {
            return false;
        }
        int half = (width.intValue() - 1) / 2;
        for (int depth = 1; depth <= reach.intValue(); depth++) {
            for (int edge = -1; edge <= 1; edge += 2) {
                for (int y = 0; y < height.intValue(); y++) {
                    BlockPos pos = base.offset(facing, depth).offset(side, edge * half).up(y);
                    if (!Blocks.isReplaceable(pos)) {
                        continue;
                    }
                    Blocks.swapTo(slot);
                    if (Blocks.placeAt(pos, false)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /**
     * Hotbar slot whose block id matches, or any block when the id is empty.
     * Falls back to any block if the named one is missing, so a highway does not
     * stop dead because the stack ran out mid-bore.
     */
    private int slotFor(String id) {
        String wanted = id == null ? "" : id.trim().toLowerCase(java.util.Locale.ROOT);
        if (wanted.contains(":")) {
            wanted = wanted.substring(wanted.indexOf(':') + 1);
        }
        int fallback = -1;
        for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = mc.player.getInventory().getStack(slot);
            if (!(stack.getItem() instanceof BlockItem block)) {
                continue;
            }
            if (fallback < 0) {
                fallback = slot;
            }
            if (wanted.isEmpty()) {
                return slot;
            }
            if (Registries.BLOCK.getId(block.getBlock()).getPath().equals(wanted)) {
                return slot;
            }
        }
        return fallback;
    }

    @Override
    public String suffix() {
        return mc.player == null ? "" : mc.player.getHorizontalFacing().asString();
    }
}
