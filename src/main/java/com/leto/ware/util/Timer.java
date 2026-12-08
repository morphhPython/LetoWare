package com.leto.ware.util;

public final class Timer {

    private long last = System.currentTimeMillis();

    public long elapsed() {
        return System.currentTimeMillis() - last;
    }

    public boolean passed(long ms) {
        return elapsed() >= ms;
    }

    public boolean passed(double ms) {
        return elapsed() >= (long) ms;
    }

    public void reset() {
        last = System.currentTimeMillis();
    }

    public long last() {
        return last;
    }

    /** Returns true and resets when the interval elapsed. */
    public boolean every(long ms) {
        if (passed(ms)) {
            reset();
            return true;
        }
        return false;
    }

    /** Tick-based helper: 50ms per tick on a vanilla server. */
    public static long ticks(double ticks) {
        return (long) (ticks * 50.0);
    }

    /** Seconds as milliseconds, for rate caps expressed per second. */
    public static double seconds(double seconds) {
        return seconds * 1000.0;
    }
}
