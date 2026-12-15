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
import net.minecraft.entity.vehicle.TntMinecartEntity;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

import java.util.List;

/**
 * TNT minecart trap.
 *
 * <p>A stationary TNT minecart is not a bomb. {@code killAndDropSelf} only
 * primes it when the killing damage is fire or explosion, or when the cart is
 * already rolling - a plain sword hit on a cart standing still just drops the
 * item back on the ground. That is why older "hit the cart" versions never
 * exploded. This one builds the only client-reproducible ignition the game
 * offers: activator rail, cart, redstone block next to the rail. The powered
 * activator rail calls {@code prime} on the server and the fuse starts.
 *
 * <p>Order is rail, cart, power, with one action per delay tick. The power
 * block goes in last, because a powered activator rail primes the cart the
 * instant it is placed and an earlier placement would prime the cart before it
 * sits on the rail.
 */
public class AutoCart extends Module {

    private enum Stage {FIND, RAIL, CART, PRIME}

    private final MultiSetting<Target> targets = multi("Targets", "Who to blow up.", Target.PLAYERS);
    private final NumberSetting range = number("Range", "Rail placement reach.", 4.2, 2.0, 6.0, 0.05);
    private final NumberSetting targetRange = number("Search", "Target search radius.", 8.0, 3.0, 16.0, 0.5);
    private final NumberSetting minDamage = number("Min damage", "Skip spots under this target damage.", 5.0, 0.0, 20.0, 0.5);
    private final NumberSetting maxSelf = number("Max self", "Refuse spots above this self damage.", 7.0, 0.0, 20.0, 0.5);
    private final NumberSetting delay = number("Delay", "Ticks between build steps.", 3, 0, 20, 1, "t");

    private final BoolSetting restore = bool("Restore slot", "Return to the original hotbar slot.", true);
    private final BoolSetting rotate = bool("Rotate", "Send rotations for placement and use.", true);
    private final BoolSetting swing = bool("Swing", "Swing when placing.", true);

    private final Timer timer = new Timer();

    private static final Direction[] SIDES = {
            Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST
    };

    private Stage stage = Stage.FIND;
    private BlockPos railPos;
    private int savedSlot = -1;

    public AutoCart() {
        super("AutoCart", "Activator rail, TNT minecart, redstone block, boom.", Category.COMBAT);
    }

    @Override
    public void onEnable() {
        stage = Stage.FIND;
        railPos = null;
        savedSlot = -1;
        timer.reset();
    }

    @Override
    public void onDisable() {
        restoreSlot();
        stage = Stage.FIND;
        railPos = null;
    }

    private void restoreSlot() {
        if (savedSlot >= 0 && mc.player != null
                && mc.player.getInventory().getSelectedSlot() != savedSlot) {
            Packets.selectSlot(savedSlot);
        }
        savedSlot = -1;
    }

    private void hold(int slot) {
        if (slot < 0) {
            return;
        }
        if (savedSlot < 0) {
            savedSlot = mc.player.getInventory().getSelectedSlot();
        }
        if (mc.player.getInventory().getSelectedSlot() != slot) {
            Packets.selectSlot(slot);
        }
    }

    private List<TntMinecartEntity> cartsNear(BlockPos pos) {
        Vec3d center = Vec3d.ofCenter(pos);
        return mc.world.getEntitiesByClass(TntMinecartEntity.class,
                net.minecraft.util.math.Box.of(center, 5.0, 5.0, 5.0), cart -> true);
    }

