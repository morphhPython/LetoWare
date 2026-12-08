package com.leto.ware.modules.render;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.EnumSetting;
import com.leto.ware.setting.NumberSetting;
import net.minecraft.client.MinecraftClient;

/**
 * Horizontal stretch, the CS-style "4:3 stretched" look.
 *
 * The projection matrix is built with the window aspect; multiplying its x
 * column by {@code actual / target} squeezes or widens the frame exactly like
 * rendering at the target resolution and stretching it to the monitor. The 2D
 * projection applies the same factor, so ESP boxes stay glued to their entities.
 */
public class AspectRatio extends Module {

    public enum Ratio {
        R16_9(16f / 9f),
        R16_10(16f / 10f),
        R3_2(3f / 2f),
        R4_3(4f / 3f),
        R5_4(5f / 4f),
        R1_1(1f),
        R21_9(21f / 9f),
        R32_9(32f / 9f),
        Custom(0f);

        private final float aspect;

        Ratio(float aspect) {
            this.aspect = aspect;
        }

        public float aspect() {
            return aspect;
        }
    }

    private static AspectRatio instance;

    private final EnumSetting<Ratio> preset = mode("Ratio", "Target aspect the image is stretched to.", Ratio.R4_3);
    private final NumberSetting custom = number("Stretch", "Custom horizontal factor.", 1.333, 0.5, 2.0, 0.005);

    public AspectRatio() {
        super("AspectRatio", "Horizontal stretch with aspect presets.", Category.RENDER);
        instance = this;
    }

    /** Multiplier applied to clip-space x. 1 means untouched. */
    public static float xScale() {
        if (instance == null || !instance.enabled()) {
            return 1f;
        }
        Ratio ratio = instance.preset.get();
        if (ratio == Ratio.Custom) {
            return (float) instance.custom.value();
        }
        float actual = actualAspect();
        if (actual <= 0f || ratio.aspect() <= 0f) {
            return 1f;
        }
        return actual / ratio.aspect();
    }

    private static float actualAspect() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.getWindow() == null) {
            return 0f;
        }
        return (float) mc.getWindow().getFramebufferWidth()
                / Math.max(1, mc.getWindow().getFramebufferHeight());
    }

    @Override
    public String suffix() {
        Ratio ratio = preset.get();
        if (ratio == Ratio.Custom) {
            return String.format("%.2fx", custom.value());
        }
        return ratio.name().substring(1).replace('_', ':');
    }
}
