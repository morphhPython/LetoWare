package com.leto.ware.mixin;

import com.leto.ware.modules.render.CameraTweaks;
import com.leto.ware.modules.render.FreeCam;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Camera override.
 *
 * Camera.update is the single place that decides where the view sits and which
 * way it faces, so both FreeCam and CameraTweaks hook its tail: FreeCam replaces
 * the position outright, CameraTweaks pushes the third-person distance out and
 * switches the collision clip off. setPos/setRotation are protected, hence the
 * shadow methods and the CameraAccess duck interface.
 */
@Mixin(Camera.class)
public abstract class CameraMixin implements com.leto.ware.util.CameraAccess {

    @Shadow
    protected abstract void setPos(double x, double y, double z);

    @Shadow
    protected abstract void setRotation(float yaw, float pitch);

    @Shadow
    public abstract Vec3d getCameraPos();

    @Shadow
    public abstract float getYaw();

    @Shadow
    public abstract float getPitch();

    @Override
    public void leto$setPos(double x, double y, double z) {
        setPos(x, y, z);
    }

    @Override
    public void leto$setRotation(float yaw, float pitch) {
        setRotation(yaw, pitch);
    }

    @Override
    public void leto$setPosVec(Vec3d pos) {
        setPos(pos.x, pos.y, pos.z);
    }

    @Inject(method = "update", at = @At("TAIL"))
    private void leto$camera(World world, Entity focusedEntity, boolean thirdPerson, boolean inverseView,
                             float tickProgress, CallbackInfo ci) {
        FreeCam freeCam = FreeCam.get();
        if (freeCam != null && freeCam.enabled()) {
            freeCam.applyCamera((Camera) (Object) this);
            return;
        }
        CameraTweaks tweaks = CameraTweaks.get();
        if (tweaks != null && tweaks.enabled()) {
            tweaks.applyCamera((Camera) (Object) this, focusedEntity, thirdPerson);
        }
    }
}


