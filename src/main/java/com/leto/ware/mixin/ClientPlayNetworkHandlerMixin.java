package com.leto.ware.mixin;

import com.leto.ware.LetoWare;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPlayNetworkHandler.class)
public class ClientPlayNetworkHandlerMixin {

    @Inject(method = "sendChatMessage", at = @At("HEAD"), cancellable = true)
    private void leto$commands(String content, CallbackInfo ci) {
        if (LetoWare.get() == null) {
            return;
        }
        if (LetoWare.get().commands().dispatch(content)) {
            ci.cancel();
        }
    }
}
