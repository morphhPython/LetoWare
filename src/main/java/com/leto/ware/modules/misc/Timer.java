package com.leto.ware.modules.misc;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;

/**
 * Game tick multiplier.
 *
 * <p>Two sources feed one clock: this module's own speed, and a boost pushed in
 * by Speed. The old build had a single field and the module overwrote whatever
 * Speed had written, so Speed's timer option only worked when Timer happened to
 * be enabled as well.
 *
 * <p>The ceiling comes from the profile. Grim compares the client tick cadence
 * against its own transaction rate and setback at 1.03x; anything above that is
 * a Timer flag within a few seconds. The clamp is a toggle because a vanilla
 * server has no such check.
 */
public class Timer extends Module {

    private static Timer instance;

    private final NumberSetting speed = number("Speed", "Tick multiplier.", 1.05, 0.1, 3.0, 0.01);
    private final NumberSetting minTps = number("Min TPS", "Disable below this server tps.", 15, 5, 20, 1);

    private final BoolSetting clamp = bool("Clamp", "Keep the multiplier inside the anticheat ceiling.", true);
    private final BoolSetting onlyMoving = bool("Moving only", "Apply only while moving.", false);
    private final BoolSetting onlyOnGround = bool("Ground only", "Apply only while grounded.", false);
    private final BoolSetting disableOnLowTps = bool("Tps guard", "Turn off on laggy servers.", true);

    private float own = 1f;
    private float external = 1f;

    public Timer() {
        super("Timer", "Client tick speed control.", Category.MISC);
        instance = this;
        withBypass();
    }

    public static float multiplier() {
        return instance == null ? 1f : instance.effective();
    }

    /** Highest of the two sources: a boost set by Speed survives a disabled Timer. */
    private float effective() {
        float value = Math.max(enabled() ? own : 1f, external);
        if (!clamp.value()) {
            return value;
        }
        return Math.min(value, profile().timerCap());
    }

    /** Called by Speed. Independent of the module being enabled. */
    public void setMultiplier(float value) {
        this.external = Math.max(1f, value);
    }

    @Override
    public void onTick() {
        if (!inGame()) {
            own = 1f;
            return;
        }
        if (onlyMoving.value() && !com.leto.ware.util.PlayerUtil.isMoving()) {
            own = 1f;
            return;
        }
        if (onlyOnGround.value() && !mc.player.isOnGround()) {
            own = 1f;
            return;
        }
        if (disableOnLowTps.value() && com.leto.ware.util.ServerUtil.tps() < minTps.value()) {
            own = 1f;
            return;
        }
        own = speed.floatValue();
    }

    @Override
    public void onDisable() {
        own = 1f;
    }

    @Override
    public String suffix() {
        return String.format("%.2fx", effective());
    }
}
