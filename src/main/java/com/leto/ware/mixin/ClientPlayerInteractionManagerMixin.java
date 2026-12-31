package com.leto.ware.mixin;

import com.leto.ware.modules.combat.Criticals;
import com.leto.ware.modules.misc.KillSay;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The one place every attack goes through.
 *
 * Left click, KillAura, TriggerBot, AutoMace and AutoCrystal all end up in
 * attackEntity, so the critical-hit packets are emitted here instead of being
 * duplicated per module - that duplication is why Criticals only ever worked on
 * a manual click. The packets are sent before the attack packet because the
 * server evaluates the crit from the position it has already seen.
 */
@Mixin(ClientPlayerInteractionManager.class)
public class ClientPlayerInteractionManagerMixin {

    @Inject(method = "attackEntity", at = @At("HEAD"), require = 1)
    private void leto$critBeforeAttack(PlayerEntity player, Entity target, CallbackInfo ci) {
        if (player instanceof ClientPlayerEntity client && client == com.leto.ware.LetoWare.mc().player) {
            Criticals.beforeAttack(target);
            com.leto.ware.modules.render.AttackEffect.onAttack(target);
            com.leto.ware.modules.render.KillEffects.onAttack(target);
            KillSay.onAttack(target);
        }
    }
}
