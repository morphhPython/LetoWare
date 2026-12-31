package com.leto.ware.modules.combat;

import com.leto.ware.LetoWare;
import com.leto.ware.setting.MultiSetting;
import com.leto.ware.util.EntityCache;
import com.leto.ware.util.Friends;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.passive.AnimalEntity;
import net.minecraft.entity.player.PlayerEntity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class CombatUtil {

    private static LivingEntity lastAttacked;
    private static long lastAttackedAt;

    private CombatUtil() {
    }

    private static MinecraftClient mc() {
        return MinecraftClient.getInstance();
    }

    public static boolean valid(Entity entity, MultiSetting<Target> targets, double range) {
        if (!(entity instanceof LivingEntity living) || entity == mc().player || !living.isAlive()) {
            return false;
        }
        if (living.isDead() || living.getHealth() <= 0) {
            return false;
        }
        if (mc().player == null || mc().player.distanceTo(entity) > range) {
            return false;
        }
        if (entity.isInvisible() && !targets.has(Target.INVISIBLE)) {
            return false;
        }
        if (entity instanceof PlayerEntity) {
            if (!targets.has(Target.PLAYERS)) {
                return false;
            }
            if (Friends.isFriend(entity.getName().getString())) {
                return false;
            }
            if (entity.isSpectator()) {
                return false;
            }
        } else if (entity instanceof Monster) {
            if (!targets.has(Target.MOBS)) {
                return false;
            }
        } else if (entity instanceof AnimalEntity) {
            if (!targets.has(Target.ANIMALS)) {
                return false;
            }
        } else if (!targets.has(Target.MOBS)) {
            return false;
        }
        return true;
    }

    public static List<LivingEntity> find(MultiSetting<Target> targets, double range, float fov) {
        List<LivingEntity> found = new ArrayList<>();
        if (mc().world == null || mc().player == null) {
            return found;
        }
        for (Entity entity : EntityCache.entities()) {
            if (!valid(entity, targets, range)) {
                continue;
            }
            if (fov < 360 && !com.leto.ware.util.Rotations.inFov(entity, fov)) {
                continue;
            }
            found.add((LivingEntity) entity);
        }
        found.sort(Comparator.comparingDouble(e -> mc().player.distanceTo(e)));
        return found;
    }

    public static LivingEntity best(MultiSetting<Target> targets, double range, float fov, boolean healthWeighted) {
        List<LivingEntity> list = find(targets, range, fov);
        if (list.isEmpty()) {
            return null;
        }
        if (!healthWeighted) {
            return list.get(0);
        }
        return list.stream()
                .min(Comparator.comparingDouble(e -> e.getHealth() + mc().player.distanceTo(e) * 0.5))
                .orElse(list.get(0));
    }

    public static boolean canSee(Entity entity) {
        return mc().player != null && mc().player.canSee(entity);
    }

    public static void attack(LivingEntity target, boolean swing) {
        attackEntity(target, swing);
    }

    /** Any entity - crystals, anchors, boats. Interaction manager owns the packet. */
    public static void attackEntity(Entity target, boolean swing) {
        if (mc().interactionManager == null || mc().player == null) {
            return;
        }
        if (target instanceof LivingEntity living) {
            lastAttacked = living;
            lastAttackedAt = System.currentTimeMillis();
        }
        com.leto.ware.modules.render.AttackEffect.onAttack(target);
        mc().interactionManager.attackEntity(mc().player, target);
        if (swing) {
            mc().player.swingHand(net.minecraft.util.Hand.MAIN_HAND);
        }
    }

    /** Last entity hit by any LetoWare combat module, within the last 2 seconds. */
    public static LivingEntity lastAttacked() {
        if (lastAttacked == null || System.currentTimeMillis() - lastAttackedAt > 2000L) {
            return null;
        }
        return lastAttacked;
    }

    public static boolean isAntiBotName(String name) {
        String lower = name.toLowerCase();
        return lower.startsWith("bot") || lower.contains("[npc]") || lower.startsWith("cit-")
                || lower.contains("shop") || lower.contains("guard") || lower.contains("npc");
    }

    public static boolean isNpc(LivingEntity entity) {
        if (!(entity instanceof PlayerEntity player)) {
            return false;
        }
        String name = player.getName().getString();
        if (isAntiBotName(name)) {
            return true;
        }
        // Tab list miss = unlisted, usually an NPC or a vanish.
        if (mc().getNetworkHandler() == null) {
            return false;
        }
        return mc().getNetworkHandler().getPlayerListEntry(player.getUuid()) == null;
    }

    public static double hp(LivingEntity entity) {
        return entity.getHealth() + entity.getAbsorptionAmount();
    }

    public static double crystalDamage(LivingEntity target, net.minecraft.util.math.Vec3d crystalPos) {
        double distance = target.getEntityPos().distanceTo(crystalPos);
        if (distance > 12.0) {
            return 0.0;
        }
        // Explosion falloff is linear to the edge of the 12 block radius. The
        // armour term is a flat percentage because the exact vanilla formula also
        // folds in toughness and the damage itself; the old 1-armour/25 shape
        // returned ~2 damage against full diamond, which sat under every module's
        // placement gate - crystals and anchors were skipped as "not worth it".
        double raw = 14.0 * Math.max(0.0, 1.0 - distance / 12.0);
        double armour = 1.0 - Math.min(20.0, target.getArmor()) * 0.0225;
        double resistance = target.hasStatusEffect(net.minecraft.entity.effect.StatusEffects.RESISTANCE)
                ? 1.0 - 0.2 * (target.getStatusEffect(
                        net.minecraft.entity.effect.StatusEffects.RESISTANCE).getAmplifier() + 1)
                : 1.0;
        return raw * armour * Math.max(0.0, resistance);
    }
}
