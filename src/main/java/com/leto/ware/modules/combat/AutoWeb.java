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

/**
 * Drops cobweb on the target's feet. Webs are the cheapest hold in the game:
 * no damage, no armour check, and movement in a web is slow enough that a
 * reach or a crystal lands far more often than against a strafing player.
 *
 * The placement targets the block the player is standing in and the one above
 * the head only when "Stack" is on - a web directly overhead is what stops a
 * jump, but it also hides the target's own head from the client's hitbox.
 */
public class AutoWeb extends Module {

    private final MultiSetting<Target> targets = multi("Targets", "Who to web.", Target.PLAYERS);
    private final NumberSetting range = number("Range", "Target search radius.", 5.0, 2.0, 8.0, 0.1);
    private final NumberSetting placeRange = number("Place range", "Block placement reach.", 4.5, 2.0, 6.0, 0.05);
    private final NumberSetting delay = number("Delay", "Ticks between placements.", 2, 0, 20, 1, "t");

    private final BoolSetting stack = bool("Stack", "Also web the block above the head.", false);
    private final BoolSetting rotate = bool("Rotate", "Send look packets while placing.", true);
    private final BoolSetting swapBack = bool("Swap back", "Restore the previous slot after placing.", true);

    private final Timer timer = new Timer();
    private int previousSlot = -1;

    public AutoWeb() {
        super("AutoWeb", "Places cobweb on the target.", Category.COMBAT);
    }

    @Override
    public void onTick() {
        if (!inGame() || mc.currentScreen != null || mc.player.isDead()) {
            return;
        }
        LivingEntity target = CombatUtil.best(targets, range.value(), 360, false);
        if (target == null) {
            restore();
            return;
        }
        if (!timer.passed(Timer.ticks(delay.value()))) {
            return;
        }

        int slot = Blocks.findSlot(Items.COBWEB);
        if (slot == -1) {
            restore();
            return;
        }
        if (previousSlot == -1) {
            previousSlot = mc.player.getInventory().getSelectedSlot();
        }
        Blocks.swapTo(slot);

        BlockPos feet = target.getBlockPos();
        double reachSq = placeRange.value() * placeRange.value();
        boolean placed = place(feet, reachSq);
        if (!placed && stack.value()) {
            placed = place(feet.up(2), reachSq);
        }
        if (placed) {
            timer.reset();
            if (swapBack.value()) {
                restore();
            }
        }
    }

    private boolean place(BlockPos pos, double reachSq) {
        if (!Blocks.isReplaceable(pos)) {
            return false;
        }
        if (mc.player.getBlockPos().equals(pos)) {
            return false;
        }
        if (mc.player.getEyePos().squaredDistanceTo(Vec3d.ofCenter(pos)) > reachSq) {
            return false;
        }
        return Blocks.placeAt(pos, rotate.value());
    }

    private void restore() {
        if (previousSlot == -1) {
            return;
        }
        if (mc.player != null) {
            Blocks.swapTo(previousSlot);
        }
        previousSlot = -1;
    }

    @Override
    public void onDisable() {
        restore();
    }
}
