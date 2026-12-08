package com.leto.ware.util;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

/** Direct network helpers. Rotation packets are separated from the position stream on purpose. */
public final class Packets {

    private Packets() {
    }

    private static MinecraftClient mc() {
        return MinecraftClient.getInstance();
    }

    public static void send(net.minecraft.network.packet.Packet<?> packet) {
        if (mc().getNetworkHandler() != null) {
            mc().getNetworkHandler().sendPacket(packet);
        }
    }

    /**
     * Hotbar switch that reaches the server before the next interaction packet.
     * Setting the slot alone only queues the update for the end of the client
     * tick, so a use packet built in the same tick still names the old item.
     */
    public static void selectSlot(int slot) {
        ClientPlayerEntity player = mc().player;
        if (player == null) {
            return;
        }
        player.getInventory().setSelectedSlot(slot);
        send(new net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket(slot));
    }

    public static void sendLook(float yaw, float pitch, boolean onGround) {
        ClientPlayerEntity player = mc().player;
        if (player == null) {
            return;
        }
        send(new PlayerMoveC2SPacket.LookAndOnGround(yaw, pitch, onGround, player.horizontalCollision));
    }

    /** Sends the rotation without touching the client-side entity yaw. */
    public static void sendSilentRotation(float[] angles, boolean onGround) {
        sendLook(angles[0], angles[1], onGround);
    }

    public static void sendPosition(Vec3d pos, boolean onGround) {
        ClientPlayerEntity player = mc().player;
        if (player == null) {
            return;
        }
        send(new PlayerMoveC2SPacket.PositionAndOnGround(pos, onGround, player.horizontalCollision));
    }

    public static void sendPositionRotation(Vec3d pos, float yaw, float pitch, boolean onGround) {
        ClientPlayerEntity player = mc().player;
        if (player == null) {
            return;
        }
        send(new PlayerMoveC2SPacket.Full(pos, yaw, pitch, onGround, player.horizontalCollision));
    }

    /** Ground flag only - the packet the server uses for its own on-ground prediction. */
    public static void sendGround(boolean onGround) {
        ClientPlayerEntity player = mc().player;
        if (player == null) {
            return;
        }
        send(new PlayerMoveC2SPacket.OnGroundOnly(onGround, player.horizontalCollision));
    }

    public static void startBlockBreak(BlockPos pos, Direction direction) {
        Blocks.attackBlock(pos, direction);
    }

    public static void stopBlockBreak(BlockPos pos, Direction direction) {
        if (mc().interactionManager != null) {
            mc().interactionManager.cancelBlockBreaking();
        }
    }

    public static void useItem(Hand hand) {
        ClientPlayerEntity player = mc().player;
        if (player == null) {
            return;
        }
        send(new PlayerInteractItemC2SPacket(hand, 0, player.getYaw(), player.getPitch()));
    }

    public static void swing(Hand hand) {
        ClientPlayerEntity player = mc().player;
        if (player == null) {
            return;
        }
        player.swingHand(hand);
    }

    public static void dropHand() {
        ClientPlayerEntity player = mc().player;
        if (player == null) {
            return;
        }
        // Vanilla path: sends the sequence-correct drop packet for the held stack.
        player.dropSelectedItem(true);
    }

    public static ItemStack held() {
        ClientPlayerEntity player = mc().player;
        return player == null ? ItemStack.EMPTY : player.getMainHandStack();
    }

    public static boolean isHolding(Class<?> itemClass) {
        return itemClass.isInstance(held().getItem());
    }
}
