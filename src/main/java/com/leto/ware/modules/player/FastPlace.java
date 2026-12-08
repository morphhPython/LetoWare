package com.leto.ware.modules.player;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.util.Timer;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;

/**
 * Places faster than the vanilla right-click cooldown.
 *
 * 1.21.11 moved itemUseCooldown into a private field of MinecraftClient, so the
 * old "set it to zero" trick is gone. The honest route is to drive the
 * interaction ourselves: MinecraftClient.doItemUse is what gates on that field,
 * and interactBlock below never reads it. The timer supplies the new cadence, so
 * a placement still costs one packet per configured delay instead of a burst.
 */
public class FastPlace extends Module {

    private final NumberSetting delay = number("Delay", "Ticks between placements.", 0, 0, 4, 1, "t");
    private final NumberSetting limit = number("Rate cap", "Maximum placements per second.", 18, 4, 40, 1, "/s");

    private final BoolSetting blocksOnly = bool("Blocks only", "Ignore food, potions and buckets.", true);
    private final BoolSetting inGui = bool("In GUI", "Keep placing with containers open.", false);
    private final BoolSetting swing = bool("Swing", "Play the hand animation.", true);

    private final Timer timer = new Timer();
    private final Timer rate = new Timer();

    public FastPlace() {
        super("FastPlace", "Removes the right click cooldown.", Category.PLAYER);
    }

    @Override
    public void onDisable() {
        timer.reset();
        rate.reset();
    }

    @Override
    public void onTick() {
        if (!inGame() || mc.interactionManager == null) {
            return;
        }
        if (!inGui.value() && mc.currentScreen != null) {
            return;
        }
        if (!mc.options.useKey.isPressed()) {
            return;
        }
        if (blocksOnly.value() && !(mc.player.getMainHandStack().getItem() instanceof net.minecraft.item.BlockItem)) {
            return;
        }
        if (!timer.passed(Timer.ticks(delay.value())) || !rate.passed(Timer.seconds(1.0 / limit.value()))) {
            return;
        }
        if (!(mc.crosshairTarget instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
            return;
        }
        mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit);
        if (swing.value()) {
            mc.player.swingHand(Hand.MAIN_HAND);
        }
        timer.reset();
        rate.reset();
    }

    @Override
    public String suffix() {
        return delay.value() + "t";
    }
}
