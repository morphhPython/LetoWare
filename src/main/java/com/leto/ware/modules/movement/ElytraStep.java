package com.leto.ware.modules.movement;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;
import net.minecraft.util.math.Vec3d;

/**
 * Vertical assist for elytra: when the wings meet a wall, climb it instead of
 * stopping dead and dropping.
 *
 * <p>Elytra flight is pitch-driven: the player aims into the wall, the server
 * clamps the horizontal move, and the wings lose speed until the player falls.
 * This module watches the collision flag the movement code already sets and
 * writes an upward velocity for a few ticks, which is the same thing a player
 * does by aiming up - just without losing the pass. It never touches position
 * packets, so there is no teleport for a server to correct.
 *
 * <p>It is separate from Step on purpose: Step changes the walking attribute,
 * this one is flight-only and must not fire on the ground.
 */
public class ElytraStep extends Module {

    private final NumberSetting climb = number("Climb", "Upward velocity while climbing.", 0.55,
            0.15, 1.4, 0.05);
    private final NumberSetting boost = number("Forward", "Forward velocity kept during the climb.", 0.35,
            0.0, 1.5, 0.05);
    private final NumberSetting ticks = number("Hold", "Ticks to keep climbing after contact.", 6, 1, 30, 1, "t");
    private final NumberSetting cooldown = number("Cooldown", "Ticks between climbs.", 4, 0, 40, 1, "t");
    private final BoolSetting requireSpace = bool("Wall only", "Climb only when a wall blocks the path.", true);
    private final BoolSetting onlyWall = bool("No ceiling", "Stop when a block is directly overhead.", true);

    private int held;
    private int cooldownTicks;

    public ElytraStep() {
        super("ElytraStep", "Climbs walls while gliding without landing.", Category.MOVEMENT);
    }

    @Override
    public void onTick() {
        if (!inGame()) {
            return;
        }
        if (cooldownTicks > 0) {
            cooldownTicks--;
        }
        if (!mc.player.isGliding()) {
            held = 0;
            return;
        }
        if (onlyWall.value() && mc.world != null
                && !mc.world.getBlockState(mc.player.getBlockPos().up(2)).isAir()) {
            held = 0;
            return;
        }
        if (requireSpace.value() && !mc.player.horizontalCollision && held == 0) {
            return;
        }
        if (held == 0) {
            if (cooldownTicks > 0) {
                return;
            }
            held = (int) ticks.value();
        }
        Vec3d velocity = mc.player.getVelocity();
        double yaw = Math.toRadians(mc.player.getYaw());
        double forwardX = -Math.sin(yaw);
        double forwardZ = Math.cos(yaw);
        mc.player.setVelocity(
                velocity.x + forwardX * boost.value() * 0.25,
                Math.max(velocity.y, climb.value()),
                velocity.z + forwardZ * boost.value() * 0.25);
        held--;
        if (held == 0) {
            cooldownTicks = (int) cooldown.value();
        }
    }

    @Override
    public void onDisable() {
        held = 0;
        cooldownTicks = 0;
    }

    @Override
    public String suffix() {
        return held > 0 ? "climb" : "";
    }
}
