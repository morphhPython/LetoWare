package com.leto.ware.modules.combat;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;

public class Velocity extends Module {

    private static Velocity instance;

    private final NumberSetting horizontal = number("Horizontal", "Percent of knockback kept.", 0.0, 0.0, 100.0, 1.0, "%");
    private final NumberSetting vertical = number("Vertical", "Percent of upward knockback kept.", 0.0, 0.0, 100.0, 1.0, "%");
    private final BoolSetting explosions = bool("Explosions", "Also cancel explosion knockback.", true);
    private final BoolSetting fishing = bool("Fishing", "Cancel fishing rod pull.", true);
    private final BoolSetting onlyOnGround = bool("On ground", "Apply only while standing.", false);
    private final NumberSetting maxIgnored = number("Max ignored", "Do not modify knockback weaker than this.", 0.0, 0.0, 1.0, 0.01);
    private final BoolSetting bypass = bool("Bypass", "Keep the minimum knockback the anti-cheat expects.", true);

    public Velocity() {
        super("Velocity", "Knockback reduction.", Category.COMBAT);
        instance = this;
    }

    public static Velocity get() {
        return instance;
    }

    /**
     * Zero knockback is the loudest thing a client can do: the server sends the
     * packet, the player does not move, and every AC on the list notices. The
     * profile floor keeps a slice of the original knockback so the movement
     * still matches what the server predicted.
     */
    public double modifyHorizontal() {
        double wanted = horizontal.value() / 100.0;
        if (!bypass.value()) {
            return wanted;
        }
        return Math.max(wanted, com.leto.ware.module.Module.profileOf(Velocity.class).velocityKeep());
    }

    public double modifyVertical() {
        double wanted = vertical.value() / 100.0;
        if (!bypass.value()) {
            return wanted;
        }
        return Math.max(wanted, com.leto.ware.module.Module.profileOf(Velocity.class).velocityKeep() * 0.6);
    }

    public boolean onGroundOnly() {
        return onlyOnGround.value();
    }

    public double maxIgnored() {
        return maxIgnored.value();
    }

    @Override
    public String suffix() {
        return Math.round(horizontal.value()) + "%";
    }
}
