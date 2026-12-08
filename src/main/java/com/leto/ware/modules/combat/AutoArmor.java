package com.leto.ware.modules.combat;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.util.Timer;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.SlotActionType;

/**
 * Equips the strongest armour already in the inventory.
 *
 * Slot routing goes through the player's own equipment-slot resolver, so modded
 * and component-based armour (1.21 dropped ArmorItem) lands in the right place
 * without a material enum.
 */
public class AutoArmor extends Module {

    private static final EquipmentSlot[] ARMOR = {
            EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD
    };

    private final NumberSetting delay = number("Delay", "Ticks between equips.", 2, 0, 20, 1, "t");
    private final BoolSetting helmet = bool("Helmet", "Equip the best helmet.", true);
    private final BoolSetting chestplate = bool("Chestplate", "Equip the best chestplate.", true);
    private final BoolSetting leggings = bool("Leggings", "Equip the best leggings.", true);
    private final BoolSetting boots = bool("Boots", "Equip the best boots.", true);
    private final BoolSetting elytra = bool("Elytra", "Never replace an elytra.", true);
    private final BoolSetting onlyIfBetter = bool("Better only", "Do not downgrade.", true);

    private final Timer timer = new Timer();
    private boolean chestplateSkip;

    public AutoArmor() {
        super("AutoArmor", "Equips the strongest armour from the inventory.", Category.COMBAT);
    }

    @Override
    public void onTick() {
        if (!inGame() || mc.currentScreen != null || mc.interactionManager == null) {
            return;
        }
        if (!timer.passed(Timer.ticks(delay.value()))) {
            return;
        }
        if (elytra.value() && mc.player.getEquippedStack(EquipmentSlot.CHEST).isOf(Items.ELYTRA)) {
            // Only the chest is off limits. The early return used to skip the
            // helmet, leggings and boots too whenever an elytra was worn.
            chestplateSkip = true;
        } else {
            chestplateSkip = false;
        }

        for (EquipmentSlot equipped : ARMOR) {
            if (equipped == EquipmentSlot.CHEST && chestplateSkip) {
                continue;
            }
            if (!wanted(equipped)) {
                continue;
            }
            ItemStack current = mc.player.getEquippedStack(equipped);
            double bestScore = score(current);
            double bestCandidate = bestScore;
            int bestSlot = -1;

            for (int slot = 0; slot < 36; slot++) {
                ItemStack candidate = mc.player.getInventory().getStack(slot);
                if (!fits(candidate, equipped)) {
                    continue;
                }
                double candidateScore = score(candidate);
                if (candidateScore > bestCandidate) {
                    bestCandidate = candidateScore;
                    bestSlot = slot;
                }
            }

            if (bestSlot == -1 || (onlyIfBetter.value() && bestCandidate <= bestScore)) {
                continue;
            }

            int screenSlot = bestSlot < 9 ? bestSlot + 36 : bestSlot;
            mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, screenSlot, 0,
                    SlotActionType.QUICK_MOVE, mc.player);
            timer.reset();
            return;
        }
    }

    private boolean wanted(EquipmentSlot slot) {
        return switch (slot) {
            case FEET -> boots.value();
            case LEGS -> leggings.value();
            case CHEST -> chestplate.value();
            case HEAD -> helmet.value();
            default -> false;
        };
    }

    private boolean fits(ItemStack stack, EquipmentSlot target) {
        if (stack.isEmpty()) {
            return false;
        }
        return mc.player.getPreferredEquipmentSlot(stack) == target;
    }

    /** Max durability times remaining fraction: strength and wear in one number. */
    private double score(ItemStack stack) {
        if (stack.isEmpty()) {
            return 0;
        }
        double base = stack.getMaxDamage();
        if (base <= 0) {
            // Unbreakable pieces have no durability curve; keep them above plain gear.
            return 1;
        }
        double remaining = 1.0 - (double) stack.getDamage() / base;
        return base * Math.max(0.0, remaining);
    }
}
