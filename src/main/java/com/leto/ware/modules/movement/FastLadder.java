package com.leto.ware.modules.movement;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;

public class FastLadder extends Module {

    private final NumberSetting speed = number("Speed", "Climb velocity.", 0.28, 0.05, 0.6, 0.01);
    private final BoolSetting onlyUp = bool("Up only", "Do not modify descending.", true);
    private final BoolSetting sneakDown = bool("Sneak down", "Sneak to descend faster.", true);
    private final BoolSetting clamp = bool("Clamp", "Keep the climb inside the anticheat ceiling.", true);

    public FastLadder() {
        super("FastLadder", "Faster ladder and vine climbing.", Category.MOVEMENT);
        withBypass();
    }

    @Override
    public void onTick() {
        if (!inGame()) {
            return;
        }
        if (!mc.player.isClimbing()) {
            return;
        }
        double y = mc.player.getVelocity().y;
        if (onlyUp.value() && y < 0 && !(sneakDown.value() && mc.options.sneakKey.isPressed())) {
            return;
        }
        // Ladder motion is server-compared against the vanilla 0.2/tick climb;
        // the profile ceiling is the part above it that still reads as gravity.
        double climb = speed.value();
        if (clamp.value()) {
            climb = Math.min(climb, com.leto.ware.module.Module.profileOf(FastLadder.class).spiderLift());
        }
        mc.player.setVelocity(mc.player.getVelocity().x, climb, mc.player.getVelocity().z);
    }
}
