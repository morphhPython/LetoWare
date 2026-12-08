package com.leto.ware.modules.combat;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;

/** Filters bot-like entities out of every combat module. */
public class AntiBot extends Module {

    private static AntiBot instance;

    private final BoolSetting tabList = bool("Tab list", "Require a tab list entry.", true);
    private final BoolSetting invalidName = bool("Invalid name", "Skip names with shop or npc markers.", true);
    private final BoolSetting ping = bool("Ping check", "Skip a player with zero ping after 2s.", true);
    private final BoolSetting alwaysInvisible = bool("Invisible bots", "Skip invisible players standing still.", true);
    private final NumberSetting groundedTicks = number("Idle ticks", "Ticks without motion to flag a bot.", 60, 20, 200, 10, "t");

    public AntiBot() {
        super("AntiBot", "Filters fake server-side entities.", Category.COMBAT);
        instance = this;
    }

    public static boolean isBot(LivingEntity entity) {
        if (instance == null || !instance.enabled() || !(entity instanceof PlayerEntity player)) {
            return false;
        }
        String name = player.getName().getString();
        if (instance.invalidName.value()) {
            String lower = name.toLowerCase();
            if (lower.contains("cit-") || lower.contains("npc") || lower.startsWith("bot")
                    || lower.contains("[") || lower.contains("shop")) {
                return true;
            }
        }
        if (instance.tabList.value()) {
            var handler = net.minecraft.client.MinecraftClient.getInstance().getNetworkHandler();
            if (handler != null && handler.getPlayerListEntry(player.getUuid()) == null) {
                return true;
            }
        }
        if (instance.ping.value()) {
            var handler = net.minecraft.client.MinecraftClient.getInstance().getNetworkHandler();
            if (handler != null) {
                var entry = handler.getPlayerListEntry(player.getUuid());
                if (entry != null && entry.getLatency() <= 0 && player.age > 100) {
                    return true;
                }
            }
        }
        if (instance.alwaysInvisible.value() && player.isInvisible()
                && player.getVelocity().lengthSquared() < 0.0001) {
            return true;
        }
        return false;
    }
}
