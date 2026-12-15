package com.leto.ware.modules.movement;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.EnumSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.util.Packets;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec3d;

/**
 * Firework boost, independent of ElytraTarget.
 *
 * <p>A separate module because a boost is useful without a target: climbing,
 * escaping, crossing a gap, keeping altitude while ElytraFly steers. Coupling
 * it to the target module meant the only way to get a firework was to lock onto
 * somebody.
 *
 * <p>Rocket discovery checks offhand, main hand, then the hotbar. A hotbar swap
 * is restored after a short delay - restoring in the same tick sends the use
 * packet with the old stack in some server implementations, and never restoring
 * leaves the player holding a rocket instead of a sword.
 */
public class ElytraBoost extends Module {

    public enum Source {
        OFFHAND("offhand"),
        MAINHAND("mainhand"),
        HOTBAR("hotbar");

        private final String label;

        Source(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private final NumberSetting delay = number("Delay", "Ticks between boosts.", 10, 2, 60, 1, "t");
    private final NumberSetting boostBelow = number("Boost under", "Only boost below this speed.", 1.6,
            0.2, 4.0, 0.05);
    private final BoolSetting onlyBelow = bool("Speed gate", "Skip the boost while already fast.", true);
    private final EnumSetting<Source> source = mode("Source", "Where the rocket is taken from.", Source.OFFHAND);
    private final BoolSetting restore = bool("Restore slot", "Return to the previous hotbar slot.", true);

    private int cooldown;
    private int restoreSlot = -1;
    private long restoreAt;

    public ElytraBoost() {
        super("ElytraBoost", "Firework boosts while gliding, on a timer.", Category.MOVEMENT);
    }

    @Override
    public void onDisable() {
        restoreSlot();
        cooldown = 0;
    }

    @Override
    public void onTick() {
        if (!inGame()) {
            return;
        }
        if (restoreSlot >= 0 && System.currentTimeMillis() >= restoreAt) {
            restoreSlot();
        }
        if (!mc.player.isGliding()) {
            cooldown = 0;
            return;
        }
        if (cooldown > 0) {
            cooldown--;
            return;
        }
        Vec3d velocity = mc.player.getVelocity();
        double horizontal = Math.sqrt(velocity.x * velocity.x + velocity.z * velocity.z);
        if (onlyBelow.value() && horizontal >= boostBelow.value()) {
            return;
        }
        if (!boost()) {
            return;
        }
        cooldown = (int) delay.value();
    }

    private boolean boost() {
        Hand hand = rocketHand();
        if (hand != null) {
            Packets.useItem(hand);
            mc.player.swingHand(hand);
            return true;
        }
        if (source.get() == Source.HOTBAR) {
            int slot = hotbarSlot();
            if (slot < 0) {
                return false;
            }
            int previous = mc.player.getInventory().getSelectedSlot();
            boolean already = previous == slot;
            Packets.selectSlot(slot);
            Packets.useItem(Hand.MAIN_HAND);
            mc.player.swingHand(Hand.MAIN_HAND);
            if (restore.value() && !already) {
                restoreSlot = previous;
                restoreAt = System.currentTimeMillis() + 180L;
            }
            return true;
        }
        return false;
    }

    private Hand rocketHand() {
        if (source.get() == Source.MAINHAND
                && mc.player.getMainHandStack().isOf(Items.FIREWORK_ROCKET)) {
            return Hand.MAIN_HAND;
        }
        if (source.get() == Source.OFFHAND
                && mc.player.getOffHandStack().isOf(Items.FIREWORK_ROCKET)) {
            return Hand.OFF_HAND;
        }
        // Fall back to the other hand: a player who keeps rockets in the main
        // hand should still get the boost when the source says offhand.
        if (mc.player.getMainHandStack().isOf(Items.FIREWORK_ROCKET)) {
            return Hand.MAIN_HAND;
        }
        if (mc.player.getOffHandStack().isOf(Items.FIREWORK_ROCKET)) {
            return Hand.OFF_HAND;
        }
        return null;
    }

    private int hotbarSlot() {
        for (int slot = 0; slot < 9; slot++) {
            if (mc.player.getInventory().getStack(slot).isOf(Items.FIREWORK_ROCKET)) {
                return slot;
            }
        }
        return -1;
    }

    private void restoreSlot() {
        if (restoreSlot >= 0 && mc.player != null) {
            Packets.selectSlot(restoreSlot);
        }
        restoreSlot = -1;
    }

    @Override
    public String suffix() {
        return cooldown > 0 ? cooldown + "t" : "";
    }
}
