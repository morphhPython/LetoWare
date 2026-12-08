package com.leto.ware.modules.movement;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.EnumSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.util.Packets;
import net.minecraft.util.math.Vec3d;

public class Fly extends Module {

    private enum Mode {Vanilla, Packet, Glide}

    private final EnumSetting<Mode> mode = mode("Mode", "Fly implementation.", Mode.Vanilla);
    private final NumberSetting speed = number("Speed", "Horizontal speed.", 1.0, 0.1, 5.0, 0.05);
    private final NumberSetting vertical = number("Vertical", "Vertical speed.", 1.0, 0.1, 5.0, 0.05);
    private final NumberSetting glideFall = number("Glide fall", "Downward glide rate.", 0.08, 0.0, 0.5, 0.01);
    private final NumberSetting packetRate = number("Packet rate", "Position packets per tick.", 3, 1, 10, 1);

    private final BoolSetting antiKick = bool("Anti kick", "Dip every second to look vanilla.", true);
    private final BoolSetting stopOnDisable = bool("Land", "Stop motion when disabled.", true);
    private final BoolSetting onlyWhenFalling = bool("Falling", "Only assist while airborne.", false);

    private int tick;

    public Fly() {
        super("Fly", "Creative-style flight on any server.", Category.MOVEMENT);
    }

    @Override
    public void onTick() {
        if (!inGame() || mc.currentScreen != null) {
            return;
        }
        if (onlyWhenFalling.value() && mc.player.isOnGround()) {
            return;
        }
        tick++;

        double yaw = Math.toRadians(mc.player.getYaw());
        double forward = 0;
        double strafe = 0;
        if (mc.options.forwardKey.isPressed()) {
            forward += 1;
        }
        if (mc.options.backKey.isPressed()) {
            forward -= 1;
        }
        if (mc.options.leftKey.isPressed()) {
            strafe += 1;
        }
        if (mc.options.rightKey.isPressed()) {
            strafe -= 1;
        }

        double dx = (forward * -Math.sin(yaw) + strafe * Math.cos(yaw)) * speed.value();
        double dz = (forward * Math.cos(yaw) + strafe * Math.sin(yaw)) * speed.value();
        double dy = 0;

        if (mc.options.jumpKey.isPressed()) {
            dy = vertical.value();
        } else if (mc.options.sneakKey.isPressed()) {
            dy = -vertical.value();
        } else if (mode.is(Mode.Glide)) {
            dy = -glideFall.value();
        }

        if (antiKick.value() && tick % 20 == 0 && dy >= 0) {
            dy = -0.04;
        }

        switch (mode.get()) {
            case Vanilla -> {
                mc.player.setVelocity(dx, dy, dz);
                mc.player.setOnGround(false);
            }
            case Packet -> {
                Vec3d pos = mc.player.getEntityPos().add(dx, dy, dz);
                for (int i = 0; i < packetRate.intValue(); i++) {
                    Packets.sendPosition(pos, false);
                }
                mc.player.setPosition(pos);
            }
            case Glide -> {
                mc.player.setVelocity(dx, mc.player.getVelocity().y * 0.98 - glideFall.value(), dz);
                mc.player.setOnGround(false);
            }
        }
    }

    @Override
    public void onDisable() {
        if (stopOnDisable.value() && mc.player != null) {
            mc.player.setVelocity(0, mc.player.getVelocity().y, 0);
        }
    }

    @Override
    public String suffix() {
        return mode.displayValue();
    }
}
