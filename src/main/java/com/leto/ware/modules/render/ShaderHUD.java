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
        if (module == null || !module.enabled() || w <= 2 || h <= 2) {
            return;
        }
        if (module.mode.get() == Mode.BLOOM) {
            return;
        }
        Palette palette = com.leto.ware.LetoWare.get().themes().current();
        // The old 0.22 multiplier produced ~19/255 alpha at the default slider,
        // which was invisible over the dark glass body. 0.78 lands around 70/255:
        // a readable wash that still lets cards and text sit on top.
        int alpha = (int) (module.wash.value() * 255.0 * 0.78);
        if (alpha < 1) {
            return;
        }
        int top = palette.alpha(palette.accent(), alpha);
        int bottom = palette.alpha(0xFFFFFF, Math.max(1, (int) (alpha * 0.22f)));
        Render2D.gradientV(ctx, x + 1, y + 1, w - 2, Math.max(2, h - 2), top, bottom);
        // Bright top edge sheen so the wash reads as a lit surface.
        Render2D.rounded(ctx, x + Math.min(radius, w * 0.25f), y + 1,
                Math.max(1, w - Math.min(radius, w * 0.25f) * 2), Math.max(1, Math.min(3, h * 0.12f)),
                1, palette.alpha(0xFFFFFF, Math.min(220, (int) (alpha * 0.9f))));
    }

    private void draw(DrawContext ctx, float x, float y, float w, float h, int radius) {
        Palette palette = com.leto.ware.LetoWare.get().themes().current();
        if (mode.get() != Mode.GRADIENT) {
            int layers = 5;
            float strengthValue = (float) strength.value();
            // Outermost layer faint, innermost bright: stacked rounded rects
            // build a real halo. At the default 0.55 strength the inside edge
            // reaches ~150/255 cumulative alpha instead of the old ~15/255.
            for (int i = layers; i >= 1; i--) {
                float t = i / (float) layers;
                int alpha = (int) (strengthValue * 150f * (1f - t * 0.78f));
                if (alpha <= 1) {
                    continue;
                }
                float grow = (float) (spread.value() * t);
                Render2D.rounded(ctx, x - grow, y - grow, w + grow * 2, h + grow * 2,
                        radius + (int) grow, palette.alpha(palette.accent(), alpha));
            }
        }
        if (mode.get() == Mode.GRADIENT) {
            // Gradient-only mode: a strong light bank across the top third.
            int alpha = (int) (strength.value() * 110f);
            Render2D.gradientV(ctx, x + 1, y + 1, Math.max(1, w - 2), Math.max(2, h * 0.38f),
                    palette.alpha(0xFFFFFF, alpha), palette.alpha(0xFFFFFF, 0));
        }
    }

    /** Screen-space pass so the module is visible even with no panel open. */
    @Override
    public void onRender2D(DrawContext ctx, float tickDelta) {
        if (!inGame() || !hud.value()) {
            return;
        }
        Palette palette = com.leto.ware.LetoWare.get().themes().current();
        int w = mc.getWindow().getScaledWidth();
        int h = mc.getWindow().getScaledHeight();
        float strengthValue = (float) strength.value();
        float spreadPx = (float) spread.value();
        boolean bloom = mode.get() != Mode.GRADIENT;
        boolean gradient = mode.get() != Mode.BLOOM;

        if (bloom) {
            int edgeAlpha = Math.max(8, (int) (strengthValue * 70f));
            int band = (int) Math.max(18f, spreadPx * 4.5f);
            Render2D.gradientV(ctx, 0, 0, w, band,
                    palette.alpha(palette.accent(), edgeAlpha), palette.alpha(palette.accent(), 0));
            Render2D.gradientV(ctx, 0, h - band, w, band,
                    palette.alpha(palette.accent(), 0), palette.alpha(palette.accent(), (int) (edgeAlpha * 0.75f)));
            Render2D.glow(ctx, -band * 0.5f, -band * 0.5f, band * 2f, band * 2f, 20,
                    palette.accent(), strengthValue * 0.45f);
            Render2D.glow(ctx, w - band * 1.5f, -band * 0.5f, band * 2f, band * 2f, 20,
                    palette.accent(), strengthValue * 0.45f);
        }
        if (gradient) {
            int washAlpha = (int) (wash.value() * 48f);
            if (washAlpha > 0) {
                Render2D.gradientV(ctx, 0, 0, w, (int) (h * 0.24f),
                        palette.alpha(palette.accent(), washAlpha), palette.alpha(palette.accent(), 0));
            }
        }
    }

    @Override
    public String suffix() {
        return mode.get().toString();
    }
}
