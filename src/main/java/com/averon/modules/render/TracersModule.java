package com.averon.modules.render;

import com.averon.core.Category;
import com.averon.core.Module;
import com.averon.render.Projector;
import com.averon.render.Render2D;
import com.averon.setting.BoolSetting;
import com.averon.setting.ModeSetting;
import com.averon.setting.NumberSetting;
import com.averon.util.EntityUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

/**
 * Трейсеры: каждая линия — один повёрнутый прямоугольник (без пикселей и без лагов).
 * Сущности берутся из общего кэша, число линий ограничено настройкой.
 */
public class TracersModule extends Module {
    private final NumberSetting range = add(new NumberSetting("Range", 64, 8, 128, 1));
    private final NumberSetting thickness = add(new NumberSetting("Thickness", 1.0, 0.5, 3.0, 0.5));
    private final NumberSetting maxTargets = add(new NumberSetting("Max targets", 24, 4, 64, 1));
    private final ModeSetting origin = add(new ModeSetting("Origin", "Bottom", "Bottom", "Center", "Crosshair"));
    private final ModeSetting target = add(new ModeSetting("Target point", "Center", "Feet", "Center", "Head"));
    private final BoolSetting fade = add(new BoolSetting("Distance fade", true));
    private final BoolSetting players = add(new BoolSetting("Players", true));
    private final BoolSetting hostile = add(new BoolSetting("Hostile", true));
    private final BoolSetting passive = add(new BoolSetting("Passive", false));

    private final double[] p = new double[2];

    public TracersModule() {
        super("Tracers", "Smooth lines from the screen to entities.", Category.RENDER);
    }

    @Override
    public void onRender2D(Render2D r, float pt) {
        if (!Projector.begin(pt, r.width(), r.height())) return;
        double ox = r.width() / 2.0;
        double oy = origin.is("Bottom") ? r.height() : r.height() / 2.0;
        double rng = range.d();
        int limit = maxTargets.i();
        int drawn = 0;

        for (Entity e : EntityUtil.nearby(rng)) {
            if (drawn >= limit) break;
            if (!EntityUtil.valid(e, players.get(), hostile.get(), passive.get())) continue;
            double x = Mth.lerp(pt, e.xo, e.getX());
            double y = Mth.lerp(pt, e.yo, e.getY());
            double z = Mth.lerp(pt, e.zo, e.getZ());
            if (target.is("Center")) y += e.getBbHeight() / 2.0;
            else if (target.is("Head")) y += e.getEyeHeight();
            if (!Projector.project(x, y, z, p)) continue;

            int color = EspModule.colorFor(e);
            if (fade.get()) {
                double d = Math.sqrt(mc.player.distanceToSqr(e));
                color = Render2D.alpha(color, 1.0 - 0.6 * Mth.clamp(d / rng, 0.0, 1.0));
            }
            r.line(ox, oy, p[0], p[1], color, thickness.f());
            drawn++;
        }
    }
}
