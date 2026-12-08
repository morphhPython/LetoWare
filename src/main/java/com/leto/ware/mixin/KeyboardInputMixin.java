package com.leto.ware.mixin;

import com.leto.ware.LetoWare;
import net.minecraft.client.input.Input;
import net.minecraft.client.input.KeyboardInput;
import net.minecraft.client.network.ClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Input hook that runs after the keys have been read and before the player moves.
 *
 * Module.onTick fires at the end of the client tick, which is one whole movement
 * tick too late: a sneak written there is replaced by the next KeyboardInput.tick
 * and never reaches the collision code. SafeWalk and NoClip both need the flag
 * before the movement, so they are dispatched from here.
 */
@Mixin(KeyboardInput.class)
public class KeyboardInputMixin {

    @Inject(method = "tick", at = @At("TAIL"), require = 1)
    private void leto$input(CallbackInfo ci) {
        if (LetoWare.get() == null) {
            return;
        }
        ClientPlayerEntity player = LetoWare.mc().player;
        if (player == null) {
            return;
        }
        // Only the input instance the player is actually using.
        if (player.input != (Input) (Object) this) {
            return;
        }
        LetoWare.get().modules().onInput(player);
    }
}
