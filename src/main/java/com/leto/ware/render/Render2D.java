package com.leto.ware.render;

import com.leto.ware.LetoWare;
import com.leto.ware.theme.Palette;
import net.minecraft.client.gui.DrawContext;

/**
 * Every 2D primitive the client draws goes through here.
 *
 * 1.21.11 DrawContext exposes fill / fillGradient / drawText and nothing else that
 * is stable across patches, so rounded corners are rasterised here row by row
 * instead of relying on a helper that may or may not exist in the next snapshot.
 */
public final class Render2D {

    private Render2D() {
    }

    private static Palette p() {
        return LetoWare.get().themes().current();
    }

    // ------------------------------------------------------------------ shapes

    public static void rect(DrawContext ctx, float x, float y, float w, float h, int color) {
        if (w <= 0 || h <= 0 || (color >>> 24) == 0) {
            return;
        }
        int x1 = Math.round(x);
        int y1 = Math.round(y);
        int x2 = Math.round(x + w);
        int y2 = Math.round(y + h);
        if (x2 <= x1 || y2 <= y1) {
            return;
        }
        ctx.fill(x1, y1, x2, y2, color);
    }

    /**
     * Rounded rectangle. Each pixel row inside the corner radius gets its own
     * horizontal span, which is how the radius stays crisp without AA.
     */
    public static void rounded(DrawContext ctx, float x, float y, float w, float h, int radius, int color) {
        if (w <= 0 || h <= 0 || (color >>> 24) == 0) {
            return;
        }
        int r = Math.max(0, Math.min(radius, (int) Math.min(w / 2f, h / 2f)));
        if (r == 0) {
            rect(ctx, x, y, w, h, color);
            return;
        }

        int x1 = Math.round(x);
        int y1 = Math.round(y);
        int x2 = Math.round(x + w);
        int y2 = Math.round(y + h);
        int width = x2 - x1;
        int height = y2 - y1;
        if (width <= 0 || height <= 0) {
            return;
        }

        for (int row = 0; row < height; row++) {
            int inset;
            if (row < r) {
                inset = r - cornerInset(r, row);
            } else if (row >= height - r) {
                inset = r - cornerInset(r, height - 1 - row);
            } else {
                inset = 0;
            }
            ctx.fill(x1 + inset, y1 + row, x2 - inset, y1 + row + 1, color);
        }
    }

    /** Horizontal inset of the circle at the given row distance from the corner. */
    private static int cornerInset(int radius, int row) {
        double dy = radius - row - 0.5;
        double dx = Math.sqrt(Math.max(0.0, radius * radius - dy * dy));
        return (int) Math.round(radius - dx);
    }

    public static void outline(DrawContext ctx, float x, float y, float w, float h, int radius, int color) {
        rounded(ctx, x, y, w, h, radius, color);
        rounded(ctx, x + 1, y + 1, w - 2, h - 2, Math.max(0, radius - 1), 0xFF000000);
    }

    public static void border(DrawContext ctx, float x, float y, float w, float h, int radius, int color) {
        if ((color >>> 24) == 0) {
            return;
        }
        rect(ctx, x, y, w, 1, color);
        rect(ctx, x, y + h - 1, w, 1, color);
        rect(ctx, x, y, 1, h, color);
        rect(ctx, x + w - 1, y, 1, h, color);
    }

    /** Soft drop shadow built from stacked rounded rects - no shader pass needed. */
    public static void shadow(DrawContext ctx, float x, float y, float w, float h, int radius, int strength) {
        for (int i = 4; i >= 1; i--) {
            int alpha = (int) (strength * (0.20f * i / 4f));
            if (alpha <= 0) {
                continue;
            }
            rounded(ctx, x - i, y - i, w + i * 2, h + i * 2, radius + i, alpha << 24);
        }
    }

    public static void gradientV(DrawContext ctx, float x, float y, float w, float h, int top, int bottom) {
        ctx.fillGradient(Math.round(x), Math.round(y), Math.round(x + w), Math.round(y + h), top, bottom);
    }

