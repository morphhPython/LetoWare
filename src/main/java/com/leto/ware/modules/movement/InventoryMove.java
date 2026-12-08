package com.leto.ware.modules.movement;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.Vec2f;

/**
 * Walk while a GUI screen is open.
 *
 * Reads the real key bindings rather than the input object: with a screen open
 * vanilla never copies key state into the player input, so the only reliable
 * source is the binding itself. InputMixin hands the vector to the game.
 */
public class InventoryMove extends Module {

    private static InventoryMove instance;

    private final BoolSetting whileChat = bool("Chat", "Move while typing in chat.", false);
    private final BoolSetting whileInventory = bool("Inventory", "Move with the inventory open.", true);
    private final BoolSetting whileAny = bool("Any screen", "Move with any GUI open.", false);
    private final BoolSetting jump = bool("Jump", "Allow jumping with a screen open.", true);
    private final BoolSetting sneak = bool("Sneak", "Allow sneaking with a screen open.", true);

    public InventoryMove() {
        super("InventoryMove", "Walk with GUI screens open.", Category.MOVEMENT);
        instance = this;
    }

    public static InventoryMove get() {
        return instance;
    }

    public static boolean allow(Screen screen) {
        if (instance == null || !instance.enabled() || screen == null) {
            return false;
        }
        if (screen instanceof ChatScreen) {
            return instance.whileChat.value();
        }
        if (screen instanceof HandledScreen<?>) {
            return instance.whileInventory.value();
        }
        return instance.whileAny.value();
    }

    /** Movement vector built from the live bindings, vanilla sign convention. */
    public static Vec2f rawInput() {
        var options = com.leto.ware.LetoWare.mc().options;
        float sideways = (options.leftKey.isPressed() ? 1f : 0f) - (options.rightKey.isPressed() ? 1f : 0f);
        float forward = (options.forwardKey.isPressed() ? 1f : 0f) - (options.backKey.isPressed() ? 1f : 0f);
        return new Vec2f(sideways, forward);
    }

    @Override
    public void onTick() {
        if (!inGame() || mc.currentScreen == null) {
            return;
        }
        if (!allow(mc.currentScreen)) {
            return;
        }
        ClientPlayerEntity player = mc.player;
        if (jump.value() && mc.options.jumpKey.isPressed()) {
            player.setJumping(true);
        }
        if (sneak.value() && mc.options.sneakKey.isPressed()) {
            player.setSneaking(true);
        }
    }
}
