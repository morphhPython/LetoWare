package com.leto.ware.setting;

public class ColorSetting extends Setting<Integer> {

    public ColorSetting(String name, String description, int argb) {
        super(name, description, argb);
    }

    public int argb() {
        return get();
    }

    @Override
    public String displayValue() {
        return String.format("#%06X", get() & 0xFFFFFF);
    }
}
