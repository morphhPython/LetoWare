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
 * <p>This dropdown is the one global override; the per-module Profile rows pick
 * their own limits on top of it. Both are read live from the settings, so a
 * choice applies whether or not the module that owns it is switched on.
 *
 * <p>The announce toggle is the only part of this module that needs to be
 * enabled: it is a chat message, not a setting.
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

    /** Read by {@link Bypass} directly; the module does not have to be enabled. */
    public ServerProfile manualProfile() {
        ServerProfile chosen = profile.get();
        return chosen == null ? ServerProfile.AUTO : chosen;
    }

    @Override
    public void onTick() {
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
