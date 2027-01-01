package com.leto.ware.bypass;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ServerInfo;

/**
 * Detects which platform the player is on and hands the matching limits to the
 * modules. Detection is address based: platforms keep stable domains and the
 * address is available before the world loads, so nothing has to sniff packets
 * to know which AC is listening.
 *
 * Singleplayer resolves to VANILLA (no anti-cheat exists to bypass). Any online
 * server whose address is not on the known list resolves to GRIM: every paid
 * "practice" server and most public ones run Grim or a fork of it, and treating
 * an unknown server as vanilla was the reason the profile label always read
 * "vanilla" in the GUI.
 */
public final class Bypass {

    private Bypass() {
    }

    private static ServerProfile resolved = ServerProfile.GRIM;
    private static String address = "";
    private static long lastPoll;

    /**
     * The global override, read straight from the module setting.
     *
     * <p>It used to be pushed in from the module's tick, which only runs while
     * the module is enabled - so the dropdown did nothing unless the user
     * happened to switch the module on. Reading it here makes the choice apply
     * the moment it is picked.
     */
    public static ServerProfile manual() {
        com.leto.ware.LetoWare leto = com.leto.ware.LetoWare.get();
        if (leto == null) {
            return ServerProfile.AUTO;
        }
        com.leto.ware.modules.misc.BypassInfo info =
                leto.modules().get(com.leto.ware.modules.misc.BypassInfo.class);
        if (info == null) {
            return ServerProfile.AUTO;
        }
        ServerProfile chosen = info.manualProfile();
        return chosen == null ? ServerProfile.AUTO : chosen;
    }

    /** The profile the modules must obey right now. */
    public static ServerProfile profile() {
        long now = System.currentTimeMillis();
        if (now - lastPoll > 1000L) {
            lastPoll = now;
            resolved = resolve();
        }
        return resolved == ServerProfile.AUTO ? ServerProfile.GRIM : resolved;
    }

    public static String address() {
        return address;
    }

    public static boolean singleplayer() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.getNetworkHandler() == null) {
            return true;
        }
        ServerInfo info = mc.getNetworkHandler().getServerInfo();
        return info == null || info.address == null || info.address.isBlank();
    }

    /** Human readable name of what was detected, for the module suffix. */
    public static String detected() {
        ServerProfile manual = manual();
        if (manual != ServerProfile.AUTO) {
            return manual.label();
        }
        ServerProfile auto = resolve();
        return auto == ServerProfile.AUTO ? "Grim (auto)" : auto.label() + " (auto)";
    }

    private static ServerProfile resolve() {
        ServerProfile manual = manual();
        if (manual != ServerProfile.AUTO) {
            return manual;
        }
        ServerInfo info = serverInfo();
        address = info == null || info.address == null ? "" : info.address.toLowerCase();
        if (address.isEmpty()) {
            // No server info means the integrated server: nothing to bypass.
            return ServerProfile.VANILLA;
        }
        if (match("funtime") || match("fun-time")) {
            return ServerProfile.FUNTIME;
        }
        if (match("spooky")) {
            return ServerProfile.SPOOKYTIME;
        }
        if (match("dexland")) {
            return ServerProfile.DEXLAND;
        }
        if (match("polar")) {
            return ServerProfile.POLAR;
        }
        if (match("reallyworld") || match("really-world")) {
            return ServerProfile.REALLYWORLD;
        }
        if (match("holyworld") || match("holy-world")) {
            return ServerProfile.HOLYWORLD;
        }
        if (match("hypixel")) {
            return ServerProfile.HYPIXEL;
        }
        if (match("matrix")) {
            return ServerProfile.MATRIX;
        }
        if (match("grim") || match("intave") || match("polar") || match("vulcan") || match("ncp")) {
            return ServerProfile.GRIM;
        }
        // Unknown online host: assume the strictest common denominator.
        return ServerProfile.GRIM;
    }

    private static boolean match(String needle) {
        return address.contains(needle);
    }

    private static ServerInfo serverInfo() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.getNetworkHandler() == null) {
            return null;
        }
        return mc.getNetworkHandler().getServerInfo();
    }
}
