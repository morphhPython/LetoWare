package com.leto.ware.modules.movement;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;
import net.minecraft.entity.Entity;
import net.minecraft.entity.vehicle.AbstractBoatEntity;
import net.minecraft.util.math.Vec2f;
import net.minecraft.util.math.Vec3d;

/**
 * Boat flight.
 *
 * <p>Boats are one of the few entities whose movement the client owns: the
 * server takes the boat's position from the rider's vehicle-move packet and
 * only sanity-checks the delta. That is why this works without touching the
 * player position packet at all - write the boat's velocity, let vanilla send
 * the vehicle move it already sends every tick, and the server follows.
 *
 * <p>Horses, pigs and striders are server-simulated; forcing their velocity
 * from the client only makes them rubberband. That is EntitySpeed's problem,
 * not this module's: BoatFly refuses to run on anything that is not a boat.
 */
public class BoatFly extends Module {

    private final NumberSetting speed = number("Speed", "Horizontal speed, blocks per tick.", 0.9,
            0.1, 3.0, 0.05);
    private final NumberSetting vertical = number("Vertical", "Up/down speed.", 0.55, 0.1, 1.5, 0.05);
    private final BoolSetting glide = bool("Glide", "Hold altitude when no jump or sneak.", true);
    private final BoolSetting autoForward = bool("Auto forward", "Fly where you look without keys.", false);
    private final BoolSetting pads = bool("Paddles", "Animate the paddles with the input.", true);
    private final BoolSetting bypass = bool("Bypass", "Clamp speed to a vanilla-ish ceiling.", true);

    public BoatFly() {
        super("BoatFly", "Flies the boat you are riding.", Category.MOVEMENT);
    }

    @Override
    public void onTick() {
        if (!inGame() || mc.player.getVehicle() == null) {
            return;
        }
        Entity vehicle = mc.player.getVehicle();
        if (!(vehicle instanceof AbstractBoatEntity boat)) {
            return;
        }
        Vec2f move = mc.player.input.getMovementInput();
        double yaw = Math.toRadians(mc.player.getYaw());
        Vec3d local = new Vec3d(move.x, 0, move.y);
        Vec3d direction;
        if (local.lengthSquared() > 1.0E-4) {
            direction = local.rotateY((float) -yaw).normalize();
        } else if (autoForward.value()) {
            direction = new Vec3d(-Math.sin(yaw), 0, Math.cos(yaw));
        } else {
            direction = Vec3d.ZERO;
        }
        double limit = speed.value();
        if (bypass.value()) {
            // Vanilla boats top out near 0.45 blocks/tick on ice; the bypass
            // ceiling keeps the vehicle move under what a server's own boat
            // prediction tolerates between corrections.
            limit = Math.min(limit, 1.2);
        }
        double vy;
        if (mc.options.jumpKey.isPressed()) {
            vy = vertical.value();
        } else if (mc.options.sneakKey.isPressed()) {
            vy = -vertical.value();
        } else {
            vy = glide.value() ? 0.0 : boat.getVelocity().y;
        }
        boat.setVelocity(direction.x * limit, vy, direction.z * limit);
        boat.setYaw(mc.player.getYaw());
        if (pads.value()) {
            boat.setInputs(move.x > 0.01f, move.x < -0.01f, move.y > 0.01f, move.y < -0.01f);
        }
    }

    @Override
    public String suffix() {
        return mc.player != null && mc.player.getVehicle() instanceof AbstractBoatEntity
                ? String.format("%.2f", speed.value()) : "";
    }
}
