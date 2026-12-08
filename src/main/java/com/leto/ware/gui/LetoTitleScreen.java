package com.leto.ware.gui;

import com.leto.ware.LetoWare;
import com.leto.ware.render.Render2D;
import com.leto.ware.theme.Palette;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.text.Text;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Main menu. Black plate, two slow green blooms, clock and date on top, the
 * button column in the middle, the account chip underneath - the layout the
 * reference screenshots use, painted with the client's own palette so a theme
 * switch repaints the menu too.
 */
public class LetoTitleScreen extends Screen {

    private static final float COLUMN_WIDTH = 208f;
    private static final float ROW_HEIGHT = 40f;
    private static final float ROW_GAP = 6f;
    private static final DateTimeFormatter DATE =
            DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.ENGLISH);

    private final List<Hit> hits = new ArrayList<>();

    public LetoTitleScreen() {
        super(Text.literal("LetoWare"));
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        Palette palette = LetoWare.get().themes().current();
        int accent = palette.accent();
        hits.clear();

        paintBackdrop(ctx, accent);

        float cx = width / 2f;
        LocalTime now = LocalTime.now();
        String clock = String.format("%02d:%02d", now.getHour(), now.getMinute());
        float clockWidth = Render2D.textWidth(clock) * 4.0f;
        Render2D.textScaled(ctx, clock, cx - clockWidth / 2f, 54, 4.0f, 0xFFF2F5F3);
        String date = LocalDate.now().format(DATE);
        float dateWidth = Render2D.textWidth(date);
        Render2D.text(ctx, date, cx - dateWidth / 2f, 96, 0xFF7C8880);

        float columnX = cx - COLUMN_WIDTH / 2f;
        float y = 150;
        y = row(ctx, palette, "Singleplayer", columnX, y, mouseX, mouseY,
                () -> client.setScreen(new SelectWorldScreen(this)));
        y = row(ctx, palette, "Multiplayer", columnX, y, mouseX, mouseY,
                () -> client.setScreen(new MultiplayerScreen(this)));
        y = row(ctx, palette, "Options", columnX, y, mouseX, mouseY,
                () -> client.setScreen(new OptionsScreen(this, client.options)));
        y = row(ctx, palette, "Accounts", columnX, y, mouseX, mouseY,
                () -> client.setScreen(new AltManagerScreen(this)));
        row(ctx, palette, "Quit", columnX, y, mouseX, mouseY,
                () -> client.scheduleStop());

        drawAccount(ctx, palette, cx, height - 108);
    }

    private void paintBackdrop(DrawContext ctx, int accent) {
        Render2D.rect(ctx, 0, 0, width, height, 0xFF050706);
        // Two wide, low-alpha blooms keep the plate from reading as flat black.
        glow(ctx, width * 0.18f, height * 0.22f, 420, accent, 22);
        glow(ctx, width * 0.82f, height * 0.74f, 380, accent, 14);
    }

    private void glow(DrawContext ctx, float cx, float cy, float radius, int accent, int alpha) {
        for (int i = 6; i >= 1; i--) {
            float r = radius * i / 6f;
            int color = (accent & 0x00FFFFFF) | ((alpha / i) << 24);
            Render2D.rounded(ctx, cx - r, cy - r * 0.6f, r * 2, r * 1.2f, (int) r, color);
        }
    }

    private float row(DrawContext ctx, Palette palette, String label,
                      float x, float y, int mouseX, int mouseY, Runnable action) {
        float w = COLUMN_WIDTH;
        boolean hovered = Render2D.hovered(mouseX, mouseY, x, y, w, ROW_HEIGHT);
        int fill = hovered ? palette.accentSoft() : 0xFF101512;
        Render2D.rounded(ctx, x, y, w, ROW_HEIGHT, 7, fill);
        Render2D.outline(ctx, x, y, w, ROW_HEIGHT, 7,
                hovered ? palette.alpha(palette.accent(), 90) : 0x30FFFFFF);
        // Leading dot is the only ornament; the label carries the row.
        Render2D.rounded(ctx, x + 14, y + ROW_HEIGHT / 2f - 2, 4, 4, 2,
                hovered ? palette.accent() : 0xFF4A554D);
        Render2D.text(ctx, label, x + 28, y + ROW_HEIGHT / 2f - 4,
                hovered ? 0xFFFFFFFF : 0xFFD3DAD5);

        hits.add(new Hit(x, y, w, ROW_HEIGHT, action));
        return y + ROW_HEIGHT + ROW_GAP;
    }

    private void drawAccount(DrawContext ctx, Palette palette, float cx, float y) {
        String nick = client.getSession().getUsername();
        if (nick == null || nick.isEmpty()) {
            nick = "player";
        }
        Render2D.rounded(ctx, cx - 14, y, 28, 28, 14, 0xFF141A16);
        Render2D.outline(ctx, cx - 14, y, 28, 28, 14, palette.alpha(palette.accent(), 110));
        String initial = nick.substring(0, 1).toUpperCase(Locale.ROOT);
        Render2D.text(ctx, initial, cx - Render2D.textWidth(initial) / 2f, y + 9, palette.accent());

        float nickWidth = Render2D.textWidth(nick);
        Render2D.text(ctx, nick, cx - nickWidth / 2f, y + 38, 0xFFFFFFFF);
        String tag = "glad to see you in LetoWare";
        float tagWidth = Render2D.textWidth(tag);
        Render2D.text(ctx, tag, cx - tagWidth / 2f, y + 52, 0xFF6E7A72);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        for (Hit hit : hits) {
            if (Render2D.hovered(click.x(), click.y(), hit.x, hit.y, hit.w, hit.h)) {
                hit.action.run();
                return true;
            }
        }
        return super.mouseClicked(click, doubled);
    }

    private record Hit(float x, float y, float w, float h, Runnable action) {
    }
}
