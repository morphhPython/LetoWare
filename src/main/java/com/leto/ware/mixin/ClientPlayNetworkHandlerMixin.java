package com.leto.ware.mixin;

import com.leto.ware.LetoWare;
import com.leto.ware.modules.misc.KillSay;
import com.leto.ware.modules.render.KillEffects;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.entity.Entity;
import net.minecraft.network.packet.s2c.play.EntityDamageS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPlayNetworkHandler.class)
public class ClientPlayNetworkHandlerMixin {

    @Inject(method = "sendChatMessage", at = @At("HEAD"), cancellable = true)
    private void leto$commands(String content, CallbackInfo ci) {
        if (LetoWare.get() == null) {
            return;
        }
        if (LetoWare.get().commands().dispatch(content)) {
            ci.cancel();
        }
    }

    /**
     * Death status byte. Status 3 is the vanilla death animation packet sent
     * for any living entity the moment it dies; it is the one signal that does
     * not depend on the client's own health simulation.
     */
    /** Damage packet: feeds HitFX before the hurt flash is applied. */
    @Inject(method = "onEntityDamage", at = @At("TAIL"))
    private void leto$entityDamage(EntityDamageS2CPacket packet, CallbackInfo ci) {
        if (LetoWare.get() == null || packet == null) {
            return;
        }
        World world = LetoWare.mc().world;
        if (world == null) {
            return;
        }
        Entity entity = world.getEntityById(packet.entityId());
        if (entity != null) {
            com.leto.ware.modules.render.HitFX.onDamage(entity);
        }
    }

    @Inject(method = "onEntityStatus", at = @At("TAIL"))
    private void leto$entityStatus(EntityStatusS2CPacket packet, CallbackInfo ci) {
        if (LetoWare.get() == null || packet == null || packet.getStatus() != 3) {
            return;
        }
        World world = LetoWare.mc().world;
        if (world == null) {
            return;
        }
        Entity entity = packet.getEntity(world);
        if (entity != null) {
            KillEffects.onDeath(entity);
            KillSay.onDeath(entity);
        }
    }
}
