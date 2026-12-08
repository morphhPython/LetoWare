package com.leto.ware.modules.movement;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.EnumSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.util.Packets;

public class NoFall extends Module {

    private enum Mode {Packet, Spoof, Ground}

    private final EnumSetting<Mode> mode = mode("Mode", "Fall damage bypass.", Mode.Packet);
    private final NumberSetting minFall = number("Min fall", "Fall distance before acting.", 3.0, 1.0, 20.0, 0.5);

    private final BoolSetting onlyIntoVoid = bool("Only void", "Act only when the void is below.", false);
    private final BoolSetting sendY = bool("Send Y", "Include the position in the spoof packet.", false);

    public NoFall() {
        super("NoFall", "Cancels fall damage.", Category.MOVEMENT);
    }

    @Override
    public void onTick() {
        if (!inGame() || mc.player == null) {
            return;
        }
        if (mc.player.fallDistance < minFall.value()) {
            return;
        }
        if (onlyIntoVoid.value()) {
            boolean voidBelow = true;
            for (int i = 1; i < Math.min(256, mc.player.getY() + 64); i++) {
                if (!mc.world.getBlockState(mc.player.getBlockPos().down(i)).isAir()) {
                    voidBelow = false;
                    break;
                }
            }
            if (!voidBelow) {
                return;
            }
        }
        switch (mode.get()) {
            case Packet -> Packets.sendGround(true);
            case Spoof -> {
                if (sendY.value()) {
                    Packets.sendPosition(mc.player.getEntityPos().add(0, 0.001, 0), true);
                } else {
                    Packets.sendGround(true);
                }
                mc.player.fallDistance = 0;
            }
            case Ground -> mc.player.fallDistance = 0;
        }
    }

    @Override
    public String suffix() {
        return mode.displayValue();
    }
}
