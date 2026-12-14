package com.leto.ware.theme;

/** Immutable palette. Alpha is baked into every constant. */
public record Palette(String name,
                      int accent,
                      int accentSoft,
                      int background,
                      int panel,
                      int card,
                      int cardHover,
                      int border,
                      int text,
                      int textDim,
                      int textMuted,
                      int success,
                      int danger) {

    public static Palette of(String name, int accent) {
        int background = blend(0x000000, accent, 0.035f) | 0xFF000000;
        int panel = blend(0x080A09, accent, 0.06f) | 0xFF000000;
        int card = blend(0x0C0F0D, accent, 0.05f) | 0xFF000000;
        int cardHover = blend(0x121712, accent, 0.08f) | 0xFF000000;
        return new Palette(
                name,
                accent | 0xFF000000,
                (accent & 0xFFFFFF) | 0x33000000,
                background,
                panel,
                card,
                cardHover,
                blend(0xFFFFFF, accent, 0.35f) | 0x22FFFFFF,
                0xFFE9F2EC,
                0xFF9AA79F,
                0xFF5D6A63,
                0xFF3BE07A,
                0xFFE5484D
        );
    }

    public Palette withAccent(int argb) {
        int rgb = argb & 0xFFFFFF;
        return new Palette(name, rgb | 0xFF000000, rgb | 0x33000000, background, panel, card, cardHover,
                blend(0xFFFFFF, rgb, 0.35f) | 0x22FFFFFF, text, textDim, textMuted, success, danger);
    }

    public int alpha(int color, int a) {
        return (color & 0xFFFFFF) | (Math.max(0, Math.min(255, a)) << 24);
    }

    /** Body of a glass sheet: near-black with the accent folded in. */
    public int glassTint() {
        return blend(0x05070A, accent, 0.10f) | 0xC8000000;
    }

    /** Deepest layer, behind everything - the backdrop wash. */
    public int glassDeep() {
        return blend(0x020304, accent, 0.05f) | 0xE6000000;
    }

    /** Inner light that reads as a curved surface. */
    public int glassSheen() {
        return alpha(0xFFFFFF, 30);
    }

    /** Bevel. Bright on top, dark underneath. */
    public int glassRim() {
        return alpha(0xFFFFFF, 20);
    }

    /** Accent at a chosen strength, for glows. */
    public int accentGlow(float strength) {
        return alpha(accent, (int) (255 * Math.max(0f, Math.min(1f, strength))));
    }

    public static int blend(int a, int b, float t) {
        int ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
        int br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
        int r = (int) (ar + (br - ar) * t);
        int g = (int) (ag + (bg - ag) * t);
        int bl = (int) (ab + (bb - ab) * t);
        return (r << 16) | (g << 8) | bl;
    }
}
