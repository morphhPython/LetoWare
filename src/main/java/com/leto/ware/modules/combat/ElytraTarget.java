package com.leto.ware.modules.combat;

import com.leto.ware.bypass.Reach;
import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.EnumSetting;
import com.leto.ware.setting.MultiSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.util.Packets;
import com.leto.ware.util.Rotations;
import com.leto.ware.util.Timer;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec3d;

/**
 * Elytra target lock: fly at whoever is on the list, hold the crosshair on them,
 * and swing every time a pass gets in range.
 *
 * <p>Flight is written as velocity, not as look input, because the elytra
 * steering model cannot hold an intercept on a moving player - a look vector
 * gives the server a direction, and the server decides the speed, so the pass
 * arrives wherever it arrives. Writing the velocity the way ElytraFly does keeps
 * the intercept geometry under our control; the look is sent separately so the
 * attack the server validates is aimed at the body it sees.
 *
 * <p>Altitude is the part that kills elytra modules in practice: a straight line
 * to a target standing on a hill is a flight path through the hill. The vertical
 * term is clamped and lifted near the floor, and the firework boost only fires
 * when the horizontal speed has decayed.
 */
public class ElytraTarget extends Module {

    public enum AimMode {
        LOCK("lock"),
        SMOOTH("smooth"),
        OFF("off");

        private final String label;

