package com.leto.ware.modules.player;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;
import net.minecraft.block.BlockState;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.math.BlockPos;

public class AutoTool extends Module {

    private final NumberSetting switchBack = number("Switch back", "Ticks before restoring the slot.", 40, 0, 200, 5, "t");
    private final BoolSetting preferSilk = bool("Prefer silk", "Prefer silk touch on ores.", false);
    private final BoolSetting onlyOres = bool("Only ores", "Work only on ore blocks.", false);
    private final BoolSetting swords = bool("Swords", "Allow swords for instant-break blocks.", false);

    private int previousSlot = -1;
    private long switchTime;

    public AutoTool() {
        super("AutoTool", "Picks the best tool for the block in front.", Category.PLAYER);
    }

    @Override
    public void onTick() {
        if (!inGame() || mc.currentScreen != null) {
            return;
        }
        boolean breaking = mc.options.attackKey.isPressed()
                && mc.crosshairTarget instanceof net.minecraft.util.hit.BlockHitResult;
        if (!breaking) {
            restore();
            return;
        }
        BlockPos pos = ((net.minecraft.util.hit.BlockHitResult) mc.crosshairTarget).getBlockPos();
        BlockState state = mc.world.getBlockState(pos);
        if (state.isAir()) {
            return;
        }
        if (onlyOres.value() && !state.getBlock().getTranslationKey().contains("ore")) {
            return;
        }

        int best = -1;
        float bestSpeed = 1.0f;
        for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = mc.player.getInventory().getStack(slot);
            float speed = stack.getMiningSpeedMultiplier(state);
            if (speed > bestSpeed) {
                bestSpeed = speed;
                best = slot;
            }
        }
        if (best == -1) {
            return;
        }
        if (previousSlot == -1) {
            previousSlot = mc.player.getInventory().getSelectedSlot();
            switchTime = System.currentTimeMillis();
        }
        mc.player.getInventory().setSelectedSlot(best);
    }

    private void restore() {
        if (previousSlot == -1) {
            return;
        }
        if (System.currentTimeMillis() - switchTime > switchBack.value() * 50L) {
            mc.player.getInventory().setSelectedSlot(previousSlot);
            previousSlot = -1;
        }
    }

    @Override
    public void onDisable() {
        restore();
        previousSlot = -1;
    }
}
