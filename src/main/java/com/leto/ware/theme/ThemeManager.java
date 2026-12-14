package com.leto.ware.theme;

import com.leto.ware.LetoWare;

import java.util.ArrayList;
import java.util.List;

public final class ThemeManager {

    private final List<Palette> presets = new ArrayList<>();
    private Palette current;
    private int accentOverride = 0;
    private boolean customAccent;

    public void init() {
        // Twelve families, two shades each - enough that every setup finds a
        // match without the picker turning into a wall of near-identical greens.
        presets.add(Palette.of("Emerald", 0x2FD97A));
        presets.add(Palette.of("Jade", 0x35C9A0));
        presets.add(Palette.of("Forest", 0x1E8F52));
        presets.add(Palette.of("Moss", 0x7FA650));
        presets.add(Palette.of("Lime", 0xA8E05F));
        presets.add(Palette.of("Cyan", 0x35E3E3));
        presets.add(Palette.of("Ocean", 0x2FA8D9));
        presets.add(Palette.of("Ice", 0x8FD8FF));
        presets.add(Palette.of("Midnight", 0x6E7BFF));
        presets.add(Palette.of("Cobalt", 0x3D6BFF));
        presets.add(Palette.of("Violet", 0xA463F3));
        presets.add(Palette.of("Orchid", 0xD46BF0));
        presets.add(Palette.of("Magenta", 0xE546C4));
        presets.add(Palette.of("Rose", 0xF0709A));
        presets.add(Palette.of("Blood", 0xE0433F));
        presets.add(Palette.of("Rust", 0xC4562A));
        presets.add(Palette.of("Amber", 0xE8A33D));
        presets.add(Palette.of("Gold", 0xFFD166));
        presets.add(Palette.of("Sand", 0xC9B08A));
        presets.add(Palette.of("Arctic", 0xD7E3EC));
        presets.add(Palette.of("Mono", 0xBFC7C2));
        presets.add(Palette.of("Steel", 0x7C8FA6));
        presets.add(Palette.of("Void", 0x8B7BD8));
        presets.add(Palette.of("Toxic", 0xB6FF3F));
        current = presets.get(0);
    }

    public Palette current() {
        if (customAccent) {
            return current.withAccent(accentOverride);
        }
        return current;
    }

    public List<Palette> presets() {
        return presets;
    }

    public Palette byName(String name) {
        for (Palette palette : presets) {
            if (palette.name().equalsIgnoreCase(name)) {
                return palette;
            }
        }
        return presets.get(0);
    }

    public void select(Palette palette) {
        this.current = palette;
        LetoWare.get().config().markDirty();
    }

    public void next() {
        int index = presets.indexOf(current);
        select(presets.get((index + 1) % presets.size()));
    }

    public int accent() {
        return current().accent();
    }

    public int accent(float alpha) {
        return current().alpha(current().accent(), (int) (alpha * 255));
    }

    public boolean customAccent() {
        return customAccent;
    }

    public int accentOverride() {
        return accentOverride;
    }

    public void setCustomAccent(int argb) {
        this.customAccent = true;
        this.accentOverride = argb;
        LetoWare.get().config().markDirty();
    }

    public void clearCustomAccent() {
        this.customAccent = false;
        LetoWare.get().config().markDirty();
    }
}
