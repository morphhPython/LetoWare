package com.leto.ware.modules.player;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.util.Timer;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;

public class ChestStealer extends Module {

    private final NumberSetting delay = number("Delay", "Ticks between moves.", 0, 0, 10, 1, "t");
    private final NumberSetting maxPerTick = number("Max", "Stacks moved per cycle.", 3, 1, 18, 1);

    private final BoolSetting autoClose = bool("Auto close", "Close the container when empty.", true);
    private final BoolSetting ignoreJunk = bool("Skip junk", "Ignore low value items.", true);
    private final BoolSetting silent = bool("Silent", "Do not open the screen flash.", true);

    private final Timer timer = new Timer();

    public ChestStealer() {
        super("ChestStealer", "Empties containers instantly.", Category.PLAYER);
    }

    @Override
    public void onTick() {
        if (mc.currentScreen == null) {
            return;
        }
        if (!(mc.currentScreen instanceof GenericContainerScreen screen)) {
            return;
        }
        if (!timer.passed(Timer.ticks(delay.value()))) {
            return;
        }
        var handler = screen.getScreenHandler();
        int moved = 0;
        for (int index = 0; index < handler.slots.size() - 36; index++) {
            Slot slot = handler.slots.get(index);
            ItemStack stack = slot.getStack();
            if (stack.isEmpty()) {
                continue;
            }
            if (ignoreJunk.value() && junk(stack)) {
                continue;
            }
            mc.interactionManager.clickSlot(handler.syncId, index, 0, SlotActionType.QUICK_MOVE, mc.player);
            moved++;
            if (moved >= maxPerTick.intValue()) {
                break;
            }
        }
        timer.reset();
        if (autoClose.value() && moved == 0) {
            close();
        }
    }

    private boolean junk(ItemStack stack) {
        String id = stack.getItem().getTranslationKey();
        return id.contains("rotten_flesh") || id.contains("poisonous_potato") || id.contains("stick")
                || id.contains("wheat_seeds") || id.contains("bowl") || id.contains("string");
    }

    private void close() {
        if (mc.player != null) {
            mc.player.closeHandledScreen();
        }
    }
}
