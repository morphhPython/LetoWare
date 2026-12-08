package com.leto.ware.modules.render;

import com.leto.ware.LetoWare;
import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.render.Projection;
import com.leto.ware.render.Render2D;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.theme.Palette;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Names anchored above the entity's head.
 *
 * The plate is positioned from the projected head point, which is why it now
 * stays glued to the player instead of drifting: the old projection had a broken
 * pitch term and returned points in front of the camera for entities behind it.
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
        if (!inGame()) {
            return;
        }
        Palette palette = LetoWare.get().themes().current();
        for (LivingEntity living : collect()) {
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
                extra.append(String.format("  %.1f", living.getHealth()));
            }
            if (ping.value() && living instanceof net.minecraft.client.network.ClientPlayerEntity) {
                extra.append("  ").append(living.getDisplayName().getString());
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
                float ew = Render2D.textWidth(extra.toString()) * s;
                Render2D.textScaledShadow(ctx, extra.toString().trim(),
                        screen.x() - ew / 2f, lineY, s * 0.9f, 0xFFE4E4E4);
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
                for (net.minecraft.entity.EquipmentSlot slot : new net.minecraft.entity.EquipmentSlot[]{
                        net.minecraft.entity.EquipmentSlot.HEAD,
                        net.minecraft.entity.EquipmentSlot.CHEST,
                        net.minecraft.entity.EquipmentSlot.LEGS,
                        net.minecraft.entity.EquipmentSlot.FEET}) {
                    if (!player.getEquippedStack(slot).isEmpty()) {
                        pieces++;
                    }
                }
                if (pieces > 0) {
                    String gear = pieces + "/4";
                    float gw = Render2D.textWidth(gear) * s * 0.85f;
                    Render2D.textScaledShadow(ctx, gear, screen.x() - gw / 2f,
                            lineY + h * 0.85f, s * 0.85f, palette.textDim());
                }
            }
        }
    }

    private List<LivingEntity> collect() {
        List<LivingEntity> out = new ArrayList<>();
        if (mc.world == null || mc.player == null) {
            return out;
        }
        for (net.minecraft.entity.Entity entity : mc.world.getEntities()) {
            if (entity == mc.player || mc.player.distanceTo(entity) > range.value()) {
                continue;
            }
            if (entity instanceof PlayerEntity) {
                out.add((PlayerEntity) entity);
            } else if (mobs.value() && entity instanceof LivingEntity living
                    && entity instanceof net.minecraft.entity.mob.Monster) {
                out.add(living);
            }
        }
        out.sort(Comparator.comparingDouble((LivingEntity e) -> mc.player.squaredDistanceTo(e)).reversed());
        return out;
    }
}
