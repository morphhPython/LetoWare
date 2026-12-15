package com.leto.ware.modules.misc;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.setting.StringSetting;
import com.leto.ware.util.Timer;
import net.minecraft.client.gui.screen.ingame.AnvilScreen;
import net.minecraft.client.gui.screen.ingame.GrindstoneScreen;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.screen.AnvilScreenHandler;
import net.minecraft.screen.GrindstoneScreenHandler;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;

import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Re-enchants gear to a chosen enchantment set.
 *
 * <p>Two halves, because the game has two and neither is enough alone:
 *
 * <ul>
 *   <li>grindstone strips every non-curse enchantment from the item;</li>
 *   <li>anvil applies enchanted books for the wanted ids, one book per pass.</li>
 * </ul>
 *
 * The module only acts inside an open grindstone or anvil - it never opens the
 * screen, never moves the item out of the container, and never clicks an output
 * it cannot afford. Ids are written without the {@code minecraft:} prefix.
 */
public class AutoEnchant extends Module {

    private final StringSetting enchants = string("Enchants",
            "Wanted ids, comma separated. e.g. sharpness,mending,unbreaking",
            "sharpness,mending,unbreaking");
    private final NumberSetting delay = number("Delay", "Ticks between clicks.", 4, 1, 20, 1, "t");

    private final BoolSetting strip = bool("Strip", "Grindstone unwanted enchantments first.", true);
    private final BoolSetting apply = bool("Apply books", "Anvil books for the wanted ids.", true);
    private final BoolSetting curses = bool("Keep curses", "Do not count curses as unwanted.", true);

    private final Timer timer = new Timer();

    public AutoEnchant() {
        super("AutoEnchant", "Strips unwanted enchantments and applies chosen books.", Category.MISC);
    }

    @Override
    public void onDisable() {
        timer.reset();
    }

    @Override
    public void onTick() {
        if (!inGame() || mc.currentScreen == null || mc.interactionManager == null) {
            return;
        }
        if (!timer.passed(Timer.ticks(delay.value()))) {
            return;
        }
        ScreenHandler handler = mc.player.currentScreenHandler;
        if (mc.currentScreen instanceof GrindstoneScreen && strip.value()
                && handler instanceof GrindstoneScreenHandler) {
            if (grindstone(handler)) {
                timer.reset();
            }
        } else if (mc.currentScreen instanceof AnvilScreen && apply.value()
                && handler instanceof AnvilScreenHandler) {
            if (anvil(handler)) {
                timer.reset();
            }
        }
    }

    private boolean grindstone(ScreenHandler handler) {
        ItemStack input = handler.getSlot(0).getStack();
        ItemStack output = handler.getSlot(2).getStack();

        if (!output.isEmpty()) {
            click(handler, 2, SlotActionType.QUICK_MOVE);
            return true;
        }
        if (!input.isEmpty()) {
            return false;
        }
        int slot = findInventory(handler, this::shouldStrip);
        if (slot < 0) {
            return false;
        }
        click(handler, slot, SlotActionType.QUICK_MOVE);
        return true;
    }

    private boolean anvil(ScreenHandler handler) {
        ItemStack input = handler.getSlot(0).getStack();
        ItemStack book = handler.getSlot(1).getStack();
        ItemStack output = handler.getSlot(2).getStack();

        if (!output.isEmpty()) {
            AnvilScreenHandler anvil = (AnvilScreenHandler) handler;
            if (anvil.getLevelCost() > mc.player.experienceLevel) {
                return false;
            }
            click(handler, 2, SlotActionType.QUICK_MOVE);
            return true;
        }
        if (input.isEmpty()) {
            int slot = findInventory(handler, this::needsWanted);
            if (slot < 0) {
                return false;
            }
            click(handler, slot, SlotActionType.QUICK_MOVE);
            return true;
        }
        if (book.isEmpty()) {
            Set<String> missing = missingWanted(input);
            int slot = findInventory(handler, stack -> isBookFor(stack, missing));
            if (slot < 0) {
                return false;
            }
            click(handler, slot, SlotActionType.QUICK_MOVE);
            return true;
        }
        return false;
    }

    private void click(ScreenHandler handler, int slot, SlotActionType type) {
        mc.interactionManager.clickSlot(handler.syncId, slot, 0, type, mc.player);
    }

    private int findInventory(ScreenHandler handler, java.util.function.Predicate<ItemStack> filter) {
        for (int i = 0; i < handler.slots.size(); i++) {
            Slot slot = handler.slots.get(i);
            if (slot.inventory != mc.player.getInventory()) {
                continue;
            }
            ItemStack stack = slot.getStack();
            if (!stack.isEmpty() && filter.test(stack)) {
                return i;
            }
        }
        return -1;
    }

    // ------------------------------------------------------------------ rules

    private Set<String> wantedIds() {
        Set<String> ids = new LinkedHashSet<>();
        String raw = enchants.get();
        if (raw == null) {
            return ids;
        }
        for (String part : raw.split(",")) {
            String id = part.trim().toLowerCase(Locale.ROOT);
            if (id.isEmpty()) {
                continue;
            }
            if (id.contains(":")) {
                id = id.substring(id.indexOf(':') + 1);
            }
            ids.add(id);
        }
        return ids;
    }

    private static Set<String> idsOn(ItemStack stack) {
        Set<String> ids = new LinkedHashSet<>();
        if (stack.isEmpty()) {
            return ids;
        }
        for (RegistryEntry<Enchantment> entry : EnchantmentHelper.getEnchantments(stack).getEnchantments()) {
            entry.getKey().ifPresent(key -> ids.add(key.getValue().getPath()));
        }
        return ids;
    }

    private boolean isCurse(RegistryEntry<Enchantment> entry) {
        return entry.getKey().map(key -> key.getValue().getPath().startsWith("curse_")).orElse(false);
    }

    /** Item has a wanted id missing from the set configured. */
    private boolean needsWanted(ItemStack stack) {
        if (stack.isEmpty() || !(stack.hasEnchantments() || stack.isDamageable())) {
            return false;
        }
        Set<String> have = idsOn(stack);
        for (String id : wantedIds()) {
            if (!have.contains(id)) {
                return true;
            }
        }
        return false;
    }

    /** Grindstone removes everything non-curse, so strip only when extras exist. */
    private boolean shouldStrip(ItemStack stack) {
        if (stack.isEmpty() || !stack.hasEnchantments()) {
            return false;
        }
        Set<String> wanted = wantedIds();
        for (RegistryEntry<Enchantment> entry : EnchantmentHelper.getEnchantments(stack).getEnchantments()) {
            String path = entry.getKey().map(key -> key.getValue().getPath()).orElse("");
            if (path.isEmpty()) {
                continue;
            }
            if (curses.value() && isCurse(entry)) {
                continue;
            }
            if (!wanted.contains(path)) {
                return true;
            }
        }
        return false;
    }

    private Set<String> missingWanted(ItemStack stack) {
        Set<String> have = idsOn(stack);
        Set<String> missing = new LinkedHashSet<>(wantedIds());
        missing.removeAll(have);
        return missing;
    }

    private boolean isBookFor(ItemStack stack, Set<String> missing) {
        if (stack.isEmpty() || missing.isEmpty() || !stack.isOf(Items.ENCHANTED_BOOK)) {
            return false;
        }
        for (RegistryEntry<Enchantment> entry : EnchantmentHelper.getEnchantments(stack).getEnchantments()) {
            String path = entry.getKey().map(key -> key.getValue().getPath()).orElse("");
            if (missing.contains(path)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public String suffix() {
        return wantedIds().size() + "";
    }
}
