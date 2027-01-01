package com.leto.ware.modules.render;

import com.leto.ware.LetoWare;
import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.render.Projection;
import com.leto.ware.render.Render2D;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.theme.Palette;
import com.leto.ware.util.EntityCache;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.Vec3d;

/**
 * Names anchored above the entity's head. Reads the shared tick snapshot and
 * formats numbers without allocating a Formatter per line.
 */
public class Nametags extends Module {

    private final NumberSetting range = number("Range", "Render distance.", 96.0, 8.0, 256.0, 1.0);
    private final NumberSetting scale = number("Scale", "Text scale.", 1.0, 0.5, 2.0, 0.05);
    private final NumberSetting offsetY = number("Offset", "Extra height above the head.", 0.35, 0.0, 1.5, 0.05);

    private final BoolSetting health = bool("Health", "Show health.", true);
    private final BoolSetting armour = bool("Armour", "Show armour count.", true);
    private final BoolSetting ping = bool("Ping", "Show latency.", true);
    private final BoolSetting items = bool("Held items", "Show the held item name.", false);
    private final BoolSetting background = bool("Background", "Plate behind the text.", true);
    private final BoolSetting mobs = bool("Mobs", "Tag hostile mobs too.", false);

    public Nametags() {
        super("Nametags", "Custom name plates.", Category.RENDER);
    }

    @Override
    public void onRender2D(DrawContext ctx, float tickDelta) {
        if (!inGame() || mc.player == null) {
            return;
        }
        Palette palette = LetoWare.get().themes().current();
        double limitSq = range.value() * range.value();
        java.util.List<Entity> snapshot = EntityCache.entities();
        for (int i = snapshot.size() - 1; i >= 0; i--) {
            Entity entity = snapshot.get(i);
            if (entity == mc.player || entity.squaredDistanceTo(mc.player) > limitSq
                    || !(entity instanceof LivingEntity living)) {
                continue;
            }
            if (!(living instanceof PlayerEntity) && !(mobs.value() && living instanceof Monster)) {
                continue;
            }
            Vec3d anchor = living.getLerpedPos(tickDelta).add(0, living.getHeight() + offsetY.value(), 0);
            Projection.Screen screen = Projection.of(anchor);
            if (!screen.visible()) {
                continue;
            }
            float s = (float) scale.value();
            String name = living.getName().getString();
            int color = living instanceof PlayerEntity ? palette.accent() : palette.danger();

            StringBuilder extra = new StringBuilder();
            if (health.value()) {
                extra.append("  ").append(ESP.oneDecimal(living.getHealth()));
            }
            if (ping.value() && living instanceof PlayerEntity player) {
                var handler = net.minecraft.client.MinecraftClient.getInstance().getNetworkHandler();
                if (handler != null) {
                    var entry = handler.getPlayerListEntry(player.getUuid());
                    if (entry != null) {
                        extra.append("  ").append(entry.getLatency()).append("ms");
                    }
                }
            }

            float textW = Render2D.textWidth(name) * s;
            float pad = 4 * s;
            float h = (Render2D.fontHeight() + 2) * s;

            if (background.value()) {
                Render2D.rounded(ctx, screen.x() - textW / 2f - pad, screen.y() - pad,
                        textW + pad * 2, h + pad * 1.5f, (int) (3 * s), 0xB0000000);
            }
            Render2D.textScaledShadow(ctx, name, screen.x() - textW / 2f, screen.y(), s, color);

            float lineY = screen.y() + h + 1;
            if (extra.length() > 0) {
                String line = extra.toString().trim();
                float ew = Render2D.textWidth(line) * s;
                Render2D.textScaledShadow(ctx, line, screen.x() - ew / 2f, lineY, s * 0.9f, 0xFFE4E4E4);
                lineY += h;
            }
            if (items.value() && living instanceof PlayerEntity player) {
                ItemStack held = player.getMainHandStack();
                if (!held.isEmpty()) {
                    String heldName = held.getName().getString();
                    float iw = Render2D.textWidth(heldName) * s * 0.85f;
                    Render2D.textScaledShadow(ctx, heldName, screen.x() - iw / 2f, lineY,
                            s * 0.85f, palette.textDim());
                }
            }
            if (armour.value() && living instanceof PlayerEntity player) {
                int pieces = 0;
                if (!player.getEquippedStack(net.minecraft.entity.EquipmentSlot.HEAD).isEmpty()) pieces++;
                if (!player.getEquippedStack(net.minecraft.entity.EquipmentSlot.CHEST).isEmpty()) pieces++;
                if (!player.getEquippedStack(net.minecraft.entity.EquipmentSlot.LEGS).isEmpty()) pieces++;
                if (!player.getEquippedStack(net.minecraft.entity.EquipmentSlot.FEET).isEmpty()) pieces++;
                if (pieces > 0) {
                    String gear = pieces + "/4";
                    float gw = Render2D.textWidth(gear) * s * 0.85f;
                    Render2D.textScaledShadow(ctx, gear, screen.x() - gw / 2f,
                            lineY + h * 0.85f, s * 0.85f, palette.textDim());
                }
            }
        }
    }
}
