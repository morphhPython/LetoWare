package com.leto.ware.modules.misc;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;

/**
 * Guards the packet pipeline: oversized packets, particle bombs and book
 * exploits are dropped before they reach the client decoder.
 */
public class AntiCrash extends Module {

    private static AntiCrash instance;

    private final NumberSetting maxPacket = number("Max packet", "Drop packets larger than this in KB.", 512, 32, 4096, 32, "kb");
    private final NumberSetting maxParticles = number("Particles", "Maximum particle packets per tick.", 64, 4, 512, 4);
    private final NumberSetting maxEntities = number("Entities", "Maximum entities per packet.", 256, 16, 2048, 16);

    private final BoolSetting particleBomb = bool("Particle bomb", "Drop particle floods.", true);
    private final BoolSetting bookExploit = bool("Book exploit", "Drop oversized written books.", true);
    private final BoolSetting chunkBan = bool("Chunk ban", "Drop bad chunk packets.", true);
    private final BoolSetting log = bool("Log", "Print dropped packet types.", false);

    private int particlesThisTick;

    public AntiCrash() {
        super("AntiCrash", "Drops malicious packets before decoding.", Category.MISC);
        instance = this;
    }

    public static AntiCrash get() {
        return instance;
    }

    public boolean shouldDrop(String packetName, int sizeBytes) {
        if (!enabled()) {
            return false;
        }
        if (sizeBytes > maxPacket.value() * 1024) {
            return true;
        }
        if (particleBomb.value() && packetName.contains("Particle")) {
            particlesThisTick++;
            return particlesThisTick > maxParticles.intValue();
        }
        if (bookExploit.value() && packetName.contains("Book") && sizeBytes > 32 * 1024) {
            return true;
        }
        if (chunkBan.value() && packetName.contains("ChunkData") && sizeBytes > 2 * 1024 * 1024) {
            return true;
        }
        return false;
    }

    @Override
    public void onTick() {
        particlesThisTick = 0;
    }

    @Override
    public String suffix() {
        return "guard";
    }
}
