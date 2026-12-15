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
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.projectile.ExplosiveProjectileEntity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.entity.projectile.thrown.ThrownEntity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.util.ArrayList;
import java.util.List;

/**
 * Trajectories for projectiles that are already in the air.
 *
 * <p>Trajectories covers the held bow, pearl and trident before the shot. This
 * one takes every live projectile entity, replays its own velocity through the
 * same per-type gravity and drag vanilla applies, and raycasts each step against
 * world colliders as well as the entity boxes near the path. The endpoint is
 * drawn with a marker, a box around the struck block and a short label naming
 * what the projectile is.
 */
public class Predictions extends Module {

    private final NumberSetting range = number("Range", "Only projectiles this close are drawn.", 48.0, 8.0, 128.0, 2.0);
    private final NumberSetting ticks = number("Ticks", "Simulation length.", 100, 10, 300, 10, "t");
    private final NumberSetting lineAlpha = number("Line alpha", "Trail opacity percent.", 170, 0, 255, 5, "%");

    private final BoolSetting own = bool("Own", "Your own projectiles.", true);
    private final BoolSetting others = bool("Others", "Projectiles from other entities.", true);
    private final BoolSetting impact = bool("Impact", "Box the landing position.", true);
    private final BoolSetting labels = bool("Labels", "Name the projectile at the impact point.", true);

    public Predictions() {
        super("Predictions", "Flight prediction for projectiles in the air.", Category.RENDER);
    }

    @Override
    public void onRender2D(DrawContext ctx, float tickDelta) {
        if (!inGame() || mc.world == null) {
            return;
        }
        Palette palette = LetoWare.get().themes().current();
        int alpha = (int) Math.min(255, Math.max(0, lineAlpha.value()));

        for (Entity entity : mc.world.getEntities()) {
            if (!(entity instanceof ProjectileEntity projectile) || projectile.isRemoved()) {
                continue;
            }
            if (mc.player.distanceTo(projectile) > range.value()) {
                continue;
            }
            boolean mine = projectile.getOwner() == mc.player;
            if (mine ? !own.value() : !others.value()) {
                continue;
            }
            simulate(ctx, projectile, palette, alpha, tickDelta);
        }
    }

    private void simulate(DrawContext ctx, ProjectileEntity projectile, Palette palette,
                          int alpha, float tickDelta) {
        Vec3d pos = projectile.getLerpedPos(tickDelta);
        Vec3d velocity = projectile.getVelocity();
        double gravity = gravityOf(projectile);
        double drag = dragOf(projectile);

        int color = (palette.accent() & 0x00FFFFFF) | (alpha << 24);
        int tail = (palette.accent() & 0x00FFFFFF) | (Math.min(alpha, 60) << 24);

        List<Box> targets = nearbyTargets(projectile);
        Vec3d prev = pos;
        Vec3d impactPos = null;
        Box impactBox = null;

        int steps = (int) Math.min(300, ticks.value());
        for (int i = 0; i < steps; i++) {
            Vec3d next = prev.add(velocity);

            BlockHitResult block = mc.world.raycast(new RaycastContext(
                    prev, next, RaycastContext.ShapeType.COLLIDER,
                    RaycastContext.FluidHandling.NONE, projectile));
            if (block.getType() != HitResult.Type.MISS) {
                segment(ctx, prev, block.getPos(), i == 0 ? color : tail);
                impactPos = block.getPos();
                impactBox = new Box(net.minecraft.util.math.BlockPos.ofFloored(block.getPos()));
                break;
            }

            Box moved = new Box(next.x - 0.15, next.y - 0.15, next.z - 0.15,
                    next.x + 0.15, next.y + 0.15, next.z + 0.15);
            boolean hitEntity = false;
            for (Box box : targets) {
                if (box.intersects(moved)) {
                    segment(ctx, prev, next, color);
                    impactPos = next;
                    impactBox = box;
                    hitEntity = true;
                    break;
                }
            }
            if (hitEntity) {
                break;
            }

            segment(ctx, prev, next, i == 0 ? color : tail);
            prev = next;
            velocity = velocity.multiply(drag).add(0.0, -gravity, 0.0);
        }

        if (impactPos == null) {
            return;
        }
        Projection.Screen screen = Projection.of(impactPos);
        if (screen.visible()) {
            Render2D.rect(ctx, screen.x() - 3, screen.y() - 3, 6, 6, palette.accent());
            Render2D.border(ctx, screen.x() - 5, screen.y() - 5, 10, 10, 2, palette.accent());
            if (labels.value()) {
                Render2D.text(ctx, projectile.getType().getName().getString(),
                        screen.x() + 8, screen.y() - 4, palette.textDim());
            }
        }
        if (impact.value() && impactBox != null) {
            Projection.Rect rect = Projection.bounds(impactBox);
            if (rect.valid()) {
                Render2D.border(ctx, rect.x1(), rect.y1(), rect.width(), rect.height(), 2, palette.accent());
            }
        }
    }

    /** Living entities the shot could reach, excluding the shooter and the shot. */
    private List<Box> nearbyTargets(ProjectileEntity projectile) {
        List<Box> boxes = new ArrayList<>();
        double reach = Math.min(range.value(), 64.0);
        for (Entity entity : mc.world.getEntities()) {
            if (!(entity instanceof LivingEntity living) || entity == projectile.getOwner()) {
                continue;
            }
            if (mc.player.distanceTo(living) > reach) {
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

    private void segment(DrawContext ctx, Vec3d from, Vec3d to, int color) {
        Projection.Screen a = Projection.of(from);
        Projection.Screen b = Projection.of(to);
        if (!a.visible() || !b.visible()) {
            return;
        }
        float dx = b.x() - a.x();
        float dy = b.y() - a.y();
        int steps = (int) Math.min(48, Math.max(1, Math.sqrt(dx * dx + dy * dy)));
        for (int i = 0; i <= steps; i++) {
            float f = i / (float) steps;
            Render2D.rect(ctx, a.x() + dx * f, a.y() + dy * f, 1.5f, 1.5f, color);
        }
    }
}
