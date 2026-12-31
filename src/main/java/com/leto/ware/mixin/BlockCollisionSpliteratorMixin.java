package com.leto.ware.mixin;

import com.leto.ware.modules.exploit.Phase;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.BlockCollisionSpliterator;
import net.minecraft.world.BlockView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Feeds Phase's collision filter into the client block-collision iterator.
 * Only the collision lookup is filtered; rendering, raycasts and interaction
 * still see the real block states.
 */
@Mixin(BlockCollisionSpliterator.class)
public class BlockCollisionSpliteratorMixin {

    @Redirect(method = "computeNext", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/BlockView;getBlockState(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/block/BlockState;"))
    private BlockState leto$phaseCollision(BlockView view, BlockPos pos) {
        BlockState state = view.getBlockState(pos);
        return Phase.filterCollision(pos, state);
    }
}
