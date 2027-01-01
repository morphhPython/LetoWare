package com.leto.ware.mixin;

import com.leto.ware.modules.player.NoHurtCam;
import com.leto.ware.modules.render.CameraTweaks;
import com.leto.ware.modules.render.FreeCam;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public class GameRendererMixin {

    @Inject(method = "tiltViewWhenHurt", at = @At("HEAD"), cancellable = true)
    private void leto$noHurtCam(net.minecraft.client.util.math.MatrixStack matrices, float tickDelta, CallbackInfo ci) {
        // 1.21.11 passes the matrix stack into this one now; the old float-only
        // descriptor fails the mixin check at class load.
        // NoRender carries the same toggle: one module is enough to kill the
        // tilt, and two independent switches read as a bug.
        if (NoHurtCam.active() || com.leto.ware.modules.render.NoRender.hide(n -> n.hurtCam)) {
            ci.cancel();
        }
    }

    @Inject(method = "bobView", at = @At("HEAD"), cancellable = true)
    private void leto$noBob(net.minecraft.client.util.math.MatrixStack matrices, float tickDelta, CallbackInfo ci) {
        // Bob is a camera effect, so FreeCam has to kill it or the detached view
        // shakes with the frozen body.
        if (NoHurtCam.noBob() || FreeCam.active()) {
            ci.cancel();
        }
    }

    /**
     * FOV override + capture. The projection matrix is built from this one
     * float, so replacing the argument is enough - rebuilding the matrix by hand
     * would drop the near/far planes and the depth convention with them.
     *
     * The value that wins is also handed to the 2D projection, because sprinting
     * and every other FOV modifier multiply the slider value: projecting with the
     * slider alone made ESP boxes drift away from their entity off-centre.
     */
    @ModifyVariable(method = "getBasicProjectionMatrix", at = @At("HEAD"), argsOnly = true, require = 1)
    private float leto$fov(float fov) {
        return com.leto.ware.modules.render.Zoom.modifyFov(CameraTweaks.fovOverride(fov));
    }

    /**
     * The FOV the world is actually rendered with.
     *
     * Captured here, on the one call that builds the world matrix, because the
     * same helper is also used for screen-space helpers with a plain 70 degree
     * FOV - taking the last call of the frame would hand the 2D projection the
     * wrong number again.
     */
    @ModifyArg(method = "renderWorld",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/render/GameRenderer;getBasicProjectionMatrix(F)Lorg/joml/Matrix4f;"),
            index = 0, require = 1)
    private float leto$captureFov(float fov) {
        com.leto.ware.render.Projection.setFrameFov(
                com.leto.ware.modules.render.Zoom.modifyFov(CameraTweaks.fovOverride(fov)));
        return fov;
    }

    @Inject(method = "renderHand", at = @At("HEAD"), cancellable = true)
    private void leto$hideHand(CallbackInfo ci) {
        if (FreeCam.hideHand()) {
            ci.cancel();
        }
    }

    /**
     * AspectRatio stretch. Scaling clip-space x is the whole trick: the depth
     * buffer, the near/far planes and the vertical FOV stay exactly as vanilla
     * built them, only the horizontal extent changes.
     */
    @Inject(method = "getBasicProjectionMatrix", at = @At("RETURN"), cancellable = true, require = 1)
    private void leto$aspect(float fov, org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<org.joml.Matrix4f> cir) {
        float scale = com.leto.ware.modules.render.AspectRatio.xScale();
        if (Math.abs(scale - 1.0f) < 1.0E-4f) {
            return;
        }
        org.joml.Matrix4f matrix = cir.getReturnValue();
        if (matrix == null) {
            return;
        }
        cir.setReturnValue(new org.joml.Matrix4f(matrix).scale(scale, 1.0f, 1.0f));
    }
}
