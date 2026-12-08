package com.leto.ware.mixin;

import com.leto.ware.modules.render.Fullbright;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.world.dimension.DimensionType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Fullbright, the part that actually works.
 *
 * The gamma option is clamped to 0..1 by vanilla, so setting 16 is silently
 * reduced and caves stay dark. Every lightmap texel is built from these two
 * brightness helpers, so forcing their return value to 1.0 lights the whole world
 * without touching the option file.
 */
@Mixin(LightmapTextureManager.class)
public class LightmapMixin {

    @Inject(method = "getBrightness(Lnet/minecraft/world/dimension/DimensionType;I)F", at = @At("RETURN"), cancellable = true)
    private static void leto$brightness(DimensionType dimension, int light, CallbackInfoReturnable<Float> cir) {
        if (Fullbright.lightmap()) {
            cir.setReturnValue(1.0f);
        }
    }

    @Inject(method = "getBrightness(FI)F", at = @At("RETURN"), cancellable = true)
    private static void leto$brightnessFactor(float factor, int light, CallbackInfoReturnable<Float> cir) {
        if (Fullbright.lightmap()) {
            cir.setReturnValue(1.0f);
        }
    }
}
