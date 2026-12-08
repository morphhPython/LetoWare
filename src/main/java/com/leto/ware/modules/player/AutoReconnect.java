package com.leto.ware.modules.player;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;

public class AutoReconnect extends Module {

    private final NumberSetting delay = number("Delay", "Seconds before reconnecting.", 3, 1, 60, 1, "s");
    private final BoolSetting onKick = bool("On kick", "Reconnect after a kick.", true);
    private final BoolSetting onTimeout = bool("On timeout", "Reconnect after a timeout.", true);
    private final BoolSetting onlyMultiplayer = bool("Multiplayer", "Skip singleplayer worlds.", true);
    private final NumberSetting attempts = number("Attempts", "Maximum reconnect attempts.", 5, 1, 30, 1);

    private int used;
    private String server;

    public AutoReconnect() {
        super("AutoReconnect", "Returns to the server after a disconnect.", Category.PLAYER);
    }

    @Override
    public void onTick() {
        if (mc.currentScreen instanceof net.minecraft.client.gui.screen.DisconnectedScreen screen) {
            if (onlyMultiplayer.value() && mc.getCurrentServerEntry() == null) {
                return;
            }
            if (used >= attempts.intValue()) {
                return;
            }
            used++;
        }
        if (mc.currentScreen == null) {
            used = 0;
        }
    }

    public int delaySeconds() {
        return delay.intValue();
    }

    public boolean onKick() {
        return enabled() && onKick.value();
    }

    public boolean onTimeout() {
        return enabled() && onTimeout.value();
    }
}
