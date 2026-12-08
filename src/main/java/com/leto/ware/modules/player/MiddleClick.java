package com.leto.ware.modules.player;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.EnumSetting;
import com.leto.ware.util.Packets;

/**
 * Throws a support item on middle click.
 *
 * The old version changed the inventory slot locally and sent the use packet in
 * the same tick, so the server still had the previous item selected and either
 * ignored the use or threw the wrong stack - the player had to switch by hand.
 * The slot packet is now sent first, the use second, and the restore a couple of
 * ticks later so the server has time to register the swap.
 */
public class MiddleClick extends Module {

    private enum Action {Pearl, Gap, Totem, Firework}

    private final EnumSetting<Action> action = mode("Action", "Item thrown on middle click.", Action.Pearl);
    private final BoolSetting silent = bool("Silent", "Return to the previous slot afterwards.", true);
    private final BoolSetting guide = bool("Guide", "Throw toward the crosshair.", true);
    private final BoolSetting swing = bool("Swing", "Swing the hand.", true);

    private final com.leto.ware.util.Timer timer = new com.leto.ware.util.Timer();

    private int restoreSlot = -1;
    private int restoreIn;

    public MiddleClick() {
        super("MiddleClick", "Throws a support item with the mouse wheel.", Category.PLAYER);
    }

    public void onMiddleClick() {
        if (!inGame() || mc.currentScreen != null || !timer.passed(150)) {
            return;
        }
        net.minecraft.item.Item item = switch (action.get()) {
            case Pearl -> net.minecraft.item.Items.ENDER_PEARL;
            case Gap -> net.minecraft.item.Items.GOLDEN_APPLE;
            case Totem -> net.minecraft.item.Items.TOTEM_OF_UNDYING;
            case Firework -> net.minecraft.item.Items.FIREWORK_ROCKET;
        };
        int slot = com.leto.ware.util.Blocks.findSlot(item);
        if (slot == -1) {
            return;
        }
        int previous = mc.player.getInventory().getSelectedSlot();
        if (guide.value()) {
            float[] angles = com.leto.ware.util.Rotations.toVec(mc.player.getEyePos(),
                    mc.player.getEyePos().add(mc.player.getRotationVec(1.0f).multiply(32.0)));
            Packets.sendLook(angles[0], angles[1], mc.player.isOnGround());
        }
        Packets.selectSlot(slot);
        Packets.useItem(net.minecraft.util.Hand.MAIN_HAND);
        if (swing.value()) {
            mc.player.swingHand(net.minecraft.util.Hand.MAIN_HAND);
        }
        if (silent.value() && previous != slot) {
            restoreSlot = previous;
            restoreIn = 3;
        }
        timer.reset();
    }

    @Override
    public void onTick() {
        if (restoreSlot < 0) {
            return;
        }
        if (--restoreIn <= 0) {
            Packets.selectSlot(restoreSlot);
            restoreSlot = -1;
        }
    }

    @Override
    public void onDisable() {
        if (restoreSlot >= 0 && mc.player != null) {
            Packets.selectSlot(restoreSlot);
            restoreSlot = -1;
        }
    }
}
