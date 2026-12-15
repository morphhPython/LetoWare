package com.leto.ware.modules.render;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.render.Render2D;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.EnumSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.theme.Palette;
import net.minecraft.client.gui.DrawContext;

/**
 * Lighting pass for every glass sheet.
 *
 * <p>There is no post-process blur here on purpose: a real blur needs the frame
 * in a framebuffer and a shader pass, which means owning the render target and
 * losing compatibility with Sodium and every other pipeline mod. What reads as
 * "glass with light behind it" at 2D scale is bloom - a stack of accent layers
 * that bleed a few pixels past the sheet and die out - plus a vertical wash that
 * fakes the refraction gradient. Both are cheap enough to run over every panel
 * every frame, and both are pure 2D fills, so nothing can break a driver.
 *
 * <p>{@link Render2D} calls into this from {@code glass()}, so every panel, card
 * and HUD widget picks it up without a single call site changing.
 */
public class ShaderHUD extends Module {

    public enum Mode {
        /** Accent bleed around the sheet - the closest thing to bloom without shaders. */
        BLOOM("bloom"),
        /** Soft vertical wash inside the sheet, like light coming through frosted glass. */
        GRADIENT("gradient"),
        /** Bloom plus wash. */
        BOTH("both");

        private final String label;

        Mode(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private static ShaderHUD instance;

    private final EnumSetting<Mode> mode = mode("Mode", "How panels are lit.", Mode.BOTH);
    private final NumberSetting strength = number("Strength", "Bleed intensity.", 0.55, 0.05, 1.0, 0.05);
    private final NumberSetting spread = number("Spread", "Bleed distance in pixels.", 6.0, 2.0, 18.0, 0.5);
    private final NumberSetting wash = number("Wash", "Inner gradient opacity.", 0.35, 0.0, 1.0, 0.05);
    private final BoolSetting hud = bool("HUD", "Light HUD widgets as well as panels.", true);

    public ShaderHUD() {
        super("ShaderHUD", "Bloom and gradient lighting on every glass panel.", Category.RENDER);
        instance = this;
    }

    /** Called before the sheet body is drawn; keeps the bleed underneath it. */
    public static void decorate(DrawContext ctx, float x, float y, float w, float h, int radius) {
        ShaderHUD module = instance;
        if (module == null || !module.enabled()) {
            return;
        }
        module.draw(ctx, x, y, w, h, radius);
    }

    /** Second half of the pass: the inner wash sits on top of the body. */
    public static void wash(DrawContext ctx, float x, float y, float w, float h, int radius) {
        ShaderHUD module = instance;
        if (module == null || !module.enabled()) {
            return;
        }
        if (module.mode.get() == Mode.BLOOM) {
            return;
        }
        Palette palette = com.leto.ware.LetoWare.get().themes().current();
        float alpha = (float) (module.wash.value() * 255.0 * 0.22);
        if (alpha < 1) {
            return;
        }
        int top = palette.alpha(palette.accent(), (int) alpha);
        int bottom = palette.alpha(0xFFFFFF, (int) (alpha * 0.35f));
        Render2D.gradientV(ctx, x + 1, y + 1, w - 2, Math.max(2, h - 2), top, bottom);
    }

    private void draw(DrawContext ctx, float x, float y, float w, float h, int radius) {
        Palette palette = com.leto.ware.LetoWare.get().themes().current();
        if (mode.get() != Mode.GRADIENT) {
            int layers = 4;
            float base = (float) (strength.value() * 0.30);
            for (int i = layers; i >= 1; i--) {
                float t = i / (float) layers;
                int alpha = (int) (base * 255f * t * 0.35f / layers);
                if (alpha <= 1) {
                    continue;
                }
                float grow = (float) (spread.value() * t);
                Render2D.rounded(ctx, x - grow, y - grow, w + grow * 2, h + grow * 2,
                        radius + (int) grow, palette.alpha(palette.accent(), alpha));
            }
        }
        if (mode.get() == Mode.GRADIENT) {
            // No bleed: just a thin light bank at the top edge, which is the part
            // of the glass look a driver-light machine can still afford.
            int alpha = (int) (strength.value() * 40f);
            Render2D.rounded(ctx, x, y, w, Math.max(2, h * 0.30f), radius,
                    palette.alpha(0xFFFFFF, alpha));
        }
    }

    @Override
    public String suffix() {
        return mode.get().toString();
    }
}
