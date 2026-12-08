package com.leto.ware.hud.widgets;

import com.leto.ware.LetoWare;
import com.leto.ware.hud.HudElement;
import com.leto.ware.render.Render2D;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.theme.Palette;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Totem pop counter.
 *
 * Status 35 is the totem-popped entity event - it is sent by the server to every
 * nearby player, so the count here matches what the death screen later confirms.
 * Entries expire after the configured window because a name list that never
 * empties is useless by the third fight.
 */
public class PopCounterHUD extends HudElement {

    private static final byte TOTEM_STATUS = 35;

    private final NumberSetting rows = number("Rows", "Maximum entries shown.", 6, 1, 16, 1);
    private final NumberSetting timeout = number("Timeout", "Seconds before an entry is dropped.", 30, 5, 120, 5, "s");
    private final BoolSetting showSelf = bool("Show self", "Count your own pops.", false);
    private final BoolSetting total = bool("Total", "Show the total pop count in the header.", true);

    private final Map<String, Entry> pops = new HashMap<>();

    private static final class Entry {
        int count;
        long last;
    }

    public PopCounterHUD() {
        super("PopCounter", "Totem pops per player.", 0.012f, 0.44f);
    }

    @Override
    public void onPacketReceive(Packet<?> packet) {
        if (!(packet instanceof EntityStatusS2CPacket status) || status.getStatus() != TOTEM_STATUS) {
            return;
        }
        if (mc.world == null) {
            return;
        }
        Entity entity = status.getEntity(mc.world);
        if (!(entity instanceof LivingEntity) || entity == mc.player && !showSelf.value()) {
            return;
        }
        String name = entity.getName().getString();
        if (name == null || name.isEmpty()) {
            return;
        }
        Entry entry = pops.get(name);
        if (entry == null) {
            entry = new Entry();
            pops.put(name, entry);
        }
        entry.count++;
        entry.last = System.currentTimeMillis();
    }

    @Override
    public void onTick() {
        if (mc.world == null) {
            pops.clear();
            return;
        }
        long cutoff = System.currentTimeMillis() - (long) (timeout.value() * 1000.0);
        pops.entrySet().removeIf(e -> e.getValue().last < cutoff);
    }

    private List<Map.Entry<String, Entry>> sorted() {
        List<Map.Entry<String, Entry>> list = new ArrayList<>(pops.entrySet());
        list.sort(Comparator.<Map.Entry<String, Entry>>comparingInt(e -> e.getValue().count)
                .reversed()
                .thenComparing(Map.Entry::getKey));
        return list;
    }

    private int shown() {
        return Math.min(rows.intValue(), pops.size());
    }

    private int sumCounts() {
        int total = 0;
        for (Entry entry : pops.values()) {
            total += entry.count;
        }
        return total;
    }

    @Override
    public float width(DrawContext ctx) {
        return 118;
    }

    @Override
    public float height(DrawContext ctx) {
        return 13 + shown() * 10;
    }

    @Override
    public void draw(DrawContext ctx, float tickDelta) {
        Palette palette = LetoWare.get().themes().current();
        int count = shown();
        float height = 13 + count * 10;

        Render2D.rounded(ctx, 0, 0, 118, height, 5, palette.alpha(palette.card(), 205));
        Render2D.rounded(ctx, 5, 4, 5, 5, 1, palette.accent());
        Render2D.label(ctx, "pops", 14, 3, palette.textMuted());
        if (total.value()) {
            Render2D.textRight(ctx, String.valueOf(sumCounts()), 112, 3, palette.textDim());
        }
        if (count == 0) {
            Render2D.text(ctx, "no drops yet", 14, 14, palette.textDim());
            return;
        }

        List<Map.Entry<String, Entry>> list = sorted();
        for (int i = 0; i < count; i++) {
            Map.Entry<String, Entry> row = list.get(i);
            float y = 14 + i * 10;
            Render2D.text(ctx, trim(row.getKey(), 92), 6, y, palette.text());
            Render2D.textRight(ctx, String.valueOf(row.getValue().count), 112, y, palette.accent());
        }
    }

    private static String trim(String text, float maxWidth) {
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
