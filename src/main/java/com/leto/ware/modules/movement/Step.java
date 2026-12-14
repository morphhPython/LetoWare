package com.leto.ware.modules.movement;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributes;

/**
 * Step height is an entity attribute since 1.21.6 - the old stepHeight field is
 * gone. Writing the base value here keeps the server-side movement prediction
 * consistent, because the attribute is what the client's own collision walk
 * reads before it emits the position packet.
 */
public class Step extends Module {

    private final NumberSetting height = number("Height", "Step height in blocks.", 1.0, 0.6, 2.5, 0.1);
    private final BoolSetting onlyOnGround = bool("On ground", "Apply while grounded only.", true);
    private final BoolSetting revertOnDisable = bool("Revert", "Restore vanilla step height.", true);
    private final BoolSetting clamp = bool("Clamp", "Keep the step inside the anticheat ceiling.", true);

    private double original = 0.6;

    public Step() {
        super("Step", "Walk up full blocks.", Category.MOVEMENT);
        withBypass();
    }

    private EntityAttributeInstance instance() {
        return mc.player == null ? null
                : mc.player.getAttributeInstance(EntityAttributes.STEP_HEIGHT);
    }

    @Override
    public void onEnable() {
        EntityAttributeInstance attribute = instance();
        if (attribute != null) {
            original = attribute.getBaseValue();
        }
    }

    @Override
    public void onTick() {
        if (!inGame()) {
            return;
        }
        EntityAttributeInstance attribute = instance();
        if (attribute == null) {
            return;
        }
        if (onlyOnGround.value() && !mc.player.isOnGround()) {
            attribute.setBaseValue(original);
            return;
        }
        // Grim and Intave both walk the player's own step prediction: a base
        // value above their ceiling turns every block climb into a correction.
        double value = height.value();
        if (clamp.value()) {
            value = Math.min(value, com.leto.ware.module.Module.profileOf(Step.class).stepCap());
        }
        attribute.setBaseValue(value);
    }

    @Override
    public void onDisable() {
        EntityAttributeInstance attribute = instance();
        if (revertOnDisable.value() && attribute != null) {
            attribute.setBaseValue(original);
        }
    }

    @Override
    public String suffix() {
        return String.format("%.1f", height.value());
    }
}
