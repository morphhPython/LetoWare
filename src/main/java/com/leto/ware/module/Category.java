package com.leto.ware.module;

public enum Category {

    COMBAT("Combat", "Combat"),
    MOVEMENT("Movement", "Movement"),
    RENDER("Render", "Render"),
    SKINS("Skins", "Skins"),
    PLAYER("Player", "Player"),
    WORLD("World", "World"),
    HUD("HUD", "Hud"),
    MISC("Misc", "Misc"),
    EXPLOIT("Exploit", "Exploit");

    private final String label;
    private final String icon;

    Category(String label, String icon) {
        this.label = label;
        this.icon = icon;
    }

    public String label() {
        return label;
    }

    public String icon() {
        return icon;
    }
}
