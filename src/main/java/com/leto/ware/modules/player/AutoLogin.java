package com.leto.ware.modules.player;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.util.ServerUtil;

/**
 * Re-sends the register/login sequence on the usual Russian server plugins when
 * the tab list arrives without a gamemode change. Password lives in the config.
 */
public class AutoLogin extends Module {

    private final BoolSetting register = bool("Register", "Send /register on first join.", true);
    private final BoolSetting login = bool("Login", "Send /login on every join.", true);
    private final NumberSetting delay = number("Delay", "Ticks to wait after join.", 40, 20, 200, 10, "t");
    private final BoolSetting onlyOnce = bool("Once", "Do not repeat within a session.", true);

    private int ticks;
    private boolean sent;
    private String lastServer = "";

    public AutoLogin() {
        super("AutoLogin", "Sends the auth command after a join.", Category.PLAYER);
    }

    @Override
    public void onTick() {
        if (!inGame() || mc.getNetworkHandler() == null) {
            return;
        }
        String server = ServerUtil.address();
        if (!server.equals(lastServer)) {
            lastServer = server;
            sent = false;
            ticks = 0;
        }
        if (sent && onlyOnce.value()) {
            return;
        }
        ticks++;
        if (ticks < delay.value()) {
            return;
        }
        String password = com.leto.ware.LetoWare.get().config().authPassword();
        if (password == null || password.isBlank()) {
            return;
        }
        if (register.value()) {
            mc.getNetworkHandler().sendChatCommand("register " + password + " " + password);
        }
        if (login.value()) {
            mc.getNetworkHandler().sendChatCommand("login " + password);
        }
        sent = true;
        ticks = 0;
    }

    @Override
    public String suffix() {
        return lastServer.isBlank() ? "" : ServerUtil.host();
    }
}
