package com.leto.ware.mixin;

import com.leto.ware.modules.world.Ambience;
import net.minecraft.client.option.CloudRenderMode;
import net.minecraft.client.render.CloudRenderer;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Cloud visibility toggle - the colour and height are handled as environment attributes. */
@Mixin(CloudRenderer.class)
public class CloudRendererMixin {

    @Inject(method = "renderClouds", at = @At("HEAD"), cancellable = true)
    private void leto$noClouds(int color, CloudRenderMode mode, float height, Vec3d cameraPos,
                               long ticks, float delta, CallbackInfo ci) {
        if (Ambience.hideClouds()) {
            ci.cancel();
        }
    }
}
