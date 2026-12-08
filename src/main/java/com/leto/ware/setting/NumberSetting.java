package com.leto.ware.setting;

/** Double slider rounded to the configured step. */
public class NumberSetting extends Setting<Double> {

    private final double min;
    private final double max;
    private final double step;
    private final String suffix;

    public NumberSetting(String name, String description, double value, double min, double max, double step) {
        this(name, description, value, min, max, step, "");
    }

    public NumberSetting(String name, String description, double value, double min, double max, double step, String suffix) {
        super(name, description, clamp(value, min, max, step));
        this.min = min;
        this.max = max;
        this.step = step;
        this.suffix = suffix;
    }

    private static double clamp(double v, double min, double max, double step) {
        double c = Math.max(min, Math.min(max, v));
        return step <= 0 ? c : Math.round(c / step) * step;
    }

    public double value() {
        return get();
    }

    public float floatValue() {
        return (float) (double) get();
    }

    public int intValue() {
        return (int) Math.round(get());
    }

    @Override
    public void set(Double value) {
        super.set(clamp(value, min, max, step));
    }

    public double min() {
        return min;
    }

    public double max() {
        return max;
    }

    public String suffix() {
        return suffix;
    }

    public double fraction() {
        return (get() - min) / (max - min);
    }

    @Override
    public String displayValue() {
        String v = step >= 1 ? String.valueOf(intValue()) : String.format("%.2f", get());
        return v + suffix;
    }
}
