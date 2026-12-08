package com.leto.ware.modules.movement;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;
import net.minecraft.block.BlockState;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.fluid.FluidState;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec2f;

/**
 * Walk on water and lava.
 *
 * The old version pushed velocity upward, and vanilla's travel() overwrote it
 * before the move - the module was never observed by the movement code, which is
 * why it "died". This one runs in two places: the input hook rewrites the
 * velocity to the land-speed the player expects, and the tick hook puts the feet
 * on the fluid surface every tick so gravity has nothing to pull down.
 */
public class Jesus extends Module {

    private final NumberSetting offset = number("Offset", "Height above the surface.", 0.02, 0.0, 0.4, 0.01);
    private final NumberSetting speed = number("Speed", "Horizontal speed on liquid.", 0.24, 0.05, 0.5, 0.01);

    private final BoolSetting lava = bool("Lava", "Also walk on lava.", true);
    private final BoolSetting sneak = bool("Sneak to sink", "Sink when holding sneak.", true);

    public Jesus() {
        super("Jesus", "Walk on water and lava.", Category.MOVEMENT);
    }

    private boolean sinking() {
        return sneak.value() && mc.options.sneakKey.isPressed();
    }

    /** Top surface of the liquid column under the player, or NaN when there is none. */
    private double surface() {
        if (!inGame()) {
            return Double.NaN;
        }
        ClientPlayerEntity player = mc.player;
        double best = Double.NaN;
        for (int dy = 1; dy >= -1; dy--) {
            BlockPos pos = BlockPos.ofFloored(player.getX(), player.getY() + 0.1 + dy, player.getZ());
            BlockState state = mc.world.getBlockState(pos);
            FluidState fluid = state.getFluidState();
            if (fluid.isEmpty()) {
                continue;
            }
            if (fluid.isIn(FluidTags.WATER) || (lava.value() && fluid.isIn(FluidTags.LAVA))) {
                double top = pos.getY() + fluid.getHeight();
                if (Double.isNaN(best) || top > best) {
                    best = top;
                }
            }
        }
        return best;
    }

    @Override
    public void onInput(ClientPlayerEntity player) {
        if (sinking()) {
            return;
        }
        double top = surface();
        if (Double.isNaN(top)) {
            return;
        }
        // Too deep to be "standing" - the player jumped into a lake on purpose.
        if (player.getY() < top - 1.2) {
            return;
        }
        Vec2f move = player.input.getMovementInput();
        double yaw = Math.toRadians(player.getYaw());
        double sin = Math.sin(yaw);
        double cos = Math.cos(yaw);
        double dx = (move.x * cos - move.y * sin) * speed.value();
        double dz = (move.x * sin + move.y * cos) * speed.value();
        player.setVelocity(dx, 0.0, dz);
        player.setOnGround(true);
        player.fallDistance = 0f;
    }

    @Override
    public void onTick() {
        if (sinking()) {
            return;
        }
        double top = surface();
        if (Double.isNaN(top)) {
            return;
        }
        ClientPlayerEntity player = mc.player;
        if (player.getY() < top - 1.2) {
            return;
        }
        // Feet on the surface, no residual fall, no gravity next tick.
        player.setPosition(player.getX(), top + offset.value(), player.getZ());
        var velocity = player.getVelocity();
        player.setVelocity(velocity.x, 0.0, velocity.z);
        player.setOnGround(true);
        player.fallDistance = 0f;
    }

    @Override
    public String suffix() {
        return "surface";
    }
}
