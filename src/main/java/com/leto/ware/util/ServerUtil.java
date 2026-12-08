package com.leto.ware.util;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.util.math.BlockPos;

public final class ServerUtil {

    private ServerUtil() {
    }

    public static String address() {
        MinecraftClient mc = MinecraftClient.getInstance();
        ServerInfo info = mc.getCurrentServerEntry();
        if (info != null) {
            return info.address;
        }
        if (mc.getServer() != null) {
            return "singleplayer";
        }
        return "unknown";
    }

    public static String host() {
        String address = address();
        int colon = address.indexOf(':');
        return colon > 0 ? address.substring(0, colon) : address;
    }

    public static boolean isOn(String hostFragment) {
        return host().toLowerCase().contains(hostFragment.toLowerCase());
    }

    public static String serverBrand() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.player.networkHandler == null) {
            return "vanilla";
        }
        String brand = mc.player.networkHandler.getBrand();
        return brand == null ? "vanilla" : brand;
    }

    public static int ping() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.getNetworkHandler() == null) {
            return 0;
        }
        var entry = mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
        return entry == null ? 0 : entry.getLatency();
    }

    public static int tps() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null) {
            return 20;
        }
        // World ticks are wall-clocked by the server; average over a second of ticks.
        long now = System.currentTimeMillis();
        if (now - lastTickSample > 1000L) {
            lastTickSample = now;
            measuredTps = Math.round(tickCount * 1000f / 1000f);
            tickCount = 0;
        }
        return measuredTps <= 0 ? 20 : Math.min(20, measuredTps);
    }

    private static long lastTickSample = System.currentTimeMillis();
    private static int tickCount;
    private static int measuredTps = 20;

    public static void onWorldTick() {
        tickCount++;
    }

    public static String dimension() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null) {
            return "unknown";
        }
        return mc.world.getRegistryKey().getValue().getPath();
    }

    public static String coords() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) {
            return "0, 0, 0";
        }
        BlockPos pos = mc.player.getBlockPos();
        return pos.getX() + ", " + pos.getY() + ", " + pos.getZ();
    }

    public static boolean isSingleplayer() {
        return MinecraftClient.getInstance().isInSingleplayer();
    }
}
