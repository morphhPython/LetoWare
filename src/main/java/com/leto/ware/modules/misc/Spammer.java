package com.leto.ware.modules.misc;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.setting.StringSetting;
import com.leto.ware.util.Timer;

import java.util.Random;

public class Spammer extends Module {

    private final StringSetting template = new StringSetting("Message", "Text sent to chat. {r} inserts a random tag.",
            "letoware on top {r}");
    private final StringSetting tagPool = new StringSetting("Pool", "Comma separated {r} replacements.", "gg,ez,wp,leto");
    private final NumberSetting delay = number("Delay", "Seconds between messages.", 6, 1, 120, 1, "s");
    private final NumberSetting variance = number("Variance", "Random seconds added.", 2, 0, 20, 1, "s");

    private final BoolSetting bypassFilter = bool("Bypass filter", "Insert zero width characters.", true);
    private final BoolSetting onlyAlive = bool("Alive only", "Do not spam while dead.", true);

    private final Timer timer = new Timer();
    private final Random random = new Random();

    public Spammer() {
        super("Spammer", "Chat message cycler.", Category.MISC);
        settings.add(template);
        settings.add(tagPool);
    }

    @Override
    public void onTick() {
        if (!inGame() || mc.getNetworkHandler() == null) {
            return;
        }
        if (onlyAlive.value() && !mc.player.isAlive()) {
            return;
        }
        long wait = (long) ((delay.value() + random.nextInt(Math.max(1, variance.intValue() + 1))) * 1000L);
        if (!timer.passed(wait)) {
            return;
        }
        String message = template.get().replace("{r}", randomTag());
        if (bypassFilter.value()) {
            message = obfuscate(message);
        }
        mc.getNetworkHandler().sendChatMessage(message);
        timer.reset();
    }

    private String randomTag() {
        String[] pool = tagPool.get().split(",");
        if (pool.length == 0) {
            return "";
        }
        return pool[random.nextInt(pool.length)].trim();
    }

    private String obfuscate(String input) {
        StringBuilder out = new StringBuilder();
        for (char c : input.toCharArray()) {
            out.append(c);
            if (c != ' ' && random.nextInt(3) == 0) {
                out.append('\u200B');
            }
        }
        return out.toString();
    }
}
