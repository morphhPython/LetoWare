package com.leto.ware.modules.combat;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.MultiSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.util.Blocks;
import com.leto.ware.util.Packets;
import com.leto.ware.util.Rotations;
import net.minecraft.block.BlockState;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

/**
 * Breaks the wall of the target's hole so they fall out of position.
 *
 * One block is held at a time and fed to the interaction manager every tick:
 * vanilla tracks a single breaking target, and alternating between two positions
 * resets progress on both, which is why a naive "break everything" loop never
 * finishes a block against an anti-cheat that checks break time.
 *
 * Bedrock and anything with a negative hardness are skipped, and "Protect self"
 * refuses blocks that sit against the player's own feet, because citying the
 * block you are standing next to is how a client drops itself into the void.
 */
public class AutoCity extends Module {

    private final MultiSetting<Target> targets = multi("Targets", "Whose hole to open.", Target.PLAYERS);
    private final NumberSetting range = number("Range", "Target search radius.", 5.0, 2.0, 8.0, 0.1);
    private final NumberSetting breakRange = number("Break range", "Block reach.", 4.5, 2.0, 6.0, 0.05);
    private final NumberSetting retarget = number("Retarget", "Milliseconds before switching to another block.", 400, 50, 2000, 50, "ms");

    private final BoolSetting above = bool("Above", "Also clear head-level blocks.", true);
    private final BoolSetting protectSelf = bool("Protect self", "Never break your own footing.", true);
    private final BoolSetting rotate = bool("Rotate", "Send look packets at the block.", true);

    private BlockPos current;
    private long switchedAt;

    public AutoCity() {
        super("AutoCity", "Mines the target out of their hole.", Category.COMBAT);
    }

    @Override
    public void onTick() {
        if (!inGame() || mc.currentScreen != null || mc.player.isDead()) {
            current = null;
            return;
        }
        LivingEntity target = CombatUtil.best(targets, range.value(), 360, false);
        if (target == null) {
            current = null;
            return;
        }
        BlockPos feet = target.getBlockPos();

        boolean stale = current == null
                || mc.world.getBlockState(current).isAir()
                || System.currentTimeMillis() - switchedAt > retarget.value();

        if (stale) {
            current = nextBlock(feet);
            switchedAt = System.currentTimeMillis();
            if (current == null) {
                return;
            }
        }

        BlockState state = mc.world.getBlockState(current);
        if (!state.isAir() && state.getHardness(mc.world, current) < 0) {
            current = null;
            return;
        }

        Direction side = bestFace(current);
        if (rotate.value()) {
            float[] angles = Rotations.toVec(mc.player.getEyePos(),
                    Vec3d.ofCenter(current).add(0, 0.2, 0));
            Packets.sendLook(angles[0], angles[1], mc.player.isOnGround());
        }
        if (mc.interactionManager != null) {
            mc.interactionManager.updateBlockBreakingProgress(current, side);
        }
    }

    private BlockPos nextBlock(BlockPos feet) {
        BlockPos[] candidates = {
                feet.north(), feet.south(), feet.east(), feet.west(),
                feet.up().north(), feet.up().south(), feet.up().east(), feet.up().west()
        };
        double reachSq = breakRange.value() * breakRange.value();
        for (BlockPos pos : candidates) {
            if (pos.equals(current)) {
                continue;
            }
            if (!above.value() && pos.getY() > feet.getY() + 1) {
                continue;
            }
            if (protectSelf.value() && nearOwnFeet(pos)) {
                continue;
            }
            BlockState state = mc.world.getBlockState(pos);
            if (state.isAir() || state.isReplaceable()) {
                continue;
            }
            if (state.getHardness(mc.world, pos) < 0) {
                continue;
            }
            if (mc.player.getEyePos().squaredDistanceTo(Vec3d.ofCenter(pos)) > reachSq) {
                continue;
            }
            return pos;
        }
        return null;
    }

    private boolean nearOwnFeet(BlockPos pos) {
        BlockPos own = mc.player.getBlockPos();
        return pos.equals(own) || pos.equals(own.north()) || pos.equals(own.south())
                || pos.equals(own.east()) || pos.equals(own.west()) || pos.equals(own.down());
    }

    private Direction bestFace(BlockPos pos) {
        for (Direction side : Direction.values()) {
            if (Blocks.solid(pos.offset(side))) {
                return side.getOpposite();
            }
        }
        return Direction.UP;
    }

    @Override
    public void onDisable() {
        current = null;
        if (mc.interactionManager != null) {
            mc.interactionManager.cancelBlockBreaking();
        }
    }
}
