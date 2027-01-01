package com.leto.ware.modules.combat;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.EnumSetting;
import com.leto.ware.setting.KeySetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.util.Packets;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket;

/**
 * Two-item offhand swap on a dedicated key, built on the FunTime/Grim click
 * bypass posted by oblamovvv (April 2026).
 *
 * <p>The swap never touches the hotbar: the picked stack is carried through
 * the cursor into the offhand slot (45 in the player screen handler) and the
 * displaced stack is dropped back where the new one came from. Sprint is
 * stopped before the click sequence and restarted after it, because Polar's
 * interaction check reads inventory clicks during a sprint tick as impossible.
 *
 * <p>The trigger is polled instead of using the module bind so the module can
 * stay enabled for a whole session and alternate the two items per tap.
 */
public class AutoSwap extends Module {

    public enum Choice {
        GoldenApple,
        EnchantedApple,
        Shield,
        Totem,
        Ball,
        Pearl
    }

    private final EnumSetting<Choice> first = mode("First item", "Item loaded on odd presses.", Choice.GoldenApple);
    private final EnumSetting<Choice> second = mode("Second item", "Item loaded on even presses.", Choice.Shield);
    private final KeySetting swapKey = key("Swap key", "Key that triggers the next swap.");
    private final NumberSetting cooldown = number("Cooldown", "Minimum ms between swaps.", 300, 100, 1500, 25, "ms");
    private final BoolSetting enchantedTotem = bool("Enchanted totem",
            "Only swap in a totem that carries enchantments.", false);
    private final BoolSetting announce = bool("Announce", "Print the swapped item in chat.", false);

    private boolean wasDown;
    private boolean useFirst = true;
    private long lastSwap;

    public AutoSwap() {
        super("AutoSwap", "Alternates two support items in the offhand on a key.", Category.COMBAT);
    }

    @Override
    public void onDisable() {
        wasDown = false;
    }

    private Item itemFor(Choice choice) {
        return switch (choice) {
            case GoldenApple -> Items.GOLDEN_APPLE;
            case EnchantedApple -> Items.ENCHANTED_GOLDEN_APPLE;
            case Shield -> Items.SHIELD;
            case Totem -> Items.TOTEM_OF_UNDYING;
            case Ball -> Items.PLAYER_HEAD;
            case Pearl -> Items.ENDER_PEARL;
        };
    }

    /** Inventory index (0..35) of the requested item, or -1. */
    private int find(Choice choice) {
        Item item = itemFor(choice);
        for (int i = 0; i < 36; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (!stack.isOf(item)) {
                continue;
            }
            if (choice == Choice.Totem && enchantedTotem.value() && !stack.hasEnchantments()) {
                continue;
            }
            return i;
        }
        return -1;
    }

    /** Hotbar indices shift by 36 in the player screen handler. */
    private static int screenSlot(int inventoryIndex) {
        return inventoryIndex < 9 ? inventoryIndex + 36 : inventoryIndex;
    }

    private void swapIn(Choice choice) {
        ItemStack offhand = mc.player.getOffHandStack();
        if (offhand.isOf(itemFor(choice))
                && (choice != Choice.Totem || !enchantedTotem.value() || offhand.hasEnchantments())) {
            // Already in the offhand: keep the alternating order but skip the
            // three clicks, which would end up back where they started.
            useFirst = !useFirst;
            return;
        }
        int slot = find(choice);
        if (slot < 0) {
            if (announce.value()) {
                mc.player.sendMessage(net.minecraft.text.Text.literal(
                        "§7[Leto]§r no " + choice + " in the inventory"), false);
            }
            return;
        }
        int syncId = mc.player.playerScreenHandler.syncId;
        boolean sprinting = mc.player.isSprinting();
        if (sprinting) {
            Packets.send(new ClientCommandC2SPacket(mc.player, ClientCommandC2SPacket.Mode.STOP_SPRINTING));
        }
        mc.interactionManager.clickSlot(syncId, screenSlot(slot), 0,
                net.minecraft.screen.slot.SlotActionType.PICKUP, mc.player);
        mc.interactionManager.clickSlot(syncId, 45, 0,
                net.minecraft.screen.slot.SlotActionType.PICKUP, mc.player);
        mc.interactionManager.clickSlot(syncId, screenSlot(slot), 0,
                net.minecraft.screen.slot.SlotActionType.PICKUP, mc.player);
        if (sprinting) {
            Packets.send(new ClientCommandC2SPacket(mc.player, ClientCommandC2SPacket.Mode.START_SPRINTING));
        }
        lastSwap = System.currentTimeMillis();
        useFirst = !useFirst;
        if (announce.value()) {
            mc.player.sendMessage(net.minecraft.text.Text.literal(
                    "§7[Leto]§r swapped in §a" + choice), false);
        }
    }

    @Override
    public void onTick() {
        if (!inGame() || mc.player == null || mc.interactionManager == null
                || mc.currentScreen != null || swapKey.key() == org.lwjgl.glfw.GLFW.GLFW_KEY_UNKNOWN) {
            wasDown = false;
            return;
        }
        boolean down = swapKey.isDown();
        if (down && !wasDown && System.currentTimeMillis() - lastSwap >= cooldown.value()) {
            Choice choice = useFirst ? first.get() : second.get();
            swapIn(choice);
        }
        wasDown = down;
    }

    @Override
    public String suffix() {
        return useFirst ? first.get().name() : second.get().name();
    }
}