    @Override
    public void onTick() {
        if (!inGame() || mc.currentScreen != null) {
            return;
        }
        if (!timer.passed(Timer.ticks(delay.value()))) {
            return;
        }

        int railSlot = Blocks.findSlot(Items.ACTIVATOR_RAIL);
        int cartSlot = Blocks.findSlot(Items.TNT_MINECART);
        int powerSlot = Blocks.findSlot(Items.REDSTONE_BLOCK);
        if (railSlot < 0 || cartSlot < 0 || powerSlot < 0) {
            stage = Stage.FIND;
            return;
        }

        LivingEntity target = CombatUtil.best(targets, targetRange.value(), 360f, false);
        if (target == null) {
            stage = Stage.FIND;
            railPos = null;
            restoreSlot();
            return;
        }

        if (stage == Stage.FIND) {
            railPos = findSpot(target);
            stage = railPos == null ? Stage.FIND : Stage.RAIL;
            return;
        }
        if (railPos == null) {
            stage = Stage.FIND;
            return;
        }

        // Blast check every tick: the target moving out turns the spot stale.
        // TNT minecart power is 4, the crystal formula is tuned for 6, so the
        // estimate is scaled instead of refused for a difference in warhead.
        double targetDamage = blast(target, railPos);
        if (targetDamage < minDamage.value()) {
            stage = Stage.FIND;
            railPos = null;
            return;
        }
        if (blast(mc.player, railPos) > maxSelf.value()) {
            stage = Stage.FIND;
            railPos = null;
            return;
        }

        if (stage == Stage.RAIL) {
            hold(railSlot);
            if (!mc.player.getMainHandStack().isOf(Items.ACTIVATOR_RAIL)) {
                return;
            }
            BlockPos support = railPos.down();
            if (place(support, Direction.UP)) {
                stage = Stage.CART;
                timer.reset();
            }
            return;
        }

        if (stage == Stage.CART) {
            if (!mc.world.getBlockState(railPos).isOf(net.minecraft.block.Blocks.ACTIVATOR_RAIL)) {
                stage = Stage.RAIL;
                return;
            }
            List<TntMinecartEntity> carts = cartsNear(railPos);
            if (!carts.isEmpty()) {
                stage = Stage.PRIME;
                timer.reset();
                return;
            }
            hold(cartSlot);
            if (!mc.player.getMainHandStack().isOf(Items.TNT_MINECART)) {
                return;
            }
            if (place(railPos, Direction.UP)) {
                timer.reset();
            }
            return;
        }

        if (stage == Stage.PRIME) {
            List<TntMinecartEntity> carts = cartsNear(railPos);
            if (carts.isEmpty()) {
                // Cart gone - either it exploded or the server never accepted it.
                stage = Stage.FIND;
                railPos = null;
                restoreSlot();
                return;
            }
            if (carts.stream().anyMatch(TntMinecartEntity::isPrimed)) {
                // Fuse is running; keep the cart in view and wait for the blast.
                return;
            }
            int power = powerSpot();
            if (power < 0) {
                stage = Stage.FIND;
                railPos = null;
                return;
            }
            hold(powerSlot);
            if (!mc.player.getMainHandStack().isOf(Items.REDSTONE_BLOCK)) {
                return;
            }
            if (Blocks.placeAt(railPos.offset(SIDES[power]), rotate.value())) {
                timer.reset();
            }
            return;
        }
    }

    private static double blast(LivingEntity entity, BlockPos pos) {
        return CombatUtil.crystalDamage(entity, Vec3d.ofCenter(pos)) * (4.0 / 6.0);
    }

    /** Offset index 0..3 of an air block around the rail that can carry power. */
    private int powerSpot() {
        for (int i = 0; i < SIDES.length; i++) {
            BlockPos pos = railPos.offset(SIDES[i]);
            if (Blocks.isReplaceable(pos) && !Blocks.isReplaceable(pos.down())) {
                return i;
            }
        }
        for (int i = 0; i < SIDES.length; i++) {
            if (Blocks.isReplaceable(railPos.offset(SIDES[i]))) {
                return i;
            }
        }
        return -1;
    }

    /**
     * Solid block with two blocks of clearance around the target.
     *
     * The rail has to sit on a full block; a rail on a slab or a fence is
     * rejected by the server. One block of clearance above the rail for the
     * minecart's bounding box, and the spot has to be inside placement reach.
     */
    private BlockPos findSpot(LivingEntity target) {
        BlockPos origin = target.getBlockPos();
        BlockPos best = null;
        double bestScore = Double.MAX_VALUE;
        Vec3d eye = mc.player.getEyePos();
        for (int dy = 1; dy >= -1; dy--) {
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    BlockPos step = origin.add(dx, dy, dz);
                    if (!isRailSpot(step)) {
                        continue;
                    }
                    double reach = com.leto.ware.bypass.Reach.distance(eye,
                            new net.minecraft.util.math.Box(step));
                    if (reach > range.value()) {
                        continue;
                    }
                    double score = Math.abs(dx) + Math.abs(dz) + Math.abs(dy) * 1.5;
                    if (score < bestScore) {
                        bestScore = score;
                        best = step;
                    }
                }
            }
        }
        return best;
    }

    private boolean isRailSpot(BlockPos pos) {
        if (!Blocks.isReplaceable(pos) || !Blocks.isReplaceable(pos.up())
                || !Blocks.isReplaceable(pos.up(2))) {
            return false;
        }
        if (!Blocks.solid(pos.down())) {
            return false;
        }
        // The rail itself must be placeable against the top face, and the cart
        // needs the block above the rail to be empty.
        return !mc.world.getBlockState(pos.down()).isAir();
    }

    private boolean place(BlockPos pos, Direction side) {
        Vec3d hit = new Vec3d(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
        boolean ok = Blocks.place(pos, side, hit, rotate.value());
        if (ok && swing.value()) {
            mc.player.swingHand(Hand.MAIN_HAND);
        }
        return ok;
    }

    @Override
    public String suffix() {
        return stage.name().toLowerCase(java.util.Locale.ROOT);
    }
}
