package com.leto.ware.mixin;

import com.leto.ware.modules.render.ViewModel;
import com.leto.ware.render.model.WeaponViewRenderer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Applies ViewModel's hand transform and swaps in 3D weapon viewmodels. */
@Mixin(HeldItemRenderer.class)
public class HeldItemRendererMixin {

    @Inject(method = "renderItem(Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/item/ItemStack;Lnet/minecraft/item/ItemDisplayContext;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;I)V",
            at = @At("HEAD"), cancellable = true)
    private void leto$viewModel(LivingEntity entity, ItemStack stack, ItemDisplayContext displayContext,
                                MatrixStack matrices, OrderedRenderCommandQueue queue,
                                int light, CallbackInfo ci) {
        ViewModel.apply(matrices, displayContext);
        if (WeaponViewRenderer.render(entity, stack, displayContext, matrices, queue, light)) {
            ci.cancel();
        }
    }
}
