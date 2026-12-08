package com.leto.ware.mixin;

import com.leto.ware.modules.misc.Timer;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Timer hack. The counter is fed a synthetic clock: real deltas are scaled by the
 * module multiplier, then re-accumulated, so the internal delta equals
 * realDelta * multiplier without ever touching the server's own tick loop.
 */
@Mixin(RenderTickCounter.Dynamic.class)
public class TimerMixin {

    private static long leto$realLast = -1;
    private static long leto$virtualLast = -1;

    @ModifyVariable(method = "beginRenderTick", at = @At("HEAD"), argsOnly = true, index = 1)
    private long leto$timer(long timeMillis) {
        float multiplier = Timer.multiplier();
        if (leto$realLast < 0 || leto$virtualLast < 0) {
            leto$realLast = timeMillis;
            leto$virtualLast = timeMillis;
            return timeMillis;
        }
        long realDelta = timeMillis - leto$realLast;
        if (realDelta < 0 || realDelta > 1000) {
            // A paused window produces garbage deltas - resync instead of scaling them.
            leto$realLast = timeMillis;
            leto$virtualLast = timeMillis;
            return timeMillis;
        }
        long virtualDelta = Math.round(realDelta * Math.max(0.1f, multiplier));
        leto$realLast = timeMillis;
        leto$virtualLast += virtualDelta;
        return leto$virtualLast;
    }
}