    /** Horizontal gradient: DrawContext only ships the vertical one, so slice it. */
    public static void gradientH(DrawContext ctx, float x, float y, float w, float h, int left, int right) {
        int slices = Math.max(1, Math.min(48, Math.round(w / 3f)));
        float sliceW = w / slices;
        for (int i = 0; i < slices; i++) {
            int color = lerpColor(left, right, (i + 0.5f) / slices);
            rect(ctx, x + i * sliceW, y, sliceW + 0.5f, h, color);
        }
    }

    /** Glass card: base fill, subtle inner highlight along the top edge. */
    public static void card(DrawContext ctx, float x, float y, float w, float h, int radius) {
        Palette palette = p();
        rounded(ctx, x, y, w, h, radius, palette.card());
        rounded(ctx, x, y, w, 1, 1, palette.border());
    }

    public static void panel(DrawContext ctx, float x, float y, float w, float h, int radius) {
        Palette palette = p();
        shadow(ctx, x, y, w, h, radius, 60);
        rounded(ctx, x, y, w, h, radius, palette.panel());
        rounded(ctx, x, y, w, 1, 1, palette.border());
    }

    public static void accentPill(DrawContext ctx, float x, float y, float w, float h) {
        Palette palette = p();
        rounded(ctx, x, y, w, h, (int) (h / 2), palette.accentSoft());
        rounded(ctx, x + 1, y + 1, w - 2, h - 2, Math.max(1, (int) (h / 2) - 1), palette.accent());
    }

    // ------------------------------------------------------------- liquid glass

    /**
     * Rounded 1px ring.
     *
     * <p>{@link #outline} fakes a ring by filling the inside with opaque black,
     * which is useless over a translucent glass sheet - it punches a hole in the
     * panel. This walks the same rows {@link #rounded} fills and only touches the
     * two end pixels plus the top and bottom spans, so the fill underneath stays
     * visible.
     */
    public static void roundedStroke(DrawContext ctx, float x, float y, float w, float h,
                                     int radius, int color) {
        if (w <= 0 || h <= 0 || (color >>> 24) == 0) {
            return;
        }
        int r = Math.max(0, Math.min(radius, (int) Math.min(w / 2f, h / 2f)));
        int x1 = Math.round(x);
        int y1 = Math.round(y);
        int x2 = Math.round(x + w);
        int y2 = Math.round(y + h);
        int width = x2 - x1;
        int height = y2 - y1;
        if (width <= 0 || height <= 0) {
            return;
        }
        int spans = r == 0 ? 1 : r;
        for (int row = 0; row < height; row++) {
            int inset;
            if (row < r) {
                inset = r - cornerInset(r, row);
            } else if (row >= height - r) {
                inset = r - cornerInset(r, height - 1 - row);
            } else {
                inset = 0;
            }
            int left = x1 + inset;
            int right = x2 - inset;
            if (row < spans) {
                ctx.fill(left, y1 + row, right, y1 + row + 1, color);
            } else if (row >= height - spans) {
                ctx.fill(left, y1 + row, right, y1 + row + 1, color);
            } else {
                ctx.fill(left, y1 + row, left + 1, y1 + row + 1, color);
                ctx.fill(right - 1, y1 + row, right, y1 + row + 1, color);
            }
        }
    }

