package com.leto.ware.hud.widgets;

import com.leto.ware.LetoWare;
import com.leto.ware.hud.HudElement;
import com.leto.ware.render.Render2D;
import com.leto.ware.theme.Palette;
import com.leto.ware.util.ServerUtil;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

public class InfoHUD extends HudElement {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");

    /** Strings are rebuilt four times a second, not every frame. */
    private long cachedAt;
    private String cachedLeft = "";
    private String cachedRight = "";
    private int cachedFps;
    private int cachedFpsAt;

    public InfoHUD() {
        super("Info", "Server, coords, bps, tps and clock.", 0.012f, 0.93f);
    }

    @Override
    public float width(DrawContext ctx) {
        return 168;
    }

    @Override
    public float height(DrawContext ctx) {
        return 13;
    }

    @Override
    public void draw(DrawContext ctx, float tickDelta) {
        Palette palette = LetoWare.get().themes().current();
        float width = width(ctx);
        Render2D.glass(ctx, 0, 0, width, 13, 5, 0f);
        Render2D.rounded(ctx, 5, 4, 5, 5, 1, palette.accent());

        long now = System.currentTimeMillis();
        if (now - cachedAt > 250L) {
            cachedAt = now;
            cachedLeft = ServerUtil.coords() + "  "
                    + String.format("%.1f", com.leto.ware.util.PlayerUtil.bps()) + " bps";
            cachedRight = TIME.format(LocalTime.now());
        }
        if (now - cachedFpsAt > 500L) {
            cachedFpsAt = (int) now;
            cachedFps = MinecraftClient.getInstance().getCurrentFps();
        }

        Render2D.text(ctx, cachedLeft, 14, 3, palette.textDim());
        Render2D.textRight(ctx, cachedRight, width - 6, 3, palette.textMuted());
        Render2D.text(ctx, String.valueOf(cachedFps), width + 4, 3, palette.textMuted());
    }
}
