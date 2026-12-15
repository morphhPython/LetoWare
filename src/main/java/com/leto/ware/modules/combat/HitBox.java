package com.leto.ware.modules.combat;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Box;

public class HitBox extends Module {

    private static HitBox instance;

    private final NumberSetting scale = number("Scale", "Multiplier on the entity hitbox.", 1.25, 1.0, 2.0, 0.05);
    private final BoolSetting onlyPlayers = bool("Players only", "Expand player hitboxes only.", true);
    // Off by default: the profile caps sat at 1.05 for Grim, which silently
    // clamped every scale back to the vanilla box and made the module a no-op.
    private final BoolSetting clamp = bool("Clamp", "Keep the expansion inside the anticheat ceiling.", false);

    public HitBox() {
        super("HitBox", "Expands entity hitboxes for easier hits.", Category.COMBAT);
        instance = this;
        withBypass();
    }

    /** The expansion that survives the server's reach comparison. */
    public static float effectiveScale() {
        if (instance == null) {
            return 1f;
        }
        float wanted = instance.scale.floatValue();
        if (!instance.clamp.value()) {
            return wanted;
        }
        double cap = com.leto.ware.module.Module.profileOf(HitBox.class).hitboxCap();
        // A cap at or below a percent is the profile saying "the box is the box".
        // Clamping to it turned the module off silently, which read as broken.
        if (cap < 1.1) {
            return wanted;
        }
        return (float) Math.min(wanted, cap);
    }

    public static float scaleFor(Entity entity) {
        if (instance == null || !instance.enabled()) {
            return 1f;
        }
        // Own hitbox: growing it desyncs every server-side reach check and makes
        // the client collide with blocks it can actually stand in.
        if (entity == net.minecraft.client.MinecraftClient.getInstance().player) {
            return 1f;
        }
        if (instance.onlyPlayers.value() && !(entity instanceof net.minecraft.entity.player.PlayerEntity)) {
            return 1f;
        }
        return effectiveScale();
    }

    /** Fresh box from the entity dimensions, expanded by the current scale. */
    public static Box expand(Entity entity, Box base) {
        float factor = scaleFor(entity);
        if (factor <= 1.0f) {
            return base;
        }
        if (instance.clamp.value()) {
            // The server's own tolerance is the component's hitbox margin, per
            // axis. Expanding past it cannot create a hit it would accept; it
            // only desyncs the client box, so the clamp stops exactly there.
            double margin = 0.0;
            try {
                var component = net.minecraft.client.MinecraftClient.getInstance().player.getAttackRange();
                margin = component.hitboxMargin();
            } catch (RuntimeException ignored) {
                margin = 0.0;
            }
            double maxExtraX = base.getLengthX() * (factor - 1) * 0.5;
            double maxExtraZ = base.getLengthZ() * (factor - 1) * 0.5;
            if (margin > 0) {
                maxExtraX = Math.min(maxExtraX, margin);
                maxExtraZ = Math.min(maxExtraZ, margin);
            }
            return base.expand(maxExtraX, 0, maxExtraZ);
        }
        double extraX = base.getLengthX() * (factor - 1) * 0.5;
        double extraZ = base.getLengthZ() * (factor - 1) * 0.5;
        return base.expand(extraX, 0, extraZ);
    }

    /**
     * Box for the F3+B renderer. Rebuilt from the dimensions rather than read
     * from the current bounding box so an already-expanded box is never scaled a
     * second time by the two hooks running together.
     */
    public static Box debugBox(Entity entity) {
        Box base = entity.getDimensions(entity.getPose()).getBoxAt(entity.getEntityPos());
        return expand(entity, base);
    }

    @Override
    public String suffix() {
        return String.format("%.2fx", scale.value());
    }
}
