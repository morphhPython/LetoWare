package com.leto.ware.setting;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Single-choice setting backed by an enum. */
public class EnumSetting<E extends Enum<E>> extends Setting<E> {

    private final List<E> values;

    public EnumSetting(String name, String description, E value) {
        super(name, description, value);
        this.values = new ArrayList<>(Arrays.asList(value.getDeclaringClass().getEnumConstants()));
    }

    public EnumSetting<E> without(E... excluded) {
        values.removeAll(Arrays.asList(excluded));
        if (!values.contains(get())) {
            set(values.get(0));
        }
        return this;
    }

    public List<E> values() {
        return values;
    }

    public boolean is(E e) {
        return get() == e;
    }

    public void cycle(int direction) {
        int index = values.indexOf(get());
        index = (index + direction) % values.size();
        if (index < 0) {
            index = values.size() - 1;
        }
        set(values.get(index));
    }

    @Override
    public String displayValue() {
        String raw = get().name().toLowerCase().replace('_', ' ');
        return Character.toUpperCase(raw.charAt(0)) + raw.substring(1);
    }
}
