package com.leto.ware.modules.combat;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.util.Movement;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;

import java.util.Random;

/** Circles the current target - keeps distance while KillAura keeps pressure. */
public class TargetStrafe extends Module {

    private final NumberSetting distance = number("Distance", "Preferred orbit radius.", 2.8, 1.0, 6.0, 0.1);
    private final NumberSetting speed = number("Speed", "Strafe input strength.", 0.6, 0.1, 1.0, 0.05);
    private final BoolSetting onlyWhileAura = bool("KillAura only", "Requires an active KillAura target.", true);
    private final BoolSetting jump = bool("Jump", "Jump while strafing.", false);
    private final BoolSetting randomDirection = bool("Random", "Flip direction on damage.", true);

    private final Random random = new Random();
    private int direction = 1;
    private boolean active;

    public TargetStrafe() {
        super("TargetStrafe", "Orbits the current target.", Category.MOVEMENT);
    }

    @Override
    public void onTick() {
        if (!inGame() || mc.currentScreen != null) {
            stop();
            return;
        }
        KillAura aura = com.leto.ware.LetoWare.get().modules().get(KillAura.class);
        LivingEntity target = aura == null ? null : aura.currentTarget();
        if (target == null || (onlyWhileAura.value() && !aura.enabled())) {
            // Without this the forced forward/back flags stayed set after the
            // target dropped and the player kept walking on his own.
            stop();
            return;
        }
        active = true;
        double current = mc.player.distanceTo(target);
        if (randomDirection.value() && random.nextInt(240) == 0) {
            direction = -direction;
        }

        float bearing = (float) Math.toDegrees(Math.atan2(
                target.getZ() - mc.player.getZ(), target.getX() - mc.player.getX())) - 90f;
        // Tangent to the bearing, so the orbit stays a circle instead of
        // collapsing onto the target.
        float tangential = bearing + 90f * direction;
        mc.player.setYaw((float) MathHelper.lerp(0.25, mc.player.getYaw(), tangential));

        boolean inward = current > distance.value();
        Movement.setForward(inward);
        Movement.setBackward(!inward);

        if (jump.value() && mc.player.isOnGround() && current < distance.value() + 1.0) {
            Movement.setJump(true);
        } else {
            Movement.setJump(false);
        }
    }

    private void stop() {
        if (!active) {
            return;
        }
        active = false;
        Movement.reset();
        mc.options.jumpKey.setPressed(false);
    }

    @Override
    public void onDisable() {
        active = false;
        Movement.reset();
        mc.options.jumpKey.setPressed(false);
    }
}
