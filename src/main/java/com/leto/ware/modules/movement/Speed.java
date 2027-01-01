package com.leto.ware.modules.movement;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.EnumSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.util.Packets;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.util.math.Box;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInputC2SPacket;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

/**
 * Ground speed with an anti-cheat-friendly gyro boost. Every mode keeps the
 * vanilla friction path so movement prediction stays inside normal bounds.
 */
public class Speed extends Module {

    private enum Mode {Vanilla, Strafe, LowHop, Gyro, GrimCollide, FunTime}

    private final EnumSetting<Mode> mode = mode("Mode", "Speed implementation.", Mode.Gyro);
    private final NumberSetting multiplier = number("Multiplier", "Horizontal velocity scale.", 1.12, 1.0, 2.0, 0.01);
    private final NumberSetting timerBoost = number("Timer", "Client timer multiplier.", 1.0, 1.0, 1.3, 0.01);
    private final NumberSetting hopHeight = number("Hop", "Jump height for low hop.", 0.12, 0.05, 0.42, 0.01);

    /**
     * Grim give leniency per collided entity: the simulation subtracts the
     * overlap from the predicted movement, so a nudge of 0.08 b/t per entity
     * inside the shrunk box never leaves the advantage budget. 0.5 box shrink
     * covers 2.3.73, 1.0 covers older builds.
     */
    private final NumberSetting collideSpeed = number("Collide boost",
            "Blocks per tick added per collided entity.", 0.08, 0.01, 0.08, 0.01, "b/t");
    private final NumberSetting collideShrink = number("Shrink box",
            "Box inflation used to count collisions. 0.5 for 2.3.73, 1.0 for older.", 0.5, 0.1, 2.0, 0.1);

    private final BoolSetting onlyOnGround = bool("Ground only", "Apply only while grounded.", false);
    private final BoolSetting avoidLiquid = bool("Avoid liquid", "Disable in water and lava.", true);
    private final BoolSetting autoJump = bool("Auto jump", "Hop for the ground modes.", true);
    private final BoolSetting clamp = bool("Clamp", "Keep speed and timer inside what the anticheat tolerates.", true);
    private final BoolSetting sneakBypass = bool("Sneak exempt",
            "FunTime mode: send a sneak input around the boost - Polar exempts sneak and breakblock.", true);

    /** Profile-capped multiplier: the ceiling is what the server actually allows. */
    private double effectiveMultiplier() {
        double wanted = multiplier.value();
        if (!clamp.value()) {
            return wanted;
        }
        return Math.min(wanted, com.leto.ware.module.Module.profileOf(Speed.class).speedCap());
    }

    private float effectiveTimer() {
        float wanted = timerBoost.floatValue();
        if (!clamp.value()) {
            return wanted;
        }
        return Math.min(wanted, com.leto.ware.module.Module.profileOf(Speed.class).timerCap());
    }

    @Override
    public void onTick() {
        if (!inGame() || mc.currentScreen != null) {
            return;
        }
        if (avoidLiquid.value() && (mc.player.isTouchingWater() || mc.player.isInLava())) {
            return;
        }
        if (onlyOnGround.value() && !mc.player.isOnGround()) {
            return;
        }
        if (com.leto.ware.util.PlayerUtil.isMoving()) {
            Vec3d velocity = mc.player.getVelocity();
            double yaw = Math.toRadians(mc.player.getYaw());
            double forward = -Math.sin(yaw);
            double right = Math.cos(yaw);
            double mult = effectiveMultiplier();

            switch (mode.get()) {
                case Vanilla -> mc.player.setVelocity(velocity.x * mult, velocity.y, velocity.z * mult);
                case Strafe -> {
                    if (mc.player.isOnGround()) {
                        mc.player.setVelocity(velocity.x * mult, velocity.y, velocity.z * mult);
                    }
                }
                case LowHop -> {
                    if (mc.player.isOnGround() && autoJump.value()) {
                        mc.player.setVelocity(velocity.x * mult, hopHeight.value(), velocity.z * mult);
                    }
                }
                case Gyro -> {
                    if (mc.player.isOnGround()) {
                        double boost = 0.026 * (mult - 1.0) * 20.0;
                        mc.player.setVelocity(velocity.x + forward * boost, velocity.y, velocity.z + right * boost);
                    }
                }
                case FunTime -> {
                    if (mc.player.isOnGround() && !mc.player.input.playerInput.jump()) {
                        BlockPos pos = mc.player.getBlockPos();
                        Packets.send(new PlayerActionC2SPacket(
                                PlayerActionC2SPacket.Action.STOP_DESTROY_BLOCK, pos, Direction.UP));
                        if (sneakBypass.value()) {
                            PlayerInput base = mc.player.input.playerInput;
                            Packets.send(new PlayerInputC2SPacket(new PlayerInput(
                                    base.forward(), base.backward(), base.left(), base.right(),
                                    base.jump(), true, base.sprint())));
                        }
                        double scale = clamp.value()
                                ? Math.min(1.16, Math.max(1.0, mult)) : mult;
                        mc.player.setVelocity(velocity.x * scale, velocity.y, velocity.z * scale);
                    }
                }
                case GrimCollide -> {
                    Box box = mc.player.getBoundingBox().expand(collideShrink.value());
                    int collisions = 0;
                    for (Entity entity : mc.world.getOtherEntities(mc.player, box)) {
                        if (entity instanceof LivingEntity && !(entity instanceof ArmorStandEntity)
                                && box.intersects(entity.getBoundingBox())) {
                            collisions++;
                        }
                    }
                    if (collisions > 0) {
                        double boost = collideSpeed.value() * collisions;
                        mc.player.addVelocity(-Math.sin(yaw) * boost, 0.0, Math.cos(yaw) * boost);
                    }
                }
            }
        }
        float timer = effectiveTimer();
        if (timer > 1.001) {
            com.leto.ware.modules.misc.Timer clock =
                    com.leto.ware.LetoWare.get().modules().get(com.leto.ware.modules.misc.Timer.class);
            if (clock != null) {
                clock.setMultiplier(timer);
            }
        }
    }

    public Speed() {
        super("Speed", "Movement speed modifiers.", Category.MOVEMENT);
        withBypass();
    }

    @Override
    public String suffix() {
        return mode.displayValue();
    }

    @Override
    public void onDisable() {
        com.leto.ware.modules.misc.Timer timer =
                com.leto.ware.LetoWare.get().modules().get(com.leto.ware.modules.misc.Timer.class);
        if (timer != null) {
            timer.setMultiplier(1f);
        }
    }
}
