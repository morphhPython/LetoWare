package com.leto.ware.modules.movement;

import com.leto.ware.bypass.Bypass;
import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;
import net.minecraft.util.math.Vec2f;
import net.minecraft.util.math.Vec3d;

/**
 * Sideways acceleration. Only the side input is touched, and the per-tick nudge
 * is clamped to what the detected profile still reads as vanilla air friction -
 * Grim compares the air-move magnitude against its own prediction, so a large
 * push shows up as a speed flag on the very next tick.
 */
public class Strafe extends Module {

    private final NumberSetting boost = number("Boost", "Sideways acceleration per tick.", 0.055, 0.005, 0.20, 0.005);
    private final NumberSetting cap = number("Cap", "Maximum horizontal speed added.", 0.30, 0.05, 0.60, 0.01);
    private final BoolSetting clamp = bool("Clamp", "Keep the nudge inside the anticheat ceiling.", true);
    private final BoolSetting airOnly = bool("Air only", "Apply while airborne.", true);
    private final BoolSetting preserveSprint = bool("Sprint", "Only while sprinting.", false);

    public Strafe() {
        super("Strafe", "Sideways movement assist.", Category.MOVEMENT);
        withBypass();
    }

    @Override
    public void onTick() {
        if (!inGame() || mc.currentScreen != null) {
            return;
        }
        if (airOnly.value() && mc.player.isOnGround()) {
            return;
        }
        if (preserveSprint.value() && !mc.player.isSprinting()) {
            return;
        }

        Vec2f move = mc.player.input.getMovementInput();
        if (move.x == 0.0f) {
            return;
        }

        // Side vector is the yaw-rotated right axis; sign follows the strafe key.
        double yaw = Math.toRadians(mc.player.getYaw());
        double rightX = Math.cos(yaw);
        double rightZ = Math.sin(yaw);

        double limit = cap.value();
        if (clamp.value()) {
            // Anything past what the profile allows for speed is what gets pulled
            // back, so the added nudge cannot push the speed value over the cap.
            limit = Math.min(limit, Math.max(0.01, (com.leto.ware.module.Module.profileOf(Strafe.class).speedCap() - 1.0) * 0.5));
        }
        double amount = Math.min(boost.value(), limit) * Math.signum(move.x);

        Vec3d velocity = mc.player.getVelocity();
        mc.player.setVelocity(velocity.x + rightX * amount, velocity.y, velocity.z + rightZ * amount);
    }

    @Override
    public String suffix() {
        return String.format("%.3f", boost.value());
    }
}
