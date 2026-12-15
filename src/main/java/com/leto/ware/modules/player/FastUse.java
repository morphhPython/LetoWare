package com.leto.ware.modules.player;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.util.Packets;
import com.leto.ware.util.Timer;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;

/**
 * Throws experience bottles at a fixed cadence.
 *
 * <p>Scope is the ask: experience bottles only. Every other usable item is
 * ignored, so the module cannot eat a golden apple, drink a potion, or place a
 * block by accident. The bottle itself carries a 10-tick use cooldown in
 * vanilla, so the requested CPS is clamped under that rather than fighting the
 * cooldown manager: firing faster only produces rejected uses and a burst of
 * animations the server throws away.
 *
 * <p>Uses go through {@code ClientPlayerInteractionManager.interactItem}, which
 * is the sequence-correct path. A hand-built packet with sequence 0 is out of
 * order with the server's interaction counter.
 */
public class FastUse extends Module {

    private final NumberSetting cps = number("CPS", "Bottle throws per second.", 6.0, 1.0, 20.0, 0.5);
    private final NumberSetting slotDelay = number("Restore delay", "Ticks before the slot is restored.", 3, 1, 20, 1, "t");

    private final BoolSetting autoSwitch = bool("Auto switch", "Switch to a bottle in the hotbar.", true);
    private final BoolSetting restore = bool("Restore slot", "Return to the slot you were on.", true);
    private final BoolSetting swing = bool("Swing", "Swing the hand while throwing.", true);
    private final BoolSetting onlyHeld = bool("Held only", "Never switch, use only what is in hand.", false);

    private final Timer useTimer = new Timer();

    private int savedSlot = -1;
    private int switchSlot = -1;
    private int restoreIn;

    public FastUse() {
        super("FastUse", "Auto-throws experience bottles.", Category.PLAYER);
    }

    @Override
    public void onDisable() {
        finishRestore();
        savedSlot = -1;
        switchSlot = -1;
        restoreIn = 0;
    }

    private void finishRestore() {
        if (!restore.value() || savedSlot < 0 || mc.player == null) {
            return;
        }
        if (mc.player.getInventory().getSelectedSlot() == switchSlot) {
            Packets.selectSlot(savedSlot);
        }
    }

    private int bottleSlot() {
        for (int slot = 0; slot < 9; slot++) {
            if (mc.player.getInventory().getStack(slot).isOf(Items.EXPERIENCE_BOTTLE)) {
                return slot;
            }
        }
        return -1;
    }

    @Override
    public void onTick() {
        if (!inGame() || mc.currentScreen != null || mc.interactionManager == null) {
            return;
        }
        if (restoreIn > 0 && --restoreIn == 0) {
            finishRestore();
            savedSlot = -1;
            switchSlot = -1;
        }

        long interval = (long) (1000.0 / Math.max(1.0, cps.value()));
        if (!useTimer.passed(interval)) {
            return;
        }

        ItemStack held = mc.player.getMainHandStack();
        int slot = held.isOf(Items.EXPERIENCE_BOTTLE) ? mc.player.getInventory().getSelectedSlot() : -1;
        if (slot < 0) {
            if (onlyHeld.value() || !autoSwitch.value()) {
                return;
            }
            slot = bottleSlot();
            if (slot < 0) {
                return;
            }
            if (savedSlot < 0) {
                savedSlot = mc.player.getInventory().getSelectedSlot();
            }
            switchSlot = slot;
            if (mc.player.getInventory().getSelectedSlot() != slot) {
                Packets.selectSlot(slot);
                restoreIn = (int) slotDelay.value();
                return;
            }
            held = mc.player.getMainHandStack();
            if (!held.isOf(Items.EXPERIENCE_BOTTLE)) {
                return;
            }
        }

        if (mc.player.getItemCooldownManager().isCoolingDown(held)) {
            return;
        }
        if (mc.player.isUsingItem()) {
            mc.interactionManager.stopUsingItem(mc.player);
        }
        mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
        if (swing.value()) {
            mc.player.swingHand(Hand.MAIN_HAND);
        }
        useTimer.reset();
        if (switchSlot >= 0) {
            restoreIn = (int) slotDelay.value();
        }
    }

    @Override
    public String suffix() {
        return String.valueOf((int) Math.round(cps.value()));
    }
}
