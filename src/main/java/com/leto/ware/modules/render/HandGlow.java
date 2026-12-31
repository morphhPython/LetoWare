package com.leto.ware.modules.render;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.render.Projection;
import com.leto.ware.render.Render2D;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.ColorSetting;
import com.leto.ware.setting.EnumSetting;
import com.leto.ware.setting.NumberSetting;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.Camera;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.registry.Registries;

/**
 * mcgui HandGlow: a soft animated glow anchored to the first-person hand.
 * Gradient modes wave / diagonal / vertical / radial / pulse, flame particles,
 * radius, intensity and item-colour mode are exposed.
 */
public class HandGlow extends Module {

    public enum GradientMode {wave, diagonal, vertical, radial, pulse}

    private final BoolSetting itemColor = bool("Item colour", "Derive the glow tint from the held item.", false);
    private final ColorSetting colorFrom = new ColorSetting("Color from", "Gradient start.", 0xFF36A7FF);
    private final ColorSetting colorTo = new ColorSetting("Color to", "Gradient end.", 0xFFFF6B36);
    private final EnumSetting<GradientMode> gradientMode = mode("Gradient mode", "How the two colours blend.", GradientMode.wave);
    private final NumberSetting gradientSpeed = number("Gradient speed", "Gradient animation speed.", 0.5, 0.0, 5.0, 0.05);
    private final NumberSetting gradientScale = number("Gradient scale", "Gradient spatial scale.", 3.0, 0.5, 8.0, 0.1);
    private final NumberSetting radius = number("Radius", "Glow radius in pixels.", 16.0, 4.0, 64.0, 1.0, "px");
    private final NumberSetting intensity = number("Intensity", "Glow strength.", 1.5, 0.3, 4.0, 0.05);
    private final BoolSetting animation = bool("Animation", "Enable flame particles.", false);
    private final NumberSetting flameStrength = number("Flame strength", "Flame particle count.", 3.0, 1.0, 5.0, 1.0);
    private final NumberSetting flameRise = number("Flame rise", "Flame rise speed.", 2.5, 0.5, 4.0, 0.1);
    private final NumberSetting flameWobble = number("Flame wobble", "Flame horizontal wobble.", 2.0, 0.0, 2.0, 0.1);
    private final NumberSetting flameFade = number("Flame fade", "Flame fade distance percent.", 50.0, 0.0, 80.0, 1.0, "%");
    private final NumberSetting flameIntensity = number("Flame intensity", "Flame opacity.", 2.0, 0.5, 4.0, 0.1);

    public HandGlow() {
        super("HandGlow", "Animated glow around the held hand with flame particles.", Category.RENDER);
        settings.add(colorFrom);
        settings.add(colorTo);
        flameStrength.visibleIf(animation::value);
        flameRise.visibleIf(animation::value);
        flameWobble.visibleIf(animation::value);
        flameFade.visibleIf(animation::value);
        flameIntensity.visibleIf(animation::value);
    }

