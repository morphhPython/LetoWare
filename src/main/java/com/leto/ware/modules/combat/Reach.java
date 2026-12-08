package com.leto.ware.modules.combat;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;

/** Values consumed by the reach mixins. Keeping the state here means the mixin
 *  never touches settings directly. */
public class Reach extends Module {

    private static Reach instance;

    private final NumberSetting blocks = number("Blocks", "Entity reach in blocks.", 3.6, 3.0, 6.0, 0.05);
    private final NumberSetting blockReach = number("Block reach", "Block interaction reach.", 5.0, 4.5, 7.0, 0.05);
    private final BoolSetting onlyKillAura = bool("KillAura only", "Apply reach only while KillAura is active.", false);

    public Reach() {
        super("Reach", "Extends attack range.", Category.COMBAT);
        instance = this;
    }

    public static float entityReach() {
        if (instance == null || !instance.enabled()) {
            return 3.0f;
        }
        if (instance.onlyKillAura.value()
                && !com.leto.ware.LetoWare.get().modules().isEnabled(KillAura.class)) {
            return 3.0f;
        }
        return instance.blocks.floatValue();
    }

    public static float blockReach() {
        return instance == null || !instance.enabled() ? 4.5f : instance.blockReach.floatValue();
    }

    @Override
    public String suffix() {
        return String.format("%.2f", blocks.value());
    }
}
