package com.leto.ware.modules.movement;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.setting.StringSetting;
import com.leto.ware.util.Movement;
import com.leto.ware.util.Rotations;
import com.leto.ware.util.WaypointManager;
import net.minecraft.block.Blocks;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec2f;
import net.minecraft.util.math.Vec3d;

/**
 * Walks to a waypoint instead of just walking forward.
 *
 * <p>The steering runs in {@code onInput}, not in the tick: the movement vector
 * is consumed by the same tick that built it, so a vector written from
 * {@code onTick} arrives one movement late and the player drifts off the line.
 * Yaw is turned first, then the vector is set to "forward", which makes the
 * existing movement code do the trigonometry.
 *
 * <p>Obstacles are handled with a jump when the collision flag is set while
 * grounded. Drops larger than the threshold stop the walker instead of letting
 * a straight line lead it off a cliff; lava under the feet does the same.
 */
public class AutoWalk extends Module {

    private final StringSetting target = new StringSetting("Waypoint",
            "Name to walk to; blank follows the active waypoint.", "");
    private final NumberSetting speed = number("Speed", "Forward input, 1.0 is vanilla walk.", 0.95, 0.2, 1.4, 0.05);
    private final NumberSetting turn = number("Turn", "Degrees per tick; 0 snaps.", 18.0, 0.0, 90.0, 1.0, " deg");
    private final NumberSetting stop = number("Stop", "Distance at which the walk ends.", 1.2, 0.4, 6.0, 0.1, "m");
    private final BoolSetting sprint = bool("Sprint", "Sprint while walking.", true);
    private final BoolSetting autoJump = bool("Jump", "Jump over low obstacles.", true);
    private final BoolSetting avoidDrops = bool("Avoid drops", "Stop instead of walking off a ledge.", true);
    private final BoolSetting avoidLava = bool("Avoid lava", "Stop when lava is underfoot.", true);

    private String state = "";

    public AutoWalk() {
        super("AutoWalk", "Walks to a waypoint on its own.", Category.MOVEMENT);
        settings.add(target);
    }

    @Override
    public void onInput(ClientPlayerEntity player) {
        if (!inGame() || player != mc.player || mc.currentScreen != null) {
            return;
        }
        WaypointManager.ensureLoaded();
        String name = target.get() == null || target.get().isBlank()
                ? WaypointManager.activeName() : target.get().trim();
        WaypointManager.Waypoint waypoint = name == null ? null : WaypointManager.byName(name);
        if (waypoint == null) {
            state = "no target";
            return;
        }
        String dimension = mc.world.getRegistryKey().getValue().toString();
        if (!waypoint.dimension().equals(dimension)) {
            state = "wrong dimension";
            return;
        }
        Vec3d delta = waypoint.pos().subtract(player.getEntityPos());
        double distance = delta.horizontalLength();
        if (distance <= stop.value()) {
            state = "arrived";
            WaypointManager.setActive(null);
            setEnabled(false);
            return;
        }
        if (avoidLava.value() && lavaBelow(player)) {
            state = "lava";
            Movement.setVector(Vec2f.ZERO);
            return;
        }

        float[] angles = Rotations.toVec(player.getEyePos(), waypoint.pos());
        float yaw = turn.value() <= 0.01
                ? angles[0]
                : Rotations.snap(player.getYaw(), angles[0], turn.floatValue());
        player.setYaw(yaw);

        Vec3d forward = new Vec3d(-Math.sin(Math.toRadians(yaw)), 0, Math.cos(Math.toRadians(yaw)));
        if (avoidDrops.value() && Movement.edgeAhead(forward.x * 0.35, forward.z * 0.35, 3.0)) {
            state = "drop";
            Movement.setVector(Vec2f.ZERO);
            return;
        }
        if (autoJump.value() && player.horizontalCollision && player.isOnGround()) {
            Movement.setJump(true);
        }
        Movement.setSprint(sprint.value());
        Movement.setVector(new Vec2f(0f, speed.floatValue()));
        state = String.format("%.0fm", distance);
    }

    /** Fluid and solid block check under the feet, two deep. */
    private boolean lavaBelow(ClientPlayerEntity player) {
        if (mc.world == null) {
            return false;
        }
        BlockPos base = player.getBlockPos();
        for (int i = 1; i <= 2; i++) {
            if (mc.world.getBlockState(base.down(i)).isOf(Blocks.LAVA)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void onDisable() {
        Movement.setSprint(false);
        state = "";
    }

    @Override
    public String suffix() {
        return state;
    }
}
