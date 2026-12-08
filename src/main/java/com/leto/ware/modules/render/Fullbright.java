package com.leto.ware.modules.render;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;

/**
 * Full brightness.
 *
 * Gamma alone cannot do this: the option is clamped to 0..1 by vanilla, and even
 * at 1.0 the lightmap still darkens caves. Two layers are used instead -
 * LightmapTextureManager.getBrightness is forced to 1.0 by a mixin (that is what
 * actually lifts the shadows), and a client-only night vision effect is applied
 * so fog, water and lava shading follow.
 */
public class Fullbright extends Module {

    private static Fullbright instance;

    private final NumberSetting gamma = number("Gamma", "Default gamma value to hold.", 1.0, 0.0, 1.0, 0.05);

    private final BoolSetting lightmap = bool("Lightmap", "Force the lightmap to full. This is the part that works.",
            true);
    private final BoolSetting nightVision = bool("Night vision", "Client-only night vision effect.", true);
    private final BoolSetting restore = bool("Restore", "Put gamma back on disable.", true);

    private double original = 1.0;

    public Fullbright() {
        super("Fullbright", "Full world brightness.", Category.RENDER);
        instance = this;
    }

    public static Fullbright get() {
        return instance;
    }

    /** True when the lightmap mixin should force full brightness. */
    public static boolean lightmap() {
        return instance != null && instance.enabled() && instance.lightmap.value();
    }

    public static boolean active() {
        return instance != null && instance.enabled();
    }

    @Override
    public void onEnable() {
        original = mc.options.getGamma().getValue();
        mc.options.getGamma().setValue(gamma.value());
    }

    @Override
    public void onDisable() {
        if (restore.value()) {
            mc.options.getGamma().setValue(original);
        }
        if (mc.player != null && nightVision.value()) {
            mc.player.removeStatusEffect(StatusEffects.NIGHT_VISION);
        }
    }

    @Override
    public void onTick() {
        if (!inGame()) {
            return;
        }
        // Re-applied every tick: the server can clear effects, and the effect is
        // client-side only so no packet is involved.
        if (nightVision.value()) {
            StatusEffectInstance current = mc.player.getStatusEffect(StatusEffects.NIGHT_VISION);
            if (current == null || current.getDuration() < 200) {
                mc.player.addStatusEffect(new StatusEffectInstance(
                        StatusEffects.NIGHT_VISION, 800, 0, false, false, false));
            }
        }
    }
}
