package com.leto.ware.mixin;

import com.leto.ware.modules.player.FastBreak;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Break speed multiplier.
 *
 * getBlockBreakingSpeed is what the client uses to advance break progress, so
 * scaling it here makes the same progressive packets finish sooner. A packet burst
 * would be rejected; a faster client-side progress bar is not.
 */
@Mixin(PlayerEntity.class)
public class PlayerEntitySpeedMixin {

    @Inject(method = "getBlockBreakingSpeed", at = @At("RETURN"), cancellable = true)
    private void leto$fastBreak(BlockState state, CallbackInfoReturnable<Float> cir) {
        PlayerEntity self = (PlayerEntity) (Object) this;
        if (self != com.leto.ware.LetoWare.mc().player) {
            return;
        }
        float factor = FastBreak.factor(state);
        if (factor <= 1f) {
            return;
        }
        cir.setReturnValue(cir.getReturnValue() * factor);
    }
}
