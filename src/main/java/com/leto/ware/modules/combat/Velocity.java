package com.leto.ware.modules.combat;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.EnumSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.util.Packets;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.network.packet.s2c.play.EntityDamageS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityVelocityUpdateS2CPacket;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

/**
 * Knockback control.
 *
 * <p><b>Grim</b> mode follows the technique published against 2.3.44-MC1.17
 * (Grim issue 1133): a damage packet arms the handler, the velocity packet that
 * follows is dropped before the client ever applies it, and the tick is closed
 * with duplicate position packets plus a stop-destroy action on the block the
 * player is standing in. Grim treats the digging action as the exempt that
 * closes its velocity transaction, so the knockback it predicted never enters
 * the simulation.
 *
 * <p><b>Reduce</b> keeps the old percentage model with the profile floor - the
 * only option on servers without movement prediction.
 *
 * <p><b>Jump</b> converts the knockback into a jump reset: velocity is kept but
 * the vertical component is replaced with the jump impulse on the next tick,
 * which is what a human does when they expect the hit.
 */
public class Velocity extends Module {

    public enum Mode {REDUCE, GRIM, JUMP}

    private static Velocity instance;

    private final EnumSetting<Mode> mode = mode("Mode", "Packet technique or percentage.",
            Mode.GRIM);
    private final NumberSetting horizontal = number("Horizontal", "Percent of knockback kept.", 0.0, 0.0, 100.0, 1.0, "%");
    private final NumberSetting vertical = number("Vertical", "Percent of upward knockback kept.", 0.0, 0.0, 100.0, 1.0, "%");
    private final BoolSetting explosions = bool("Explosions", "Also cancel explosion knockback.", true);
    private final BoolSetting fishing = bool("Fishing", "Cancel fishing rod pull.", true);
    private final BoolSetting onlyOnGround = bool("On ground", "Apply only while standing.", false);
    private final NumberSetting maxIgnored = number("Max ignored", "Do not modify knockback weaker than this.", 0.0, 0.0, 1.0, 0.01);
    private final BoolSetting clamp = bool("Clamp", "Keep the minimum knockback the anticheat expects.", true);
    private final NumberSetting dupePackets = number("Dupe packets",
            "Position packets sent after the dropped velocity.", 4, 1, 8, 1);

    private boolean armed;
    private int jumpTicks;

    public Velocity() {
        super("Velocity", "Knockback reduction.", Category.COMBAT);
        instance = this;
        withBypass();
    }

    public static Velocity get() {
        return instance;
    }

    /**
     * Called from the connection mixin before the client applies the packet.
     * Returning true drops it entirely.
     */
    public static boolean cancelIncoming(Packet<?> packet) {
        if (instance == null || !instance.enabled() || instance.mode.get() != Mode.GRIM) {
            return false;
        }
        return instance.handleIncoming(packet);
    }

    @Override
    public void onDisable() {
        armed = false;
        jumpTicks = 0;
    }

    @Override
    public void onPacketReceive(Packet<?> packet) {
        if (mode.get() == Mode.GRIM) {
            // The mixin does the cancel; this path only runs when the mixin is
            // not installed (dev without mixin re-apply), and it still needs the
            // arm/release cycle so the state machine stays consistent.
            handleIncoming(packet);
        }
    }

    private boolean handleIncoming(Packet<?> packet) {
        if (mc.player == null) {
            return false;
        }
        if (packet instanceof EntityDamageS2CPacket damage && damage.entityId() == mc.player.getId()) {
            armed = true;
            return false;
        }
        if (!(packet instanceof EntityVelocityUpdateS2CPacket velocity)
                || velocity.getEntityId() != mc.player.getId()) {
            return false;
        }
        if (!armed) {
            // Knockback that did not start with a damage packet (explosion,
            // fishing rod, plugin push) only gets dropped when the user asked.
            if (!explosions.value() && !fishing.value()) {
                return false;
            }
            if (onlyOnGround.value() && !mc.player.isOnGround()) {
                return false;
            }
        }
        armed = false;

        if (mode.get() == Mode.JUMP) {
            jumpTicks = 2;
            return false;
        }

        flushExempt();
        return true;
    }

    /**
     * Duplicate the current position and close the tick with a stop-destroy on
     * the block under the player. The action is what makes Grim drop the
     * velocity from its own transaction queue; without it the position spam
     * reads as a speed violation instead.
     */
    private void flushExempt() {
        if (mc.player == null) {
            return;
        }
        for (int i = 0; i < dupePackets.intValue(); i++) {
            Packets.sendPosition(mc.player.getEntityPos(), mc.player.isOnGround());
        }
        BlockPos pos = mc.player.getBlockPos();
        Direction dir = mc.player.getHorizontalFacing().getOpposite();
        Packets.send(new PlayerActionC2SPacket(PlayerActionC2SPacket.Action.STOP_DESTROY_BLOCK, pos, dir));
    }

    @Override
    public void onTick() {
        if (jumpTicks > 0 && mc.player != null) {
            jumpTicks--;
            if (jumpTicks == 0 && mc.player.isOnGround()) {
                mc.player.jump();
            }
        }
    }

    /**
     * Zero knockback is the loudest thing a client can do on a percentage-based
     * server: the server sends the packet, the player does not move, and every
     * check notices. The profile floor keeps a slice of the original knockback.
     */
    public double modifyHorizontal() {
        double wanted = horizontal.value() / 100.0;
        if (!clamp.value()) {
            return wanted;
        }
        return Math.max(wanted, com.leto.ware.module.Module.profileOf(Velocity.class).velocityKeep());
    }

    public double modifyVertical() {
        double wanted = vertical.value() / 100.0;
        if (!clamp.value()) {
            return wanted;
        }
        return Math.max(wanted, com.leto.ware.module.Module.profileOf(Velocity.class).velocityKeep() * 0.6);
    }

    public boolean onGroundOnly() {
        return onlyOnGround.value();
    }

    public double maxIgnored() {
        return maxIgnored.value();
    }

    @Override
    public String suffix() {
        return switch (mode.get()) {
            case GRIM -> "grim";
            case JUMP -> "jump";
            case REDUCE -> Math.round(horizontal.value()) + "%";
        };
    }
}