    /**
     * The whole liquid-glass stack for one sheet.
     *
     * <p>Order matters: shadow, tinted body, frost gradient, accent bleed, then
     * the three rim passes. The eye reads the top sheen as a curved surface and
     * the accent bleed along the bottom as light coming through the sheet, which
     * is the trick that makes a flat fill look like glass instead of paint.
     *
     * @param elevation 0 = resting card, 1 = hovered / lifted
     */
    public static void glass(DrawContext ctx, float x, float y, float w, float h, int radius,
                             float elevation) {
        Palette palette = p();
        float e = Math.max(0f, Math.min(1f, elevation));

        // Upstream: bloom bleed sits under the sheet, so the shadow and body
        // are painted over its inner half.
        com.leto.ware.modules.render.ShaderHUD.decorate(ctx, x, y, w, h, radius);

        // Cast shadow grows with lift.
        int shadowStrength = (int) (58 + 66 * e);
        shadow(ctx, x, y + 1, w, h, radius, shadowStrength);

        // Body: dark tinted glass, slight accent in the mix.
        int body = palette.alpha(palette.panel(), 214);
        rounded(ctx, x, y, w, h, radius, body);

        // Downstream: inner wash sits on the body, under frost and rims.
        com.leto.ware.modules.render.ShaderHUD.wash(ctx, x, y, w, h, radius);

        // Frost: light pooling at the top, thinning toward the middle.
        int frostTop = palette.alpha(0xFFFFFF, (int) (26 + 10 * e));
        int frostMid = palette.alpha(0xFFFFFF, 8);
        gradientV(ctx, x + 2, y + 2, w - 4, Math.max(2, h * 0.46f), frostTop, frostMid);

        // Accent bleed along the bottom edge: light refracted through the sheet.
        float bleedH = Math.max(3, h * 0.30f);
        gradientV(ctx, x + 2, y + h - bleedH - 2, w - 4, bleedH,
                palette.alpha(palette.accent(), 0),
                palette.alpha(palette.accent(), (int) (16 + 12 * e)));

        // Rim: bright top-left, dim bottom - the bevel tell.
        int rimOuter = palette.alpha(0xFFFFFF, (int) (16 + 16 * e));
        int rimLow = palette.alpha(0x000000, 60);
        roundedStroke(ctx, x, y, w, h, radius, rimOuter);
        if (h > 6) {
            gradientV(ctx, x + 1, y + h - 2, w - 2, 1, palette.alpha(0x000000, 0), rimLow);
        }

        // Specular: the short bright line near the top edge, inset so the
        // corners stay dark and the surface reads as convex.
        float inset = Math.min(w * 0.14f, 18f);
        if (w > inset * 2 + 8 && h > 8) {
            rounded(ctx, x + inset, y + 1, w - inset * 2, 1, 0,
                    palette.alpha(0xFFFFFF, (int) (44 + 24 * e)));
            rounded(ctx, x + inset * 1.8f, y + 2, w - inset * 3.6f, 1, 0,
                    palette.alpha(0xFFFFFF, 16));
        }

        // Accent hairline at the very top for the sheets that are "active".
        if (e > 0.02f) {
            rounded(ctx, x + radius * 0.9f, y, w - radius * 1.8f, 1, 0,
                    palette.alpha(palette.accent(), (int) (150 * e)));
        }
    }

    public static void glass(DrawContext ctx, float x, float y, float w, float h, int radius) {
        glass(ctx, x, y, w, h, radius, 0f);
    }

    /** Inset well: the sunken counterpart, used for sliders and search fields. */
    public static void glassWell(DrawContext ctx, float x, float y, float w, float h, int radius) {
        Palette palette = p();
        rounded(ctx, x, y, w, h, radius, palette.alpha(0x000000, 74));
        gradientV(ctx, x + 1, y + 1, w - 2, Math.max(1, h * 0.5f),
                palette.alpha(0x000000, 52), palette.alpha(0x000000, 8));
        roundedStroke(ctx, x, y, w, h, radius, palette.alpha(0x000000, 90));
        if (h > 4) {
            rounded(ctx, x + 2, y + h - 1, w - 4, 1, 0, palette.alpha(0xFFFFFF, 14));
        }
    }

    /** Glow behind a focused or active element. */
    public static void glow(DrawContext ctx, float x, float y, float w, float h, int radius,
                            int color, float strength) {
        int layers = 4;
        for (int i = layers; i >= 1; i--) {
            int alpha = (int) (strength * 255f * (0.10f * i / layers));
            if (alpha <= 1) {
                continue;
            }
            float spread = i * 1.6f;
            rounded(ctx, x - spread, y - spread, w + spread * 2, h + spread * 2,
                    radius + (int) spread, (color & 0xFFFFFF) | (alpha << 24));
        }
    }