    @Override
    public void onRender2D(DrawContext ctx, float tickDelta) {
        if (!inGame() || mc.player == null) {
            return;
        }
        int w = mc.getWindow().getScaledWidth();
        int h = mc.getWindow().getScaledHeight();
        float cx = w * 0.83f;
        float cy = h * 0.80f;
        if (mc.gameRenderer != null && mc.gameRenderer.getCamera() != null) {
            Camera camera = mc.gameRenderer.getCamera();
            // Anchor to the actual first-person hand: the right hand sits in
            // view space forward of the eye, to the right and below. Project
            // that world point through the live camera so the glow follows the
            // hand when FOV/aspect ratio changes instead of sitting in a fixed
            // screen corner.
            float yaw = (float) Math.toRadians(camera.getYaw());
            float pitch = (float) Math.toRadians(camera.getPitch());
            float cosYaw = MathHelper.cos(yaw);
            float sinYaw = MathHelper.sin(yaw);
            float cosPitch = MathHelper.cos(pitch);
            float sinPitch = MathHelper.sin(pitch);
            Vec3d forward = new Vec3d(-sinYaw * cosPitch, -sinPitch, cosYaw * cosPitch);
            Vec3d right = new Vec3d(-cosYaw, 0, -sinYaw);
            Vec3d up = new Vec3d(-sinYaw * sinPitch, cosPitch, cosYaw * sinPitch);
            boolean offHand = mc.player.getOffHandStack().isEmpty()
                    ? false : mc.player.getActiveHand() == net.minecraft.util.Hand.OFF_HAND;
            float side = offHand ? -1f : 1f;
            Vec3d hand = camera.getCameraPos()
                    .add(forward.multiply(0.62))
                    .add(right.multiply(0.46 * side))
                    .add(up.multiply(-0.40));
            Projection.Screen screen = Projection.of(hand);
            if (screen.visible()) {
                cx = screen.x();
                cy = screen.y();
            }
        }
        double seconds = (System.currentTimeMillis() % 3_600_000L) / 1000.0;
        double t = seconds * gradientSpeed.value();
        int from = colorFrom.argb();
        int to = colorTo.argb();
        int[] palette = palette(from, to, t);
        int base = palette[0];

        float scale = Math.max(0.55f, Math.min(1.8f, h / 720f));
        float r = radius.floatValue() * scale;
        int layers = 6;
        for (int i = layers - 1; i >= 0; i--) {
            float f = (i + 1) / (float) layers;
            float size = r * (0.7f + f * 1.5f) * 2.0f;
            float x = cx - size * 0.5f;
            float y = cy - size * 0.5f;
            int c = mix(palette[0], palette[1], f);
            int alpha = (int) ((1f - f) * 70.0f * intensity.value());
            alpha = Math.max(0, Math.min(255, alpha));
            Render2D.rounded(ctx, x, y, size, size, (int) (size * 0.35f),
                    (c & 0x00FFFFFF) | (alpha << 24));
        }

        // Hot core
        int coreAlpha = Math.max(0, Math.min(255, (int) (55.0 * intensity.value())));
        Render2D.rounded(ctx, cx - r * 0.55f, cy - r * 0.55f, r * 1.1f, r * 1.1f, (int) (r * 0.4f),
                (base & 0x00FFFFFF) | (coreAlpha << 24));

        if (animation.value()) {
            int count = (int) Math.round(8 + flameStrength.value() * 5);
            float rise = flameRise.floatValue();
            float wobble = flameWobble.floatValue();
            float fadePercent = flameFade.floatValue() / 100.0f;
            float fIntensity = flameIntensity.floatValue();
            for (int i = 0; i < count; i++) {
                double seed = i * 12.9898;
                double phase = (seconds * rise * 0.55 + i * 0.173) % 1.0;
                double hx = cx + Math.sin(phase * 6.0 + seed) * r * 0.45 + Math.cos(seed * 1.7 + seconds * wobble) * r * 0.3;
                double hy = cy - phase * r * (2.2 + fadePercent * 2.0) - r * 0.2;
                float size = (float) (r * (0.12 + 0.14 * (1.0 - phase)) * (0.7 + leftHandItemFactor(i)));
                int c = mix(base, palette[1], (float) phase);
                float fade = (float) Math.max(0.0, 1.0 - phase / Math.max(0.15, 1.0 - fadePercent * 0.6));
                int alpha = Math.max(0, Math.min(255, (int) (fade * 30.0f * fIntensity)));
                Render2D.rounded(ctx, (float) (hx - size), (float) (hy - size), size * 2f, size * 2f,
                        (int) size, (c & 0x00FFFFFF) | (alpha << 24));
            }
        }
    }

    private double leftHandItemFactor(int i) {
        return ((i * 37) % 7) / 7.0;
    }

    private int[] palette(int from, int to, double t) {
        if (itemColor.value()) {
            ItemStack stack = mc.player.getMainHandStack();
            if (!stack.isEmpty()) {
                Identifier id = Registries.ITEM.getId(stack.getItem());
                int hash = id.toString().hashCode();
                int h1 = (hash & 0xFFFFFF);
                int derived = 0xFF000000 | (h1 | 0x302020);
                return new int[]{derived, blend(derived, 0xFFFFFFFF, 0.35f)};
            }
        }
        float phase = (float) ((t * 0.35) % 1.0);
        switch (gradientMode.get()) {
            case diagonal -> {
                float p = (float) ((t * 0.3) % 1.0);
                return new int[]{blend(from, to, p), blend(to, from, p)};
            }
            case vertical -> {
                float p = (float) ((t * 0.3) % 1.0);
                return new int[]{blend(from, to, p), blend(from, to, (p + 0.5f) % 1.0f)};
            }
            case radial -> {
                float p = (float) ((t * 0.3) % 1.0);
                return new int[]{blend(from, to, 0.5f + 0.5f * (float) Math.sin(p * Math.PI * 2)), from};
            }
            case pulse -> {
                float p = 0.5f + 0.5f * (float) Math.sin(t * Math.PI * 2);
                return new int[]{blend(from, to, p), to};
            }
            default -> {
                float p = 0.5f + 0.5f * (float) Math.sin(t * Math.PI * 2 * gradientScale.value() * 0.1);
                return new int[]{blend(from, to, p), blend(to, from, phase)};
            }
        }
    }

    private static int blend(int a, int b, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
        int br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
        int r = (int) (ar + (br - ar) * t);
        int g = (int) (ag + (bg - ag) * t);
        int bl = (int) (ab + (bb - ab) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    private static int mix(int a, int b, float t) {
        int c = blend(a, b, t);
        int alpha = (int) ((((a >>> 24) & 0xFF) + (((b >>> 24) & 0xFF) - ((a >>> 24) & 0xFF)) * t));
        return (c & 0x00FFFFFF) | (Math.max(0, Math.min(255, alpha)) << 24);
    }
}
