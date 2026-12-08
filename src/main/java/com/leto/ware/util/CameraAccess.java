package com.leto.ware.util;

/** Duck interface so modules can drive the camera without a public API. */
public interface CameraAccess {

    void leto$setPos(double x, double y, double z);

    void leto$setRotation(float yaw, float pitch);

    void leto$setPosVec(net.minecraft.util.math.Vec3d pos);
}

