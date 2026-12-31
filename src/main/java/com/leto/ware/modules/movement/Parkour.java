package com.leto.ware.modules.movement;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.util.Movement;
import net.minecraft.block.BlockState;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec2f;
import net.minecraft.util.math.Vec3d;

/**
 * Jumps at the edge - but only when there is somewhere to land.
 *
 * <p>The old shape ("sneak at the edge, then jump") either jumped every tick on
 * flat ground or walked off the ledge, because neither version checked the far
 * side of the gap. This one samples the landing column before pressing jump:
 * a supported block within the drop limit, two blocks of headroom, and the
 * gap itself clear. No landing, no jump.
 *
 * <p>Input is written from {@code KeyboardInput.tick}, the same hook SafeWalk
 * uses, because the jump flag has to exist before the movement tick.
 */
public class Parkour extends Module {

    private final NumberSetting maxGap = number("Max gap", "Longest gap to jump.", 3.0, 1.0, 5.0, 0.25);
    private final NumberSetting maxDrop = number("Max drop", "Deepest landing allowed.", 3.0, 0.0, 6.0, 0.5);
    private final NumberSetting lookAhead = number("Look ahead", "Edge detection distance.", 0.55, 0.2, 1.5, 0.05);

    private final BoolSetting onlyForward = bool("Forward only", "Jump only while moving forward.", false);
    private final BoolSetting sprintJump = bool("Sprint jump", "Force sprint while airborne.", true);

    private boolean jumping;

    public Parkour() {
        super("Parkour", "Auto-jumps gaps when the landing is reachable.", Category.MOVEMENT);
    }

    @Override
    public void onDisable() {
        jumping = false;
    }

    @Override
    public void onInput(ClientPlayerEntity player) {
        if (!enabled()) {
            return;
        }
        jumping = false;
        if (mc.world == null || !player.isOnGround() || player.isSpectator()
                || player.getAbilities().flying || player.isGliding() || player.hasVehicle()
                || player.isTouchingWater() || player.isInLava() || player.isSneaking()) {
            return;
        }
        Vec2f move = player.input.getMovementInput();
        if (move.lengthSquared() < 1.0E-4f) {
            return;
        }
        if (onlyForward.value() && move.y <= 0.01f) {
            return;
        }

        float yaw = (float) Math.toRadians(player.getYaw());
        Vec3d dir = new Vec3d(move.x, 0.0, move.y).rotateY(-yaw).normalize();
        double x = player.getX();
        double z = player.getZ();

        // Standing surface under the next step? Then there is no edge to jump.
        if (Movement.supportedAt(x + dir.x * lookAhead.value(), z + dir.z * lookAhead.value(), 0.4)) {
            return;
        }

        if (!landingExists(player, dir, x, z)) {
            return;
        }
        Movement.setJump(true);
        jumping = true;
        if (sprintJump.value()) {
            Movement.setSprint(true);
        }
    }

    private boolean landingExists(ClientPlayerEntity player, Vec3d dir, double x, double z) {
        Box box = player.getBoundingBox();
        double startY = box.minY;
        double gap = maxGap.value();
        for (double d = 0.9; d <= gap + 0.8; d += 0.25) {
            double px = x + dir.x * d;
            double pz = z + dir.z * d;
            BlockPos feet = BlockPos.ofFloored(px, startY + 0.1, pz);

            // Headroom: two empty blocks above the candidate floor.
            boolean clear = true;
            for (int i = 0; i < 2; i++) {
                BlockState state = mc.world.getBlockState(feet.up(i));
                if (!state.getCollisionShape(mc.world, feet.up(i)).isEmpty()) {
                    clear = false;
                    break;
                }
            }
            if (!clear) {
                continue;
            }

            // Walk down to a floor within the drop limit. The first sample
            // (d = 0.9) is still under the block being left, so finding floor
            // there proves nothing - the scan has to keep walking forward.
            boolean landing = false;
            for (int down = 0; down <= (int) Math.ceil(maxDrop.value()); down++) {
                BlockPos floor = feet.down(down);
                if (mc.world.getBlockState(floor).getCollisionShape(mc.world, floor).isEmpty()) {
                    continue;
                }
                landing = true;
                break;
            }
            if (!landing) {
                continue;
            }
            if (d < 1.1) {
                continue;
            }
            if (supportSpan(px, pz, box, startY)) {
                return true;
            }
        }
        return false;
    }

    /** Both halves of the player's footprint need a floor near the same level. */
    private boolean supportSpan(double x, double z, Box box, double startY) {
        double half = (box.maxX - box.minX) * 0.5;
        double probeY = startY - 0.08;
        int bestY = Integer.MIN_VALUE;
        for (double[] p : new double[][]{{x - half, z}, {x + half, z}, {x, z - half}, {x, z + half}, {x, z}}) {
            int floorY = floorY(p[0], p[1], probeY);
            if (floorY == Integer.MIN_VALUE) {
                return false;
            }
            if (bestY == Integer.MIN_VALUE) {
                bestY = floorY;
            } else if (Math.abs(bestY - floorY) > 1) {
                return false;
            }
        }
        return true;
    }

    private int floorY(double x, double z, double probeY) {
        BlockPos base = BlockPos.ofFloored(x, probeY, z);
        int depth = (int) Math.ceil(maxDrop.value());
        for (int i = 0; i <= depth; i++) {
            BlockPos pos = base.down(i);
            if (!mc.world.getBlockState(pos).getCollisionShape(mc.world, pos).isEmpty()) {
                return pos.getY();
            }
        }
        return Integer.MIN_VALUE;
    }

    @Override
    public String suffix() {
        return jumping ? "jump" : "";
    }
}
