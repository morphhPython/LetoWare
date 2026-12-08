package com.leto.ware.modules.movement;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;

public class AirJump extends Module {

    private final NumberSetting height = number("Height", "Jump impulse in air.", 0.42, 0.1, 1.0, 0.01);
    private final NumberSetting maxJumps = number("Max jumps", "Air jumps before landing.", 3, 1, 10, 1);
    private final BoolSetting onlyForward = bool("Forward only", "Require a forward input.", false);

    private int used;
    private boolean wasGround = true;

    public AirJump() {
        super("AirJump", "Extra jumps in mid air.", Category.MOVEMENT);
    }

    @Override
    public void onTick() {
        if (!inGame()) {
            return;
        }
        if (mc.player.isOnGround()) {
            used = 0;
            wasGround = true;
            return;
        }
        if (wasGround) {
            wasGround = false;
        }
        if (onlyForward.value() && !mc.player.input.playerInput.forward()) {
            return;
        }
        if (mc.options.jumpKey.isPressed() && used < maxJumps.intValue()) {
            mc.player.setVelocity(mc.player.getVelocity().x, height.value(), mc.player.getVelocity().z);
            used++;
            mc.options.jumpKey.setPressed(false);
        }
    }
}
