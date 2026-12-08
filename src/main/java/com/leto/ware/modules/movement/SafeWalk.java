package com.leto.ware.modules.movement;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.util.Movement;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.Vec2f;
import net.minecraft.util.math.Vec3d;

/**
 * Stops the player on the last supported pixel of a ledge.
 *
 * The sneak version was wrong for the ask: pressing sneak makes the player creep,
 * shrinks the collider and still lets a sprint carry them over the edge. This one
 * rewrites the movement vector for the tick before the step - the component that
 * would leave the ground is removed, the component along the edge is kept - and
 * kills the matching velocity so there is no slide afterwards. No sneak flag, no
 * crouch animation, no camera drop.
 */
public class SafeWalk extends Module {

    private final NumberSetting edge = number("Edge", "Look-ahead distance for the ledge check.", 0.12, 0.02, 0.6, 0.01);
    private final NumberSetting minHeight = number("Min height", "Drops up to this depth are walked.", 1.0, 0.0, 8.0, 0.5);

    private boolean held;

    public SafeWalk() {
        super("SafeWalk", "Stops you at the last pixel of a ledge.", Category.MOVEMENT);
    }

    @Override
    public void onInput(ClientPlayerEntity player) {
        if (!player.isOnGround() || player.getAbilities().flying || player.isSpectator()) {
            release(player);
            return;
        }
        Vec2f move = player.input.getMovementInput();
        if (move.lengthSquared() < 1.0E-4f) {
            release(player);
            return;
        }
        float yaw = (float) Math.toRadians(player.getYaw());
        Vec3d world = new Vec3d(move.x, 0.0, move.y).rotateY(-yaw);
        double look = edge.value();
        double drop = minHeight.value();
        double x = player.getX();
        double z = player.getZ();

        if (Movement.supportedAt(x + world.x * look, z + world.z * look, drop)) {
            release(player);
            return;
        }

        // Split the step: sliding along the edge is allowed, walking off it is not.
        boolean keepX = Movement.supportedAt(x + world.x * look, z, drop);
        boolean keepZ = Movement.supportedAt(x, z + world.z * look, drop);
        Vec3d clamped = new Vec3d(keepX ? world.x : 0.0, 0.0, keepZ ? world.z : 0.0);

        if (clamped.horizontalLengthSquared() < 1.0E-6) {
            Movement.setVector(Vec2f.ZERO);
        } else {
            Vec3d local = clamped.rotateY(yaw);
            Movement.setVector(new Vec2f((float) local.x, (float) local.z));
        }

        // Velocity is applied before the next input sample; leaving it alone is
        // what let a sprint carry the player half a block past the stop point.
        Vec3d velocity = player.getVelocity();
        player.setVelocity(keepX ? velocity.x : 0.0, velocity.y, keepZ ? velocity.z : 0.0);
        held = true;
    }

    private void release(ClientPlayerEntity player) {
        held = false;
    }

    @Override
    public void onDisable() {
        held = false;
    }

    @Override
    public String suffix() {
        return held ? "edge" : "";
    }
}
