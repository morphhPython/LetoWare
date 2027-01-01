package com.leto.ware.mixin;

import com.leto.ware.LetoWare;
import com.leto.ware.hud.HudEditor;
import com.leto.ware.modules.render.NoRender;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * HUD hooks: the module 2D pass, the drag editor overlay, and every NoRender
 * toggle that actually lives inside InGameHud.
 *
 * The overlay methods are private with distinct names in 1.21.11, so each toggle
 * maps to a real method rather than a screenshot-wide "hide everything" switch.
 */
@Mixin(InGameHud.class)
public class InGameHudMixin {

    @Inject(method = "render", at = @At("TAIL"))
    private void leto$renderHud(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        if (LetoWare.get() == null) {
            return;
        }
        float tickDelta = tickCounter.getTickProgress(true);
        LetoWare.get().modules().onRender2D(context, tickDelta);
        LetoWare.get().hud().renderNotifications(context);
        HudEditor.render(context);
    }

    @Inject(method = "renderScoreboardSidebar(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/scoreboard/ScoreboardObjective;)V",
            at = @At("HEAD"), cancellable = true)
    private void leto$hideScoreboard(DrawContext context, net.minecraft.scoreboard.ScoreboardObjective objective,
                                     CallbackInfo ci) {
        if (NoRender.hide(n -> n.scoreboard)) {
            ci.cancel();
        }
    }

    @Inject(method = "renderCrosshair", at = @At("HEAD"), cancellable = true)
    private void leto$hideCrosshair(DrawContext context, RenderTickCounter counter, CallbackInfo ci) {
        if (NoRender.hide(n -> n.crosshair)
                || com.leto.ware.modules.render.Crosshair.suppressVanilla()) {
            ci.cancel();
        }
    }

    @Inject(method = "renderHotbar", at = @At("HEAD"), cancellable = true)
    private void leto$hideHotbar(DrawContext context, RenderTickCounter counter, CallbackInfo ci) {
        if (NoRender.hide(n -> n.hotbar)) {
            ci.cancel();
        }
    }

    @Inject(method = "renderBossBarHud", at = @At("HEAD"), cancellable = true)
    private void leto$hideBossBar(DrawContext context, RenderTickCounter counter, CallbackInfo ci) {
        if (NoRender.hide(n -> n.bossBar)) {
            ci.cancel();
        }
    }

    @Inject(method = "renderChat", at = @At("HEAD"), cancellable = true)
    private void leto$hideChat(DrawContext context, RenderTickCounter counter, CallbackInfo ci) {
        if (NoRender.hide(n -> n.chat)) {
            ci.cancel();
        }
    }

    @Inject(method = "renderStatusEffectOverlay", at = @At("HEAD"), cancellable = true)
    private void leto$hideEffects(DrawContext context, RenderTickCounter counter, CallbackInfo ci) {
        if (NoRender.hide(n -> n.potions)) {
            ci.cancel();
        }
    }

    @Inject(method = "renderVignetteOverlay", at = @At("HEAD"), cancellable = true)
    private void leto$hideVignette(DrawContext context, Entity entity, CallbackInfo ci) {
        if (NoRender.hide(n -> n.vignette)) {
            ci.cancel();
        }
    }

    @Inject(method = "renderNauseaOverlay", at = @At("HEAD"), cancellable = true)
    private void leto$hideNausea(DrawContext context, float strength, CallbackInfo ci) {
        if (NoRender.hide(n -> n.nausea)) {
            ci.cancel();
        }
    }

    @Inject(method = "renderPortalOverlay", at = @At("HEAD"), cancellable = true)
    private void leto$hidePortal(DrawContext context, float strength, CallbackInfo ci) {
        if (NoRender.hide(n -> n.nausea)) {
            ci.cancel();
        }
    }

    // Fire, water and the totem pop moved to InGameOverlayRenderer in 1.21.11;
    // those toggles are hooked in InGameOverlayRendererMixin.

    @Inject(method = "renderArmor", at = @At("HEAD"), cancellable = true)
    private static void leto$hideArmor(DrawContext context, net.minecraft.entity.player.PlayerEntity player,
                                       int y, int width, int height, int x, CallbackInfo ci) {
        if (NoRender.hide(n -> n.armor)) {
            ci.cancel();
        }
    }

    @Inject(method = "renderHealthBar", at = @At("HEAD"), cancellable = true)
    private void leto$hideHealth(DrawContext context, net.minecraft.entity.player.PlayerEntity player,
                                 int x, int y, int width, int height, float maxHealth,
                                 int absorbed, int heartRows, int barHeight, boolean blinking,
                                 CallbackInfo ci) {
        if (NoRender.hide(n -> n.health)) {
            ci.cancel();
        }
    }

    @Inject(method = "renderFood", at = @At("HEAD"), cancellable = true)
    private void leto$hideFood(DrawContext context, net.minecraft.entity.player.PlayerEntity player,
                               int x, int y, CallbackInfo ci) {
        if (NoRender.hide(n -> n.hunger)) {
            ci.cancel();
        }
    }
}
