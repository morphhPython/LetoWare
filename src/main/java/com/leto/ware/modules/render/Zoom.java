package com.leto.ware.modules.render;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;

/**
 * OptiFine-style zoom. While the module is enabled the world FOV is divided by
 * the zoom factor; the projection matrix, ESP projection and hand all share
 * {@link #modifyFov(float)} so nothing drifts off-centre while zoomed.
 *
 * <p>Transitions ease at 14 % per frame by default; the smooth switch off makes
 * the zoom instant for a scope feel. The module is meant to sit on a bind, so
 * holding the key zooms and releasing restores vanilla FOV.
 */
public class Zoom extends Module {

    private static Zoom instance;

    private final NumberSetting factor = number("Factor", "FOV divisor while zoomed.", 3.0, 1.25, 8.0, 0.25, "x");
    private final BoolSetting smooth = bool("Smooth", "Ease into and out of the zoom.", true);
    private final BoolSetting reduceSensitivity = bool("Lower sensitivity", "Slow the mouse while zoomed.", true);

    private float applied = 1f;
    private long lastNanos;

    public Zoom() {
        super("Zoom", "Hold to zoom the field of view.", Category.RENDER);
        instance = this;
    }

    public static Zoom get() {
        return instance;
    }

    public static float modifyFov(float original) {
        Zoom zoom = instance;
        if (zoom == null) {
            return original;
        }
        return zoom.apply(original);
    }

    private float apply(float original) {
        long now = System.nanoTime();
        float delta = lastNanos == 0L ? 0.016f : Math.min(0.25f, (now - lastNanos) / 1_000_000_000f);
        lastNanos = now;

        float target = enabled() ? factor.floatValue() : 1f;
        if (smooth.value()) {
            float weight = 1f - (float) Math.pow(0.04, delta * 4f);
            applied += (target - applied) * weight;
            if (Math.abs(target - applied) < 0.005f) {
                applied = target;
            }
        } else {
            applied = target;
        }
        if (applied <= 1.0001f) {
            return original;
        }
        return (float) Math.max(12.0, original / applied);
    }

    /** Sensitivity scale for the current zoom state. */
    public static float sensitivityScale() {
        Zoom zoom = instance;
        if (zoom == null || !zoom.enabled() || !zoom.reduceSensitivity.value()) {
            return 1f;
        }
        return 1f / Math.max(1f, zoom.applied);
    }

    @Override
    public void onDisable() {
        applied = 1f;
        lastNanos = 0L;
    }

    @Override
    public boolean holdBind() {
        return true;
    }

    @Override
    public String suffix() {
        return String.format("%.2fx", factor.value());
    }
}
