package com.leto.ware.modules.movement;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;

public class Sprint extends Module {

    private final BoolSetting allDirections = bool("All directions", "Sprint even when not moving forward.", true);
    private final BoolSetting whileUsingItem = bool("While using", "Keep sprinting while eating.", false);
    private final BoolSetting whileHungry = bool("While hungry", "Sprint below the hunger threshold.", true);

    public Sprint() {
        super("Sprint", "Forces the sprint state.", Category.MOVEMENT);
    }

    @Override
    public void onTick() {
        if (!inGame()) {
            return;
        }
        if (!whileHungry.value() && mc.player.getHungerManager().getFoodLevel() <= 6) {
            return;
        }
        if (!whileUsingItem.value() && mc.player.isUsingItem()) {
            return;
        }
        boolean moving = allDirections.value()
                || mc.player.input.playerInput.forward();
        if (moving) {
            mc.player.setSprinting(true);
        }
    }
}
