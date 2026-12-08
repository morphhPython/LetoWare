package com.leto.ware.hud.widgets;

import com.leto.ware.LetoWare;
import com.leto.ware.hud.HudElement;
import com.leto.ware.render.Render2D;
import com.leto.ware.theme.Palette;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.PlayerListEntry;

import java.util.ArrayList;
import java.util.List;

/** Staff / spectator detection. Vanished players show up here because they are in the world but not the tab list. */
public class StaffList extends HudElement {

    public StaffList() {
        super("StaffList", "Staff, spectators and vanished players.", 0.76f, 0.015f);
    }

    private record Staff(String name, String role) {
    }

    private List<Staff> staff() {
        List<Staff> list = new ArrayList<>();
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null || mc.player == null || mc.getNetworkHandler() == null) {
            return list;
        }
        for (AbstractClientPlayerEntity player : mc.world.getPlayers()) {
            if (player == mc.player) {
                continue;
            }
            PlayerListEntry entry = mc.getNetworkHandler().getPlayerListEntry(player.getUuid());
            if (entry == null) {
                list.add(new Staff(player.getName().getString(), "Vanished"));
                continue;
            }
            if (player.isSpectator()) {
                list.add(new Staff(player.getName().getString(), "Spectator"));
            }
        }
        return list;
    }

    @Override
    public float width(DrawContext ctx) {
        return 138;
    }

    @Override
    public float height(DrawContext ctx) {
        return 20 + Math.max(1, staff().size()) * 13;
    }

    @Override
    public void draw(DrawContext ctx, float tickDelta) {
        Palette palette = LetoWare.get().themes().current();
        float width = width(ctx);
        Render2D.rounded(ctx, 0, 0, width, height(ctx), 6, palette.alpha(palette.card(), 205));
        Render2D.text(ctx, "Staff", 8, 6, palette.textDim());
        Render2D.textRight(ctx, String.valueOf(staff().size()), width - 8, 6, palette.textMuted());

        float y = 20;
        List<Staff> list = staff();
        if (list.isEmpty()) {
            Render2D.text(ctx, "nobody online", 8, y, palette.textMuted());
            return;
        }
        for (Staff person : list) {
            Render2D.text(ctx, person.name(), 8, y, palette.text());
            Render2D.textRight(ctx, person.role(), width - 8, y, palette.danger());
            y += 13;
        }
    }
}
