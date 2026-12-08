package com.leto.ware.mixin;

import com.leto.ware.util.ServerUtil;
import net.minecraft.client.world.ClientWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientWorld.class)
public class ClientWorldMixin {

    @Inject(method = "tick", at = @At("TAIL"))
    private void leto$tick(CallbackInfo ci) {
        ServerUtil.onWorldTick();
    }
}
