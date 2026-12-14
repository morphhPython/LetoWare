package com.leto.ware.modules.combat;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.EnumSetting;
import com.leto.ware.setting.MultiSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.util.Packets;
import com.leto.ware.util.PlayerUtil;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Vec3d;

/**
 * Critical hits for every attack source.
 *
 * The module no longer scans for a target on its own tick: any attack that goes
 * through the interaction manager calls beforeAttack, so a KillAura swing, a
 * TriggerBot hit and a manual click all get the same treatment. The packet mode
 * sends an upward nudge followed by the real position, which is the only shape
 * a modern server reads as a fall; the client-side position never changes.
 */
public class Criticals extends Module {

    private enum Mode {Packet, Grim, Jump}

    private static Criticals instance;

    private final MultiSetting<Target> targets =
            multi("Targets", "What counts as a crit target.", Target.PLAYERS, Target.MOBS);
    private final EnumSetting<Mode> mode = mode("Mode", "How the crit is produced.", Mode.Packet);
    private final NumberSetting packetHop = number("Hop", "Vertical offset for packet crits.", 0.0625, 0.05, 0.42, 0.005);
    private final NumberSetting interval = number("Interval", "Minimum milliseconds between crit packets.", 80, 0, 600, 5, "ms");
    private final BoolSetting onlyWeapon = bool("Weapon only", "Crit only while holding a weapon.", true);
    private final BoolSetting setOnGround = bool("Ground flag", "Send the ground flag so the fall is registered.", true);

    private long lastCrit;

    public Criticals() {
        super("Criticals", "Turns ground hits into critical hits.", Category.COMBAT);
        instance = this;
    }

    /** Called from the attack hook before the interaction packet is queued. */
    public static void beforeAttack(Entity target) {
        if (instance != null) {
            instance.crit(target, false);
        }
    }

    /**
     * Forced crit for modules with their own Crits toggle (KillAura, TriggerBot).
     * Ignores the module's own enabled flag so the toggle on the combat module
     * stays the switch the player thinks it is.
     */
    public static void force(Entity target) {
        if (instance != null) {
            instance.crit(target, true);
        }
    }

    private void crit(Entity target, boolean forced) {
        if (!inGame() || mc.player == null) {
            return;
        }
        if (!forced && !enabled()) {
            return;
        }
        if (!(target instanceof LivingEntity living) || living == mc.player || !living.isAlive()) {
            return;
        }
        if (!targets.has(target instanceof net.minecraft.entity.player.PlayerEntity
                ? Target.PLAYERS : Target.MOBS)) {
            return;
        }
        if (onlyWeapon.value() && !PlayerUtil.isHoldingWeapon()) {
            return;
        }
        if (mc.player.isTouchingWater() || mc.player.hasVehicle()) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastCrit < interval.value()) {
            return;
        }
        lastCrit = now;

        if (mode.is(Mode.Jump)) {
            if (mc.player.isOnGround()) {
                mc.player.setVelocity(mc.player.getVelocity().x, 0.42, mc.player.getVelocity().z);
            }
            return;
        }

        // Packet crit: up, back down, then the real ground state. The server
        // needs to see a fall between two positions to award the crit.
        Vec3d base = mc.player.getEntityPos();
        if (mode.is(Mode.Grim)) {
            // Grim 2.3.59: while airborne, a single 1e-6 drop still reads as
            // falling to vanilla but is far below the simulation threshold, so
            // the movement prediction accepts it. Sending the hop while standing
            // is what flags, so the ground case keeps the vanilla path.
            if (mc.player.isOnGround()) {
                Packets.sendPosition(base.add(0, packetHop.value(), 0), false);
                Packets.sendPosition(base, false);
                return;
            }
            Packets.sendPositionRotation(base.add(0, -0.000001, 0),
                    mc.player.getYaw(), mc.player.getPitch(), false);
            return;
        }
        Packets.sendPosition(base.add(0, packetHop.value(), 0), false);
        Packets.sendPosition(base, false);
        if (setOnGround.value()) {
            Packets.sendGround(mc.player.isOnGround());
        }
    }

    @Override
    public String suffix() {
        return switch (mode.get()) {
            case Packet -> "packet";
            case Grim -> "grim";
            case Jump -> "jump";
        };
    }
}
