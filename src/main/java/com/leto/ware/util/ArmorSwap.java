package com.leto.ware.util;

import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.SlotActionType;

/**
 * Chest-slot switching for the mace module.
 *
 * Clicking the armour slot is the only reliable way to move armour: the server
 * owns that slot, so a local inventory write is reverted on the next tick. The
 * calls are spread over ticks by the caller - two clicks in one tick desync the
 * screen handler and the item lands in the cursor stack.
 */
public final class ArmorSwap {

    private ArmorSwap() {
    }

    /** Screen handler slot index of the chest armour piece. */
    private static final int CHEST_SLOT = 6;
    private static final int HOTBAR_HANDLER_START = 36;
    private static final int MAIN_HANDLER_START = 9;

    private static net.minecraft.client.MinecraftClient mc() {
        return net.minecraft.client.MinecraftClient.getInstance();
    }

    public static boolean wearing(ItemStack item) {
        if (mc().player == null) {
            return false;
        }
        return mc().player.getEquippedStack(EquipmentSlot.CHEST).isOf(item.getItem());
    }

    public static boolean wearingElytra() {
        return wearing(new ItemStack(Items.ELYTRA));
    }

    public static boolean hasElytra() {
        return findInInventory(Items.ELYTRA) >= 0 || wearingElytra();
    }

    /** Best chestplate in the inventory, or null. */
    public static net.minecraft.item.Item bestChestplate() {
        for (net.minecraft.item.Item item : new net.minecraft.item.Item[]{
                Items.NETHERITE_CHESTPLATE, Items.DIAMOND_CHESTPLATE,
                Items.IRON_CHESTPLATE, Items.GOLDEN_CHESTPLATE,
                Items.CHAINMAIL_CHESTPLATE, Items.LEATHER_CHESTPLATE}) {
            if (wearing(new ItemStack(item)) || findInInventory(item) >= 0) {
                return item;
            }
        }
        return null;
    }

    /**
     * Equips the wanted chest item, one click per call.
     *
     * @return true when the item is already worn
     */
    public static boolean equip(net.minecraft.item.Item item) {
        var player = mc().player;
        if (player == null || mc().interactionManager == null || item == null) {
            return false;
        }
        if (player.getEquippedStack(EquipmentSlot.CHEST).isOf(item)) {
            return true;
        }
        int syncId = player.playerScreenHandler.syncId;
        int hotbar = findHotbar(item);
        if (hotbar >= 0) {
            mc().interactionManager.clickSlot(syncId, CHEST_SLOT, hotbar, SlotActionType.SWAP, player);
            return false;
        }
        int main = findMain(item);
        if (main >= 0) {
            // Move it into the last hotbar slot first; the swap happens next tick.
            mc().interactionManager.clickSlot(syncId, MAIN_HANDLER_START + main, 8,
                    SlotActionType.SWAP, player);
        }
        return false;
    }

    private static int findHotbar(net.minecraft.item.Item item) {
        for (int slot = 0; slot < 9; slot++) {
            if (mc().player.getInventory().getStack(slot).isOf(item)) {
                return slot;
            }
        }
        return -1;
    }

    private static int findMain(net.minecraft.item.Item item) {
        for (int slot = 9; slot < 36; slot++) {
            if (mc().player.getInventory().getStack(slot).isOf(item)) {
                return slot - MAIN_HANDLER_START;
            }
        }
        return -1;
    }

    private static int findInInventory(net.minecraft.item.Item item) {
        if (mc().player == null) {
            return -1;
        }
        for (int slot = 0; slot < 36; slot++) {
            if (mc().player.getInventory().getStack(slot).isOf(item)) {
                return slot;
            }
        }
        return -1;
    }

    /** Handler slot for a hotbar index, for direct swaps. */
    public static int hotbarHandlerSlot(int hotbar) {
        return HOTBAR_HANDLER_START + hotbar;
    }
}
