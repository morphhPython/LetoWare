package com.leto.ware.modules.misc;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;

/**
 * Game tick multiplier. The mixin scales the render tick delta so the client
 * ticks faster than the server; keep the range sane or the server will see
 * impossible movement speeds.
 */
public class Timer extends Module {

    private static Timer instance;

    private final NumberSetting speed = number("Speed", "Tick multiplier.", 1.05, 0.1, 3.0, 0.01);
    private final NumberSetting minTps = number("Min TPS", "Disable below this server tps.", 15, 5, 20, 1);

    private final BoolSetting onlyMoving = bool("Moving only", "Apply only while moving.", false);
    private final BoolSetting onlyOnGround = bool("Ground only", "Apply only while grounded.", false);
    private final BoolSetting disableOnLowTps = bool("Tps guard", "Turn off on laggy servers.", true);

    private float multiplier = 1f;

    public Timer() {
        super("Timer", "Client tick speed control.", Category.MISC);
        instance = this;
    }

    public static float multiplier() {
        return instance == null || !instance.enabled() ? 1f : instance.multiplier;
    }

    public void setMultiplier(float value) {
        this.multiplier = value;
    }

    @Override
    public void onTick() {
        if (!inGame()) {
            return;
        }
        if (onlyMoving.value() && !com.leto.ware.util.PlayerUtil.isMoving()) {
            multiplier = 1f;
            return;
        }
        if (onlyOnGround.value() && !mc.player.isOnGround()) {
            multiplier = 1f;
            return;
        }
        if (disableOnLowTps.value() && com.leto.ware.util.ServerUtil.tps() < minTps.value()) {
            multiplier = 1f;
            return;
        }
        multiplier = speed.floatValue();
    }

    @Override
    public void onDisable() {
        multiplier = 1f;
    }

    @Override
    public String suffix() {
        return String.format("%.2fx", multiplier);
    }
}
