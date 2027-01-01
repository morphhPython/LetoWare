package com.leto.ware.modules.render;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.render.Render2D;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.ColorSetting;
import com.leto.ware.setting.EnumSetting;
import com.leto.ware.setting.NumberSetting;
import net.minecraft.client.gui.DrawContext;

/**
 * Custom crosshair. Replaces the vanilla crosshair while enabled: four styles,
 * adjustable length/gap/thickness, a dark outline for bright backgrounds, and
 * an optional swing kick that widens the arms during a hit.
 *
 * <p>The vanilla crosshair is cancelled in InGameHudMixin through
 * {@link #suppressVanilla()}, which checks the same visibility rules this
 * module draws under, so the two never show at once and the screen never ends
 * up with no crosshair while a GUI is open.
 */
public class Crosshair extends Module {

    public enum Style {Cross, CrossDot, Dot, Circle}

    private static Crosshair instance;

    private final EnumSetting<Style> style = mode("Style", "Crosshair shape.", Style.Cross);
    private final NumberSetting length = number("Length", "Arm length in pixels.", 6, 1, 18, 1);
    private final NumberSetting gap = number("Gap", "Space from the centre.", 3, 0, 16, 1);
    private final NumberSetting thickness = number("Thickness", "Line thickness.", 1, 1, 4, 1);
    private final BoolSetting outline = bool("Outline", "Dark border around every pixel.", true);
    private final BoolSetting dynamic = bool("Swing kick", "Arms widen during a swing.", true);
    private final BoolSetting accentOnTarget = bool("Accent on target", "Use the theme accent when aiming at an entity.", true);
    private final ColorSetting color = new ColorSetting("Color", "Crosshair colour.", 0xFFFFFFFF);

    public Crosshair() {
        super("Crosshair", "Custom crosshair with styles and swing kick.", Category.RENDER);
        settings.add(color);
        instance = this;
    }

    /** True when the vanilla crosshair must be hidden because this module draws. */
    public static boolean suppressVanilla() {
        Crosshair self = instance;
        if (self == null || !self.enabled()) {
            return false;
        }
        var client = net.minecraft.client.MinecraftClient.getInstance();
        return client.player != null && client.world != null
                && client.currentScreen == null && !client.options.hudHidden;
    }

    @Override
    public void onRender2D(DrawContext ctx, float tickDelta) {
        if (!suppressVanilla() || mc.player == null) {
            return;
        }
        float cx = mc.getWindow().getScaledWidth() / 2f;
        float cy = mc.getWindow().getScaledHeight() / 2f;
        float arm = length.floatValue();
        float gapPx = gap.floatValue();
        int thick = Math.max(1, Math.round(thickness.floatValue()));

        if (dynamic.value()) {
            float swing = mc.player.getHandSwingProgress(tickDelta);
            gapPx += (float) Math.sin(swing * Math.PI) * 3.0f;
        }

        int base = color.argb();
        if (accentOnTarget.value() && mc.crosshairTarget instanceof net.minecraft.util.hit.EntityHitResult) {
            base = com.leto.ware.LetoWare.get().themes().current().accent();
        }
        boolean border = outline.value();

        switch (style.get()) {
            case Cross -> {
                drawArm(ctx, cx, cy, gapPx, arm, thick, true, border, base);
                drawArm(ctx, cx, cy, gapPx, arm, thick, false, border, base);
            }
            case CrossDot -> {
                drawArm(ctx, cx, cy, gapPx, arm, thick, true, border, base);
                drawArm(ctx, cx, cy, gapPx, arm, thick, false, border, base);
                drawDot(ctx, cx, cy, thick + 1, border, base);
            }
            case Dot -> drawDot(ctx, cx, cy, thick + 1, border, base);
            case Circle -> drawRing(ctx, cx, cy, Math.max(3.0f, gapPx + arm * 0.5f), thick, border, base);
        }
    }

    private static void drawArm(DrawContext ctx, float cx, float cy, float gapPx, float arm,
                                int thick, boolean horizontal, boolean border, int color) {
        float half = thick / 2f;
        if (horizontal) {
            rect(ctx, cx - gapPx - arm, cy - half, arm, thick, border, color);
            rect(ctx, cx + gapPx, cy - half, arm, thick, border, color);
        } else {
            rect(ctx, cx - half, cy - gapPx - arm, thick, arm, border, color);
            rect(ctx, cx - half, cy + gapPx, thick, arm, border, color);
        }
    }

    private static void drawDot(DrawContext ctx, float cx, float cy, int size, boolean border, int color) {
        float half = size / 2f;
        rect(ctx, cx - half, cy - half, size, size, border, color);
    }

    /** 16-segment ring built from Render2D.line segments - no shader needed. */
    private static void drawRing(DrawContext ctx, float cx, float cy, float radius,
                                 int thick, boolean border, int color) {
        int segments = 16;
        int shadow = border ? (color & 0x00FFFFFF) | 0xB4000000 : 0;
        for (int pass = border ? 1 : 0; pass >= 0; pass--) {
            int c = pass == 1 ? shadow : color;
            float t = pass == 1 ? thick + 2f : thick;
            float r = pass == 1 ? radius + 1f : radius;
            for (int i = 0; i < segments; i++) {
                double a0 = i * Math.PI * 2.0 / segments;
                double a1 = (i + 1) * Math.PI * 2.0 / segments;
                Render2D.line(ctx, cx + (float) Math.cos(a0) * r, cy + (float) Math.sin(a0) * r,
                        cx + (float) Math.cos(a1) * r, cy + (float) Math.sin(a1) * r, t, c);
            }
        }
    }

    private static void rect(DrawContext ctx, float x, float y, float w, float h,
                             boolean border, int color) {
        if (border) {
            int shadow = (color & 0x00FFFFFF) | 0xB4000000;
            Render2D.rect(ctx, x - 1, y - 1, w + 2, h + 2, shadow);
        }
        Render2D.rect(ctx, x, y, w, h, color);
    }
}
