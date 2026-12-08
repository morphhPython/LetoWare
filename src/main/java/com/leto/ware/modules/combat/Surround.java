package com.leto.ware.modules.combat;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.util.Blocks;
import com.leto.ware.util.Timer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Walls yourself in, two blocks high, with a closed top.
 *
 * The old version only built the feet ring and placed the head blocks after the
 * feet blocks were already sealed, so the second layer had nothing to click and
 * the roof was never built at all. Layers here go feet ring, head ring, roof,
 * and every placement finds its own supporting face.
 */
public class Surround extends Module {

    private final NumberSetting delay = number("Delay", "Ticks between placements.", 1, 0, 20, 1, "t");
    private final NumberSetting range = number("Range", "Placement reach.", 4.5, 2.0, 6.0, 0.05);
    private final NumberSetting blocksPerTick = number("Blocks", "Placements per tick.", 4, 1, 8, 1);
    private final BoolSetting center = bool("Center", "Snap to the block centre first.", true);
    private final BoolSetting below = bool("Below", "Also seal under the feet.", true);
    private final BoolSetting roof = bool("Roof", "Close the top layer.", true);
    private final BoolSetting onlyOnGround = bool("On ground", "Run only while grounded.", true);
    private final BoolSetting rotate = bool("Rotate", "Send rotations.", true);
    private final BoolSetting autoDisable = bool("Auto disable", "Turn off once surrounded.", false);

    private final Timer timer = new Timer();

    public Surround() {
        super("Surround", "Walls yourself in with two layers and a roof.", Category.COMBAT);
    }

    @Override
    public void onTick() {
        if (!inGame() || mc.currentScreen != null) {
            return;
        }
        if (onlyOnGround.value() && !mc.player.isOnGround()) {
            return;
        }
        if (!timer.passed(Timer.ticks(delay.value()))) {
            return;
        }
        if (center.value()) {
            BlockPos feet = mc.player.getBlockPos();
            double dx = (feet.getX() + 0.5) - mc.player.getX();
            double dz = (feet.getZ() + 0.5) - mc.player.getZ();
            if (Math.abs(dx) > 0.05 || Math.abs(dz) > 0.05) {
                mc.player.setPosition(mc.player.getX() + dx * 0.35, mc.player.getY(), mc.player.getZ() + dz * 0.35);
            }
        }
        int slot = Blocks.findBlockSlot();
        if (slot == -1) {
            return;
        }
        Blocks.swapTo(slot);

        BlockPos feet = mc.player.getBlockPos();
        double reachSq = range.value() * range.value();
        Vec3d eye = mc.player.getEyePos();
        List<BlockPos> plan = plan(feet);
        plan.sort(Comparator.comparingDouble(pos -> eye.squaredDistanceTo(Vec3d.ofCenter(pos))));

        // Multiple placements per tick. Surround is reactionary: the player is
        // already taking damage while the shell goes up, and one block per tick
        // meant an eight-block ring took eight ticks to close.
        int budget = Math.max(1, (int) Math.round(blocksPerTick.value()));
        int placed = 0;
        for (BlockPos pos : plan) {
            if (!Blocks.isReplaceable(pos)) {
                continue;
            }
            if (eye.squaredDistanceTo(Vec3d.ofCenter(pos)) > reachSq) {
                continue;
            }
            // Never place inside our own body.
            if (pos.equals(feet) || pos.equals(feet.up())) {
                continue;
            }
            if (Blocks.placeAt(pos, rotate.value())) {
                if (++placed >= budget) {
                    break;
                }
            }
        }
        if (placed > 0) {
            timer.reset();
            return;
        }
        if (autoDisable.value()) {
            setEnabled(false);
        }
    }

    private List<BlockPos> plan(BlockPos feet) {
        List<BlockPos> plan = new ArrayList<>(30);
        plan.addAll(ring(feet));
        plan.addAll(ring(feet.up()));
        if (roof.value()) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    plan.add(feet.add(dx, 2, dz));
                }
            }
        }
        if (below.value()) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dz == 0) {
                        continue;
                    }
                    plan.add(feet.add(dx, -1, dz));
                }
            }
        }
        return plan;
    }

    private List<BlockPos> ring(BlockPos feet) {
        List<BlockPos> out = new ArrayList<>(8);
        out.add(feet.north());
        out.add(feet.south());
        out.add(feet.east());
        out.add(feet.west());
        out.add(feet.north().east());
        out.add(feet.north().west());
        out.add(feet.south().east());
        out.add(feet.south().west());
        return out;
    }

    @Override
    public String suffix() {
        return roof.value() ? "2+roof" : "2";
    }
}
