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

    /**
     * Entity reach with the weapon's own range folded in.
     *
     * <p>1.21.11 resolves attack reach through {@code LivingEntity.getAttackRange()}
     * and an {@code AttackRangeComponent}: a spear reaches further than a sword,
     * creative reaches further than survival, and a component can carry a
     * per-weapon bonus. Reading only the module setting made every weapon behave
     * like a sword and made the kinetic spear shorter than vanilla.
     */
    public static double rangeFor(net.minecraft.entity.LivingEntity target) {
        var client = net.minecraft.client.MinecraftClient.getInstance();
        double vanilla = 3.0;
        if (client.player != null && target != null) {
            try {
                var component = client.player.getAttackRange();
                vanilla = component.getEffectiveMaxRange(target) + component.hitboxMargin();
            } catch (RuntimeException ignored) {
                // Component missing on an odd entity: fall back to the attribute.
            }
        }
        return Math.max(vanilla, entityReach());
    }

    /** Interaction range for blocks, which is a separate attribute in 1.21.11. */
    public static double blockRangeFor() {
        var client = net.minecraft.client.MinecraftClient.getInstance();
        double vanilla = 4.5;
        if (client.player != null) {
            vanilla = Math.max(vanilla, client.player.getBlockInteractionRange());
        }
        return Math.max(vanilla, blockReach());
    }

    @Override
    public String suffix() {
        return String.format("%.2f", blocks.value());
    }
}
