package com.leto.ware.mixin;

import com.leto.ware.modules.movement.NoSlow;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Cobweb slowdown lives in Entity.slowMovement in 1.21.11 - there is no
 * getVelocityMultiplier override to hook on the block state any more. Cancelling
 * the call for a cobweb is what makes NoSlow's web toggle actually move at full
 * speed instead of crawling.
 */
@Mixin(Entity.class)
public class EntitySlowMixin {

    @Inject(method = "slowMovement", at = @At("HEAD"), cancellable = true)
    private void leto$noSlowWeb(BlockState state, Vec3d multiplier, CallbackInfo ci) {
        if (!NoSlow.webs()) {
            return;
        }
        Entity self = (Entity) (Object) this;
        if (self != com.leto.ware.LetoWare.mc().player) {
            return;
        }
        if (state.isOf(Blocks.COBWEB) || state.isOf(Blocks.POWDER_SNOW)) {
            ci.cancel();
        }
    }
}
