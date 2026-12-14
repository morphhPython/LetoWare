package com.leto.ware.hud.widgets;

import com.leto.ware.LetoWare;
import com.leto.ware.hud.HudElement;
import com.leto.ware.render.Render2D;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.theme.Palette;
import net.minecraft.client.gui.DrawContext;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * WASD plus mouse buttons on glass, with a click counter.
 *
 * <p>State comes from the key bindings, not from GLFW directly: a rebind moves
 * {@code attackKey} to another button and the widget follows it, where a hard
 * {@code MOUSE_BUTTON_LEFT} check would silently show the wrong key.
 *
 * <p>Clicks are counted on the rising edge of the pressed state and kept in a
 * one-second window. Sampling happens on the client tick, so the readout is a
 * 20 Hz estimate rather than an exact count - which is the same thing every
 * other client shows.
 */
public class Keystrokes extends HudElement {

    private static final float KEY = 22f;
    private static final float TALL = 18f;
    private static final float GAP = 2f;

    private final BoolSetting showMouse = bool("Mouse", "Show LMB and RMB.", true);
    private final BoolSetting showCps = bool("CPS", "Show clicks per second in the mouse keys.", true);
    private final BoolSetting background = bool("Glass", "Draw the glass plate behind the keys.", true);

    private final Deque<Long> leftClicks = new ArrayDeque<>();
    private final Deque<Long> rightClicks = new ArrayDeque<>();
    private boolean leftDown;
    private boolean rightDown;

    public Keystrokes() {
        super("Keystrokes", "WASD and mouse overlay.", 0.012f, 0.30f);
    }

    @Override
    public float width(DrawContext ctx) {
        return KEY * 3 + GAP * 2;
    }

    @Override
    public float height(DrawContext ctx) {
        return showMouse.value() ? TALL * 3 + GAP * 2 : TALL * 2 + GAP;
    }

    @Override
    public void onTick() {
        if (mc.player == null || mc.currentScreen != null) {
            leftDown = false;
            rightDown = false;
            return;
        }
        long now = System.currentTimeMillis();
        boolean left = mc.options.attackKey.isPressed();
        boolean right = mc.options.useKey.isPressed();
        if (left && !leftDown) {
            leftClicks.addLast(now);
        }
        if (right && !rightDown) {
            rightClicks.addLast(now);
        }
        leftDown = left;
        rightDown = right;
        trim(leftClicks, now);
        trim(rightClicks, now);
    }

    private static void trim(Deque<Long> clicks, long now) {
        while (!clicks.isEmpty() && now - clicks.peekFirst() > 1000L) {
            clicks.pollFirst();
        }
        // A stuck key or a very fast macro would grow the window past a second
        // of samples; the cap keeps the deque bounded regardless.
        while (clicks.size() > 40) {
            clicks.pollFirst();
        }
    }

    @Override
    public void draw(DrawContext ctx, float tickDelta) {
        Palette palette = LetoWare.get().themes().current();
        float width = width(ctx);
        float height = height(ctx);

        if (background.value()) {
            Render2D.glass(ctx, 0, 0, width + 4, height + 4, 6, 0f);
        }

        float left = 2;
        float top = 2;

        key(ctx, palette, "W", left + KEY + GAP, top, KEY, TALL,
                mc.options.forwardKey.isPressed());
        float row2 = top + TALL + GAP;
        key(ctx, palette, "A", left, row2, KEY, TALL, mc.options.leftKey.isPressed());
        key(ctx, palette, "S", left + KEY + GAP, row2, KEY, TALL, mc.options.backKey.isPressed());
        key(ctx, palette, "D", left + (KEY + GAP) * 2, row2, KEY, TALL, mc.options.rightKey.isPressed());

        if (showMouse.value()) {
            float row3 = row2 + TALL + GAP;
            float wide = (width - GAP) / 2f;
            mouseKey(ctx, palette, "LMB", left, row3, wide, TALL, leftDown,
                    showCps.value() ? leftClicks.size() : -1);
            mouseKey(ctx, palette, "RMB", left + wide + GAP, row3, wide, TALL, rightDown,
                    showCps.value() ? rightClicks.size() : -1);
        }
    }

    private void key(DrawContext ctx, Palette palette, String label, float x, float y,
                     float w, float h, boolean pressed) {
        if (pressed) {
            Render2D.rounded(ctx, x, y, w, h, 4, palette.accent());
            Render2D.textCentered(ctx, label, x + w / 2f, y + (h - 8) / 2f, 0xFF10141A);
        } else {
            Render2D.glassWell(ctx, x, y, w, h, 4);
            Render2D.rounded(ctx, x, y, w, h, 4, palette.alpha(palette.text(), 10));
            Render2D.textCentered(ctx, label, x + w / 2f, y + (h - 8) / 2f, palette.textDim());
        }
    }

    private void mouseKey(DrawContext ctx, Palette palette, String label, float x, float y,
                          float w, float h, boolean pressed, int cps) {
        if (pressed) {
            Render2D.rounded(ctx, x, y, w, h, 4, palette.accent());
            Render2D.textCentered(ctx, label, x + w / 2f, y + (h - 8) / 2f, 0xFF10141A);
            if (cps >= 0) {
                Render2D.textRight(ctx, String.valueOf(cps), x + w - 3, y + 1, 0xFF10141A);
            }
            return;
        }
        Render2D.glassWell(ctx, x, y, w, h, 4);
        Render2D.rounded(ctx, x, y, w, h, 4, palette.alpha(palette.text(), 10));
        Render2D.textCentered(ctx, label, x + w / 2f, y + (h - 8) / 2f, palette.textDim());
        if (cps >= 0) {
            Render2D.textRight(ctx, String.valueOf(cps), x + w - 3, y + 1, palette.textMuted());
        }
    }
}
