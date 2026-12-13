package com.averon.core;

import com.averon.render.Render2D;
import com.averon.setting.Setting;
import net.minecraft.client.Minecraft;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Базовый класс любого модуля. Наследуйся и переопредели нужные хуки. */
public abstract class Module {
    protected final Minecraft mc = Minecraft.getInstance();

    public final String name;
    public final String description;
    public final Category category;

    private boolean enabled;
    private int key = -1; // GLFW keycode, -1 = не назначена
    private final List<Setting<?>> settings = new ArrayList<>();

    protected Module(String name, String description, Category category) {
        this.name = name;
        this.description = description;
        this.category = category;
    }

    protected <S extends Setting<?>> S add(S setting) {
        settings.add(setting);
        return setting;
    }

    public List<Setting<?>> settings() {
        return Collections.unmodifiableList(settings);
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void toggle() {
        setEnabled(!enabled);
    }

    public void setEnabled(boolean value) {
        if (enabled == value) return;
        enabled = value;
        try {
            if (enabled) onEnable();
            else onDisable();
        } catch (Throwable t) {
            System.err.println("[AVERON] Module " + name + " failed: " + t);
            t.printStackTrace();
        }
    }

    /** true — состояние вкл/выкл сохраняется в конфиге (HUD-элементы). Боевые модули всегда стартуют выключенными. */
    public boolean persistEnabled() {
        return false;
    }

    public int getKey() {
        return key;
    }

    public void setKey(int key) {
        this.key = key;
    }

    /** true, если в мире есть игрок. */
    protected boolean inWorld() {
        return mc.player != null && mc.level != null;
    }

    // ---- хуки ----
    public void onEnable() {}
    public void onDisable() {}
    /** Начало тика клиента (до тика игрока). */
    public void onStartTick() {}
    /** Конец тика клиента. */
    public void onTick() {}
    /** Рисование в HUD (2D). */
    public void onRender2D(Render2D r, float partialTick) {}
    /** Выход из мира / сервера. */
    public void onDisconnect() {}
}
