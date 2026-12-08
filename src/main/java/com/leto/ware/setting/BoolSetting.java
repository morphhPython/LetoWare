package com.leto.ware.setting;

public class BoolSetting extends Setting<Boolean> {

    public BoolSetting(String name, String description, boolean value) {
        super(name, description, value);
    }

    public boolean value() {
        return get();
    }

    public void toggle() {
        set(!get());
    }

    @Override
    public String displayValue() {
        return get() ? "true" : "false";
    }
}
