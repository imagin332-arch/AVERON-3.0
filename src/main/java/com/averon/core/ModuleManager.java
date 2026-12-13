package com.averon.core;

import com.averon.gui.ClickGuiScreen;
import com.averon.hud.HudElementModule;
import com.averon.hud.HudElements;
import com.averon.modules.combat.AutoClickerModule;
import com.averon.modules.combat.KillAuraModule;
import com.averon.modules.combat.ReachModule;
import com.averon.modules.movement.FlyModule;
import com.averon.modules.movement.NoFallModule;
import com.averon.modules.movement.SpeedModule;
import com.averon.modules.movement.SprintModule;
import com.averon.modules.player.AutoToolModule;
import com.averon.modules.player.FastPlaceModule;
import com.averon.modules.player.FreecamModule;
import com.averon.modules.render.EspModule;
import com.averon.modules.render.FullbrightModule;
import com.averon.modules.render.PerformanceModule;
import com.averon.modules.render.TracersModule;
import com.averon.modules.render.XRayModule;
import com.averon.render.Projector;
import com.averon.render.Render2D;
import com.averon.util.EntityUtil;
import com.averon.util.Keys;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class ModuleManager {
    public static final int GUI_KEY = GLFW.GLFW_KEY_RIGHT_SHIFT;
    private static ModuleManager instance;

    private final Minecraft mc = Minecraft.getInstance();
    private final List<Module> modules = new ArrayList<>();
    private final Map<Integer, Boolean> keyState = new HashMap<>();

    public static ModuleManager get() {
        return instance;
    }

    public static ModuleManager init() {
        instance = new ModuleManager();
        instance.registerAll();
        return instance;
    }

    private void registerAll() {
        // Movement
        modules.add(new SprintModule());
        modules.add(new FlyModule());
        modules.add(new SpeedModule());
        modules.add(new NoFallModule());
        // Render
        modules.add(new FullbrightModule());
        modules.add(new EspModule());
        modules.add(new TracersModule());
        modules.add(new XRayModule());
        modules.add(new PerformanceModule());
        // HUD
        modules.addAll(HudElements.createAll());
        // Player
        modules.add(new AutoToolModule());
        modules.add(new FastPlaceModule());
        modules.add(new FreecamModule());
        // Combat
        modules.add(new AutoClickerModule());
        modules.add(new ReachModule());
        modules.add(new KillAuraModule());
    }

    public List<Module> all() {
        return modules;
    }

    public List<HudElementModule> hudModules() {
        List<HudElementModule> out = new ArrayList<>();
        for (Module m : modules) if (m instanceof HudElementModule h) out.add(h);
        return out;
    }

    public List<Module> byCategory(Category c) {
        List<Module> out = new ArrayList<>();
        for (Module m : modules) if (m.category == c) out.add(m);
        return out;
    }

    public void startTick() {
        if (mc.player == null || mc.level == null) return;
        for (Module m : modules) if (m.isEnabled()) safe(m, () -> m.onStartTick());
    }

    public void endTick() {
        pollKeys();
        if (mc.player == null || mc.level == null) {
            EntityUtil.clear();
            return;
        }
        EntityUtil.refresh(); // один скан сущностей за тик для всех модулей
        Projector.tick();     // динамический FOV для точной проекции
        for (Module m : modules) if (m.isEnabled()) safe(m, () -> m.onTick());
    }

    public void render2D(Render2D r, float pt) {
        if (mc.player == null || mc.level == null) return;
        for (Module m : modules) if (m.isEnabled()) safe(m, () -> m.onRender2D(r, pt));
    }

    public void disconnect() {
        for (Module m : modules) {
            if (m.isEnabled()) safe(m, () -> m.onDisconnect());
        }
    }

    private void pollKeys() {
        if (mc.screen != null) return; // 26.2+: mc.gui.screen()
        if (pressedEdge(GUI_KEY)) {
            mc.setScreen(new ClickGuiScreen()); // 26.2+: mc.gui.setScreen(...)
            return;
        }
        for (Module m : modules) {
            int k = m.getKey();
            if (k > 0 && pressedEdge(k)) m.toggle();
        }
    }

    private boolean pressedEdge(int key) {
        boolean down = Keys.isDown(key);
        boolean was = keyState.getOrDefault(key, false);
        keyState.put(key, down);
        return down && !was;
    }

    private static void safe(Module m, Runnable r) {
        try {
            r.run();
        } catch (Throwable t) {
            System.err.println("[AVERON] " + m.name + " crashed, disabling: " + t);
            t.printStackTrace();
            m.setEnabled(false);
        }
    }
}
