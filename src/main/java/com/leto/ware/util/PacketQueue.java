package com.leto.ware.util;

import net.minecraft.client.MinecraftClient;
import net.minecraft.network.packet.Packet;

import java.util.ArrayDeque;

/**
 * Outgoing packet buffer shared by Blink and FakeLag. Drained by the client tick
 * so a burst never blocks the netty thread.
 */
public final class PacketQueue {

    private record Entry(Packet<?> packet, long time) {
    }

    private static final ArrayDeque<Entry> QUEUE = new ArrayDeque<>();
    private static boolean draining;
    private static int drainLimit = 20;

    private PacketQueue() {
    }

    public static boolean draining() {
        return draining;
    }

    public static void limit(int packetsPerTick) {
        drainLimit = Math.max(1, packetsPerTick);
    }

    public static void enqueue(Packet<?> packet) {
        if (QUEUE.size() > 4096) {
            flush();
        }
        QUEUE.addLast(new Entry(packet, System.currentTimeMillis()));
    }

    public static int size() {
        return QUEUE.size();
    }

    public static void tick() {
        if (QUEUE.isEmpty()) {
            return;
        }
        var handler = MinecraftClient.getInstance().getNetworkHandler();
        if (handler == null) {
            QUEUE.clear();
            return;
        }
        draining = true;
        try {
            int sent = 0;
            while (!QUEUE.isEmpty() && sent < drainLimit) {
                handler.sendPacket(QUEUE.pollFirst().packet());
                sent++;
            }
        } finally {
            draining = false;
        }
    }

    public static void flush() {
        var handler = MinecraftClient.getInstance().getNetworkHandler();
        if (handler == null) {
            QUEUE.clear();
            return;
        }
        draining = true;
        try {
            while (!QUEUE.isEmpty()) {
                handler.sendPacket(QUEUE.pollFirst().packet());
            }
        } finally {
            draining = false;
        }
    }

    public static long oldestAge() {
        Entry first = QUEUE.peekFirst();
        return first == null ? 0 : System.currentTimeMillis() - first.time();
    }
}
