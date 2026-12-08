package com.leto.ware.modules.combat;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Backtrack keeps a short position history per target and hands the oldest
 * sample inside the window back to KillAura's aim engine.
 *
 * It is a data provider, not a rotation source. The old version sent its own
 * LookAndOnGround packet every tick, which put two competing rotation streams
 * on the wire and produced the exact jitter pattern rotation checks look for.
 * The rewind point goes through AimEngine.tickAt instead, so one stream owns
 * the look packet.
 */
public class Backtrack extends Module {

    private record Sample(Vec3d pos, long time) {
    }

    private static Backtrack instance;

    private final com.leto.ware.setting.MultiSetting<Target> targets =
            multi("Targets", "Entities to track.", Target.PLAYERS);
    private final NumberSetting window = number("Window", "Rewind window in milliseconds.", 200, 50, 800, 10, "ms");
    private final NumberSetting range = number("Range", "Only track targets this close.", 6.0, 2.0, 8.0, 0.1);
    private final NumberSetting interval = number("Interval", "Sample interval.", 40, 10, 200, 5, "ms");
    private final BoolSetting onlyKillAura = bool("KillAura only", "Active only with KillAura.", true);

    private final Map<UUID, ArrayDeque<Sample>> history = new HashMap<>();
    private final com.leto.ware.util.Timer sampleTimer = new com.leto.ware.util.Timer();

    public Backtrack() {
        super("Backtrack", "Latency rewind aiming.", Category.COMBAT);
        instance = this;
    }

    /** Rewind point for the current target, or null when there is no usable sample. */
    public static Vec3d rewindFor(LivingEntity entity) {
        Backtrack module = instance;
        if (module == null || !module.enabled() || entity == null) {
            return null;
        }
        ArrayDeque<Sample> queue = module.history.get(entity.getUuid());
        if (queue == null || queue.isEmpty()) {
            return null;
        }
        Sample oldest = queue.peekFirst();
        return oldest.pos().add(0, entity.getHeight() * 0.5, 0);
    }

    @Override
    public void onEnable() {
        history.clear();
        sampleTimer.reset();
    }

    @Override
    public void onDisable() {
        history.clear();
    }

    @Override
    public void onTick() {
        if (!inGame()) {
            return;
        }
        if (onlyKillAura.value() && !com.leto.ware.LetoWare.get().modules().isEnabled(KillAura.class)) {
            history.clear();
            return;
        }
        if (sampleTimer.passed(interval.value())) {
            for (LivingEntity entity : CombatUtil.find(targets, range.value(), 360)) {
                ArrayDeque<Sample> queue = history.computeIfAbsent(entity.getUuid(), k -> new ArrayDeque<>());
                queue.addLast(new Sample(entity.getEntityPos(), System.currentTimeMillis()));
                // Hard ceiling: a stalled window setting must not grow the map
                // without bound on a busy server.
                while (queue.size() > 64) {
                    queue.pollFirst();
                }
            }
            sampleTimer.reset();
        }
        long now = System.currentTimeMillis();
        var iterator = history.entrySet().iterator();
        while (iterator.hasNext()) {
            ArrayDeque<Sample> queue = iterator.next().getValue();
            while (!queue.isEmpty() && now - queue.peekFirst().time() > window.value()) {
                queue.pollFirst();
            }
            if (queue.isEmpty()) {
                iterator.remove();
            }
        }
    }
}
