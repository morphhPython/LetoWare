package com.leto.ware.modules.movement;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;

/** NoSlow only needs a flag - the mixin restores the movement input vanilla scales down. */
public class NoSlow extends Module {

    private static NoSlow instance;

    private final BoolSetting items = bool("Items", "Food, potions and shields.", true);
    private final BoolSetting blocks = bool("Blocks", "Sword block and mining slow.", true);
    private final BoolSetting webs = bool("Cobwebs", "Move at full speed in cobwebs.", true);

    public NoSlow() {
        super("NoSlow", "Removes movement slowdown while using items.", Category.MOVEMENT);
        instance = this;
    }

    public static boolean active() {
        return instance != null && instance.enabled();
    }

    public static boolean items() {
        return active() && instance.items.value();
    }

    /** Full-speed multiplier for the input vector. */
    public static float multiplier() {
        return 5.0f;
    }

    public static boolean blocks() {
        return active() && instance.blocks.value();
    }

    public static boolean webs() {
        return active() && instance.webs.value();
    }
}
