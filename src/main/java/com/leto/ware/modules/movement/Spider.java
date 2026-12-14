package com.leto.ware.modules.movement;

import com.leto.ware.bypass.Bypass;
import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;
import net.minecraft.util.math.Vec3d;

/**
 * Wall climb. The lift is capped by the server profile: Grim and Intave compare
 * the vertical delta against a jump every tick, so a climb above their ceiling
 * is a flag no matter how smooth the horizontal part looks.
 */
public class Spider extends Module {

    private final NumberSetting climb = number("Climb", "Vertical speed per tick.", 0.20, 0.05, 0.42, 0.01);
    private final NumberSetting cooldown = number("Cooldown", "Ticks between climbs.", 0, 0, 10, 1);
    private final BoolSetting clamp = bool("Clamp", "Keep the lift inside the anticheat ceiling.", true);
    private final BoolSetting sneakOnly = bool("Sneak only", "Climb only while sneaking.", false);
    private final BoolSetting groundStart = bool("Ground start", "Require a grounded tick before climbing.", true);

    private int wait;
    private boolean primed;

    public Spider() {
        super("Spider", "Climbs walls.", Category.MOVEMENT);
        withBypass();
    }

    @Override
    public void onTick() {
        if (!inGame() || mc.currentScreen != null) {
            return;
        }
        if (sneakOnly.value() && !mc.player.isSneaking()) {
            return;
        }
        if (mc.player.isOnGround()) {
            primed = true;
        }
        if (groundStart.value() && !primed) {
            return;
        }
        if (!mc.player.horizontalCollision) {
            primed = true;
            return;
        }
        if (wait > 0) {
            wait--;
            return;
        }

        double cap = clamp.value() ? com.leto.ware.module.Module.profileOf(Spider.class).spiderLift() : 0.42;
        double lift = Math.min(climb.value(), cap);
        Vec3d velocity = mc.player.getVelocity();
        mc.player.setVelocity(velocity.x, lift, velocity.z);
        wait = (int) cooldown.value();
    }

    @Override
    public void onDisable() {
        wait = 0;
        primed = false;
    }

    @Override
    public String suffix() {
        return String.format("%.2f", climb.value());
    }
}
