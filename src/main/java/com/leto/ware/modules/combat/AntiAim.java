package com.leto.ware.modules.combat;

import com.leto.ware.LetoWare;
import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.EnumSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.util.Packets;

import java.util.Random;

/**
 * Aim decoy for observers and rotation checks.
 *
 * <p>Two channels, because anti-aims fail when they confuse them:
 *
 * <ul>
 *   <li>{@code Packet} sends the offset in the look packet while the camera
 *       stays where the player is actually aiming. This is the channel a
 *       server-side aim check reads.</li>
 *   <li>{@code Visual} turns the client yaw as well, which is what a spectator
 *       or a screen recording sees. It is off by default because it also turns
 *       the movement direction.</li>
 * </ul>
 *
 * <p>The module stands down while an aura is enabled or while the player is
 * moving or swinging: fighting the aim engine for the outbound rotation is how
 * an anti-aim gets a legit hit rejected.
 */
public class AntiAim extends Module {

    public enum Mode {
        JITTER("jitter"),
        SPIN("spin"),
        PITCH("pitch"),
        RANDOM("random");

        private final String label;

        Mode(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private final EnumSetting<Mode> mode = mode("Mode", "How the aim is offset.", Mode.JITTER);
    private final NumberSetting yawRange = number("Yaw range", "Maximum yaw offset.", 35.0, 2.0, 180.0, 1.0, " deg");
    private final NumberSetting pitchRange = number("Pitch range", "Maximum pitch offset.", 20.0, 0.0, 90.0, 1.0, " deg");
    private final NumberSetting speed = number("Speed", "Spin speed, degrees per tick.", 8.0, 1.0, 60.0, 0.5, " deg");
    private final BoolSetting packet = bool("Packet", "Offset the rotation sent to the server.", true);
    private final BoolSetting visual = bool("Visual", "Turn the camera as well.", false);
    private final BoolSetting idleOnly = bool("Idle only", "Stand down while moving, swinging or fighting.", true);

    private final Random random = new Random();
    private float baseYaw;
    private float basePitch;
    private boolean captured;
    private float offset;
    private long nextRandom;

    public AntiAim() {
        super("AntiAim", "Offsets the aim to break rotation checks.", Category.COMBAT);
    }

    @Override
    public void onEnable() {
        captured = false;
        offset = 0;
    }

    @Override
    public void onDisable() {
        if (captured && mc.player != null) {
            mc.player.setYaw(baseYaw);
            mc.player.setPitch(basePitch);
        }
        captured = false;
    }

    @Override
    public void onTick() {
        if (!inGame()) {
            return;
        }
        if (!captured) {
            baseYaw = mc.player.getYaw();
            basePitch = mc.player.getPitch();
            captured = true;
        }
        if (idleOnly.value() && busy()) {
            restore();
            return;
        }
        float[] aim = currentAim();
        if (visual.value()) {
            mc.player.setYaw(aim[0]);
            mc.player.setPitch(aim[1]);
        }
        if (packet.value()) {
            // Sent after the client tick, so the server sees the decoy while
            // the next interpolation does not drag the camera with it.
            Packets.sendLook(aim[0], aim[1], mc.player.isOnGround());
        }
    }

    /** True when something else owns the rotation this tick. */
    private boolean busy() {
        if (mc.player.input.getMovementInput().lengthSquared() > 1.0E-4f) {
            return true;
        }
        if (mc.player.isUsingItem() || mc.player.handSwinging) {
            return true;
        }
        return LetoWare.get().modules().isEnabled(KillAura.class)
                || LetoWare.get().modules().isEnabled(LegitAura.class)
                || LetoWare.get().modules().isEnabled(TriggerBot.class)
                || LetoWare.get().modules().isEnabled(AutoSpear.class)
                || LetoWare.get().modules().isEnabled(ElytraTarget.class);
    }

    private void restore() {
        if (visual.value()) {
            mc.player.setYaw(baseYaw);
            mc.player.setPitch(basePitch);
        }
    }

    private float[] currentAim() {
        long now = System.currentTimeMillis();
        float yawOffset;
        float pitchOffset;
        switch (mode.get()) {
            case JITTER -> {
                if (now >= nextRandom) {
                    yawOffset = (float) ((random.nextDouble() * 2.0 - 1.0) * yawRange.value());
                    pitchOffset = (float) ((random.nextDouble() * 2.0 - 1.0) * pitchRange.value());
                    offset = yawOffset;
                    nextRandom = now + 80L + random.nextInt(140);
                }
                yawOffset = offset;
                pitchOffset = (float) Math.sin(now / 220.0) * (float) pitchRange.value() * 0.4f;
            }
            case SPIN -> {
                yawOffset = (now % 3600L) / 3600f * 360f * (float) speed.value() * 0.1f;
                yawOffset = yawOffset % 360f;
                pitchOffset = (float) Math.sin(now / 500.0) * (float) pitchRange.value();
            }
            case PITCH -> {
                yawOffset = 0;
                pitchOffset = (float) Math.sin(now / 350.0) * (float) pitchRange.value();
            }
            default -> {
                float targetYaw = (float) ((random.nextDouble() * 2.0 - 1.0) * yawRange.value());
                float targetPitch = (float) ((random.nextDouble() * 2.0 - 1.0) * pitchRange.value());
                offset += (targetYaw - offset) * 0.12f;
                yawOffset = offset;
                pitchOffset = targetPitch * 0.35f;
            }
        }
        float yaw = baseYaw + yawOffset;
        float pitch = Math.max(-90f, Math.min(90f, basePitch + pitchOffset));
        return new float[]{yaw, pitch};
    }

    @Override
    public String suffix() {
        return mode.get().toString();
    }
}
