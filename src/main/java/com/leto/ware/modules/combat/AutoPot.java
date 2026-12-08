package com.leto.ware.modules.combat;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.EnumSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.util.Packets;
import com.leto.ware.util.Timer;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.Hand;

import java.util.Set;

public class AutoPot extends Module {

    private enum Which {Healing, Speed, Strength, Absorption, Resistance}

    private final Set<RegistryEntry<StatusEffect>> GOOD = Set.of(
            StatusEffects.HEALTH_BOOST, StatusEffects.SPEED, StatusEffects.STRENGTH,
            StatusEffects.ABSORPTION, StatusEffects.RESISTANCE, StatusEffects.REGENERATION);

    private final EnumSetting<Which> potion = mode("Potion", "Which potion to throw.", Which.Healing);
    private final NumberSetting health = number("Health", "Throw below this health.", 12.0, 1.0, 20.0, 0.5);
    private final NumberSetting delay = number("Delay", "Ticks between throws.", 8, 1, 40, 1, "t");
    private final BoolSetting checkEffects = bool("Check effects", "Do not re-apply an active effect.", true);
    private final BoolSetting switchBack = bool("Switch back", "Restore the previous hotbar slot.", true);
    private final BoolSetting rotate = bool("Rotate", "Pitch down before throwing.", true);

    private final Timer timer = new Timer();
    private int restoreSlot = -1;
    private int restoreIn;

    public AutoPot() {
        super("AutoPot", "Throws splash potions when the situation calls for it.", Category.COMBAT);
    }

    @Override
    public void onTick() {
        if (!inGame() || mc.currentScreen != null) {
            return;
        }
        // The throw packet has to leave with the potion slot active; the switch
        // back waits a couple of ticks so the server has seen the use.
        if (restoreSlot >= 0 && --restoreIn <= 0) {
            Packets.selectSlot(restoreSlot);
            restoreSlot = -1;
        }
        if (!timer.passed(Timer.ticks(delay.value()))) {
            return;
        }
        if (potion.is(Which.Healing) && mc.player.getHealth() > health.value()) {
            return;
        }
        int slot = findPotion();
        if (slot == -1) {
            return;
        }
        int previous = mc.player.getInventory().getSelectedSlot();
        Packets.selectSlot(slot);
        if (rotate.value()) {
            Packets.sendLook(mc.player.getYaw(), 88f, mc.player.isOnGround());
        }
        Packets.useItem(Hand.MAIN_HAND);
        mc.player.swingHand(Hand.MAIN_HAND);
        if (switchBack.value() && previous != slot) {
            restoreSlot = previous;
            restoreIn = 2;
        }
        timer.reset();
    }

    @Override
    public void onDisable() {
        if (restoreSlot >= 0) {
            Packets.selectSlot(restoreSlot);
            restoreSlot = -1;
        }
    }

    private int findPotion() {
        for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = mc.player.getInventory().getStack(slot);
            if (!stack.isOf(Items.SPLASH_POTION) && !stack.isOf(Items.LINGERING_POTION)) {
                continue;
            }
            PotionContentsComponent contents = stack.get(DataComponentTypes.POTION_CONTENTS);
            if (contents == null) {
                continue;
            }
            boolean matches = contents.potion().map(p -> p.value().getEffects().stream()
                    .anyMatch(effect -> effect.getEffectType().value() == wantedEffect())).orElse(false);
            if (!matches) {
                continue;
            }
            if (checkEffects.value() && mc.player.hasStatusEffect(wantedEffect())) {
                continue;
            }
            return slot;
        }
        return -1;
    }

    private RegistryEntry<StatusEffect> wantedEffect() {
        return switch (potion.get()) {
            case Healing -> StatusEffects.INSTANT_HEALTH;
            case Speed -> StatusEffects.SPEED;
            case Strength -> StatusEffects.STRENGTH;
            case Absorption -> StatusEffects.ABSORPTION;
            case Resistance -> StatusEffects.RESISTANCE;
        };
    }
}
