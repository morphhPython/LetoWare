package com.leto.ware.modules.player;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;

/**
 * Anti-cheat servers reject clients whose yaw jumps more than their movement
 * prediction allows. NoRotate swallows the server-side teleport rotation and
 * re-applies the client's own angles on the next tick.
 */
public class NoRotate extends Module {

    private static NoRotate instance;

    private final BoolSetting keepYaw = bool("Keep yaw", "Ignore server yaw changes.", true);
    private final BoolSetting keepPitch = bool("Keep pitch", "Ignore server pitch changes.", false);
    private final BoolSetting onlyTeleport = bool("Teleport only", "Apply only on teleport packets.", true);
    private final BoolSetting smooth = bool("Smooth", "Blend the correction over two ticks.", true);

    public NoRotate() {
        super("NoRotate", "Ignores forced server rotations.", Category.PLAYER);
        instance = this;
    }

    public static NoRotate get() {
        return instance;
    }

    public boolean keepYaw() {
        return enabled() && keepYaw.value();
    }

    public boolean keepPitch() {
        return enabled() && keepPitch.value();
    }

    public boolean smooth() {
        return smooth.value();
    }
}
