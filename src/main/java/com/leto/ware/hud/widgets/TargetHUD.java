package com.leto.ware.hud.widgets;

import com.leto.ware.LetoWare;
import com.leto.ware.hud.HudElement;
import com.leto.ware.modules.combat.KillAura;
import com.leto.ware.render.Render2D;
import com.leto.ware.theme.Palette;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;

/** Target card: head, health bar, armour, distance. Reads KillAura's live target. */
public class TargetHUD extends HudElement {

    public TargetHUD() {
        super("TargetHUD", "Live target card.", 0.45f, 0.78f);
    }

    private LivingEntity target() {
        KillAura aura = LetoWare.get().modules().get(KillAura.class);
        return aura.currentTarget();
    }

    @Override
    public float width(DrawContext ctx) {
        return 152;
    }

    @Override
    public float height(DrawContext ctx) {
        return 44;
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

        Render2D.rounded(ctx, 0, 0, 152, 44, 7, palette.alpha(palette.card(), 225));
        Render2D.rounded(ctx, 0, 0, 2.5f, 44, 2, palette.accent());

        if (target instanceof AbstractClientPlayerEntity player) {
            var skin = player.getSkin().body();
            ctx.drawTexture(net.minecraft.client.gl.RenderPipelines.GUI_TEXTURED, skin.texturePath(),
                    8, 8, 8f, 8f, 28, 28, 64, 64);
        } else {
            Render2D.rounded(ctx, 8, 8, 28, 28, 6, palette.alpha(palette.border(), 60));
        }

        Render2D.text(ctx, target.getName().getString(), 44, 9, palette.text());
        Render2D.text(ctx, String.format("%.1f hp", health), 44, 21, palette.textDim());
        Render2D.textRight(ctx, String.format("%.1fm",
                target.distanceTo(net.minecraft.client.MinecraftClient.getInstance().player)), 144, 9, palette.textMuted());

        String armour = String.valueOf(target.getArmor());
        Render2D.textRight(ctx, armour + " armour", 144, 21, palette.textMuted());

        Render2D.rounded(ctx, 44, 33, 100, 4, 2, palette.alpha(palette.border(), 70));
        Render2D.rounded(ctx, 44, 33, 100 * ratio, 4, 2,
                ratio > 0.5f ? palette.accent() : ratio > 0.25f ? 0xFFE8A33D : palette.danger());
    }
}
