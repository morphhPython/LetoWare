package com.leto.ware.mixin;

import com.leto.ware.modules.render.CustomSkin;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.util.AssetInfo;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Swaps the body skin texture on the render state when CustomSkin is active. */
@Mixin(PlayerEntityRenderer.class)
public class PlayerEntityRendererMixin {

    @Inject(method = "updateRenderState(Lnet/minecraft/entity/PlayerLikeEntity;Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;F)V",
            at = @At("TAIL"))
    private void leto$customSkin(net.minecraft.entity.PlayerLikeEntity entity,
                                 PlayerEntityRenderState state, float tickDelta, CallbackInfo ci) {
        CustomSkin skin = CustomSkin.get();
        if (skin == null || !skin.enabled() || state == null || state.skinTextures == null) {
            return;
        }
        Identifier texture = skin.textureFor(state.id);
        if (texture == null) {
            return;
        }
        SkinTextures old = state.skinTextures;
        // The renderer samples texturePath() directly. The single-argument
        // TextureAssetInfo derives textures/<path>.png from the id, which never
        // matches the dynamic texture registered under letoware:custom_skin;
        // passing the id explicitly as the texture path keeps both in sync.
        AssetInfo.TextureAsset body = new AssetInfo.TextureAssetInfo(texture, texture);
        state.skinTextures = new SkinTextures(body, old.cape(), old.elytra(), skin.skinModel(), old.secure());
    }
}
