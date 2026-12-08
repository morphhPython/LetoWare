package com.leto.ware.modules.misc;

import com.leto.ware.LetoWare;
import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;

/** Routes advancement and death messages through the client toast style. */
public class Achievements extends Module {

    private final BoolSetting suppressVanilla = bool("Suppress vanilla", "Hide vanilla advancement toasts.", true);
    private final BoolSetting vanillaDeath = bool("Death messages", "Keep death messages.", true);
    private final BoolSetting own = bool("Own toasts", "Show LetoWare toasts on module toggles.", true);

    public Achievements() {
        super("Achievements", "Custom advancement and toggle toasts.", Category.MISC);
    }

    public boolean suppress() {
        return enabled() && suppressVanilla.value();
    }

    public boolean ownToasts() {
        return enabled() && own.value();
    }

    @Override
    public String suffix() {
        return ownToasts() ? "on" : "off";
    }
}
