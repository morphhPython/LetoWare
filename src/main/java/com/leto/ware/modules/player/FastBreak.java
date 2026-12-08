package com.leto.ware.modules.player;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;

/**
 * Speeds up the block the player is already mining.
 *
 * This is a multiplier on the player's own break speed, not a packet burst.
 * That is the only way it stacks with the block's hardness on a survival server:
 * the client still sends progressive break packets, they just finish sooner.
 */
public class FastBreak extends Module {

    private static FastBreak instance;

    private final NumberSetting multiplier = number("Speed", "Break speed multiplier.", 2.0, 1.1, 10.0, 0.1, "x");
    private final NumberSetting maxHardness = number("Max hardness", "Skip blocks harder than this.", 50.0, 1.0, 50.0, 1.0);

    private final BoolSetting onlyWhileAttacking = bool("Attacking only",
            "Only apply while the attack key is held.", true);

    public FastBreak() {
        super("FastBreak", "Mines blocks faster.", Category.PLAYER);
        instance = this;
    }

    public static float factor(net.minecraft.block.BlockState state) {
        if (instance == null || !instance.enabled()) {
            return 1f;
        }
        if (instance.onlyWhileAttacking.value()
                && !com.leto.ware.LetoWare.mc().options.attackKey.isPressed()) {
            return 1f;
        }
        if (state.getBlock().getHardness() > instance.maxHardness.floatValue()) {
            return 1f;
        }
        return (float) instance.multiplier.value();
    }

    @Override
    public String suffix() {
        return "x" + String.format("%.1f", multiplier.value());
    }
}
