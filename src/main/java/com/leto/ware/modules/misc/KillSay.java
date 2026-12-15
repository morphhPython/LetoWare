package com.leto.ware.modules.misc;

import com.leto.ware.LetoWare;
import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.setting.StringSetting;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;

import java.util.Random;

/**
 * Chat line on a kill.
 *
 * <p>Trigger comes from the same two signals KillEffects uses: the attack hook
 * in the interaction manager and the death status byte from the network
 * handler. A health-poll would miss a kill the server removes before its health
 * syncs, and would fire on mobs that despawn.
 *
 * <p>The kill window is four seconds, so a death that follows our swing is
 * ours. Messages are split on {@code |} and picked at random; {@code {name}}
 * becomes the victim, {@code {kills}} the running count.
 */
public class KillSay extends Module {

    private static KillSay instance;

    private final StringSetting message = string("Message",
            "Chat line on kill. {name} victim, {kills} count, | splits variants.",
            "gg {name}|ez|letoware on top");
    private final NumberSetting cooldown = number("Cooldown", "Seconds between lines.", 2, 0, 30, 1, "s");

    private final BoolSetting playersOnly = bool("Players only", "Ignore mobs and animals.", true);
    private final BoolSetting mineOnly = bool("Mine only", "Only when the killing blow was ours.", true);

    private final Random random = new Random();

    private Entity lastAttack;
    private long lastAttackAt;
    private long lastSay;
    private int kills;

    public KillSay() {
        super("KillSay", "Sends a configurable message after a kill.", Category.MISC);
        instance = this;
    }

    /** Called from the interaction manager mixin for every attack we send. */
    public static void onAttack(Entity target) {
        KillSay module = instance;
        if (module == null || target == null) {
            return;
        }
        module.lastAttack = target;
        module.lastAttackAt = System.currentTimeMillis();
    }

    /** Called from the network handler mixin on the death status byte. */
    public static void onDeath(Entity entity) {
        KillSay module = instance;
        if (module == null || !module.enabled() || !module.inGame() || entity == null) {
            return;
        }
        if (!(entity instanceof LivingEntity) || entity == module.mc.player) {
            return;
        }
        if (module.playersOnly.value() && !(entity instanceof PlayerEntity)) {
            return;
        }
        long now = System.currentTimeMillis();
        if (module.mineOnly.value()
                && (module.lastAttack != entity || now - module.lastAttackAt > 4000L)) {
            return;
        }
        if (now - module.lastSay < (long) (module.cooldown.value() * 1000.0)) {
            return;
        }
        module.lastSay = now;
        module.lastAttack = null;
        module.kills++;
        module.say(entity.getName().getString());
    }

    private void say(String victim) {
        String raw = message.get();
        if (raw == null || raw.isBlank() || mc.getNetworkHandler() == null) {
            return;
        }
        String[] variants = raw.split("\\|");
        String line = variants[random.nextInt(variants.length)].trim();
        if (line.isEmpty()) {
            return;
        }
        line = line.replace("{name}", victim).replace("{kills}", String.valueOf(kills));
        if (line.length() > 256) {
            line = line.substring(0, 256);
        }
        mc.getNetworkHandler().sendChatMessage(line);
    }

    @Override
    public void onDisable() {
        lastAttack = null;
    }

    @Override
    public String suffix() {
        return kills == 0 ? "" : String.valueOf(kills);
    }
}
