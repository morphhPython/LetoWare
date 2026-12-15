package com.leto.ware.mixin;

import com.leto.ware.modules.render.NoRender;
import com.leto.ware.modules.world.Ambience;
import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributeInterpolator;
import net.minecraft.world.attribute.EnvironmentAttributes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Environment attribute override.
 *
 * Sky colour, cloud colour, cloud height and star brightness are not world fields
 * in 1.21.11 - they are environment attributes resolved per position through this
 * interpolator. Swapping the returned value here is the only place a client-side
 * override reaches the renderer.
 */
@Mixin(EnvironmentAttributeInterpolator.class)
public class EnvironmentAttributeMixin {

    @SuppressWarnings("unchecked")
    @Inject(method = "get", at = @At("RETURN"), cancellable = true)
    private <Value> void leto$ambience(EnvironmentAttribute<Value> attribute, float partialTick,
                                       CallbackInfoReturnable<Value> cir) {
        if (NoRender.hide(n -> n.fog)
                && (attribute == EnvironmentAttributes.FOG_END_DISTANCE_VISUAL
                || attribute == EnvironmentAttributes.FOG_START_DISTANCE_VISUAL
                || attribute == EnvironmentAttributes.SKY_FOG_END_DISTANCE_VISUAL)) {
            // Start at the far plane and end past it: the fog blend factor stays
            // at zero for every vertex inside the render distance, which is the
            // only way to kill distance fog without owning the fog shader.
            cir.setReturnValue((Value) (Object) Float.valueOf(attribute == EnvironmentAttributes.FOG_START_DISTANCE_VISUAL
                    ? 0.0f : Float.MAX_VALUE));
            return;
        }
        if (Ambience.cloudColourSet() && attribute == EnvironmentAttributes.CLOUD_COLOR_VISUAL) {
            cir.setReturnValue((Value) (Object) Integer.valueOf(Ambience.cloudColour() & 0x00FFFFFF));
        } else if (Ambience.skyColourSet() && attribute == EnvironmentAttributes.SKY_COLOR_VISUAL) {
            cir.setReturnValue((Value) (Object) Integer.valueOf(Ambience.skyColour()));
        } else if (Ambience.cloudHeightSet() && attribute == EnvironmentAttributes.CLOUD_HEIGHT_VISUAL) {
            cir.setReturnValue((Value) (Object) Float.valueOf(Ambience.cloudHeight()));
        } else if (Ambience.forceStars() && attribute == EnvironmentAttributes.STAR_BRIGHTNESS_VISUAL) {
            cir.setReturnValue((Value) (Object) Float.valueOf(1.0f));
        }
    }
}
