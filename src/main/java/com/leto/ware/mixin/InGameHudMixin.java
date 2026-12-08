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
        if (NoRender.hide(n -> n.crosshair)) {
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

    /**
     * Fire, water and pumpkin are rendered as one blob in 1.21.11, so the whole
     * pass is dropped only when all three are switched on. Anything else would
     * silently remove overlays the user asked to keep.
     */
    @Inject(method = "renderMiscOverlays", at = @At("HEAD"), cancellable = true)
    private void leto$hideMiscOverlays(DrawContext context, RenderTickCounter counter, CallbackInfo ci) {
        NoRender module = NoRender.get();
        if (module == null || !module.enabled()) {
            return;
        }
        if (module.fire.value() && module.water.value() && module.pumpkin.value()) {
            ci.cancel();
        }
    }
}
