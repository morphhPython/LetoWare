package com.leto.ware.hud.widgets;

import com.leto.ware.LetoWare;
import com.leto.ware.hud.HudElement;
import com.leto.ware.render.Render2D;
import com.leto.ware.theme.Palette;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.scoreboard.Team;
import net.minecraft.util.Formatting;

import java.util.ArrayList;
import java.util.List;

public class ScoreboardHUD extends HudElement {

    public ScoreboardHUD() {
        super("Scoreboard", "Server sidebar, restyled.", 0.845f, 0.24f);
    }

    private List<String> lines() {
        List<String> out = new ArrayList<>();
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null || mc.player == null) {
            return out;
        }
        var scoreboard = mc.world.getScoreboard();
        ScoreboardObjective objective = scoreboard.getObjectiveForSlot(
                net.minecraft.scoreboard.ScoreboardDisplaySlot.SIDEBAR);
        if (objective == null) {
            return out;
        }
        for (var entry : scoreboard.getScoreboardEntries(objective)) {
            if (entry.hidden()) {
                continue;
            }
            Team team = scoreboard.getScoreHolderTeam(entry.owner());
            String text = Team.decorateName(team, entry.name()).getString();
            out.add(Formatting.strip(text));
        }
        return out;
    }

    @Override
    public float width(DrawContext ctx) {
        int max = 96;
        for (String line : lines()) {
            max = Math.max(max, Render2D.textWidth(line) + 16);
        }
        return max;
    }

    @Override
    public float height(DrawContext ctx) {
        return 12 + Math.max(1, lines().size()) * 10;
    }

    @Override
    public void draw(DrawContext ctx, float tickDelta) {
        Palette palette = LetoWare.get().themes().current();
        float width = width(ctx);
        Render2D.rounded(ctx, 0, 0, width, height(ctx), 5, palette.alpha(palette.card(), 175));
        float y = 6;
        for (String line : lines()) {
            Render2D.text(ctx, line, 8, y, palette.textDim());
            y += 10;
        }
    }
}
