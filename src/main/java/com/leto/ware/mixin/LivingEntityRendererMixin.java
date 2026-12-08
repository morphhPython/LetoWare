package com.leto.ware.mixin;

import com.leto.ware.modules.render.Chams;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Chams swaps the entity render layer for the translucent one, which lets the
 * colour settings drive the tint.
 * <p>
 * 1.21.11 changed getRenderLayer to take a LivingEntityRenderState - declaring
 * LivingEntity here binds a descriptor that never matches and the mixin dies at
 * class load. The state carries the player skin, which is all the layer swap
 * needs.
 */
@Mixin(LivingEntityRenderer.class)
public class LivingEntityRendererMixin {

    @Inject(method = "getRenderLayer", at = @At("HEAD"), cancellable = true)
    private void leto$chams(LivingEntityRenderState state, boolean showBody, boolean translucent,
                            boolean showOutline, CallbackInfoReturnable<RenderLayer> cir) {
        if (!(state instanceof PlayerEntityRenderState player)) {
            return;
        }
        Chams chams = Chams.get();
        if (chams == null || !chams.shouldDrawPlayers()) {
            return;
        }
        cir.setReturnValue(RenderLayers.entityTranslucent(player.skinTextures.body().texturePath()));
    }
}
