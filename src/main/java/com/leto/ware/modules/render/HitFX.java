package com.leto.ware.modules.render;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.util.EntityCache;
import com.leto.ware.render.Render3D;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.ColorSetting;
import com.leto.ware.setting.EnumSetting;
import com.leto.ware.setting.NumberSetting;
import net.minecraft.client.render.Camera;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Hit feedback drawn in the world: a ring that expands out of the body and a
 * cross that fades with it.
 *
 * <p>The trigger is vanilla's own hurt flash. Every living entity sets
 * {@code hurtTime} to 10 on the tick the damage packet lands, for the local
 * player and for everyone else, so watching that value catches every hit -
 * ours, a teammate's, a mob's - without hooking the interaction manager.
 *
 * <p>Effects are a fixed list with a hard cap. A crystal fight spawns a hit per
 * tick; without the cap the buffer would grow until the next GC.
 */
public class HitFX extends Module {

    public enum Style {
        RING("ring"),
        CROSS("cross"),
        BURST("burst");

        private final String label;

        Style(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private static final int MAX_EFFECTS = 32;
    private static final long LIFE_MS = 420L;
    private static final long DEDUPE_MS = 150L;
    private static HitFX instance;

    private final EnumSetting<Style> style = mode("Style", "Shape drawn on the hit.", Style.RING);
    private final ColorSetting color = color("Colour", "Hit colour.", 0xFFFF5C7A);
    private final NumberSetting size = number("Size", "Start radius of the effect.", 0.35, 0.1, 1.5, 0.05);
    private final NumberSetting grow = number("Grow", "Extra radius at the end of the animation.", 0.9,
            0.0, 2.5, 0.05);
    private final NumberSetting thickness = number("Thickness", "Concentric rings.", 2, 1, 5, 1);

    private final BoolSetting targets = bool("Targets", "Draw on entities you did not hit.", true);
    private final BoolSetting homing = bool("Follow", "Keep the effect on the body instead of the air.", true);

    private final List<Effect> effects = new ArrayList<>();
    private final java.util.concurrent.ConcurrentLinkedQueue<LivingEntity> pending =
            new java.util.concurrent.ConcurrentLinkedQueue<>();
    private final java.util.Map<Integer, Long> hitAt = new java.util.HashMap<>();

    public HitFX() {
        super("HitFX", "World-space hit sparks.", Category.RENDER);
        settings.add(color);
        instance = this;
    }

    private ColorSetting color(String name, String description, int argb) {
        return new ColorSetting(name, description, argb);
    }

    /**
     * Damage packet hook. Runs before the hurt flash is applied, so the effect
     * appears on the exact tick the server reports a hit - including hits on
     * the local player, which EntityCache never contains.
     */
    public static void onDamage(Entity entity) {
        HitFX self = instance;
        if (self == null || !self.enabled() || !(entity instanceof LivingEntity living)) {
            return;
        }
        self.pending.offer(living);
    }

    @Override
    public void onDisable() {
        effects.clear();
        pending.clear();
        hitAt.clear();
    }

    @Override
    public void onTick() {
        if (!inGame() || mc.world == null) {
            effects.clear();
            pending.clear();
            hitAt.clear();
            return;
        }
        long now = System.currentTimeMillis();
        effects.removeIf(effect -> now - effect.born > LIFE_MS);
        hitAt.values().removeIf(at -> now - at > LIFE_MS);

        while (!pending.isEmpty()) {
            LivingEntity living = pending.poll();
            if (living != null) {
                tryAdd(living, now);
            }
        }

        // Backup scan: some servers/plugins emit damage without the packet.
        // hurtTime ticks down from 10 to 0, and module ticks can run after the
        // entity tick, so accept 8..10 instead of only 10.
        for (Entity entity : EntityCache.entities()) {
            if (entity instanceof LivingEntity living) {
                if (living.hurtTime >= 8) {
                    tryAdd(living, now);
                }
            }
        }
        if (mc.player != null && mc.player.hurtTime >= 8) {
            tryAdd(mc.player, now);
        }
    }

    private void tryAdd(LivingEntity living, long now) {
        if (living.isDead() || living.getHealth() <= 0) {
            return;
        }
        boolean self = living == mc.player;
        if (!targets.value() && (self || !(living instanceof PlayerEntity))) {
            return;
        }
        if (living.getEntityWorld() != mc.world) {
            return;
        }
        if (!Render3D.inRange(living.getEntityPos(), 48)) {
            return;
        }
        Long last = hitAt.get(living.getId());
        if (last != null && now - last < DEDUPE_MS) {
            return;
        }
        if (effects.size() >= MAX_EFFECTS) {
            effects.remove(0);
        }
        hitAt.put(living.getId(), now);
        effects.add(new Effect(living, living.getBoundingBox().getCenter(), now));
    }

    @Override
    public void onRender3D(MatrixStack matrices, Camera camera, float tickDelta) {
        if (!inGame() || effects.isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        int base = color.argb();
        int rings = (int) thickness.value();

        for (Iterator<Effect> it = effects.iterator(); it.hasNext(); ) {
            Effect effect = it.next();
            long age = now - effect.born;
            if (age > LIFE_MS) {
                it.remove();
                continue;
            }
            float life = age / (float) LIFE_MS;
            Vec3d centre = homing.value() && effect.entity != null && effect.entity.isAlive()
                    ? effect.entity.getLerpedPos(tickDelta)
                    .add(0, effect.entity.getHeight() * 0.5, 0)
                    : effect.origin;

            float radius = (float) (size.value() + grow.value() * life);
            float strength = 0.9f * (1.0f - life);
            if (strength <= 0.02f) {
                continue;
            }

            switch (style.get()) {
                case RING -> {
                    for (int r = 0; r < rings; r++) {
                        float spread = radius * (1f + r * 0.22f);
                        ring(centre, spread, Render3D.fade(base, strength * (1f - r * 0.22f)));
                    }
                }
                case CROSS -> {
                    int line = Render3D.fade(base, strength);
                    double length = radius * 1.1;
                    Render3D.line(centre.add(-length, 0, 0), centre.add(length, 0, 0), line);
                    Render3D.line(centre.add(0, -length, 0), centre.add(0, length, 0), line);
                    Render3D.line(centre.add(0, 0, -length), centre.add(0, 0, length), line);
                }
                case BURST -> {
                    int spikes = 12;
                    for (int i = 0; i < spikes; i++) {
                        double angle = i * (Math.PI * 2 / spikes) + life * 1.6;
                        Vec3d inner = centre.add(Math.cos(angle) * radius * 0.4, 0,
                                Math.sin(angle) * radius * 0.4);
                        Vec3d outer = centre.add(Math.cos(angle) * radius, Math.sin(age * 0.01 + i) * 0.12,
                                Math.sin(angle) * radius);
                        Render3D.line(inner, outer, Render3D.fade(base, strength));
                    }
                }
                default -> {
                }
            }
        }
    }

    private void ring(Vec3d centre, float radius, int color) {
        int segments = 28;
        Vec3d prev = null;
        for (int i = 0; i <= segments; i++) {
            double angle = i * (Math.PI * 2 / segments);
            Vec3d point = centre.add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius);
            if (prev != null) {
                Render3D.line(prev, point, color);
            }
            prev = point;
        }
    }

    private static final class Effect {
        private final LivingEntity entity;
        private final Vec3d origin;
        private final long born;

        private Effect(LivingEntity entity, Vec3d origin, long born) {
            this.entity = entity;
            this.origin = origin;
            this.born = born;
        }
    }
}
