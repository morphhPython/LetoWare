package com.leto.ware.modules.movement;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.EnumSetting;
import com.leto.ware.setting.NumberSetting;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.vehicle.AbstractBoatEntity;
import net.minecraft.util.math.Vec2f;
import net.minecraft.util.math.Vec3d;

/**
 * Mount speed for every rideable, with the honest limits named.
 *
 * <p>Two families behave differently:
 *
 * <ul>
 *   <li>Boats and minecarts are client-positioned - the server accepts the
 *       vehicle move the client sends, so bandwidth is the only ceiling.</li>
 *   <li>Horses, pigs, striders and camels are server-simulated: the client sends
 *       input, the server moves the mount. Writing velocity there is a request,
 *       not a command, so a strict server pulls the mount back. {@code assist}
 *       mode only stretches the speed the mount already has, which survives
 *       where a full overwrite would not.</li>
 * </ul>
 *
 * <p>No position packets are fabricated; both modes work through the normal
 * vehicle move stream.
 */
public class EntitySpeed extends Module {

    public enum Mode {
        ASSIST("assist"),
        FORCE("force");

        private final String label;

        Mode(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private final EnumSetting<Mode> mode = mode("Mode",
            "assist stretches current speed, force writes a target speed.", Mode.ASSIST);
    private final NumberSetting speed = number("Speed", "Target horizontal speed, blocks per tick.", 0.8,
            0.1, 3.0, 0.05);
    private final NumberSetting multiplier = number("Assist", "Multiplier applied to the mount's own speed.", 1.6,
            1.0, 4.0, 0.1);
    private final NumberSetting vertical = number("Vertical", "Up/down speed for client-owned mounts.", 0.5,
            0.0, 1.5, 0.05);
    private final BoolSetting boats = bool("Boats", "Apply to boats and minecarts.", true);
    private final BoolSetting living = bool("Living mounts", "Apply to horses, striders, pigs.", true);
    private final BoolSetting fly = bool("Fly", "Vertical control on client-owned mounts.", false);

    public EntitySpeed() {
        super("EntitySpeed", "Speed for boats, horses and striders.", Category.MOVEMENT);
    }

    @Override
    public void onTick() {
        if (!inGame() || mc.player.getVehicle() == null) {
            return;
        }
        Entity vehicle = mc.player.getVehicle();
        boolean clientOwned = vehicle instanceof AbstractBoatEntity
                || vehicle instanceof net.minecraft.entity.vehicle.MinecartEntity;
        if (clientOwned && !boats.value()) {
            return;
        }
        if (!clientOwned && vehicle instanceof LivingEntity && !living.value()) {
            return;
        }
        Vec2f move = mc.player.input.getMovementInput();
        Vec3d current = vehicle.getVelocity();
        Vec3d direction;
        if (move.lengthSquared() > 1.0E-4f) {
            double yaw = Math.toRadians(mc.player.getYaw());
            direction = new Vec3d(move.x, 0, move.y).rotateY((float) -yaw).normalize();
        } else if (mode.get() == Mode.ASSIST && current.horizontalLengthSquared() > 1.0E-6) {
            // No keys: keep the mount's own heading so assist works while the
            // server is still driving it forward.
            direction = new Vec3d(current.x, 0, current.z).normalize();
        } else {
            return;
        }
        double target = mode.get() == Mode.ASSIST
                ? Math.max(current.horizontalLength(), 0.05) * multiplier.value()
                : speed.value();
        target = Math.min(target, speed.value() * multiplier.value());
        double vy = current.y;
        if (fly.value() && clientOwned) {
            if (mc.options.jumpKey.isPressed()) {
                vy = vertical.value();
            } else if (mc.options.sneakKey.isPressed()) {
                vy = -vertical.value();
            } else {
                vy = 0;
            }
        }
        vehicle.setVelocity(direction.x * target, vy, direction.z * target);
        if (vehicle instanceof AbstractBoatEntity boat) {
            boat.setYaw(mc.player.getYaw());
        }
    }

    @Override
    public String suffix() {
        return mode.get() == Mode.ASSIST ? String.format("%.1fx", multiplier.value())
                : String.format("%.2f", speed.value());
    }
}
