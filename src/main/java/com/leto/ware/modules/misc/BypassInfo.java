package com.leto.ware.modules.misc;

import com.leto.ware.bypass.Bypass;
import com.leto.ware.bypass.ServerProfile;
import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.EnumSetting;
import com.leto.ware.setting.NumberSetting;

/**
 * Global anti-cheat selection and the read-out for what was detected.
 *
 * Every gameplay module also carries its own Bypass dropdown, so this one is the
 * fallback for anything left on Auto plus a visible label - the old client gave no
 * way to see which profile the limits came from, so it always looked like it was
 * running vanilla on a Grim server.
 */
public class BypassInfo extends Module {

    private final EnumSetting<ServerProfile> profile = mode("Profile",
            "Force one anti-cheat everywhere. Auto reads the server address.", ServerProfile.AUTO);

    private final BoolSetting chat = bool("Announce", "Print the detected profile when you join a server.", true);
    private final NumberSetting recheck = number("Recheck", "Seconds between address polls.", 2, 1, 30, 1, "s");

    private String lastAnnounced = "";

    public BypassInfo() {
        super("Bypass", "Anti-cheat profile selection and detection read-out.", Category.MISC);
    }

    @Override
    public void onEnable() {
        lastAnnounced = "";
    }

    @Override
    public void onTick() {
        Bypass.setManual(profile.get());
        if (!inGame()) {
            return;
        }
        String detected = Bypass.detected();
        if (chat.value() && !detected.equals(lastAnnounced)) {
            lastAnnounced = detected;
            if (mc.player != null) {
                mc.player.sendMessage(net.minecraft.text.Text.literal(
                        "§7[Leto]§r anti-cheat: §a" + detected), false);
            }
        }
    }

    @Override
    public String suffix() {
        return enabled() ? Bypass.detected() : "";
    }
}
