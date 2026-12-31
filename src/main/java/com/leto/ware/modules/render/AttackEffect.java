package com.leto.ware.modules.render;

import com.leto.ware.bypass.Reach;
import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.render.Render2D;
import com.leto.ware.render.Render3D;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.ColorSetting;
import com.leto.ware.setting.EnumSetting;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.Camera;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * mcgui AttackEffect: a short hit effect on every attack (Flash / Slash / Impact)
 * plus an optional screen flash.
 */
public class AttackEffect extends Module {

    public enum Effect {Flash, Slash, Impact}

    private static final long LIFE_MS = 280L;
    private static final int MAX_EFFECTS = 24;
    private static AttackEffect instance;

    private final EnumSetting<Effect> effect = mode("Effect", "Hit effect style.", Effect.Flash);
    private final BoolSetting flash = bool("Flash", "Screen flash on hit.", true);
    private final ColorSetting color = new ColorSetting("Colors", "Effect colour.", 0xFFFFFFFF);

    private final List<Hit> hits = new ArrayList<>();
    private long lastFlashAt;
    private long lastAttackAt;
    private int lastTargetId = Integer.MIN_VALUE;

    public AttackEffect() {
        super("AttackEffect", "mcgui hit effect: Flash, Slash or Impact.", Category.RENDER);
        settings.add(color);
        instance = this;
    }

    public static void onAttack(Entity target) {
        AttackEffect self = instance;
        if (self == null || !self.enabled()) {
            return;
        }
        var player = net.minecraft.client.MinecraftClient.getInstance().player;
        if (player == null) {
            return;
        }
        long now = System.currentTimeMillis();
        int targetId = target == null ? -1 : target.getId();
        // CombatUtil fires before interactionManager.attackEntity, and the
        // interaction mixin fires again at HEAD for the same swing. Collapse
        // the pair so one hit never spawns two effects or two flashes.
        if (targetId == self.lastTargetId && now - self.lastAttackAt < 40L) {
            return;
        }
        self.lastAttackAt = now;
        self.lastTargetId = targetId;
        self.hits.removeIf(h -> now - h.born > LIFE_MS);
        if (self.hits.size() >= MAX_EFFECTS) {
            self.hits.remove(0);
        }
        Vec3d hitPos;
        if (target != null) {
            hitPos = target.getBoundingBox().getCenter();
        } else {
            hitPos = player.getEyePos().add(player.getRotationVec(1f).multiply(2.0));
        }
        self.hits.add(new Hit(player.getEyePos(), player.getRotationVec(1f), hitPos, now));
        self.lastFlashAt = now;
    }

    @Override
    public void onDisable() {
        hits.clear();
        lastFlashAt = 0L;
        lastAttackAt = 0L;
        lastTargetId = Integer.MIN_VALUE;
    }

    @Override
    public void onRender2D(DrawContext ctx, float tickDelta) {
        if (!inGame() || !flash.value() || lastFlashAt == 0) {
            return;
        }
        long age = System.currentTimeMillis() - lastFlashAt;
        if (age > 110L) {
            return;
        }
        float fade = 1f - age / 110f;
        int argb = color.argb();
        int alpha = (int) (fade * 70.0f);
        int c = (argb & 0x00FFFFFF) | (Math.max(0, Math.min(255, alpha)) << 24);
        Render2D.rect(ctx, 0, 0, mc.getWindow().getScaledWidth(), mc.getWindow().getScaledHeight(), c);
    }

    @Override
    public void onRender3D(MatrixStack matrices, Camera camera, float tickDelta) {
        if (!inGame() || hits.isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        int base = color.argb();
        for (Iterator<Hit> it = hits.iterator(); it.hasNext(); ) {
            Hit hit = it.next();
            long age = now - hit.born;
            if (age > LIFE_MS) {
                it.remove();
                continue;
            }
            float p = age / (float) LIFE_MS;
            float fade = 1f - p;
            int line = Render3D.fade(base, fade);
            int soft = Render3D.fade(base, fade * 0.45f);
            switch (effect.get()) {
                case Flash -> {
                    Vec3d center = hit.hitPos;
                    int rays = 10;
                    double len = 0.25 + p * 0.55;
                    for (int i = 0; i < rays; i++) {
                        double a = i * (Math.PI * 2.0 / rays) + p * 1.2;
                        Vec3d dir = new Vec3d(Math.cos(a), Math.sin(a * 1.7) * 0.6, Math.sin(a)).normalize();
                        Render3D.line(center.add(dir.multiply(0.08)), center.add(dir.multiply(len)), line);
                    }
                    // Body of the flash
                    Vec3d up = new Vec3d(0, 1, 0);
                    Render3D.line(center.add(0, -len * 0.55, 0), center.add(0, len * 0.55, 0), soft);
                    Render3D.line(center.add(-len * 0.55, 0, 0), center.add(len * 0.55, 0, 0), soft);
                    Render3D.line(center.add(0, 0, -len * 0.55), center.add(0, 0, len * 0.55), soft);
                }
                case Slash -> {
                    Vec3d eye = hit.eye;
                    Vec3d look = hit.look;
                    Vec3d right = new Vec3d(-look.z, 0, look.x);
                    if (right.lengthSquared() < 1.0E-4) {
                        right = new Vec3d(1, 0, 0);
                    } else {
                        right = right.normalize();
                    }
                    Vec3d up = new Vec3d(0, 1, 0);
                    Vec3d origin = eye.add(look.multiply(1.6));
                    int steps = 18;
                    Vec3d prev = null;
                    for (int i = 0; i <= steps; i++) {
                        double t = i / (double) steps;
                        double a = (-1.1 + t * 2.2) + (p - 0.5) * 0.6;
                        Vec3d pnt = origin.add(right.multiply(Math.sin(a) * 0.95))
                                .add(up.multiply(Math.cos(a) * 0.75 - 0.15))
                                .add(look.multiply(t * 0.45));
                        if (prev != null) {
                            Render3D.line(prev, pnt, i % 3 == 0 ? soft : line);
                        }
                        prev = pnt;
                    }
                }
                case Impact -> {
                    Vec3d center = hit.hitPos;
                    double r = 0.18 + p * 0.55;
                    Render3D.line(center.add(-r, 0, 0), center.add(r, 0, 0), line);
                    Render3D.line(center.add(0, -r, 0), center.add(0, r, 0), line);
                    Render3D.line(center.add(0, 0, -r), center.add(0, 0, r), line);
                    Render3D.line(center.add(-r * 0.55, -r * 0.55, -r * 0.55), center.add(r * 0.55, r * 0.55, r * 0.55), soft);
                    Render3D.line(center.add(-r * 0.55, r * 0.55, -r * 0.55), center.add(r * 0.55, -r * 0.55, r * 0.55), soft);
                    Vec3d prev = null;
                    int segs = 20;
                    for (int i = 0; i <= segs; i++) {
                        double a = i * (Math.PI * 2.0 / segs);
                        Vec3d pnt = center.add(Math.cos(a) * r, Math.sin(a) * r * 0.4, Math.sin(a) * r);
                        if (prev != null) {
                            Render3D.line(prev, pnt, line);
                        }
                        prev = pnt;
                    }
                }
            }
        }
    }

    private record Hit(Vec3d eye, Vec3d look, Vec3d hitPos, long born) {
    }
}
