package com.leto.ware.modules.combat;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.util.Blocks;
import com.leto.ware.util.Timer;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Fills one-block holes around the player so enemies cannot drop in. */
public class HoleFiller extends Module {

    private final NumberSetting range = number("Range", "Search radius.", 4.5, 1.0, 8.0, 0.1);
    private final NumberSetting delay = number("Delay", "Ticks between placements.", 2, 0, 20, 1, "t");
    private final NumberSetting maxY = number("Max holes", "Placements per tick cycle.", 2, 1, 6, 1);

    private final BoolSetting onlyWhileFighting = bool("Fighting", "Only fill while KillAura has a target.", false);
    private final BoolSetting rotate = bool("Rotate", "Send rotations.", true);
    private final BoolSetting floor = bool("Floor", "Fill a single deep hole under you.", false);

    private final Timer timer = new Timer();

    public HoleFiller() {
        super("HoleFiller", "Seals nearby safe holes.", Category.COMBAT);
    }

    @Override
    public void onEnable() {
        timer.reset();
    }

    @Override
    public void onTick() {
        if (!inGame() || mc.currentScreen != null || !timer.passed(Timer.ticks(delay.value()))) {
            return;
        }
        if (onlyWhileFighting.value()) {
            KillAura aura = com.leto.ware.LetoWare.get().modules().get(KillAura.class);
            if (aura.currentTarget() == null || !aura.enabled()) {
                return;
            }
        }
        int slot = Blocks.findBlockSlot();
        if (slot == -1) {
            return;
        }

        List<BlockPos> holes = new ArrayList<>();
        BlockPos origin = mc.player.getBlockPos();
        int radius = (int) Math.ceil(range.value());
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                for (int dy = -2; dy <= 1; dy++) {
                    BlockPos pos = origin.add(dx, dy, dz);
                    if (!isHole(pos)) {
                        continue;
                    }
                    if (mc.player.getEyePos().squaredDistanceTo(net.minecraft.util.math.Vec3d.ofCenter(pos)) > range.value() * range.value()) {
                        continue;
                    }
                    holes.add(pos);
                }
            }
        }
        if (holes.isEmpty()) {
            return;
        }
        holes.sort(Comparator.comparingDouble(p -> mc.player.squaredDistanceTo(net.minecraft.util.math.Vec3d.ofCenter(p))));
        int placed = 0;
        Blocks.swapTo(slot);
        for (BlockPos hole : holes) {
            if (placed >= maxY.intValue()) {
                break;
            }
            Blocks.place(hole, net.minecraft.util.math.Direction.UP,
                    net.minecraft.util.math.Vec3d.ofCenter(hole).add(0.5, 0, 0.5), rotate.value());
            placed++;
        }
        timer.reset();
    }

    private boolean isHole(BlockPos pos) {
        if (!Blocks.isAir(pos) || !Blocks.isAir(pos.up())) {
            return false;
        }
        boolean floorSolid = Blocks.solid(pos.down());
        boolean walls = Blocks.solid(pos.north()) && Blocks.solid(pos.south())
                && Blocks.solid(pos.east()) && Blocks.solid(pos.west());
        if (floor.value()) {
            return floorSolid && walls;
        }
        return floorSolid && walls;
    }
}
