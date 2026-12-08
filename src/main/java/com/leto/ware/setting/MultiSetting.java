package com.leto.ware.setting;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/** Multi-choice setting. Used for target filters and feature toggles. */
public class MultiSetting<E extends Enum<E>> extends Setting<Set<E>> {

    private final E[] constants;

    public MultiSetting(String name, String description, E... defaults) {
        super(name, description, EnumSet.copyOf(java.util.Arrays.asList(defaults)));
        this.constants = defaults[0].getDeclaringClass().getEnumConstants();
    }

    public boolean has(E e) {
        return get().contains(e);
    }

    public void toggle(E e) {
        Set<E> current = EnumSet.copyOf(get());
        if (!current.remove(e)) {
            current.add(e);
        }
        set(current);
    }

    public E[] constants() {
        return constants;
    }

    @Override
    public String displayValue() {
        if (get().isEmpty()) {
            return "None";
        }
        if (get().size() == constants.length) {
            return "All";
        }
        StringBuilder sb = new StringBuilder();
        for (E e : get()) {
            if (sb.length() > 0) {
                sb.append(", ");
            }
            String raw = e.name().toLowerCase().replace('_', ' ');
            sb.append(Character.toUpperCase(raw.charAt(0))).append(raw.substring(1));
        }
        return sb.toString();
    }

    public Set<E> immutable() {
        return Collections.unmodifiableSet(get());
    }
}
