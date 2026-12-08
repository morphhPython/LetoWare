package com.leto.ware.setting;

import org.lwjgl.glfw.GLFW;

/** Value container with a visibility predicate so dependent settings can hide. */
public abstract class Setting<T> {

    private final String name;
    private final String description;
    private final T defaultValue;
    protected T value;
    private java.util.function.BooleanSupplier visible = () -> true;

    protected Setting(String name, String description, T defaultValue) {
        this.name = name;
        this.description = description;
        this.defaultValue = defaultValue;
        this.value = defaultValue;
    }

    public String name() {
        return name;
    }

    public String description() {
        return description;
    }

    public T get() {
        return value;
    }

    public void set(T value) {
        this.value = value;
    }

    /** Right-click in the GUI returns one setting to the value it shipped with. */
    public void reset() {
        set(defaultValue);
    }

    public T defaultValue() {
        return defaultValue;
    }

    @SuppressWarnings("unchecked")
    public <S extends Setting<T>> S visibleIf(java.util.function.BooleanSupplier predicate) {
        this.visible = predicate;
        return (S) this;
    }

    public boolean visible() {
        return visible.getAsBoolean();
    }

    public abstract String displayValue();

    /** Called by the GUI's key-capture mode. Default: nothing captureable. */
    public boolean onKey(int key) {
        return false;
    }

    public static String keyName(int key) {
        if (key == GLFW.GLFW_KEY_UNKNOWN) {
            return "NONE";
        }
        String name = GLFW.glfwGetKeyName(key, 0);
        return name == null ? "K" + key : name.toUpperCase();
    }
}