    /** Accent-filled button with a glass rim on top. */
    public static void glassButton(DrawContext ctx, float x, float y, float w, float h, int radius,
                                   boolean active, boolean hover) {
        Palette palette = p();
        if (active) {
            glow(ctx, x, y, w, h, radius, palette.accent(), hover ? 0.55f : 0.34f);
            rounded(ctx, x, y, w, h, radius, palette.alpha(palette.accent(), 235));
            gradientV(ctx, x + 1, y + 1, w - 2, Math.max(1, h / 2f),
                    palette.alpha(0xFFFFFF, 52), palette.alpha(0xFFFFFF, 0));
            rounded(ctx, x + 3, y + 1, w - 6, 1, 0, palette.alpha(0xFFFFFF, 90));
        } else {
            glass(ctx, x, y, w, h, radius, hover ? 0.9f : 0f);
        }
    }

    // ------------------------------------------------------------------ text

    public static int textWidth(String text) {
        return LetoWare.mc().textRenderer.getWidth(text);
    }

    public static int fontHeight() {
        return LetoWare.mc().textRenderer.fontHeight;
    }

    public static void text(DrawContext ctx, String text, float x, float y, int color) {
        ctx.drawText(LetoWare.mc().textRenderer, text, Math.round(x), Math.round(y), color, false);
    }

    public static void textShadow(DrawContext ctx, String text, float x, float y, int color) {
        ctx.drawText(LetoWare.mc().textRenderer, text, Math.round(x), Math.round(y), color, true);
    }

    public static void textCentered(DrawContext ctx, String text, float centerX, float y, int color) {
        text(ctx, text, centerX - textWidth(text) / 2f, y, color);
    }

    public static void textRight(DrawContext ctx, String text, float rightX, float y, int color) {
        text(ctx, text, rightX - textWidth(text), y, color);
    }

    /** Scaled text. Size 1.0 renders at the vanilla 9px grid. */
    public static void textScaled(DrawContext ctx, String text, float x, float y, float scale, int color) {
        var matrices = ctx.getMatrices();
        matrices.pushMatrix();
        matrices.translate(x, y);
        matrices.scale(scale, scale);
        ctx.drawText(LetoWare.mc().textRenderer, text, 0, 0, color, false);
        matrices.popMatrix();
    }

    public static void textScaledShadow(DrawContext ctx, String text, float x, float y, float scale, int color) {
        var matrices = ctx.getMatrices();
        matrices.pushMatrix();
        matrices.translate(x, y);
        matrices.scale(scale, scale);
        ctx.drawText(LetoWare.mc().textRenderer, text, 0, 0, color, true);
        matrices.popMatrix();
    }

    /** Letter-spaced caps label used for section headers. */
    public static void label(DrawContext ctx, String text, float x, float y, int color) {
        float cursor = x;
        for (char c : text.toUpperCase().toCharArray()) {
            String ch = String.valueOf(c);
            text(ctx, ch, cursor, y, color);
            cursor += textWidth(ch) + 0.8f;
        }
    }

    public static float labelWidth(String text) {
        float width = 0;
        for (char c : text.toCharArray()) {
            width += textWidth(String.valueOf(c)) + 0.8f;
        }
        return width;
    }

    // ------------------------------------------------------------------ misc

    public static void scissor(DrawContext ctx, float x, float y, float w, float h) {
        ctx.enableScissor(Math.round(x), Math.round(y), Math.round(x + w), Math.round(y + h));
    }

    public static void unscissor(DrawContext ctx) {
        ctx.disableScissor();
    }

    public static boolean hovered(double mouseX, double mouseY, float x, float y, float w, float h) {
        return mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + h;
    }

    public static int lerpColor(int a, int b, float t) {
        int aa = (a >>> 24) & 0xFF, ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
        int ba = (b >>> 24) & 0xFF, br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
        int a2 = (int) (aa + (ba - aa) * t);
        int r = (int) (ar + (br - ar) * t);
        int g = (int) (ag + (bg - ag) * t);
        int bl = (int) (ab + (bb - ab) * t);
        return (a2 << 24) | (r << 16) | (g << 8) | bl;
    }
}
