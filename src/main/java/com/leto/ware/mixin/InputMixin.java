package com.leto.ware.mixin;

import com.leto.ware.LetoWare;
import com.leto.ware.modules.movement.InventoryMove;
import com.leto.ware.modules.movement.NoSlow;
import net.minecraft.client.input.Input;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.Vec2f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Movement input rewrite.
 *
 * Two jobs, one injection point because both need the final vector:
 *
 * 1. InventoryMove - while a container or the chat is open vanilla stops feeding
 *    key state into the input, so movement dies. The vector is rebuilt from the
 *    live key bindings here instead of trying to re-run KeyboardInput.tick.
 * 2. NoSlow - vanilla multiplies the input by 0.2 while an item is in use; the
 *    same 5x factor restores it, and applying it here keeps every downstream
 *    consumer (sprint, step height, camera bob) consistent.
 */
@Mixin(Input.class)
public class InputMixin {

    @Inject(method = "getMovementInput", at = @At("RETURN"), cancellable = true)
    private void leto$movementInput(CallbackInfoReturnable<Vec2f> cir) {
        ClientPlayerEntity player = LetoWare.mc().player;
        if (player == null) {
            return;
        }

        var screen = LetoWare.mc().currentScreen;
        if (screen != null) {
            if (InventoryMove.allow(screen)) {
                cir.setReturnValue(InventoryMove.rawInput());
            }
            return;
        }

        if (!NoSlow.expandInput() || !player.isUsingItem()) {
            return;
        }
        Vec2f current = cir.getReturnValue();
        if (current == null) {
            return;
        }
        cir.setReturnValue(current.multiply(NoSlow.multiplier()));
    }
}
