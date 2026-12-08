package com.leto.ware.modules.misc;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.setting.StringSetting;
import com.leto.ware.util.Timer;

public class AutoSell extends Module {

    private final StringSetting command = new StringSetting("Command", "Sent without the slash.", "sellall");
    private final NumberSetting interval = number("Interval", "Seconds between sells.", 20, 5, 600, 1, "s");
    private final NumberSetting minItems = number("Min items", "Do not sell below this inventory fill.", 10, 0, 36, 1);

    private final BoolSetting onlyInArea = bool("Area", "Sell only inside a protected region.", false);
    private final BoolSetting notify = bool("Notify", "Print a chat line after selling.", true);

    private final Timer timer = new Timer();

    public AutoSell() {
        super("AutoSell", "Periodic sell command for economy servers.", Category.MISC);
        settings.add(command);
    }

    @Override
    public void onTick() {
        if (!inGame() || mc.getNetworkHandler() == null) {
            return;
        }
        if (!timer.passed(interval.value() * 1000)) {
            return;
        }
        int filled = 0;
        for (int slot = 0; slot < 36; slot++) {
            if (!mc.player.getInventory().getStack(slot).isEmpty()) {
                filled++;
            }
        }
        if (filled < minItems.value()) {
            return;
        }
        mc.getNetworkHandler().sendChatCommand(command.get().replace("/", ""));
        if (notify.value()) {
            mc.inGameHud.getChatHud().addMessage(net.minecraft.text.Text.literal(
                    "\u00a7aLetoWare \u00a77| sold " + filled + " slots"));
        }
        timer.reset();
    }

    @Override
    public String suffix() {
        return command.get();
    }
}
