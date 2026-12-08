package com.leto.ware.modules.world;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.util.Blocks;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.Registries;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Breaks every block in radius, one at a time.
 *
 * The old version fired attackBlock + cancelBlockBreaking on a timer, which on a
 * survival server is one animation per block and zero destroyed blocks. A block
 * only disappears when the same position is hit every tick until its hardness is
 * paid off, so the target is now held until the world says it is air.
 */
public class Nuker extends Module {

    private final NumberSetting range = number("Range", "Block break radius.", 4.5, 1.0, 6.0, 0.1);

    private final BoolSetting ores = bool("Ores", "Only break ores.", false);
    private final BoolSetting flat = bool("Flat", "Only break on your y level.", false);
    private final BoolSetting skipBedrock = bool("Skip bedrock", "Never target unbreakable blocks.", true);
    private final BoolSetting rotate = bool("Rotate", "Send look packets before each hit.", true);
    private final BoolSetting players = bool("Players", "Break blocks players are standing in.", false);

    private BlockPos target;

    public Nuker() {
        super("Nuker", "Breaks blocks around you.", Category.WORLD);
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
        // Hold the current target until it is gone. Switching mid-break resets the
        // progress counter and nothing ever finishes.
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
            Blocks.cancelMining();
            return;
        }
        Blocks.mine(target, Blocks.sideToward(target), rotate.value());
    }

    private BlockPos next() {
        if (mc.player == null || mc.world == null) {
            return null;
        }
        int r = (int) Math.ceil(range.value());
        BlockPos origin = mc.player.getBlockPos();
        int feetY = origin.getY();

        List<BlockPos> found = new ArrayList<>();
        for (int dx = -r; dx <= r; dx++) {
            for (int dy = -r; dy <= r; dy++) {
                for (int dz = -r; dz <= r; dz++) {
                    BlockPos pos = origin.add(dx, dy, dz);
                    if (flat.value() && pos.getY() != feetY) {
                        continue;
                    }
                    if (mc.player.getEyePos().squaredDistanceTo(
                            pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) > range.value() * range.value()) {
                        continue;
                    }
                    if (!valid(pos)) {
                        continue;
                    }
                    found.add(pos);
                }
            }
        }
        found.sort(Comparator.comparingDouble(p -> mc.player.squaredDistanceTo(
                p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5)));
        return found.isEmpty() ? null : found.get(0);
    }

    private boolean valid(BlockPos pos) {
        BlockState state = mc.world.getBlockState(pos);
        if (state.isAir()) {
            return false;
        }
        if (skipBedrock.value() && state.getBlock().getHardness() < 0) {
            return false;
        }
        if (ores.value() && !isOre(state)) {
            return false;
        }
        if (!players.value()) {
            for (Entity entity : mc.world.getOtherEntities(null,
                    new net.minecraft.util.math.Box(pos).expand(0.2))) {
                if (entity instanceof PlayerEntity) {
                    return false;
                }
            }
        }
        return true;
    }

    private boolean isOre(BlockState state) {
        String path = Registries.BLOCK.getId(state.getBlock()).getPath();
        return path.endsWith("_ore")
                || path.equals("ancient_debris")
                || path.equals("obsidian")
                || path.equals("crying_obsidian")
                || path.equals("spawner");
    }

    @Override
    public String suffix() {
        return target == null ? "" : "mining";
    }
}
