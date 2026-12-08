package com.leto.ware.util;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.PlayerInput;

/**
 * Movement input routing for 1.21.11, where Input carries a PlayerInput record
 * instead of the old movementForward / movementSideways floats.
 */
public final class Movement {

    private Movement() {
    }

    private static ClientPlayerEntity player() {
        MinecraftClient mc = MinecraftClient.getInstance();
        return mc.player;
    }

    public static boolean forward() {
        ClientPlayerEntity player = player();
        return player != null && player.input.playerInput.forward();
    }

    public static void setForward(boolean state) {
        ClientPlayerEntity player = player();
        if (player == null) {
            return;
        }
        PlayerInput base = player.input.playerInput;
        player.input.playerInput = new PlayerInput(state, base.backward(), base.left(), base.right(),
                base.jump(), base.sneak(), base.sprint());
    }

    public static void setBackward(boolean state) {
        ClientPlayerEntity player = player();
        if (player == null) {
            return;
        }
        PlayerInput base = player.input.playerInput;
        player.input.playerInput = new PlayerInput(base.forward(), state, base.left(), base.right(),
                base.jump(), base.sneak(), base.sprint());
    }

    public static void setJump(boolean state) {
        ClientPlayerEntity player = player();
        if (player == null) {
            return;
        }
        PlayerInput base = player.input.playerInput;
        player.input.playerInput = new PlayerInput(base.forward(), base.backward(), base.left(), base.right(),
                state, base.sneak(), base.sprint());
    }

    public static void setSprint(boolean state) {
        ClientPlayerEntity player = player();
        if (player == null) {
            return;
        }
        PlayerInput base = player.input.playerInput;
        player.input.playerInput = new PlayerInput(base.forward(), base.backward(), base.left(), base.right(),
                base.jump(), base.sneak(), state);
    }

    /**
     * Sneak through the input record, not through setSneaking.
     *
     * setSneaking only shrinks the collider for the rest of the tick and then
     * gets overwritten by the next client tick, so a module that "presses sneak"
     * that way is invisible to the movement code - which is exactly why SafeWalk
     * did nothing. This writes the flag the movement code actually reads.
     */
    public static void setSneak(boolean state) {
        ClientPlayerEntity player = player();
        if (player == null) {
            return;
        }
        PlayerInput base = player.input.playerInput;
        player.input.playerInput = new PlayerInput(base.forward(), base.backward(), base.left(), base.right(),
                base.jump(), state, base.sprint());
    }

    /** True when the incoming movement input would step off a ledge. */
    public static boolean edgeAhead(double dx, double dz, double drop) {
        ClientPlayerEntity player = player();
        if (player == null) {
            return false;
        }
        net.minecraft.client.MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null) {
            return false;
        }
        net.minecraft.util.math.Box box = player.getBoundingBox();
        for (double ox = -0.28; ox <= 0.28; ox += 0.14) {
            for (double oz = -0.28; oz <= 0.28; oz += 0.14) {
                double x = player.getX() + dx + ox;
                double z = player.getZ() + dz + oz;
                net.minecraft.util.math.BlockPos feet =
                        net.minecraft.util.math.BlockPos.ofFloored(x, box.minY - 0.08, z);
                if (!mc.world.getBlockState(feet).isAir()) {
                    continue;
                }
                // How far the ground is below this candidate column.
                for (int i = 1; i <= 6; i++) {
                    net.minecraft.util.math.BlockPos probe = feet.down(i);
                    if (!mc.world.getBlockState(probe).isAir()) {
                        if (i > drop) {
                            return true;
                        }
                        break;
                    }
                    if (i == 6) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** Replaces the whole movement vector; (x = sideways, y = forward). */
    public static void setVector(net.minecraft.util.math.Vec2f vector) {
        ClientPlayerEntity player = player();
        if (player == null) {
            return;
        }
        ((com.leto.ware.mixin.InputAccessor) (Object) player.input).leto$setMovementVector(vector);
        player.input.playerInput = new PlayerInput(
                vector.y > 0.01f, vector.y < -0.01f, vector.x > 0.01f, vector.x < -0.01f,
                player.input.playerInput.jump(), player.input.playerInput.sneak(),
                player.input.playerInput.sprint());
    }

    /**
     * Ground check under a single point, tolerating a drop of {@code drop}
     * blocks and any fluid. Used by SafeWalk to stop the player on the last
     * supported pixel instead of sneaking.
     */
    public static boolean supportedAt(double x, double z, double drop) {
        ClientPlayerEntity player = player();
        MinecraftClient mc = MinecraftClient.getInstance();
        if (player == null || mc.world == null) {
            return true;
        }
        double y = player.getBoundingBox().minY - 0.06;
        net.minecraft.util.math.BlockPos base = net.minecraft.util.math.BlockPos.ofFloored(x, y, z);
        int depth = Math.max(0, (int) Math.ceil(drop));
        for (int i = 0; i <= depth; i++) {
            net.minecraft.util.math.BlockPos pos = base.down(i);
            net.minecraft.block.BlockState state = mc.world.getBlockState(pos);
            if (!state.getFluidState().isEmpty()) {
                return true;
            }
            if (!state.getCollisionShape(mc.world, pos).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    /** Drops any forced flags back to vanilla key state on disable. */
    public static void reset() {
        ClientPlayerEntity player = player();
        if (player == null) {
            return;
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        player.input.playerInput = new PlayerInput(
                mc.options.forwardKey.isPressed(),
                mc.options.backKey.isPressed(),
                mc.options.leftKey.isPressed(),
                mc.options.rightKey.isPressed(),
                mc.options.jumpKey.isPressed(),
                mc.options.sneakKey.isPressed(),
                mc.options.sprintKey.isPressed());
    }
}
