package com.leto.ware.modules.player;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.util.Timer;

public class AntiAFK extends Module {

    private final NumberSetting interval = number("Interval", "Milliseconds between actions.", 4000, 500, 60000, 500, "ms");
    private final NumberSetting duration = number("Duration", "Action hold time.", 300, 50, 3000, 50, "ms");

    private final BoolSetting walk = bool("Walk", "Step forward occasionally.", true);
    private final BoolSetting jump = bool("Jump", "Jump occasionally.", true);
    private final BoolSetting swing = bool("Swing", "Swing the hand.", true);
    private final BoolSetting sneak = bool("Sneak", "Toggle sneak.", false);
    private final BoolSetting chat = bool("Chat", "Send a message.", false);

    private final Timer timer = new Timer();
    private long actionStart;

    public AntiAFK() {
        super("AntiAFK", "Keeps the session from timing out.", Category.PLAYER);
    }

    @Override
    public void onTick() {
        if (!inGame() || mc.currentScreen != null) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - actionStart < duration.value()) {
            return;
        }
        if (timer.passed(interval.value())) {
            actionStart = now;
            timer.reset();
            if (walk.value()) {
                mc.options.forwardKey.setPressed(true);
                new java.util.Timer().schedule(new java.util.TimerTask() {
                    @Override
                    public void run() {
                        mc.options.forwardKey.setPressed(false);
                    }
                }, (long) duration.value());
            }
            if (jump.value()) {
                mc.options.jumpKey.setPressed(true);
            }
            if (swing.value()) {
                mc.player.swingHand(net.minecraft.util.Hand.MAIN_HAND);
            }
            if (sneak.value()) {
                mc.player.setSneaking(!mc.player.isSneaking());
            }
            if (chat.value() && mc.getNetworkHandler() != null) {
                mc.getNetworkHandler().sendChatMessage("lag");
            }
        }
        if (now - actionStart >= duration.value()) {
            mc.options.jumpKey.setPressed(false);
        }
    }

    @Override
    public void onDisable() {
        mc.options.jumpKey.setPressed(false);
        mc.options.forwardKey.setPressed(false);
        if (mc.player != null) {
            mc.player.setSneaking(false);
        }
    }
}
