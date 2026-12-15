package com.leto.ware.modules.world;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.util.Blocks;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.BlockPos;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Digs a vertical shaft under the player and, optionally, under the nearest
 * enemy.
 *
 * <p>One target is held until it turns to air, the same rule Nuker learned the
 * hard way: switching blocks mid-break resets the progress counter and nothing
 * ever finishes. The self shaft counts blocks actually removed from under the
 * feet rather than reading the Y delta, because falling into the hole moves Y
 * without any block being mined.
 *
 * <p>Enemy shafts are tracked per player UUID: the counter survives the target
 * walking around, and is dropped when they leave range or die. Liquids and
 * unbreakable blocks are skipped - mining a liquid does nothing, and bedrock
 * would hold the target forever.
 */
public class AutoMinePlayer extends Module {

    private final NumberSetting selfDepth = number("Self depth", "Blocks to dig under yourself.", 8, 0, 64, 1, "b");
    private final NumberSetting enemyDepth = number("Enemy depth", "Blocks to dig under the target.", 6, 0, 32, 1, "b");
    private final NumberSetting enemyRange = number("Enemy range", "Search radius for a target.", 8.0, 2.0, 16.0, 0.5, "m");

    private final BoolSetting self = bool("Self", "Dig under yourself.", true);
    private final BoolSetting enemy = bool("Enemy", "Dig under the nearest player.", true);
    private final BoolSetting rotate = bool("Rotate", "Look at the block being mined.", true);
    private final BoolSetting stopOnLava = bool("Lava guard", "Stop the shaft if lava is next.", true);

    private final Map<UUID, Integer> enemyMined = new HashMap<>();
    private BlockPos target;
    private int selfMined;
    private UUID enemyId;
    private String state = "";

    public AutoMinePlayer() {
        super("AutoMinePlayer", "Digs down under you and under the enemy.", Category.WORLD);
    }

    @Override
    public void onDisable() {
        target = null;
        selfMined = 0;
        enemyId = null;
        enemyMined.clear();
        Blocks.cancelMining();
        state = "";
    }

    @Override
    public void onTick() {
        if (!inGame() || mc.currentScreen != null) {
            Blocks.cancelMining();
            return;
        }
        if (target != null) {
            BlockState current = mc.world.getBlockState(target);
            if (current.isAir()) {
                finished(target);
                target = null;
            } else if (!Blocks.mine(target, Blocks.sideToward(target), rotate.value())) {
                target = null;
            } else {
                return;
            }
        }
        target = next();
        if (target == null) {
            Blocks.cancelMining();
            state = "done";
            return;
        }
        Blocks.mine(target, Blocks.sideToward(target), rotate.value());
    }

    private void finished(BlockPos pos) {
        BlockPos feet = mc.player.getBlockPos();
        if (pos.getX() == feet.getX() && pos.getZ() == feet.getZ() && pos.getY() < feet.getY()) {
            selfMined++;
        } else if (enemyId != null) {
            enemyMined.merge(enemyId, 1, Integer::sum);
        }
        Blocks.cancelMining();
    }

    private BlockPos next() {
        if (self.value() && selfMined < selfDepth.intValue()) {
            BlockPos below = mc.player.getBlockPos().down();
            if (breakable(below)) {
                state = "self " + selfMined + "/" + selfDepth.intValue();
                return below;
            }
        }
        if (enemy.value() && enemyDepth.intValue() > 0) {
            PlayerEntity victim = nearestEnemy();
            if (victim != null) {
                UUID id = victim.getUuid();
                int done = enemyMined.getOrDefault(id, 0);
                if (done < enemyDepth.intValue()) {
                    BlockPos below = victim.getBlockPos().down();
                    if (breakable(below)) {
                        enemyId = id;
                        state = "enemy " + done + "/" + enemyDepth.intValue();
                        return below;
                    }
                }
            }
        }
        state = "idle";
        return null;
    }

    private PlayerEntity nearestEnemy() {
        PlayerEntity best = null;
        double bestDistance = enemyRange.value() * enemyRange.value();
        for (PlayerEntity candidate : mc.world.getPlayers()) {
            if (candidate == mc.player || !candidate.isAlive() || candidate.isSpectator()) {
                continue;
            }
            double distance = candidate.squaredDistanceTo(mc.player);
            if (distance <= bestDistance) {
                bestDistance = distance;
                best = candidate;
            }
        }
        return best;
    }

    private boolean breakable(BlockPos pos) {
        if (mc.world == null || pos.getY() < mc.world.getBottomY()) {
            return false;
        }
        BlockState state = mc.world.getBlockState(pos);
        if (state.isAir() || !state.getFluidState().isEmpty()) {
            return false;
        }
        if (state.getBlock().getHardness() < 0) {
            return false;
        }
        if (stopOnLava.value()) {
            BlockState below = mc.world.getBlockState(pos.down());
            if (below.getBlock() == net.minecraft.block.Blocks.LAVA) {
                return false;
            }
        }
        return true;
    }

    @Override
    public String suffix() {
        return state;
    }
}
