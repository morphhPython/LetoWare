package com.leto.ware.modules.render;

import com.leto.ware.util.CameraAccess;
import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;

/**
 * Camera distance, field of view and vertical offset.
 *
 * Vanilla computes the third-person camera position and then clips it against
 * terrain. Both are replaced here: the position is rebuilt from the eye point and
 * the look vector, which gives an arbitrary distance with no clipping, and the
 * projection matrix is patched in GameRendererMixin for the FOV.
 */
public class CameraTweaks extends Module {

    private static CameraTweaks instance;

    private final NumberSetting distance = number("Distance", "Third person distance.", 6.0, 1.0, 40.0, 0.5);
    private final NumberSetting fov = number("FOV", "Field of view override.", 90.0, 30.0, 160.0, 1.0);
    private final NumberSetting cameraY = number("Camera Y", "Vertical camera offset.", 0.0, -2.0, 3.0, 0.05);

    private final BoolSetting noClip = bool("No clip", "Camera ignores walls.", true);
    private final BoolSetting customDistance = bool("Custom distance", "Override the third person distance.", false);
    private final BoolSetting customFov = bool("Custom FOV", "Override the field of view.", false);

    public CameraTweaks() {
        super("CameraTweaks", "Camera distance, FOV and offset.", Category.RENDER);
        instance = this;
    }

    public static CameraTweaks get() {
        return instance;
    }

    public static float fovOverride(float original) {
        if (instance == null || !instance.enabled() || !instance.customFov.value()) {
            return original;
        }
        return instance.fov.floatValue();
    }

    /** Called from CameraMixin after vanilla computed the camera. */
    public void applyCamera(Camera camera, Entity focused, boolean thirdPerson) {
        if (focused == null) {
            return;
        }
        // First person is untouched on purpose. Any offset there moves the eye
        // point away from the hitbox the server knows about, and the hand model,
        // the crosshair raycast and the FOV all read as broken.
        if (!thirdPerson) {
            return;
        }
        CameraAccess access = (CameraAccess) camera;

        Vec3d eye = focused.getEyePos();
        float yaw = (float) Math.toRadians(camera.getYaw());
        float pitch = (float) Math.toRadians(camera.getPitch());
        Vec3d look = new Vec3d(
                -Math.sin(yaw) * Math.cos(pitch),
                -Math.sin(pitch),
                Math.cos(yaw) * Math.cos(pitch));

        double dist = customDistance.value() ? distance.value() : 4.0;
        Vec3d target = eye.subtract(look.multiply(dist)).add(0, cameraY.value(), 0);
        access.leto$setPosVec(target);
    }

    /** noClip is honoured by rebuilding the position ourselves; kept for the GUI. */
    public boolean noClip() {
        return noClip.value();
    }

    @Override
    public String suffix() {
        return customDistance.value() ? String.format("%.0f m", distance.value()) : "";
    }
}