        AimMode(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private final MultiSetting<Target> targets = multi("Targets", "Who to fly at.", Target.PLAYERS);
    private final EnumSetting<AimMode> aimMode = mode("Aim",
            "Lock snaps the look, smooth eases it in, off leaves the camera alone.", AimMode.LOCK);

    private final NumberSetting range = number("Range", "Search radius.", 48.0, 8.0, 128.0, 1.0, "m");
    private final NumberSetting speed = number("Speed", "Flight speed, blocks per tick.", 2.0, 0.4, 4.0, 0.05);
    private final NumberSetting keepDistance = number("Keep distance", "Stop closing inside this range.",
            3.0, 1.0, 12.0, 0.25, "m");
    private final NumberSetting orbit = number("Orbit", "Sideways share of the flight vector.", 0.35, 0.0, 1.0, 0.05);
    private final NumberSetting turnSpeed = number("Turn", "Smooth aim, degrees per tick.", 18.0, 1.0, 60.0, 0.5, " deg");

    private final BoolSetting autoStart = bool("Auto start", "Deploy the elytra in the air.", true);
    private final BoolSetting firework = bool("Firework", "Boost with an offhand firework.", true);
    private final NumberSetting boostDelay = number("Boost delay", "Ticks between boosts.", 12, 4, 40, 1, "t");
    private final NumberSetting boostBelow = number("Boost under", "Boost below this speed, blocks per tick.",
            1.5, 0.4, 3.0, 0.05);
    private final BoolSetting attack = bool("Attack", "Swing when a pass is in range.", true);
    private final NumberSetting cps = number("CPS", "Attack cadence.", 12.0, 1.0, 20.0, 0.5);
    private final BoolSetting swing = bool("Swing", "Client-side swing animation.", true);

    private final Timer attackTimer = new Timer();
    private int boostCooldown;
    private float[] aim = new float[2];
    private boolean aimReady;
    private LivingEntity lastTarget;

    public ElytraTarget() {
        super("ElytraTarget", "Locks onto a target while flying and strikes on the pass.",
                Category.COMBAT);
    }

    @Override
    public void onDisable() {
        boostCooldown = 0;
        aimReady = false;
        lastTarget = null;
        attackTimer.reset();
        if (mc.player != null) {
            mc.options.forwardKey.setPressed(false);
        }
    }

    @Override
    public String suffix() {
        return mc.player != null && mc.player.isGliding() ? "fly" : "";
    }

    @Override
    public void onTick() {
        if (!inGame() || mc.currentScreen != null) {
            return;
        }

        LivingEntity target = CombatUtil.best(targets, range.value(), 360, false);
        if (target == null) {
            lastTarget = null;
            boostCooldown = 0;
            return;
        }
        if (target != lastTarget) {
            lastTarget = target;
            aimReady = false;
            attackTimer.reset();
        }

        Vec3d eye = mc.player.getEyePos();
        Vec3d point = Reach.aimPoint(eye, Reach.serverBox(target), 0.2, true)
                .add(target.getVelocity().multiply(1.5));
        float[] wanted = Rotations.toVec(eye, point);
        if (!aimReady) {
            aim = wanted;
            aimReady = true;
        } else {
            aim = ease(aim, wanted);
        }

        if (!mc.player.isGliding()) {
            if (autoStart.value() && !mc.player.isOnGround()
                    && mc.player.getEquippedStack(net.minecraft.entity.EquipmentSlot.CHEST)
                    .isOf(Items.ELYTRA)) {
                mc.options.jumpKey.setPressed(true);
                mc.options.jumpKey.setPressed(false);
            }
            return;
        }

        mc.player.setSprinting(true);
        mc.options.forwardKey.setPressed(true);

        Vec3d center = target.getBoundingBox().getCenter();
        Vec3d delta = center.subtract(mc.player.getEntityPos());
        double horizontal = Math.sqrt(delta.x * delta.x + delta.z * delta.z);
        if (horizontal > 0.05) {
            double closing = horizontal > keepDistance.value() ? 1.0 : -0.55;
            double directionX = delta.x / horizontal;
            double directionZ = delta.z / horizontal;
            // Side vector keeps the flight path from ending in a head-on stall:
            // it circles the target instead of stopping on top of it.
            double sideX = -directionZ;
            double sideZ = directionX;
            double swing = orbit.value();
            double dx = (directionX * closing + sideX * swing) * speed.value();
            double dz = (directionZ * closing + sideZ * swing) * speed.value();
            double dy = Math.max(-0.55, Math.min(0.8, delta.y * 0.22));
            double floor = floorBelow();
            if (mc.player.getY() - floor < 2.5 && dy < 0) {
                dy = 0.2;
            }
            mc.player.setVelocity(dx, dy, dz);
        }

        if (aimMode.get() != AimMode.OFF) {
            Packets.sendLook(aim[0], aim[1], mc.player.isOnGround());
            if (aimMode.get() == AimMode.LOCK) {
                mc.player.setYaw(aim[0]);
                mc.player.setPitch(aim[1]);
            }
        }

        boost();

        if (attack.value()) {
            double weaponRange = mc.player.getAttackRange().getEffectiveMaxRange(target);
            double distance = Reach.serverDistanceTo(target);
            if (distance <= weaponRange + 0.35
                    && attackTimer.passed(1000.0 / Math.max(1.0, cps.value()))
                    && Reach.angleHits(eye, aim[0], aim[1], Reach.serverBox(target))) {
                CombatUtil.attack(target, swing.value());
                attackTimer.reset();
            }
        }
    }

    /** Eases the held aim toward the wanted angles by the turn cap. */
    private float[] ease(float[] current, float[] wanted) {
        float cap = (float) turnSpeed.value();
        float yaw = capAngle(current[0], wanted[0], cap);
        float pitch = capAngle(current[1], wanted[1], cap);
        return new float[]{yaw, pitch};
    }

    private static float capAngle(float from, float to, float cap) {
        float delta = wrap(to - from);
        if (Math.abs(delta) <= cap) {
            return to;
        }
        return from + Math.signum(delta) * cap;
    }

    private static float wrap(float angle) {
        angle %= 360.0f;
        if (angle >= 180.0f) {
            angle -= 360.0f;
        }
        if (angle < -180.0f) {
            angle += 360.0f;
        }
        return angle;
    }

    private void boost() {
        if (!firework.value()) {
            return;
        }
        if (boostCooldown > 0) {
            boostCooldown--;
            return;
        }
        Vec3d velocity = mc.player.getVelocity();
        double horizontal = Math.sqrt(velocity.x * velocity.x + velocity.z * velocity.z);
        if (horizontal >= boostBelow.value()) {
            return;
        }
        if (!mc.player.getOffHandStack().isOf(Items.FIREWORK_ROCKET)) {
            return;
        }
        Packets.useItem(Hand.OFF_HAND);
        boostCooldown = (int) boostDelay.value();
    }

    private double floorBelow() {
        if (mc.world == null) {
            return mc.player.getY();
        }
        int x = (int) Math.floor(mc.player.getX());
        int z = (int) Math.floor(mc.player.getZ());
        for (int y = (int) Math.floor(mc.player.getY()); y > mc.world.getBottomY(); y--) {
            if (!mc.world.getBlockState(new net.minecraft.util.math.BlockPos(x, y, z)).isAir()) {
                return y + 1.0;
            }
        }
        return mc.world.getBottomY();
    }
}
