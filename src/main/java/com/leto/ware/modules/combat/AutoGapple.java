package com.leto.ware.modules.combat;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.util.Packets;
import com.leto.ware.util.Timer;
import net.minecraft.item.Items;

/**
 * Eats a golden apple when hurt.
 *
 * The old version sent a single use packet and switched back two ticks later.
 * Eating is a held interaction: the server only counts it after ~32 ticks of
 * continuous use, so a one-shot packet always failed. This version holds the use
 * key down until the item actually leaves the hand and only then restores the
 * slot.
 */
public class AutoGapple extends Module {

    private final NumberSetting health = number("Health", "Eat below this health.", 14.0, 1.0, 20.0, 0.5);
    private final NumberSetting delay = number("Delay", "Ticks between apples.", 30, 1, 100, 1, "t");
    private final BoolSetting gap = bool("Enchanted", "Prefer the enchanted golden apple.", true);
    private final BoolSetting onlyWhenHit = bool("On hit only", "Eat only after taking damage.", true);
    private final BoolSetting switchBack = bool("Switch back", "Restore the hotbar slot.", true);

    private final Timer timer = new Timer();
    private float lastHealth = 20f;
    private int restoreSlot = -1;
    private boolean eating;
    private int eatTicks;

    public AutoGapple() {
        super("AutoGapple", "Eats golden apples under pressure.", Category.COMBAT);
    }

    @Override
    public void onTick() {
        if (!inGame() || mc.currentScreen != null) {
            stopEat();
            return;
        }
        // A held eat: keep the key down until the apple is gone.
        if (eating) {
            if (mc.player.isUsingItem() || eatTicks < 6) {
                eatTicks++;
                mc.options.useKey.setPressed(true);
                return;
            }
            stopEat();
            timer.reset();
            return;
        }

        float currentHealth = mc.player.getHealth();
        boolean tookDamage = currentHealth < lastHealth;
        lastHealth = currentHealth;

        if (currentHealth > health.value()) {
            return;
        }
        if (onlyWhenHit.value() && !tookDamage) {
            return;
        }
        if (!timer.passed(Timer.ticks(delay.value()))) {
            return;
        }
        int slot = gap.value() ? find(Items.ENCHANTED_GOLDEN_APPLE) : -1;
        if (slot == -1) {
            slot = find(Items.GOLDEN_APPLE);
        }
        if (slot == -1) {
            return;
        }
        int previous = mc.player.getInventory().getSelectedSlot();
        Packets.selectSlot(slot);
        restoreSlot = switchBack.value() && previous != slot ? previous : -1;
        eating = true;
        eatTicks = 0;
        mc.options.useKey.setPressed(true);
    }

    private void stopEat() {
        if (eating) {
            mc.options.useKey.setPressed(false);
            eating = false;
        }
        if (restoreSlot >= 0) {
            Packets.selectSlot(restoreSlot);
            restoreSlot = -1;
        }
    }

    @Override
    public void onDisable() {
        stopEat();
    }

    private int find(net.minecraft.item.Item item) {
        for (int slot = 0; slot < 9; slot++) {
            if (mc.player.getInventory().getStack(slot).isOf(item)) {
                return slot;
            }
        }
        return -1;
    }

    @Override
    public String suffix() {
        return eating ? "eating" : "";
    }
}
