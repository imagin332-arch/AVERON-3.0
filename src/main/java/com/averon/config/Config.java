package com.averon.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.averon.core.Module;
import com.averon.core.ModuleManager;
import com.averon.gui.HudLayout;
import com.averon.gui.Theme;
import com.averon.setting.Setting;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;

public final class Config {
    private Config() {}

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve("averon.json");
    }

    public static void save(ModuleManager mm) {
        try {
            JsonObject root = new JsonObject();
            root.addProperty("__theme", Theme.mode);
            root.add("__hud", HudLayout.save());
            for (Module m : mm.all()) {
                JsonObject o = new JsonObject();
                o.addProperty("key", m.getKey());
                if (m.persistEnabled()) o.addProperty("enabled", m.isEnabled());
                JsonObject s = new JsonObject();
                for (Setting<?> setting : m.settings()) s.add(setting.name, setting.save());
                o.add("settings", s);
                root.add(m.name, o);
            }
            Files.writeString(path(), GSON.toJson(root));
        } catch (Exception e) {
            System.err.println("[AVERON] Config save failed: " + e);
        }
    }

    public static void load(ModuleManager mm) {
        Path p = path();
        if (!Files.exists(p)) return;
        try {
            JsonObject root = JsonParser.parseString(Files.readString(p)).getAsJsonObject();
            if (root.has("__theme")) Theme.apply(root.get("__theme").getAsInt());
            if (root.has("__hud") && root.get("__hud").isJsonObject()) HudLayout.load(root.getAsJsonObject("__hud"));
            for (Module m : mm.all()) {
                if (!root.has(m.name)) continue;
                JsonObject o = root.getAsJsonObject(m.name);
                if (o.has("key")) m.setKey(o.get("key").getAsInt());
                if (m.persistEnabled() && o.has("enabled")) m.setEnabled(o.get("enabled").getAsBoolean());
                if (o.has("settings")) {
                    JsonObject s = o.getAsJsonObject("settings");
                    for (Setting<?> setting : m.settings()) {
                        if (s.has(setting.name)) setting.load(s.get(setting.name));
                    }
                }
            }
        } catch (Exception e) {
            System.err.println("[AVERON] Config load failed: " + e);
        }
    }
}
