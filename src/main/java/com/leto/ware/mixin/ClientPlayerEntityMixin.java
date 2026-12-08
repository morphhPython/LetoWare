package com.leto.ware.mixin;

import com.leto.ware.LetoWare;
import com.leto.ware.modules.movement.InventoryMove;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.PlayerInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPlayerEntity.class)
public class ClientPlayerEntityMixin {

    /** Movement input while a container screen is open. */
    @Inject(method = "tickMovement", at = @At("HEAD"))
    private void leto$inventoryMove(CallbackInfo ci) {
        ClientPlayerEntity player = (ClientPlayerEntity) (Object) this;
        if (LetoWare.mc().currentScreen == null) {
            return;
        }
        if (!InventoryMove.allow(LetoWare.mc().currentScreen)) {
            return;
        }
        player.input.playerInput = new PlayerInput(
                LetoWare.mc().options.forwardKey.isPressed(),
                LetoWare.mc().options.backKey.isPressed(),
                LetoWare.mc().options.leftKey.isPressed(),
                LetoWare.mc().options.rightKey.isPressed(),
                LetoWare.mc().options.jumpKey.isPressed(),
                LetoWare.mc().options.sneakKey.isPressed(),
                LetoWare.mc().options.sprintKey.isPressed());
    }
}
