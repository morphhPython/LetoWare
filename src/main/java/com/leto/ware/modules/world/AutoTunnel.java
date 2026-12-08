package com.leto.ware.modules.world;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.util.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

import java.util.ArrayList;
import java.util.List;

/**
 * Digs a tunnel in the facing direction.
 *
 * Same rule as Nuker: one block is held until the world reports air. The old
 * version sent a single attackBlock per position on a timer, so every block got
 * one animation and none of them broke.
 */
public class AutoTunnel extends Module {

    private final NumberSetting width = number("Width", "Tunnel width.", 1, 1, 3, 1);
    private final NumberSetting height = number("Height", "Tunnel height.", 2, 1, 4, 1);
    private final NumberSetting length = number("Length", "How far ahead to dig.", 3, 1, 8, 1);
    private final NumberSetting step = number("Step", "Ticks between forward pushes.", 6, 1, 20, 1, "t");

    private final BoolSetting forward = bool("Forward", "Automatically walk forward.", true);
    private final BoolSetting rotate = bool("Rotate", "Send look packets before each hit.", true);

    private BlockPos target;
    private int stepTicks;

    public AutoTunnel() {
        super("AutoTunnel", "Digs a tunnel in the facing direction.", Category.WORLD);
    }

    @Override
    public void onDisable() {
        target = null;
        Blocks.cancelMining();
    }

    @Override
    public void onTick() {
        if (!inGame()) {
            return;
        }
        if (target != null) {
            if (Blocks.isAir(target)) {
                target = null;
            } else if (Blocks.mine(target, Blocks.sideToward(target), rotate.value())) {
                return;
            } else {
                target = null;
            }
        }
        target = next();
        if (target == null) {
            if (forward.value()) {
                pushForward();
            }
            return;
        }
        Blocks.mine(target, Blocks.sideToward(target), rotate.value());
    }

    private void pushForward() {
        if (++stepTicks < step.intValue()) {
            return;
        }
        stepTicks = 0;
        mc.options.forwardKey.setPressed(true);
    }

    private BlockPos next() {
        if (mc.player == null || mc.world == null) {
            return null;
        }
        // Direction is snapped to an axis so the tunnel is straight and the
        // forward push does not drift into a wall.
        Direction facing = mc.player.getHorizontalFacing();
        if (facing.getAxis() == Direction.Axis.Y) {
            facing = Direction.NORTH;
        }
        Direction side = facing.rotateYClockwise();
        BlockPos origin = mc.player.getBlockPos();

        List<BlockPos> candidates = new ArrayList<>();
        for (int depth = 1; depth <= length.intValue(); depth++) {
            BlockPos base = origin.offset(facing, depth);
            for (int w = 0; w < width.intValue(); w++) {
                for (int h = 0; h < height.intValue(); h++) {
                    BlockPos pos = base.offset(side, w).up(h);
                    if (!mc.world.getBlockState(pos).isAir() && Blocks.solid(pos)
                            && mc.world.getBlockState(pos).getBlock().getHardness() >= 0) {
                        candidates.add(pos);
                    }
                }
            }
            // Closest layer first - digging far ahead while a near block is solid
            // leaves an unbreakable face behind the player.
            if (!candidates.isEmpty()) {
                return candidates.get(0);
            }
        }
        return null;
    }

    @Override
    public String suffix() {
        return target == null ? "" : "digging";
    }
}
