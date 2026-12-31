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
import net.minecraft.entity.projectile.ExplosiveProjectileEntity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.entity.projectile.thrown.ThrownEntity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.util.ArrayList;
import java.util.List;

/**
 * Trajectories for projectiles that are already in the air.
 *
 * <p>Simulation is expensive (one block raycast per tick per projectile), so it
 * runs once per client tick in {@link #onTick()} and the render pass only
 * projects the cached path. The old version re-raycast every projectile every
 * frame at up to 300 steps each.
 */
public class Predictions extends Module {

    private final NumberSetting range = number("Range", "Only projectiles this close are drawn.", 48.0, 8.0, 128.0, 2.0);
    private final NumberSetting ticks = number("Ticks", "Simulation length.", 100, 10, 300, 10, "t");
    private final NumberSetting lineAlpha = number("Line alpha", "Trail opacity percent.", 170, 0, 255, 5, "%");

    private final BoolSetting own = bool("Own", "Your own projectiles.", true);
    private final BoolSetting others = bool("Others", "Projectiles from other entities.", true);
    private final BoolSetting impact = bool("Impact", "Box the landing position.", true);
    private final BoolSetting labels = bool("Labels", "Name the projectile at the impact point.", true);

    private static final class Result {
        Vec3d[] points;
        int count;
        Vec3d impactPos;
        Box impactBox;
        BlockPos impactBlock;
        String name;
    }

    private final List<Result> results = new ArrayList<>();
    private List<Result> frameResults = results;

    public Predictions() {
        super("Predictions", "Flight prediction for projectiles in the air.", Category.RENDER);
    }

    @Override
    public void onDisable() {
        results.clear();
    }

    @Override
    public void onTick() {
        results.clear();
        if (!inGame() || mc.world == null || mc.player == null) {
            return;
        }
        double rangeSq = range.value() * range.value();
        int maxSteps = Math.min(300, ticks.intValue());
        for (Entity entity : EntityCache.entities()) {
            if (!(entity instanceof ProjectileEntity projectile) || projectile.isRemoved()) {
                continue;
            }
            if (projectile.squaredDistanceTo(mc.player) > rangeSq) {
                continue;
            }
            boolean mine = projectile.getOwner() == mc.player;
            if (mine ? !own.value() : !others.value()) {
                continue;
            }
            Result result = simulate(projectile, maxSteps);
            if (result != null) {
                results.add(result);
            }
        }
    }

    private Result simulate(ProjectileEntity projectile, int steps) {
        Vec3d pos = projectile.getEntityPos();
        Vec3d velocity = projectile.getVelocity();
        double gravity = gravityOf(projectile);
        double drag = dragOf(projectile);
        List<Box> targets = nearbyTargets(projectile);

        Result result = new Result();
        result.points = new Vec3d[steps + 2];
        result.name = projectile.getType().getName().getString();
        result.points[result.count++] = pos;
        Vec3d prev = pos;

        for (int i = 0; i < steps; i++) {
            Vec3d next = prev.add(velocity);
            BlockHitResult block = mc.world.raycast(new RaycastContext(
                    prev, next, RaycastContext.ShapeType.COLLIDER,
                    RaycastContext.FluidHandling.NONE, projectile));
            if (block.getType() != HitResult.Type.MISS) {
                result.points[result.count++] = block.getPos();
                result.impactPos = block.getPos();
                result.impactBlock = BlockPos.ofFloored(block.getPos());
                result.impactBox = new Box(result.impactBlock);
                return result;
            }
            Box moved = new Box(next.x - 0.15, next.y - 0.15, next.z - 0.15,
                    next.x + 0.15, next.y + 0.15, next.z + 0.15);
            for (Box box : targets) {
                if (box.intersects(moved)) {
                    result.points[result.count++] = next;
                    result.impactPos = next;
                    result.impactBox = box;
                    return result;
                }
            }
            if (result.count >= result.points.length - 1) {
                break;
            }
            result.points[result.count++] = next;
            prev = next;
            velocity = velocity.multiply(drag).add(0.0, -gravity, 0.0);
        }
        // Max length reached without an impact: keep the trail, drop the marker.
        return result.count > 1 ? result : null;
    }

    @Override
    public void onRender2D(DrawContext ctx, float tickDelta) {
        if (!inGame() || results.isEmpty()) {
            return;
        }
        Palette palette = LetoWare.get().themes().current();
        int alpha = (int) Math.min(255, Math.max(0, lineAlpha.value()));
        int color = (palette.accent() & 0x00FFFFFF) | (alpha << 24);
        int tail = (palette.accent() & 0x00FFFFFF) | (Math.min(alpha, 60) << 24);

        for (int r = 0; r < results.size(); r++) {
            Result result = results.get(r);
            Projection.Screen prev = null;
            for (int i = 0; i < result.count; i++) {
                Projection.Screen screen = Projection.of(result.points[i]);
                if (prev != null && prev.visible() && screen.visible()) {
                    Render2D.line(ctx, prev.x(), prev.y(), screen.x(), screen.y(), 1.5f,
                            i == 1 ? color : tail);
                }
                prev = screen;
            }
            if (result.impactPos == null) {
                continue;
            }
            Projection.Screen screen = Projection.of(result.impactPos);
            if (screen.visible()) {
                Render2D.rect(ctx, screen.x() - 3, screen.y() - 3, 6, 6, palette.accent());
                Render2D.border(ctx, screen.x() - 5, screen.y() - 5, 10, 10, 2, palette.accent());
                if (labels.value()) {
                    Render2D.text(ctx, result.name, screen.x() + 8, screen.y() - 4, palette.textDim());
                }
            }
            if (impact.value() && result.impactBox != null) {
                Projection.Rect rect = Projection.bounds(result.impactBox);
                if (rect.valid()) {
                    Render2D.border(ctx, rect.x1(), rect.y1(), rect.width(), rect.height(), 2, palette.accent());
                }
            }
        }
    }

    private List<Box> nearbyTargets(ProjectileEntity projectile) {
        List<Box> boxes = new ArrayList<>();
        double reach = Math.min(range.value(), 64.0);
        double reachSq = reach * reach;
        for (Entity entity : EntityCache.entities()) {
            if (!(entity instanceof LivingEntity living) || entity == projectile.getOwner()) {
                continue;
            }
            if (living.squaredDistanceTo(mc.player) > reachSq) {
                continue;
            }
            boxes.add(living.getBoundingBox().expand(0.3));
        }
        return boxes;
    }

    private static double gravityOf(ProjectileEntity projectile) {
        if (projectile instanceof ExplosiveProjectileEntity) {
            return 0.0;
        }
        if (projectile instanceof ThrownEntity) {
            return 0.03;
        }
        if (projectile instanceof PersistentProjectileEntity arrow && arrow.hasNoGravity()) {
            return 0.0;
        }
        return 0.05;
    }

    private static double dragOf(ProjectileEntity projectile) {
        if (projectile instanceof ExplosiveProjectileEntity) {
            return 0.95;
        }
        return 0.99;
    }
}
