package com.leto.ware.mixin;

import com.leto.ware.modules.render.NoRender;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleManager;
import net.minecraft.particle.ParticleEffect;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Particle kill at the factory, not at the renderer.
 *
 * <p>Cancelling here means the particle is never allocated, never ticked, and
 * never reaches a vertex buffer - hiding it in the renderer would leave the
 * simulation running and the frame cost intact. The overload taking a built
 * particle is not hooked: every spawn in 1.21.11 goes through the effect
 * overload first, and a few mods construct particles directly for effects that
 * are not world particles.
 */
@Mixin(ParticleManager.class)
public class ParticleManagerMixin {

    @Inject(method = "addParticle(Lnet/minecraft/particle/ParticleEffect;DDDDDD)Lnet/minecraft/client/particle/Particle;",
            at = @At("HEAD"), cancellable = true)
    private void leto$noParticles(ParticleEffect effect, double x, double y, double z,
                                  double velocityX, double velocityY, double velocityZ,
                                  CallbackInfoReturnable<Particle> cir) {
        if (NoRender.hide(n -> n.particles)) {
            cir.setReturnValue(null);
        }
    }
}
