package com.leto.ware.modules.misc;

import com.leto.ware.LetoWare;
import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.render.Projection;
import com.leto.ware.render.Render2D;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.theme.Palette;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Ghost markers for players who left the server.
 *
 * <p>The test for a real logout is the tab list, not the entity list: an
 * unloaded entity and a disconnected player both vanish from {@code world}, but
 * only the disconnected one also loses its {@link PlayerListEntry}. That
 * difference keeps the module from painting a marker over every player who
 * simply walked out of render distance, which is what a plain entity tracker
 * does.
 *
 * <p>Spots survive reconnects inside the session and are drawn only in the
 * dimension they were recorded in. A player who comes back deletes their own
 * spot; the position is interpolated from the last tick the entity existed.
 */
public class LogoutSpots extends Module {

    private final NumberSetting range = number("Range", "Draw distance for spots.", 256.0, 16.0, 1024.0, 8.0);
    private final NumberSetting fillAlpha = number("Fill alpha", "Box fill opacity percent.", 18, 0, 100, 1, "%");

    private final BoolSetting boxes = bool("Boxes", "Draw the marker box.", true);
    private final BoolSetting labels = bool("Labels", "Name, health and armour.", true);
    private final BoolSetting elapsed = bool("Time", "Show how long ago they left.", true);
    private final BoolSetting item = bool("Held item", "Show the last held item.", true);
    private final BoolSetting ownDimension = bool("Same dimension", "Only draw spots in your dimension.", true);

    private record Seen(String name, Vec3d pos, float health, int armor, String held, String dimension) {
    }

    private record Spot(String name, Vec3d pos, float health, int armor, String held,
                        String dimension, long when) {
    }

    private final Map<UUID, Seen> tracked = new HashMap<>();
    private final List<Spot> spots = new ArrayList<>();

    public LogoutSpots() {
        super("LogoutSpots", "Marks where players logged out.", Category.MISC);
    }

    @Override
    public void onDisable() {
        tracked.clear();
    }

    @Override
    public void onTick() {
        if (!inGame() || mc.getNetworkHandler() == null) {
            tracked.clear();
            return;
        }
        String dimension = mc.world.getRegistryKey().getValue().toString();

        for (PlayerEntity player : mc.world.getPlayers()) {
            if (player == mc.player) {
                continue;
            }
            if (spots.removeIf(spot -> spot.name().equals(player.getName().getString()))) {
                // Back online - the ghost is stale from this tick on.
            }
            tracked.put(player.getUuid(), new Seen(player.getName().getString(),
                    player.getEntityPos(), player.getHealth(), player.getArmor(),
                    player.getMainHandStack().getName().getString(), dimension));
        }

        long now = System.currentTimeMillis();
        Iterator<Map.Entry<UUID, Seen>> it = tracked.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Seen> entry = it.next();
            UUID uuid = entry.getKey();
            if (mc.world.getPlayerByUuid(uuid) != null) {
                continue;
            }
            PlayerListEntry listed = mc.getNetworkHandler().getPlayerListEntry(uuid);
            if (listed != null) {
                // Still connected: out of range, not a logout.
                it.remove();
                continue;
            }
            Seen seen = entry.getValue();
            if (seen.health() <= 0.0f) {
                it.remove();
                continue;
            }
            spots.removeIf(spot -> spot.name().equals(seen.name()));
            spots.add(new Spot(seen.name(), seen.pos(), seen.health(), seen.armor(),
                    seen.held(), seen.dimension(), now));
            it.remove();
        }
    }

    @Override
    public void onRender2D(DrawContext ctx, float tickDelta) {
        if (!inGame() || spots.isEmpty()) {
            return;
        }
        Palette palette = LetoWare.get().themes().current();
        String dimension = mc.world.getRegistryKey().getValue().toString();
        long now = System.currentTimeMillis();

        for (Spot spot : spots) {
            if (ownDimension.value() && !spot.dimension().equals(dimension)) {
                continue;
            }
            if (mc.player.getEntityPos().distanceTo(spot.pos()) > range.value()) {
                continue;
            }
            Box box = new Box(spot.pos().x - 0.32, spot.pos().y, spot.pos().z - 0.32,
                    spot.pos().x + 0.32, spot.pos().y + 1.8, spot.pos().z + 0.32);
            Projection.Rect rect = Projection.bounds(box);
            if (!rect.valid()) {
                rect = Projection.approx(box, 1.8f, 0.64f);
            }
            if (!rect.valid()) {
                continue;
            }

            int color = palette.danger();
            if (boxes.value()) {
                int alpha = (int) (fillAlpha.value() / 100f * 255);
                Render2D.rect(ctx, rect.x1(), rect.y1(), rect.width(), rect.height(),
                        (color & 0x00FFFFFF) | (alpha << 24));
                Render2D.rect(ctx, rect.x1(), rect.y1(), rect.width(), 1f, color);
                Render2D.rect(ctx, rect.x1(), rect.y2() - 1f, rect.width(), 1f, color);
                Render2D.rect(ctx, rect.x1(), rect.y1(), 1f, rect.height(), color);
                Render2D.rect(ctx, rect.x2() - 1f, rect.y1(), 1f, rect.height(), color);
            }
            if (!labels.value()) {
                continue;
            }

            String head = spot.name();
            Render2D.textCentered(ctx, head, rect.centerX(), rect.y1() - 10, color);

            StringBuilder detail = new StringBuilder();
            detail.append(String.format("%.1f hp", spot.health()));
            if (spot.armor() > 0) {
                detail.append("  ").append(spot.armor()).append(" armor");
            }
            if (item.value() && !spot.held().isEmpty()) {
                detail.append("  ").append(spot.held());
            }
            if (elapsed.value()) {
                detail.append("  ").append(ago(now - spot.when()));
            }
            Render2D.textCentered(ctx, detail.toString(), rect.centerX(), rect.y2() + 2, palette.textDim());
        }
    }

    private static String ago(long millis) {
        long seconds = millis / 1000L;
        if (seconds < 60) {
            return seconds + "s ago";
        }
        long minutes = seconds / 60L;
        if (minutes < 60) {
            return minutes + "m ago";
        }
        return (minutes / 60L) + "h ago";
    }

    @Override
    public String suffix() {
        return spots.isEmpty() ? "" : String.valueOf(spots.size());
    }
}
