package com.leto.ware.hud.widgets;

import com.leto.ware.LetoWare;
import com.leto.ware.hud.HudElement;
import com.leto.ware.modules.combat.KillAura;
import com.leto.ware.render.Render2D;
import com.leto.ware.theme.Palette;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.MathHelper;

/**
 * Target card: head, health and absorption bars, armour, held item and the
 * target's ping when it is another player. Reads KillAura's live target.
 */
public class TargetHUD extends HudElement {

    private static final float W = 164f;
    private static final float H = 48f;

    public TargetHUD() {
        super("TargetHUD", "Live target card.", 0.45f, 0.78f);
    }

    private LivingEntity target() {
        KillAura aura = LetoWare.get().modules().get(KillAura.class);
        return aura == null ? null : aura.currentTarget();
    }

    @Override
    public float width(DrawContext ctx) {
        return W;
    }

    @Override
    public float height(DrawContext ctx) {
        return H;
    }

    @Override
    public void draw(DrawContext ctx, float tickDelta) {
        LivingEntity target = target();
        if (target == null) {
            return;
        }
        Palette palette = LetoWare.get().themes().current();
        float health = MathHelper.clamp(target.getHealth(), 0f, target.getMaxHealth());
        float ratio = target.getMaxHealth() <= 0 ? 0 : health / target.getMaxHealth();
        float absorb = Math.max(0f, target.getAbsorptionAmount());
        float absorbRatio = target.getMaxHealth() <= 0 ? 0 : Math.min(1f, absorb / target.getMaxHealth());

        Render2D.glass(ctx, 0, 0, W, H, 7, 0f);
        Render2D.rounded(ctx, 0, 0, 2.5f, H, 2, palette.accent());

        if (target instanceof AbstractClientPlayerEntity player) {
            var skin = player.getSkin().body();
            ctx.drawTexture(net.minecraft.client.gl.RenderPipelines.GUI_TEXTURED, skin.texturePath(),
                    8, 8, 8f, 8f, 30, 30, 64, 64);
        } else {
            Render2D.rounded(ctx, 8, 8, 30, 30, 6, palette.alpha(palette.border(), 60));
        }

        Render2D.text(ctx, clip(target.getName().getString(), 76), 44, 8, palette.text());
        Render2D.text(ctx, String.format("%.1f / %.0f", health, target.getMaxHealth()),
                44, 19, palette.textDim());
        Render2D.textRight(ctx, String.format("%.1fm",
                target.distanceTo(net.minecraft.client.MinecraftClient.getInstance().player)),
                W - 8, 8, palette.textMuted());

        if (target instanceof PlayerEntity player) {
            int ping = pingOf(player);
            Render2D.textRight(ctx, ping < 0 ? "" : ping + "ms", W - 8, 19, palette.textMuted());
        } else {
            Render2D.textRight(ctx, target.getArmor() + " armour", W - 8, 19, palette.textMuted());
        }

        // Health bar: green segment on the palette scale, absorption in gold.
        float barW = W - 44 - 8;
        Render2D.rounded(ctx, 44, 32, barW, 4.5f, 2, palette.alpha(palette.border(), 70));
        int healthColor = ratio > 0.5f ? palette.accent() : ratio > 0.25f ? 0xFFE8A33D : palette.danger();
        Render2D.rounded(ctx, 44, 32, barW * ratio, 4.5f, 2, healthColor);
        if (absorbRatio > 0.01f) {
            Render2D.rounded(ctx, 44 + barW * ratio, 32, Math.min(barW * (1f - ratio), barW * absorbRatio),
                    4.5f, 2, 0xFFFFD166);
        }

        // Armour pips and held item along the bottom edge.
        Render2D.text(ctx, "armour " + target.getArmor(), 44, 39, palette.textMuted());
        ItemStack held = target.getMainHandStack();
        if (!held.isEmpty()) {
            ctx.drawItem(held, (int) (W - 28), (int) 27);
        }
    }

    private static String clip(String text, int maxChars) {
        return text.length() <= maxChars ? text : text.substring(0, maxChars - 1) + "..";
    }

    private int pingOf(PlayerEntity player) {
        var mc = net.minecraft.client.MinecraftClient.getInstance();
        if (mc.getNetworkHandler() == null || player.getUuid() == null) {
            return -1;
        }
        var entry = mc.getNetworkHandler().getPlayerListEntry(player.getUuid());
        return entry == null ? -1 : entry.getLatency();
    }
}
