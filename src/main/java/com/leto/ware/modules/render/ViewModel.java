package com.leto.ware.modules.render;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemDisplayContext;

/**
 * mcgui ViewModel: first-person hand/item position, scale, mirror and reset.
 * HeldItemRendererMixin calls {@link #apply(MatrixStack, ItemDisplayContext)}
 * before the hand stack is built. Values ease toward their targets at the same
 * 60 Hz exponential weight the original uses.
 */
public class ViewModel extends Module {

    private static final float SMOOTH_BASE = 0.45f;
    private static final float SMOOTH_DECAY = 0.55f;
    private static ViewModel instance;

    private final BoolSetting mirror = bool("Mirror", "Left hand mirrors the right-hand transform.", false);
    private final BoolSetting reset = bool("Reset", "Snap to the configured transform instantly.", false);
    private final NumberSetting rightX = number("Right X", "Right hand X offset.", 0.0, -2.0, 2.0, 0.01);
    private final NumberSetting rightY = number("Right Y", "Right hand Y offset.", 0.0, -2.0, 2.0, 0.01);
    private final NumberSetting rightScale = number("Right scale", "Right hand scale.", 1.0, 0.0, 3.0, 0.01);
    private final NumberSetting leftX = number("Left X", "Left hand X offset.", 0.0, -2.0, 2.0, 0.01);
    private final NumberSetting leftY = number("Left Y", "Left hand Y offset.", 0.0, -2.0, 2.0, 0.01);
    private final NumberSetting leftScale = number("Left scale", "Left hand scale.", 1.0, 0.0, 3.0, 0.01);

    private float rightCurrentX, rightCurrentY, rightCurrentScale = 1f;
    private float leftCurrentX, leftCurrentY, leftCurrentScale = 1f;
    private long lastNanos;

    public ViewModel() {
        super("ViewModel", "First-person hand position, scale and mirror.", Category.RENDER);
        instance = this;
    }

    public static ViewModel instance() {
        return instance;
    }

    @Override
    public void onDisable() {
        rightCurrentX = rightCurrentY = 0f;
        rightCurrentScale = 1f;
        leftCurrentX = leftCurrentY = 0f;
        leftCurrentScale = 1f;
        lastNanos = 0L;
    }

    private void update() {
        long now = System.nanoTime();
        float delta = lastNanos == 0L ? 0f : (now - lastNanos) / 1_000_000_000f;
        lastNanos = now;
        float step = Math.min(delta, 0.25f);
        float weight = step <= 0f ? SMOOTH_BASE : 1f - (float) Math.pow(SMOOTH_DECAY, step * 60f);

        boolean mirrored = mirror.value();
        float rx = rightX.floatValue();
        float ry = rightY.floatValue();
        float rs = rightScale.floatValue();
        float lx = mirrored ? -rx : leftX.floatValue();
        float ly = mirrored ? ry : leftY.floatValue();
        float ls = mirrored ? rs : leftScale.floatValue();

        if (reset.value()) {
            rightCurrentX = rx;
            rightCurrentY = ry;
            rightCurrentScale = rs;
            leftCurrentX = lx;
            leftCurrentY = ly;
            leftCurrentScale = ls;
        } else {
            rightCurrentX += (rx - rightCurrentX) * weight;
            rightCurrentY += (ry - rightCurrentY) * weight;
            rightCurrentScale += (rs - rightCurrentScale) * weight;
            leftCurrentX += (lx - leftCurrentX) * weight;
            leftCurrentY += (ly - leftCurrentY) * weight;
            leftCurrentScale += (ls - leftCurrentScale) * weight;
        }
        if (Math.abs(rx - rightCurrentX) < 1.0E-5f) rightCurrentX = rx;
        if (Math.abs(ry - rightCurrentY) < 1.0E-5f) rightCurrentY = ry;
        if (Math.abs(rs - rightCurrentScale) < 1.0E-5f) rightCurrentScale = rs;
        if (Math.abs(lx - leftCurrentX) < 1.0E-5f) leftCurrentX = lx;
        if (Math.abs(ly - leftCurrentY) < 1.0E-5f) leftCurrentY = ly;
        if (Math.abs(ls - leftCurrentScale) < 1.0E-5f) leftCurrentScale = ls;
    }

    /** Called from HeldItemRendererMixin for first-person hand contexts. */
    public static void apply(MatrixStack matrices, ItemDisplayContext context) {
        ViewModel self = instance;
        if (self == null || !self.enabled() || matrices == null || context == null) {
            return;
        }
        boolean right = context == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND;
        boolean left = context == ItemDisplayContext.FIRST_PERSON_LEFT_HAND;
        if (!right && !left) {
            return;
        }
        self.update();
        float x = right ? self.rightCurrentX : self.leftCurrentX;
        float y = right ? self.rightCurrentY : self.leftCurrentY;
        float s = right ? self.rightCurrentScale : self.leftCurrentScale;
        if (Math.abs(x) > 1.0E-5f || Math.abs(y) > 1.0E-5f) {
            matrices.translate(x, y, 0.0f);
        }
        if (Math.abs(s - 1.0f) > 1.0E-5f && s > 1.0E-4f) {
            matrices.scale(s, s, s);
        }
    }
}
