package com.leto.ware.modules.player;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.util.Timer;

public class AutoRespawn extends Module {

    private final NumberSetting delay = number("Delay", "Milliseconds before respawn.", 100, 0, 2000, 50, "ms");
    private final BoolSetting onlyDeath = bool("Death only", "Respawn only on the death screen.", true);
    private final BoolSetting message = bool("Message", "Keep the death message in chat.", true);

    private final Timer timer = new Timer();

    public AutoRespawn() {
        super("AutoRespawn", "Instantly respawns after death.", Category.PLAYER);
    }

    @Override
    public void onTick() {
        if (mc.currentScreen == null || mc.player == null) {
            return;
        }
        boolean deathScreen = mc.currentScreen instanceof net.minecraft.client.gui.screen.DeathScreen;
        if (onlyDeath.value() && !deathScreen) {
            return;
        }
        if (!deathScreen) {
            return;
        }
        if (!timer.passed(delay.value())) {
            return;
        }
        mc.player.requestRespawn();
        mc.setScreen(null);
        timer.reset();
    }
}
