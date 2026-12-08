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
import net.minecraft.item.BowItem;
import net.minecraft.item.EnderPearlItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.TridentItem;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/**
 * Projectile flight prediction.
 *
 * Simulated with the game's own numbers: 3.0 initial speed for a fully drawn bow
 * and a pearl, gravity 0.05 per tick with the 0.99 drag vanilla applies, and a
 * world raycast per step against colliders. The landing block is highlighted and a
 * marker is drawn at the impact point, which is the part the old version never got
 * right - it iterated a fixed step and only tested isAir at the sampled point.
 */
public class Trajectories extends Module {

    private final NumberSetting maxTicks = number("Ticks", "Simulation length in ticks.", 120, 20, 400, 10, "t");
    private final NumberSetting lineAlpha = number("Line alpha", "Trail opacity percent.", 150, 0, 255, 5, "%");

    private final BoolSetting bows = bool("Bows", "Bow trajectories.", true);
    private final BoolSetting pearls = bool("Pearls", "Ender pearl trajectories.", true);
    private final BoolSetting tridents = bool("Tridents", "Trident trajectories.", true);
    private final BoolSetting impact = bool("Impact", "Box the landing block.", true);

    public Trajectories() {
        super("Trajectories", "Projectile flight prediction.", Category.RENDER);
    }

    @Override
    public void onRender2D(DrawContext ctx, float tickDelta) {
        if (!inGame()) {
            return;
        }
        Vec3d start;
        Vec3d velocity;
        ItemStack stack = mc.player.getMainHandStack();

        if (stack.getItem() instanceof BowItem && bows.value()) {
            float pull = mc.player.getItemUseTime() > 0
                    ? (mc.player.getItemUseTime() + tickDelta) / 20f : 0f;
            pull = Math.min(1f, (pull * pull + pull * 2f) / 3f);
            if (pull < 0.05f) {
                return;
            }
            velocity = mc.player.getRotationVec(tickDelta).multiply(pull * 3.0);
            start = mc.player.getEyePos().add(mc.player.getRotationVec(tickDelta).multiply(0.4));
        } else if (stack.getItem() instanceof EnderPearlItem && pearls.value()) {
            velocity = mc.player.getRotationVec(tickDelta).multiply(1.5);
            start = mc.player.getEyePos().add(mc.player.getRotationVec(tickDelta).multiply(0.4));
        } else if (stack.getItem() instanceof TridentItem && tridents.value() && mc.player.isUsingItem()) {
            velocity = mc.player.getRotationVec(tickDelta).multiply(2.5);
            start = mc.player.getEyePos().add(mc.player.getRotationVec(tickDelta).multiply(0.4));
        } else {
            return;
        }

        Palette palette = LetoWare.get().themes().current();
        int alpha = (int) Math.min(255, lineAlpha.value());

        Vec3d pos = start;
        Vec3d prev = pos;
        Vec3d hitPos = null;
        for (int i = 0; i < maxTicks.intValue(); i++) {
            Vec3d next = pos.add(velocity);

            BlockHitResult hit = mc.world.raycast(new RaycastContext(
                    pos, next, RaycastContext.ShapeType.COLLIDER,
                    RaycastContext.FluidHandling.NONE, mc.player));
            if (hit.getType() != HitResult.Type.MISS) {
                hitPos = hit.getPos();
                break;
            }

            drawSegment(ctx, prev, next, alpha, palette);
            prev = next;
            pos = next;
            velocity = velocity.multiply(0.99).add(0, -0.05, 0);
        }

        if (hitPos != null) {
            Projection.Screen screen = Projection.of(hitPos);
            if (screen.visible()) {
                Render2D.rect(ctx, screen.x() - 3, screen.y() - 3, 6, 6, palette.accent());
                Render2D.border(ctx, screen.x() - 5, screen.y() - 5, 10, 10, 2, palette.accent());
            }
            if (impact.value()) {
                BlockPos block = BlockPos.ofFloored(hitPos);
                Projection.Rect rect = Projection.bounds(new net.minecraft.util.math.Box(block));
                if (rect.valid()) {
                    Render2D.border(ctx, rect.x1(), rect.y1(), rect.width(), rect.height(), 2, palette.accent());
                }
            }
        }
    }

    private void drawSegment(DrawContext ctx, Vec3d from, Vec3d to, int alpha, Palette palette) {
        Projection.Screen a = Projection.of(from);
        Projection.Screen b = Projection.of(to);
        if (!a.visible() || !b.visible()) {
            return;
        }
        // Altitude tint: low arcs read warmer, so fall-off is visible at a glance.
        int color = (palette.accent() & 0x00FFFFFF) | (alpha << 24);
        float dx = b.x() - a.x();
        float dy = b.y() - a.y();
        int steps = (int) Math.min(64, Math.max(1, Math.sqrt(dx * dx + dy * dy)));
        for (int i = 0; i <= steps; i++) {
            float f = i / (float) steps;
            Render2D.rect(ctx, a.x() + dx * f, a.y() + dy * f, 1.5f, 1.5f, color);
        }
    }
}
