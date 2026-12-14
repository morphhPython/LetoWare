package com.leto.ware.mixin;

import com.leto.ware.LetoWare;
import com.leto.ware.modules.exploit.Blink;
import com.leto.ware.modules.misc.PingSpoof;
import com.leto.ware.modules.misc.AntiCrash;
import com.leto.ware.util.PacketQueue;
import io.netty.channel.ChannelHandlerContext;
import net.minecraft.network.ClientConnection;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientConnection.class)
public class ClientConnectionMixin {

    @Inject(method = "send", at = @At("HEAD"), cancellable = true)
    private void leto$send(Packet<?> packet, CallbackInfo ci) {
        if (LetoWare.get() == null || PacketQueue.draining()) {
            return;
        }
        LetoWare.get().modules().onPacketSend(packet);

        // Blink buffers movement, PingSpoof holds everything else.
        boolean movement = packet instanceof PlayerMoveC2SPacket;
        if (Blink.active() && (!Blink.get().positionOnly() || movement)) {
            if (Blink.get().keepLook() && packet instanceof PlayerMoveC2SPacket.LookAndOnGround) {
                return;
            }
            PacketQueue.enqueue(packet);
            ci.cancel();
            return;
        }
        if (PingSpoof.delayMs() > 0 && (!PingSpoof.positionOnly() || movement)) {
            PacketQueue.enqueue(packet);
            ci.cancel();
        }
    }

    /**
     * 1.21.11 inherits SimpleChannelInboundHandler and overrides channelRead0,
     * not channelRead. Naming the old method made the remapper drop the hook
     * with "does not exist in any of the targets", so inbound packet handling
     * silently never ran. The typed overload is the one that sees every packet;
     * the Object bridge just casts into it.
     */
    @Inject(method = "channelRead0", at = @At("HEAD"), cancellable = true)
    private void leto$receive(ChannelHandlerContext ctx, Packet<?> packet, CallbackInfo ci) {
        if (LetoWare.get() == null || packet == null) {
            return;
        }
        // Velocity drops the entity-motion packet before the client applies it.
        // Handled here and not in the module hook because a module cannot cancel.
        if (com.leto.ware.modules.combat.Velocity.cancelIncoming(packet)) {
            ci.cancel();
            return;
        }
        AntiCrash antiCrash = AntiCrash.get();
        if (antiCrash != null && antiCrash.shouldDrop(packet.getClass().getSimpleName(), 0)) {
            ci.cancel();
            return;
        }
        LetoWare.get().modules().onPacketReceive(packet);
    }
}
