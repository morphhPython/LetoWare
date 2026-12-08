package com.leto.ware.modules.player;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.util.Timer;
import net.minecraft.entity.projectile.FishingBobberEntity;
import net.minecraft.item.Items;

public class AutoFish extends Module {

    private final NumberSetting recatch = number("Recatch", "Milliseconds before reeling again.", 400, 100, 3000, 50, "ms");
    private final NumberSetting maxTicks = number("Timeout", "Ticks before casting again.", 600, 100, 2000, 20, "t");

    private final BoolSetting autoCast = bool("Auto cast", "Cast when idle.", true);
    private final BoolSetting onlyRod = bool("Rod only", "Require the rod in hand.", true);
    private final BoolSetting splash = bool("Splash", "React to the splash sound.", true);

    private final Timer timer = new Timer();
    private int ticks;

    public AutoFish() {
        super("AutoFish", "Fishing automation.", Category.PLAYER);
    }

    @Override
    public void onTick() {
        if (!inGame() || mc.currentScreen != null) {
            return;
        }
        if (onlyRod.value() && !mc.player.getMainHandStack().isOf(Items.FISHING_ROD)) {
            return;
        }
        FishingBobberEntity bobber = mc.player.fishHook;
        if (bobber == null) {
            ticks = 0;
            if (autoCast.value() && timer.passed(recatch.value())) {
                mc.options.useKey.setPressed(true);
                timer.reset();
            }
            return;
        }
        ticks++;
        if (ticks > maxTicks.value()) {
            mc.options.useKey.setPressed(false);
            ticks = 0;
            return;
        }
        if (bobber.getVelocity().lengthSquared() > 0.02 || bobber.isTouchingWater()) {
            mc.options.useKey.setPressed(true);
            timer.reset();
        } else {
            mc.options.useKey.setPressed(false);
        }
    }

    @Override
    public void onDisable() {
        mc.options.useKey.setPressed(false);
    }
}
