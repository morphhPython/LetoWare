package com.leto.ware.modules.combat;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.setting.Setting;
import com.leto.ware.util.PlayerUtil;
import com.leto.ware.util.Timer;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

public class AutoTotem extends Module {

    private final NumberSetting delay = number("Delay", "Ticks between swaps.", 1, 0, 20, 1, "t");
    private final BoolSetting onlyWhenLow = bool("Only when low", "Swap only below the health threshold.", false);
    private final NumberSetting health = number("Health", "Health threshold in half hearts.", 8.0, 1.0, 20.0, 0.5)
            .<NumberSetting>visibleIf(() -> onlyWhenLow.value());
    private final BoolSetting offhand = bool("Offhand", "Keep the totem in the offhand.", true);
    private final BoolSetting refill = bool("Refill", "Move a new totem from the inventory.", true);

    private final Timer timer = new Timer();

    public AutoTotem() {
        super("AutoTotem", "Keeps a totem of undying in the offhand.", Category.COMBAT);
    }

    @Override
    public String suffix() {
        return String.valueOf(PlayerUtil.countItem(Items.TOTEM_OF_UNDYING));
    }

    @Override
    public void onTick() {
        if (!inGame() || mc.currentScreen != null || !timer.passed(Timer.ticks(delay.value()))) {
            return;
        }
        if (onlyWhenLow.value() && mc.player.getHealth() > health.value()) {
            return;
        }
        ItemStack offhandStack = mc.player.getOffHandStack();
        if (offhandStack.isOf(Items.TOTEM_OF_UNDYING)) {
            return;
        }
        if (!refill.value()) {
            return;
        }
        int totemSlot = findTotem();
        if (totemSlot == -1) {
            return;
        }
        if (offhand.value()) {
            // 40 is the offhand slot in the player screen handler.
            mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, totemSlot, 40,
                    net.minecraft.screen.slot.SlotActionType.SWAP, mc.player);
            timer.reset();
        }
    }

    private int findTotem() {
        for (int slot = 0; slot < 36; slot++) {
            if (mc.player.getInventory().getStack(slot).isOf(Items.TOTEM_OF_UNDYING)) {
                return slot < 9 ? slot + 36 : slot;
            }
        }
        return -1;
    }

    public boolean hasTotemInOffhand() {
        return mc.player != null && mc.player.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING);
    }
}
