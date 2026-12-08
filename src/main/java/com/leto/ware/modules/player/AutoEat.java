package com.leto.ware.modules.player;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.EnumSetting;
import com.leto.ware.setting.NumberSetting;
import net.minecraft.item.ItemStack;

public class AutoEat extends Module {

    private enum Refill {First, Best, Closest}

    private final NumberSetting hunger = number("Hunger", "Eat below this food level.", 16, 1, 20, 1);
    private final NumberSetting health = number("Health", "Also eat below this health.", 8.0, 1.0, 20.0, 0.5);
    private final NumberSetting delay = number("Delay", "Ticks between eats.", 25, 5, 100, 1, "t");

    private final EnumSetting<Refill> selection = mode("Priority", "Which slot wins.", Refill.Best);
    private final BoolSetting offhand = bool("Offhand", "Allow offhand eating.", true);
    private final BoolSetting switchBack = bool("Switch back", "Restore the hotbar slot.", true);
    private final BoolSetting stopAtFull = bool("Stop at full", "Stop when the hunger bar is full.", true);

    private int previousSlot = -1;

    public AutoEat() {
        super("AutoEat", "Eats when hungry.", Category.PLAYER);
    }

    @Override
    public void onTick() {
        if (!inGame() || mc.currentScreen != null) {
            return;
        }
        int food = mc.player.getHungerManager().getFoodLevel();
        boolean hungry = food <= hunger.value();
        if (!hungry && stopAtFull.value()) {
            release();
            return;
        }
        if (!hungry && mc.player.getHealth() > health.value()) {
            release();
            return;
        }
        int slot = findFood();
        if (slot == -1) {
            return;
        }
        if (previousSlot == -1) {
            previousSlot = mc.player.getInventory().getSelectedSlot();
        }
        mc.player.getInventory().setSelectedSlot(slot);
        mc.options.useKey.setPressed(true);
        if (mc.player.getItemUseTime() >= delay.intValue() && mc.player.getHungerManager().getFoodLevel() >= 20) {
            release();
        }
    }

    private int findFood() {
        int best = -1;
        int bestScore = Integer.MIN_VALUE;
        for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = mc.player.getInventory().getStack(slot);
            if (!stack.contains(net.minecraft.component.DataComponentTypes.FOOD)) {
                continue;
            }
            int score = switch (selection.get()) {
                case First -> 100 - slot;
                case Best -> stack.get(net.minecraft.component.DataComponentTypes.FOOD).nutrition();
                case Closest -> -(Math.abs(slot - mc.player.getInventory().getSelectedSlot()));
            };
            if (score > bestScore) {
                bestScore = score;
                best = slot;
            }
        }
        return best;
    }

    private void release() {
        mc.options.useKey.setPressed(false);
        if (previousSlot != -1 && mc.player != null) {
            mc.player.getInventory().setSelectedSlot(previousSlot);
            previousSlot = -1;
        }
    }

    @Override
    public void onDisable() {
        release();
    }
}
