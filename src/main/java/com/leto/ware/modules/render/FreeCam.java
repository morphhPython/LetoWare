package com.leto.ware.modules.render;

import com.leto.ware.util.CameraAccess;
import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;
import net.minecraft.client.render.Camera;
import net.minecraft.util.math.Vec3d;

/**
 * Detached camera.
 *
 * The player body is pinned on the spot it held when the module was enabled and
 * the view is driven by the same look direction, so the mouse aims the camera and
 * WASD flies it. The actual repositioning happens in CameraMixin, which calls
 * applyCamera on the tail of Camera.update.
 */
public class FreeCam extends Module {

    private static FreeCam instance;

    private final NumberSetting speed = number("Speed", "Horizontal fly speed.", 1.0, 0.1, 5.0, 0.05);
    private final NumberSetting vertical = number("Vertical", "Vertical fly speed.", 1.0, 0.1, 5.0, 0.05);

    private final BoolSetting freeze = bool("Freeze player", "Hold the player in place.", true);
    private final BoolSetting showHand = bool("Show hand", "Render the first person hand.", false);
    private final BoolSetting snapBack = bool("Snap back", "Return to the player on disable.", true);

    private Vec3d position = Vec3d.ZERO;
    private Vec3d frozen = null;
    private boolean ready;

    public FreeCam() {
        super("FreeCam", "Detached flying camera.", Category.RENDER);
        instance = this;
    }

    public static FreeCam get() {
        return instance;
    }

    public static boolean active() {
        return instance != null && instance.enabled();
    }

    /** Read by GameRendererMixin: hiding the hand is the only way to sell the effect. */
    public static boolean hideHand() {
        return active() && !instance.showHand.value();
    }

    @Override
    public void onEnable() {
        if (mc.player == null || mc.gameRenderer.getCamera() == null) {
            return;
        }
        position = mc.gameRenderer.getCamera().getCameraPos();
        frozen = mc.player.getEntityPos();
        ready = true;
    }

    @Override
    public void onDisable() {
        ready = false;
        frozen = null;
    }

    @Override
    public void onTick() {
        if (!inGame()) {
            return;
        }
        if (!ready) {
            onEnable();
        }
        if (freeze.value() && frozen != null) {
            // Position is pinned, not velocity: pinning velocity still lets the
            // player fall, and the server sees the fall packets.
            mc.player.setPosition(frozen.x, frozen.y, frozen.z);
            mc.player.setVelocity(0, 0, 0);
        }

        float yaw = (float) Math.toRadians(mc.player.getYaw());
        Vec3d forward = new Vec3d(-Math.sin(yaw), 0, Math.cos(yaw));
        Vec3d right = new Vec3d(-Math.cos(yaw), 0, -Math.sin(yaw));

        Vec3d move = Vec3d.ZERO;
        if (mc.options.forwardKey.isPressed()) {
            move = move.add(forward);
        }
        if (mc.options.backKey.isPressed()) {
            move = move.subtract(forward);
        }
        if (mc.options.rightKey.isPressed()) {
            move = move.add(right);
        }
        if (mc.options.leftKey.isPressed()) {
            move = move.subtract(right);
        }
        if (mc.options.jumpKey.isPressed()) {
            move = move.add(0, vertical.value(), 0);
        }
        if (mc.options.sneakKey.isPressed()) {
            move = move.subtract(0, vertical.value(), 0);
        }
        if (move.lengthSquared() > 0) {
            position = position.add(move.normalize().multiply(speed.value() * 0.42));
        }
    }

    /** Called from CameraMixin after vanilla computed the camera. */
    public void applyCamera(Camera camera) {
        if (!ready || mc.player == null) {
            return;
        }
        CameraAccess access = (CameraAccess) camera;
        access.leto$setPosVec(position);
        access.leto$setRotation(mc.player.getYaw(), mc.player.getPitch());
    }
}

