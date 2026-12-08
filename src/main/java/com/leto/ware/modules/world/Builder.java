package com.leto.ware.modules.world;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.util.Blocks;
import com.leto.ware.util.Timer;
import net.minecraft.util.math.BlockPos;

/** Places a wall or bridge along the facing direction. */
public class Builder extends Module {

    private final NumberSetting delay = number("Delay", "Ticks between placements.", 1, 0, 10, 1, "t");
    private final NumberSetting length = number("Length", "Blocks placed per cycle.", 1, 1, 5, 1);

    private final BoolSetting bridge = bool("Bridge", "Bridge in front of you.", true);
    private final BoolSetting wall = bool("Wall", "Build a two high wall.", false);
    private final BoolSetting down = bool("Down", "Include the block below.", true);
    private final BoolSetting rotate = bool("Rotate", "Send rotations.", true);

    private final Timer timer = new Timer();

    public Builder() {
        super("Builder", "Automated bridging and walling.", Category.WORLD);
    }

    @Override
    public void onTick() {
        if (!inGame() || mc.currentScreen != null || !timer.passed(Timer.ticks(delay.value()))) {
            return;
        }
        int slot = Blocks.findBlockSlot();
        if (slot == -1) {
            return;
        }
        Blocks.swapTo(slot);
        var direction = mc.player.getHorizontalFacing();
        BlockPos front = mc.player.getBlockPos().offset(direction);

        int placed = 0;
        if (bridge.value()) {
            BlockPos target = front.down();
            if (Blocks.isReplaceable(target) && Blocks.solid(target.down())) {
                Blocks.placeOn(target.down(), rotate.value());
                placed++;
            }
        }
        if (wall.value() && placed < length.intValue()) {
            for (int y = 0; y < 2; y++) {
                BlockPos target = front.up(y);
                if (Blocks.isReplaceable(target)) {
                    Blocks.placeOn(target.down(), rotate.value());
                    placed++;
                    if (placed >= length.intValue()) {
                        break;
                    }
                }
            }
        }
        if (down.value() && placed == 0) {
            BlockPos target = mc.player.getBlockPos().down();
            if (Blocks.isReplaceable(target)) {
                Blocks.placeOn(target.down(), rotate.value());
                placed++;
            }
        }
        if (placed > 0) {
            timer.reset();
        }
    }
}
