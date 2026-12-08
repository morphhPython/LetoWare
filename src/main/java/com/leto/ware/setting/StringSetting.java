package com.leto.ware.setting;

public class StringSetting extends Setting<String> {

    public StringSetting(String name, String description, String value) {
        super(name, description, value);
    }

    @Override
    public String displayValue() {
        return get();
    }
}
