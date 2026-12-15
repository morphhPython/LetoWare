package com.leto.ware.mixin;

import com.leto.ware.modules.render.NoRender;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.hud.InGameOverlayRenderer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The screen overlays that live in InGameOverlayRenderer in 1.21.11.
 *
 * <p>Fire, water and the totem pop were all moved out of InGameHud; the old
 * renderMiscOverlays injection no longer covers any of them. Each toggle maps to
 * its own method here so switching off fire does not take the water blur with
 * it. The pumpkin blur does not exist in 1.21.11 - the toggle was removed rather
 * than left as a switch that cannot do anything.
 */
@Mixin(InGameOverlayRenderer.class)
public class InGameOverlayRendererMixin {

    @Inject(method = "renderUnderwaterOverlay", at = @At("HEAD"), cancellable = true)
    private static void leto$noWater(MinecraftClient client, MatrixStack matrices,
                                     VertexConsumerProvider consumers, CallbackInfo ci) {
        if (NoRender.hide(n -> n.water)) {
            ci.cancel();
        }
    }

    @Inject(method = "renderFireOverlay", at = @At("HEAD"), cancellable = true)
    private static void leto$noFire(MatrixStack matrices, VertexConsumerProvider consumers,
                                    Sprite sprite, CallbackInfo ci) {
        if (NoRender.hide(n -> n.fire)) {
            ci.cancel();
        }
    }

    @Inject(method = "renderFloatingItem", at = @At("HEAD"), cancellable = true)
    private void leto$noTotem(MatrixStack matrices, float tickDelta,
                              net.minecraft.client.render.command.OrderedRenderCommandQueue queue,
                              CallbackInfo ci) {
        if (NoRender.hide(n -> n.totem)) {
            ci.cancel();
        }
    }
}
