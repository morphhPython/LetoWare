package com.leto.ware.mixin;

import com.leto.ware.modules.render.Zoom;
import net.minecraft.client.Mouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Zoom sensitivity. While the Zoom module is enabled the raw cursor delta is
 * scaled down by the same factor the FOV is divided by, which is what keeps the
 * crosshair controllable at 3x-8x.
 */
@Mixin(Mouse.class)
public class MouseMixin {

    @Shadow
    private double cursorDeltaX;

    @Shadow
    private double cursorDeltaY;

    @Inject(method = "onCursorPos", at = @At("TAIL"))
    private void leto$zoomSensitivity(long window, double x, double y, CallbackInfo ci) {
        float scale = Zoom.sensitivityScale();
        if (scale == 1f) {
            return;
        }
        cursorDeltaX *= scale;
        cursorDeltaY *= scale;
    }
}
