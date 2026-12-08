package com.leto.ware.hud.widgets;

import com.leto.ware.LetoWare;
import com.leto.ware.hud.HudElement;
import com.leto.ware.radio.RadioManager;
import com.leto.ware.render.Render2D;
import com.leto.ware.theme.Palette;
import net.minecraft.client.gui.DrawContext;

/**
 * Client radio readout. Deliberately its own widget: the station and track shown
 * here come from the client's decoder, never from the OS media session, so it
 * cannot be confused with whatever the player has open in Yandex or Spotify.
 */
public class RadioHUD extends HudElement {

    public RadioHUD() {
        super("Radio", "Client radio station and current track.", 0.012f, 0.62f);
    }

    @Override
    public float width(DrawContext ctx) {
        return 196;
    }

    @Override
    public float height(DrawContext ctx) {
        return 34;
    }

    @Override
    public void draw(DrawContext ctx, float tickDelta) {
        Palette palette = LetoWare.get().themes().current();
        RadioManager radio = RadioManager.get();

        Render2D.rounded(ctx, 0, 0, 196, 34, 6, palette.alpha(palette.card(), 210));
        Render2D.rounded(ctx, 0, 0, 2.5f, 34, 2, palette.accent());

        Render2D.label(ctx, "leto radio", 9, 5, palette.textMuted());
        String badge = radio.paused() ? "paused" : radio.playing() ? "live" : "off";
        int badgeColor = radio.paused() ? palette.textMuted() : radio.playing() ? palette.accent() : palette.danger();
        Render2D.textRight(ctx, badge, 188, 5, badgeColor);

        String station = radio.station().name();
        Render2D.text(ctx, trim(station, 176), 9, 14, palette.text());

        String track = radio.track();
        String line = track.isEmpty() ? radio.status() : track;
        Render2D.text(ctx, trim(line, 176), 9, 23, palette.textDim());
    }

    private static String trim(String text, float maxWidth) {
        if (text == null) {
            return "";
        }
        if (Render2D.textWidth(text) <= maxWidth) {
            return text;
        }
        String cut = text;
        while (cut.length() > 3 && Render2D.textWidth(cut + "...") > maxWidth) {
            cut = cut.substring(0, cut.length() - 1);
        }
        return cut + "...";
    }
}
