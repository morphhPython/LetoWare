package com.leto.ware.modules.player;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;

/** Hurt cam is a GameRenderer bob; the mixin reads this flag. */
public class NoHurtCam extends Module {

    private static NoHurtCam instance;

    private final BoolSetting onlyCombat = bool("Combat only", "Apply only while fighting.", false);

    public NoHurtCam() {
        super("NoHurtCam", "Removes the damage camera tilt.", Category.PLAYER);
        instance = this;
    }

    public static boolean active() {
        return instance != null && instance.enabled();
    }

    public static float strength() {
        return active() ? 0f : 1f;
    }

    /** NoBob lives in NoRender; the name is kept here so the mixin has one caller. */
    public static boolean noBob() {
        return com.leto.ware.modules.render.NoRender.hide(n -> n.vignette);
    }
}
