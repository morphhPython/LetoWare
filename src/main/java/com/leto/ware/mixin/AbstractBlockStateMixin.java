package com.leto.ware.mixin;

import com.leto.ware.modules.render.XRay;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractBlock.AbstractBlockState.class)
public class AbstractBlockStateMixin {

    @Inject(method = "isOpaqueFullCube", at = @At("HEAD"), cancellable = true)
    private void leto$xrayOpaque(CallbackInfoReturnable<Boolean> cir) {
        if (!XRay.active()) {
            return;
        }
        var state = (AbstractBlock.AbstractBlockState) (Object) this;
        if (!XRay.visible(state.getBlock())) {
            cir.setReturnValue(false);
        }
    }

    /**
     * The parameter is BlockState, not AbstractBlockState: 1.21.11 declares
     * isSideInvisible(BlockState, Direction) on the inner class. Declaring the
     * narrower type here fails the mixin descriptor check at class load.
     */
    @Inject(method = "isSideInvisible", at = @At("HEAD"), cancellable = true)
    private void leto$xraySide(BlockState state, net.minecraft.util.math.Direction direction,
                               CallbackInfoReturnable<Boolean> cir) {
        if (XRay.active() && !XRay.visible(((AbstractBlock.AbstractBlockState) (Object) this).getBlock())) {
            cir.setReturnValue(true);
        }
    }
}
