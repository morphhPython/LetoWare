package com.leto.ware.modules.misc;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;

/**
 * Hold-and-release: outgoing packets are buffered for the configured delay and
 * then flushed in order. The queue lives in ClientConnectionMixin.
 */
public class PingSpoof extends Module {

    private static PingSpoof instance;

    private final NumberSetting delay = number("Delay", "Milliseconds to hold packets.", 200, 0, 2000, 10, "ms");
    private final NumberSetting jitter = number("Jitter", "Random extra delay.", 0, 0, 500, 10, "ms");

    private final BoolSetting positionOnly = bool("Position only", "Hold only movement packets.", true);
    private final BoolSetting flushOnDisable = bool("Flush", "Send everything on disable.", true);
    private final BoolSetting skipKeepAlive = bool("Keep alive", "Never delay keep-alive.", true);

    public PingSpoof() {
        super("PingSpoof", "Artificial latency for packet timing.", Category.MISC);
        instance = this;
    }

    public static long delayMs() {
        if (instance == null || !instance.enabled()) {
            return 0;
        }
        long base = (long) instance.delay.value();
        long jitter = (long) (Math.random() * instance.jitter.value());
        return base + jitter;
    }

    public static boolean positionOnly() {
        return instance != null && instance.enabled() && instance.positionOnly.value();
    }

    public static boolean skipKeepAlive() {
        return instance == null || !instance.enabled() || instance.skipKeepAlive.value();
    }

    @Override
    public String suffix() {
        return Math.round(delay.value()) + "ms";
    }
}
