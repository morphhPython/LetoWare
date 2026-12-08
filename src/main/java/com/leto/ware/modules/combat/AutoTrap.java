package com.leto.ware.modules.combat;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.MultiSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.util.Blocks;
import com.leto.ware.util.Timer;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.Items;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Seals a target into a 3x3x3 shell.
 *
 * Four layers, in build order: the ring at feet level, the ring at head level,
 * the 3x3 roof, then the 3x3 floor. Each layer is only reachable once the one
 * below it exists, so the order is not cosmetic - placing the roof first leaves
 * the head ring with no face to click. Any block in the hotbar is accepted; the
 * obsidian preference is only a preference.
 */
public class AutoTrap extends Module {

    private final MultiSetting<Target> targets = multi("Targets", "Who to trap.", Target.PLAYERS);
    private final NumberSetting range = number("Range", "Target search radius.", 5.0, 2.0, 8.0, 0.1);
    private final NumberSetting placeRange = number("Place range", "Block placement reach.", 4.5, 2.0, 6.0, 0.05);
    private final NumberSetting delay = number("Delay", "Ticks between placements.", 1, 0, 20, 1, "t");
    private final NumberSetting blocksPerTick = number("Blocks", "Placements per tick.", 2, 1, 6, 1);

    private final BoolSetting anyBlock = bool("Any block", "Use whatever block is in the hotbar.", true);
    private final BoolSetting roof = bool("Roof", "Close the top.", true);
    private final BoolSetting floor = bool("Floor", "Seal under the target.", false);
    private final BoolSetting rotate = bool("Rotate", "Send look packets while placing.", true);
    private final BoolSetting autoDisable = bool("Auto disable", "Turn off once the target is sealed.", false);

    private final Timer timer = new Timer();

    public AutoTrap() {
        super("AutoTrap", "Boxes a target in with any block.", Category.COMBAT);
    }

    @Override
    public void onTick() {
        if (!inGame() || mc.currentScreen != null || mc.player.isDead()) {
            return;
        }
        if (!timer.passed(Timer.ticks(delay.value()))) {
            return;
        }
        LivingEntity target = CombatUtil.best(targets, range.value(), 360, false);
        if (target == null) {
            return;
        }
        int slot = pickBlock();
        if (slot == -1) {
            return;
        }
        Blocks.swapTo(slot);

        BlockPos feet = target.getBlockPos();
        List<BlockPos> plan = plan(feet);
        double reachSq = placeRange.value() * placeRange.value();
        Vec3d eye = mc.player.getEyePos();

        plan.sort(Comparator.comparingDouble(pos -> eye.squaredDistanceTo(Vec3d.ofCenter(pos))));
        // The server accepts more than one placement packet per tick; the old
        // version placed a single block and returned, so a ring took eight ticks
        // to close and the target always walked out of the half-built shell.
        int budget = Math.max(1, (int) Math.round(blocksPerTick.value()));
        int placed = 0;
        for (BlockPos pos : plan) {
            if (!Blocks.isReplaceable(pos)) {
                continue;
            }
            if (eye.squaredDistanceTo(Vec3d.ofCenter(pos)) > reachSq) {
                continue;
            }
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

    /** The 3x3x3 shell around the target, in the order it has to be built. */
    private List<BlockPos> plan(BlockPos feet) {
        List<BlockPos> plan = new ArrayList<>(34);
        // feet ring
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) {
                    continue;
                }
                plan.add(feet.add(dx, 0, dz));
            }
        }
        // head ring
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) {
                    continue;
                }
                plan.add(feet.add(dx, 1, dz));
            }
        }
        if (roof.value()) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    plan.add(feet.add(dx, 2, dz));
                }
            }
        }
        if (floor.value()) {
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

    private int pickBlock() {
        int slot = Blocks.findSlot(Items.OBSIDIAN);
        if (slot == -1) {
            slot = Blocks.findSlot(Items.CRYING_OBSIDIAN);
        }
        if (slot == -1 && anyBlock.value()) {
            slot = Blocks.findBlockSlot();
        }
        return slot;
    }

    @Override
    public String suffix() {
        return floor.value() && roof.value() ? "3x3x3" : "3x3";
    }
}
