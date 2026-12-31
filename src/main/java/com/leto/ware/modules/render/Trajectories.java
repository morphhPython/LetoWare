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

import java.util.ArrayList;
import java.util.List;

/**
 * Projectile flight prediction for the held bow, pearl or trident.
 *
 * <p>Raycasts run once per client tick in {@link #onTick()}; the 2D pass only
 * projects the cached path. The old version ran up to 400 block raycasts every
 * single frame.
 */
public class Trajectories extends Module {

    private final NumberSetting maxTicks = number("Ticks", "Simulation length in ticks.", 120, 20, 400, 10, "t");
    private final NumberSetting lineAlpha = number("Line alpha", "Trail opacity percent.", 150, 0, 255, 5, "%");

    private final BoolSetting bows = bool("Bows", "Bow trajectories.", true);
    private final BoolSetting pearls = bool("Pearls", "Ender pearl trajectories.", true);
    private final BoolSetting tridents = bool("Tridents", "Trident trajectories.", true);
    private final BoolSetting impact = bool("Impact", "Box the landing block.", true);

    private final List<Vec3d> points = new ArrayList<>();
    private Vec3d hitPos;
    private BlockPos hitBlock;

    public Trajectories() {
        super("Trajectories", "Projectile flight prediction.", Category.RENDER);
    }

    @Override
    public void onDisable() {
        points.clear();
        hitPos = null;
        hitBlock = null;
    }

    @Override
    public void onTick() {
        points.clear();
        hitPos = null;
        hitBlock = null;
        if (!inGame() || mc.world == null || mc.player == null) {
            return;
        }
        Vec3d start;
        Vec3d velocity;
        ItemStack stack = mc.player.getMainHandStack();

        if (stack.getItem() instanceof BowItem && bows.value()) {
            float pull = mc.player.getItemUseTime() > 0 ? mc.player.getItemUseTime() / 20f : 0f;
            pull = Math.min(1f, (pull * pull + pull * 2f) / 3f);
            if (pull < 0.05f) {
                return;
            }
            velocity = mc.player.getRotationVec(1f).multiply(pull * 3.0);
            start = mc.player.getEyePos().add(mc.player.getRotationVec(1f).multiply(0.4));
        } else if (stack.getItem() instanceof EnderPearlItem && pearls.value()) {
            velocity = mc.player.getRotationVec(1f).multiply(1.5);
            start = mc.player.getEyePos().add(mc.player.getRotationVec(1f).multiply(0.4));
        } else if (stack.getItem() instanceof TridentItem && tridents.value() && mc.player.isUsingItem()) {
            velocity = mc.player.getRotationVec(1f).multiply(2.5);
            start = mc.player.getEyePos().add(mc.player.getRotationVec(1f).multiply(0.4));
        } else {
            return;
        }

        Vec3d pos = start;
        points.add(pos);
        int steps = maxTicks.intValue();
        for (int i = 0; i < steps; i++) {
            Vec3d next = pos.add(velocity);
            BlockHitResult hit = mc.world.raycast(new RaycastContext(
                    pos, next, RaycastContext.ShapeType.COLLIDER,
                    RaycastContext.FluidHandling.NONE, mc.player));
            if (hit.getType() != HitResult.Type.MISS) {
                hitPos = hit.getPos();
                hitBlock = BlockPos.ofFloored(hitPos);
                if (points.size() > 1) {
                    points.add(hitPos);
                }
                break;
            }
            points.add(next);
            pos = next;
            velocity = velocity.multiply(0.99).add(0, -0.05, 0);
        }
    }

    @Override
    public void onRender2D(DrawContext ctx, float tickDelta) {
        if (!inGame() || points.size() < 2) {
            return;
        }
        Palette palette = LetoWare.get().themes().current();
        int alpha = (int) Math.min(255, lineAlpha.value());
        int color = (palette.accent() & 0x00FFFFFF) | (alpha << 24);
        Projection.Screen prev = null;
        for (int i = 0; i < points.size(); i++) {
            Projection.Screen screen = Projection.of(points.get(i));
            if (prev != null && prev.visible() && screen.visible()) {
                Render2D.line(ctx, prev.x(), prev.y(), screen.x(), screen.y(), 1.5f, color);
            }
            prev = screen;
        }
        if (hitPos != null) {
            Projection.Screen screen = Projection.of(hitPos);
            if (screen.visible()) {
                Render2D.rect(ctx, screen.x() - 3, screen.y() - 3, 6, 6, palette.accent());
                Render2D.border(ctx, screen.x() - 5, screen.y() - 5, 10, 10, 2, palette.accent());
            }
            if (impact.value() && hitBlock != null) {
                Projection.Rect rect = Projection.bounds(new net.minecraft.util.math.Box(hitBlock));
                if (rect.valid()) {
                    Render2D.border(ctx, rect.x1(), rect.y1(), rect.width(), rect.height(), 2, palette.accent());
                }
            }
        }
    }
}
