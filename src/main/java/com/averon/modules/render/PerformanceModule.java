package com.averon.modules.render;

import com.averon.core.Category;
import com.averon.core.Module;
import com.averon.setting.BoolSetting;
import com.averon.setting.NumberSetting;

/**
 * Оптимизация для слабых устройств: снятие лимита FPS / VSync и "лёгкий" режим
 * (меньше дальность прорисовки и дальность сущностей). При выключении модуля
 * возвращает прежние значения настроек видео.
 */
public class PerformanceModule extends Module {
    private final BoolSetting fpsUnlock = add(new BoolSetting("FPS unlock", true));
    private final BoolSetting lowEnd = add(new BoolSetting("Low-end mode", false));
    private final NumberSetting renderDist = add(new NumberSetting("Render distance", 6, 2, 16, 1));
    private final NumberSetting entityDist = add(new NumberSetting("Entity distance", 0.5, 0.5, 2.0, 0.1));

    private boolean saved;
    private int origLimit, origRender;
    private boolean origVsync;
    private double origEntity;

    // последнее применённое состояние (чтобы не дёргать настройки каждый тик)
    private boolean aUnlock, aLow;
    private int aRender;
    private double aEntity;
    private boolean applied;

    public PerformanceModule() {
        super("Performance", "FPS unlock and low-end optimizations for weak PCs.", Category.RENDER);
    }

    @Override
    public void onEnable() {
        applied = false;
    }

    @Override
    public void onTick() {
        boolean unlock = fpsUnlock.get(), low = lowEnd.get();
        int rd = renderDist.i();
        double ed = Math.round(entityDist.d() * 10) / 10.0;
        if (applied && unlock == aUnlock && low == aLow && rd == aRender && ed == aEntity) return;
        apply(unlock, low, rd, ed);
        aUnlock = unlock;
        aLow = low;
        aRender = rd;
        aEntity = ed;
        applied = true;
    }

    private void apply(boolean unlock, boolean low, int rd, double ed) {
        var o = mc.options;
        if (!saved) {
            origLimit = o.framerateLimit().get();
            origVsync = o.enableVsync().get();
            origRender = o.renderDistance().get();
            origEntity = o.entityDistanceScaling().get();
            saved = true;
        }
        if (unlock) {
            o.framerateLimit().set(260); // 260 = без ограничения
            o.enableVsync().set(false);
        } else {
            o.framerateLimit().set(origLimit);
            o.enableVsync().set(origVsync);
        }
        if (low) {
            o.renderDistance().set(rd);
            o.entityDistanceScaling().set(ed);
        } else {
            o.renderDistance().set(origRender);
            o.entityDistanceScaling().set(origEntity);
        }
    }

    @Override
    public void onDisable() {
        if (!saved) return;
        var o = mc.options;
        o.framerateLimit().set(origLimit);
        o.enableVsync().set(origVsync);
        o.renderDistance().set(origRender);
        o.entityDistanceScaling().set(origEntity);
        saved = false;
        applied = false;
    }
}
