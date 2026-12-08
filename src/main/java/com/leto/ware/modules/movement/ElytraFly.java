package com.leto.ware.modules.movement;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;

public class ElytraFly extends Module {

    private final NumberSetting speed = number("Speed", "Horizontal glide speed.", 1.0, 0.1, 4.0, 0.05);
    private final NumberSetting vertical = number("Vertical", "Climb rate.", 0.6, 0.0, 2.0, 0.05);
    private final NumberSetting fallSpeed = number("Fall", "Descent rate.", 0.06, 0.0, 0.5, 0.01);
    private final NumberSetting pitch = number("Pitch", "Auto pitch while gliding.", 0.0, -90.0, 90.0, 1.0);

    private final BoolSetting autoStart = bool("Auto start", "Jump and deploy automatically.", true);
    private final BoolSetting control = bool("Control", "Use WASD for direction.", true);
    private final BoolSetting bypass = bool("Bypass", "Keep the packet rate vanilla-ish.", true);

    public ElytraFly() {
        super("ElytraFly", "Full elytra control.", Category.MOVEMENT);
    }

    @Override
    public void onTick() {
        if (!inGame()) {
            return;
        }
        boolean gliding = mc.player.isGliding();
        if (!gliding) {
            if (autoStart.value() && !mc.player.isOnGround() && mc.player.getEquippedStack(net.minecraft.entity.EquipmentSlot.CHEST)
                    .isOf(net.minecraft.item.Items.ELYTRA)) {
                mc.options.jumpKey.setPressed(true);
            }
            return;
        }
        double yaw = Math.toRadians(mc.player.getYaw());
        double dx = 0;
        double dz = 0;
        if (control.value()) {
            if (mc.options.forwardKey.isPressed()) {
                dx += -Math.sin(yaw);
                dz += Math.cos(yaw);
            }
            if (mc.options.backKey.isPressed()) {
                dx += Math.sin(yaw);
                dz -= Math.cos(yaw);
            }
            if (mc.options.leftKey.isPressed()) {
                dx += Math.cos(yaw);
                dz += Math.sin(yaw);
            }
            if (mc.options.rightKey.isPressed()) {
                dx -= Math.cos(yaw);
                dz -= Math.sin(yaw);
            }
        } else {
            dx = -Math.sin(yaw);
            dz = Math.cos(yaw);
        }
        double dy = mc.options.jumpKey.isPressed() ? vertical.value() : -fallSpeed.value();
        mc.player.setVelocity(dx * speed.value(), dy, dz * speed.value());
        if (pitch.value() != 0) {
            mc.player.setPitch((float) pitch.value());
        }
    }

    @Override
    public void onDisable() {
        if (mc.player != null) {
            mc.options.jumpKey.setPressed(false);
        }
    }
}
