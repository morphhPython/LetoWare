package com.leto.ware.modules.movement;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.util.Timer;
import net.minecraft.util.math.Vec3d;

/**
 * Boosted jump distance.
 *
 * The boost is applied once, on the tick the jump starts, using the player's own
 * horizontal velocity direction. Redirecting velocity along yaw every air tick was
 * the bug: it fought the player's strafe, killed momentum on any turn and produced
 * the "kicks sideways and drops" behaviour.
 */
public class LongJump extends Module {

    private final NumberSetting boost = number("Boost", "Horizontal speed added on take-off.", 0.9, 0.1, 3.0, 0.05);
    private final NumberSetting airKeep = number("Air keep", "Fraction of horizontal speed kept per tick.", 0.98, 0.8, 1.0, 0.01);
    private final NumberSetting cooldown = number("Cooldown", "Milliseconds between jumps.", 700, 0, 5000, 50, "ms");

    private final BoolSetting autoJump = bool("Auto jump", "Jump automatically.", false);
    private final BoolSetting sneakCancel = bool("Sneak cancel", "Cancel with sneak.", true);

    private final Timer timer = new Timer();
    private boolean airborne;

    public LongJump() {
        super("LongJump", "Boosted jump distance.", Category.MOVEMENT);
        withBypass();
    }

    @Override
    public void onEnable() {
        airborne = false;
        timer.reset();
    }

    @Override
    public void onDisable() {
        airborne = false;
    }

    @Override
    public void onTick() {
        if (!inGame()) {
            return;
        }
        if (sneakCancel.value() && mc.options.sneakKey.isPressed()) {
            airborne = false;
            return;
        }
        if (mc.player.isOnGround()) {
            airborne = false;
        }
        if (airborne) {
            Vec3d v = mc.player.getVelocity();
            mc.player.setVelocity(v.x * airKeep.value(), v.y, v.z * airKeep.value());
            return;
        }
        if (!timer.passed(cooldown.value())) {
            return;
        }
        if (autoJump.value() && mc.player.isOnGround()) {
            mc.player.jump();
            return;
        }
        // Trigger on the first air tick after the player leaves the ground.
        if (mc.player.isOnGround() || mc.player.getVelocity().y <= 0) {
            return;
        }
        Vec3d v = mc.player.getVelocity();
        double horizontal = Math.sqrt(v.x * v.x + v.z * v.z);
        double dirX;
        double dirZ;
        if (horizontal > 0.02) {
            dirX = v.x / horizontal;
            dirZ = v.z / horizontal;
        } else {
            double yaw = Math.toRadians(mc.player.getYaw());
            dirX = -Math.sin(yaw);
            dirZ = Math.cos(yaw);
        }
        double cap = boost.value() * Math.min(3.0, speedCap());
        mc.player.setVelocity(dirX * (horizontal + boost.value()), Math.max(v.y, 0.42), dirZ * (horizontal + boost.value()));
        airborne = true;
        timer.reset();
    }

    private double speedCap() {
        return profile().speedCap();
    }

    @Override
    public String suffix() {
        return airborne ? "boosting" : "";
    }
}
