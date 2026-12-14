package com.leto.ware.hud.widgets;

import com.leto.ware.LetoWare;
import com.leto.ware.hud.HudElement;
import com.leto.ware.render.Render2D;
import com.leto.ware.theme.Palette;
import com.leto.ware.util.ServerUtil;
import net.minecraft.client.gui.DrawContext;

/**
 * Client mark: brand on the top line with fps and ping on the right, account
 * name on the bottom line with the server host on the right.
 *
 * The old plate was 128 wide and right-aligned the fps string at 122, which put
 * it straight through the "letoware" wordmark whenever the fps hit three digits.
 * The width now leaves a fixed gutter between the two columns, and the account
 * name the user asked for rides the second line.
 */
public class Watermark extends HudElement {

    private static final float W = 152f;
    private static final float H = 22f;
    private static final float PAD = 6f;

    public Watermark() {
        super("Watermark", "Client mark with account, fps and ping.", 0.012f, 0.015f);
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
        Palette palette = LetoWare.get().themes().current();
        net.minecraft.client.MinecraftClient mc = net.minecraft.client.MinecraftClient.getInstance();
        int fps = mc.getCurrentFps();
        String user = mc.getSession() == null ? "" : mc.getSession().getUsername();

        Render2D.glow(ctx, 0, 0, W, H, 6, palette.accent(), 0.22f);
        Render2D.glass(ctx, 0, 0, W, H, 6, 0.15f);
        Render2D.rounded(ctx, PAD, PAD, 10, 10, 3, palette.accent());
        Render2D.glow(ctx, PAD, PAD, 10, 10, 3, palette.accent(), 0.8f);
        Render2D.rounded(ctx, PAD + 3, PAD + 3, 4, 4, 1, palette.alpha(palette.background(), 255));

        float brandX = PAD + 15;
        Render2D.text(ctx, "leto", brandX, 4, palette.accent());
        Render2D.text(ctx, "ware", brandX + Render2D.textWidth("leto"), 4, palette.text());

        String stats = fps + " fps   " + ServerUtil.ping() + "ms";
        Render2D.textRight(ctx, stats, W - PAD, 4, palette.textDim());
        Render2D.textRight(ctx, ServerUtil.host(), W - PAD, 13, palette.textMuted());

        if (!user.isEmpty()) {
            Render2D.text(ctx, user, brandX, 13, palette.text());
            Render2D.text(ctx, LetoWare.VERSION, brandX + Render2D.textWidth(user) + 5, 13,
                    palette.textMuted());
        } else {
            Render2D.text(ctx, LetoWare.VERSION, brandX, 13, palette.textMuted());
        }
    }
}
