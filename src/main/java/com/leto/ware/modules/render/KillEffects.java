package com.leto.ware.modules.render;

import com.leto.ware.LetoWare;
import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.render.Render2D;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.ColorSetting;
import com.leto.ware.setting.EnumSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.theme.Palette;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;

/**
 * Screen-space feedback for a kill.
 *
 * <p>The trigger is the server's own death status packet, routed here from the
 * network handler mixin. A client-side "health reached zero" poll misses kills
 * on servers that remove the entity before its health syncs, and it fires on
 * mobs that despawn. The status packet only arrives for an actual death.
 *
 * <p>"Mine only" compares the dead entity with the last entity attacked
 * through {@code attackEntity}; a death within four seconds of our swing is
 * ours. Everything else - a fall, a teammate, a mob farm - is ignored.
 *
 * <p>The effect is three independent layers so a style can be any combination:
 * a full-screen flash, expanding shockwave rings, and the kill word with the
 * victim's name. All of them share one clock and fade together.
 */
public class KillEffects extends Module {

    public enum Style {
        FLASH("flash"),
        SHOCKWAVE("shockwave"),
        TEXT("text"),
        ALL("all");

        private final String label;

        Style(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private static KillEffects instance;

    private final EnumSetting<Style> style = mode("Style", "What appears on a kill.", Style.ALL);
    private final ColorSetting color = new ColorSetting("Colour", "Effect colour.", 0xFFFF4D6D);
    private final NumberSetting duration = number("Duration", "Fade length.", 900, 300, 2400, 50, "ms");
    private final NumberSetting size = number("Size", "Text and ring scale.", 1.4, 0.6, 3.0, 0.1);
    private final BoolSetting mineOnly = bool("Mine only", "Only trigger when the killing blow was ours.", true);
    private final BoolSetting announce = bool("Name", "Show the victim's name under the word.", true);

    private long born;
    private String victim = "";
    private Entity lastAttack;
    private long lastAttackTime;
    private int kills;

    public KillEffects() {
        super("KillEffects", "Screen effect when you get a kill.", Category.RENDER);
        settings.add(color);
        instance = this;
    }

    /** Called from the interaction manager mixin for every attack we send. */
    public static void onAttack(Entity target) {
        KillEffects module = instance;
        if (module == null || target == null) {
            return;
        }
        module.lastAttack = target;
        module.lastAttackTime = System.currentTimeMillis();
    }

    /** Called from the network handler mixin on the death status byte. */
    public static void onDeath(Entity entity) {
        KillEffects module = instance;
        if (module == null || !module.enabled() || !module.inGame() || entity == null) {
            return;
        }
        if (!(entity instanceof LivingEntity) || entity instanceof PlayerEntity && entity == module.mc.player) {
            return;
        }
        if (module.mc.player.squaredDistanceTo(entity) > 96.0 * 96.0) {
            return;
        }
        long now = System.currentTimeMillis();
        if (module.mineOnly.value()
                && (module.lastAttack != entity || now - module.lastAttackTime > 4000L)) {
            return;
        }
        module.trigger(entity.getName().getString(), now);
    }

    private void trigger(String name, long now) {
        this.born = now;
        this.victim = name == null ? "" : name;
        this.kills++;
        this.lastAttack = null;
    }

    @Override
    public void onDisable() {
        born = 0;
        victim = "";
        lastAttack = null;
    }

    @Override
    public void onRender2D(DrawContext ctx, float tickDelta) {
        if (born == 0) {
            return;
        }
        long lifetime = (long) duration.value();
        long age = System.currentTimeMillis() - born;
        if (age < 0 || age > lifetime) {
            born = 0;
            return;
        }
        float progress = age / (float) lifetime;
        // Fast attack, slow release: the effect should land instantly and leave
        // without a hard cut.
        float envelope = progress < 0.12f ? progress / 0.12f
                : (float) Math.pow(1.0f - (progress - 0.12f) / 0.88f, 1.4);
        if (envelope <= 0.01f) {
            return;
        }
        Palette palette = LetoWare.get().themes().current();
        int base = color.argb();
        int tint = palette.alpha(base, (int) (255 * envelope));
        Style mode = style.get();
        float screenW = ctx.getScaledWindowWidth();
        float screenH = ctx.getScaledWindowHeight();
        float cx = screenW / 2f;
        float cy = screenH / 2f;

        if (mode == Style.FLASH || mode == Style.ALL) {
            // A thin wash, not a whiteout: the fight is still going on.
            Render2D.rect(ctx, 0, 0, screenW, screenH,
                    palette.alpha(base, (int) (46 * envelope)));
        }
        if (mode == Style.SHOCKWAVE || mode == Style.ALL) {
            float maxRadius = Math.min(screenW, screenH) * 0.55f * (float) size.value();
            for (int ring = 0; ring < 2; ring++) {
                float local = Math.max(0f, progress - ring * 0.10f);
                float radius = maxRadius * (0.15f + local * 0.95f);
                if (radius <= 2f) {
                    continue;
                }
                float alpha = envelope * (1f - ring * 0.35f);
                float thickness = Math.max(1.5f, 4f * alpha);
                Render2D.roundedStroke(ctx, cx - radius, cy - radius, radius * 2, radius * 2,
                        Math.round(radius), palette.alpha(base, (int) (190 * alpha)));
                if (thickness > 2f) {
                    Render2D.roundedStroke(ctx, cx - radius + 2, cy - radius + 2,
                            radius * 2 - 4, radius * 2 - 4, Math.round(radius),
                            palette.alpha(base, (int) (80 * alpha)));
                }
            }
        }
        if (mode == Style.TEXT || mode == Style.ALL) {
            String word = "KILL";
            float scale = (float) (2.6 * size.value()) * (0.82f + 0.18f * Math.min(1f, progress * 5f));
            float width = Render2D.textWidth(word) * scale;
            float y = cy - Render2D.fontHeight() * scale - 10;
            Render2D.glow(ctx, cx - width / 2 - 14, y - 6, width + 28,
                    Render2D.fontHeight() * scale + 12, 6,
                    base, 0.45f * envelope);
            Render2D.textScaledShadow(ctx, word, cx - width / 2f, y, scale,
                    palette.alpha(base, (int) (255 * envelope)));
            if (announce.value() && !victim.isEmpty()) {
                float nameScale = 1.15f * (float) Math.sqrt(size.value());
                float nameWidth = Render2D.textWidth(victim) * nameScale;
                float nameY = y + Render2D.fontHeight() * scale + 6;
                Render2D.textScaledShadow(ctx, victim, cx - nameWidth / 2f, nameY, nameScale,
                        palette.alpha(palette.text(), (int) (235 * envelope)));
            }
        }
    }

    @Override
    public String suffix() {
        return String.valueOf(kills);
    }
}
