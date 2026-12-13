package com.averon.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

import java.util.List;

public class ModeSetting extends Setting<String> {
    public final List<String> modes;

    public ModeSetting(String name, String def, String... modes) {
        super(name, def);
        this.modes = List.of(modes);
    }

    public boolean is(String mode) {
        return value.equals(mode);
    }

    public void set(String mode) {
        if (modes.contains(mode)) value = mode;
    }

    public void cycle(int dir) {
        int i = modes.indexOf(value);
        i = Math.floorMod(i + dir, modes.size());
        value = modes.get(i);
    }

    @Override
    public JsonElement save() {
        return new JsonPrimitive(value);
    }

    @Override
    public void load(JsonElement e) {
        if (e != null && e.isJsonPrimitive() && modes.contains(e.getAsString())) value = e.getAsString();
    }
}
