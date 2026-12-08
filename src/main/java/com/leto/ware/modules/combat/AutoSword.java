package com.leto.ware.modules.combat;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.util.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.hit.EntityHitResult;

/**
 * Keeps the strongest weapon in hand when a hit is about to land.
 *
 * Switching on the tick a target enters the crosshair is the only version that
 * is not a tell: the item-change packet arrives alongside the attack, which is
 * what a player scrolling mid-fight produces anyway. Holding the slot permanently
 * is also offered, for servers that ignore the packet order.
 */
public class AutoSword extends Module {

    private final NumberSetting scan = number("Scan", "Crosshair distance that triggers the swap.", 3.6, 1.0, 6.0, 0.05);
    private final NumberSetting hold = number("Hold", "Ticks to keep the weapon after the target leaves.", 60, 0, 200, 5, "t");

    private final BoolSetting always = bool("Always", "Hold the best weapon at all times.", false);
    private final BoolSetting swapBack = bool("Swap back", "Return to the previous slot.", true);

    private int previousSlot = -1;
    private long lastSeen;

    public AutoSword() {
        super("AutoSword", "Switches to the best weapon before a hit.", Category.COMBAT);
    }

    @Override
    public void onTick() {
        if (!inGame() || mc.currentScreen != null || mc.player.isDead()) {
            return;
        }
        int best = bestWeaponSlot();
        if (best == -1) {
            restore();
            return;
        }

        boolean engaged = always.value() || crosshairTarget();
        if (engaged) {
            lastSeen = System.currentTimeMillis();
            if (mc.player.getInventory().getSelectedSlot() != best) {
                if (previousSlot == -1) {
                    previousSlot = mc.player.getInventory().getSelectedSlot();
                }
                Blocks.swapTo(best);
            }
            return;
        }

        if (previousSlot != -1 && System.currentTimeMillis() - lastSeen > hold.value() * 50L) {
            restore();
        }
    }

    private boolean crosshairTarget() {
        if (!(mc.crosshairTarget instanceof EntityHitResult hit)) {
            return false;
        }
        Entity entity = hit.getEntity();
        if (!entity.isAlive()) {
            return false;
        }
        return mc.player.distanceTo(entity) <= scan.value();
    }

    /** Highest scoring sword or axe in the hotbar; -1 when the player has none. */
    private int bestWeaponSlot() {
        int best = -1;
        double bestScore = 0;
        for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = mc.player.getInventory().getStack(slot);
            double score = score(stack);
            if (score > bestScore) {
                bestScore = score;
                best = slot;
            }
        }
        return best;
    }

    private static double score(ItemStack stack) {
        if (stack.isEmpty()) {
            return 0;
        }
        if (stack.isOf(Items.MACE)) {
            return 10.5;
        }
        if (stack.isOf(Items.NETHERITE_SWORD)) {
            return 10;
        }
        if (stack.isOf(Items.DIAMOND_SWORD)) {
            return 9;
        }
        if (stack.isOf(Items.IRON_SWORD)) {
            return 8;
        }
        if (stack.isOf(Items.STONE_SWORD)) {
            return 7;
        }
        if (stack.isOf(Items.GOLDEN_SWORD)) {
            return 6;
        }
        if (stack.isOf(Items.WOODEN_SWORD)) {
            return 5;
        }
        if (stack.isOf(Items.NETHERITE_AXE)) {
            return 4.5;
        }
        if (stack.isOf(Items.DIAMOND_AXE)) {
            return 4;
        }
        if (stack.isOf(Items.IRON_AXE)) {
            return 3.5;
        }
        if (stack.isOf(Items.TRIDENT)) {
            return 3.6;
        }
        if (stack.isOf(Items.STONE_AXE) || stack.isOf(Items.GOLDEN_AXE)) {
            return 3;
        }
        if (stack.isOf(Items.WOODEN_AXE)) {
            return 2.5;
        }
        return 0;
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
