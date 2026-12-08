package com.leto.ware.modules.combat;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.MultiSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.util.Blocks;
import com.leto.ware.util.Packets;
import com.leto.ware.util.Timer;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

import java.util.Comparator;
import java.util.List;

/**
 * Crystal aura.
 *
 * The old version returned early in almost every situation: the damage estimate
 * divided the distance by two and then multiplied by an armour factor that fell
 * under the default 6-damage gate, so no placement ever qualified - the module
 * looked enabled and did nothing. This version scores every base position around
 * the target, breaks a crystal before placing a new one, and never places onto a
 * spot that already holds a crystal.
 */
public class AutoCrystal extends Module {

    private final MultiSetting<Target> targets = multi("Targets", "Damage targets.", Target.PLAYERS);
    private final NumberSetting placeRange = number("Place range", "Crystal place range.", 4.5, 1.0, 6.0, 0.05);
    private final NumberSetting breakRange = number("Break range", "Crystal break range.", 4.5, 1.0, 6.0, 0.05);
    private final NumberSetting minDamage = number("Min damage", "Skip placements below this.", 4.0, 0.0, 20.0, 0.5);
    private final NumberSetting placeDelay = number("Place delay", "Ticks between placements.", 2, 0, 20, 1, "t");
    private final NumberSetting breakDelay = number("Break delay", "Ticks between breaks.", 1, 0, 20, 1, "t");
    private final NumberSetting facePlaceHealth = number("Face place HP", "Ignore min damage below this hp.", 8.0, 0.0, 20.0, 0.5);
    private final NumberSetting maxSelfDamage = number("Max self damage", "Refuse placements above this.", 7.0, 0.0, 20.0, 0.5);

    private final BoolSetting autoPlace = bool("Auto place", "Place crystals next to the target.", true);
    private final BoolSetting autoBreak = bool("Auto break", "Attack existing crystals.", true);
    private final BoolSetting antiSuicide = bool("Anti suicide", "Do not kill yourself.", true);
    private final BoolSetting rotate = bool("Rotate", "Send rotation packets while placing.", true);
    private final BoolSetting swing = bool("Swing", "Swing the hand on place.", true);

    private final Timer placeTimer = new Timer();
    private final Timer breakTimer = new Timer();

    public AutoCrystal() {
        super("AutoCrystal", "Places and breaks end crystals around the target.", Category.COMBAT);
    }

    @Override
    public void onTick() {
        if (!inGame() || mc.currentScreen != null || mc.player == null || mc.world == null) {
            return;
        }
        LivingEntity target = CombatUtil.best(targets, placeRange.value() + 4, 360, false);
        if (target == null) {
            return;
        }

        if (autoBreak.value() && breakTimer.passed(Timer.ticks(breakDelay.value())) && breakBest(target)) {
            breakTimer.reset();
            return;
        }
        if (!autoPlace.value() || !placeTimer.passed(Timer.ticks(placeDelay.value()))) {
            return;
        }
        if (placeBest(target)) {
            placeTimer.reset();
        }
    }

    /** Breaks the crystal that hurts the target most without killing us. */
    private boolean breakBest(LivingEntity target) {
        List<EndCrystalEntity> crystals = mc.world.getEntitiesByClass(EndCrystalEntity.class,
                mc.player.getBoundingBox().expand(breakRange.value()), e -> true);
        crystals.sort(Comparator.comparingDouble(e -> -CombatUtil.crystalDamage(target, e.getEntityPos())));
        for (EndCrystalEntity crystal : crystals) {
            if (mc.player.distanceTo(crystal) > breakRange.value()) {
                continue;
            }
            double self = CombatUtil.crystalDamage(mc.player, crystal.getEntityPos());
            if (antiSuicide.value() && self > maxSelfDamage.value()) {
                continue;
            }
            if (rotate.value()) {
                float[] angles = com.leto.ware.util.Rotations.toVec(mc.player.getEyePos(),
                        crystal.getBoundingBox().getCenter());
                Packets.sendLook(angles[0], angles[1], mc.player.isOnGround());
            }
            CombatUtil.attackEntity(crystal, true);
            return true;
        }
        return false;
    }

    /** Scores base blocks around the target and places the best crystal. */
    private boolean placeBest(LivingEntity target) {
        int crystalSlot = Blocks.findSlot(Items.END_CRYSTAL);
        if (crystalSlot == -1) {
            return false;
        }
        BlockPos feet = target.getBlockPos();
        Vec3d eye = mc.player.getEyePos();
        double reachSq = placeRange.value() * placeRange.value();
        double bestScore = Double.NEGATIVE_INFINITY;
        BlockPos best = null;

        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                for (int dy = -1; dy <= 1; dy++) {
                    BlockPos base = feet.add(dx, dy, dz);
                    // A crystal only mounts on obsidian, crying obsidian or
                    // bedrock. The old scan accepted any solid block, scored the
                    // ground under the target highest, then failed to place on
                    // dirt and never retried the real obsidian - which is why the
                    // module right-clicked and nothing ever appeared.
                    if (!acceptsCrystal(base)) {
                        continue;
                    }
                    BlockPos crystalPos = base.up();
                    if (!Blocks.isAir(crystalPos) || !Blocks.isAir(crystalPos.up())) {
                        continue;
                    }
                    if (eye.squaredDistanceTo(Vec3d.ofCenter(crystalPos)) > reachSq) {
                        continue;
                    }
                    if (!mc.world.getOtherEntities(null, new net.minecraft.util.math.Box(crystalPos)).isEmpty()) {
                        continue;
                    }
                    double damage = CombatUtil.crystalDamage(target, Vec3d.ofCenter(crystalPos));
                    double self = CombatUtil.crystalDamage(mc.player, Vec3d.ofCenter(crystalPos));
                    if (antiSuicide.value() && self > maxSelfDamage.value()) {
                        continue;
                    }
                    if (damage < minDamage.value() && target.getHealth() > facePlaceHealth.value()) {
                        continue;
                    }
                    double score = damage - self * 0.6;
                    if (score > bestScore) {
                        bestScore = score;
                        best = base;
                    }
                }
            }
        }
        if (best == null) {
            return false;
        }

        Blocks.swapTo(crystalSlot);
        Vec3d hit = new Vec3d(best.getX() + 0.5, best.getY() + 1.0, best.getZ() + 0.5);
        if (rotate.value()) {
            float[] angles = com.leto.ware.util.Rotations.toVec(mc.player.getEyePos(), hit);
            Packets.sendLook(angles[0], angles[1], mc.player.isOnGround());
        }
        boolean placed = Blocks.place(best, Direction.UP, hit, false);
        if (placed && swing.value()) {
            mc.player.swingHand(Hand.MAIN_HAND);
        }
        return placed;
    }

    private boolean acceptsCrystal(BlockPos base) {
        var state = mc.world.getBlockState(base);
        return state.isOf(net.minecraft.block.Blocks.OBSIDIAN)
                || state.isOf(net.minecraft.block.Blocks.CRYING_OBSIDIAN)
                || state.isOf(net.minecraft.block.Blocks.BEDROCK);
    }

    public boolean holdingCrystal() {
        return Packets.isHolding(net.minecraft.item.EndCrystalItem.class);
    }

    @Override
    public String suffix() {
        return autoPlace.value() && autoBreak.value() ? "place+break" : autoPlace.value() ? "place" : "break";
    }
}
