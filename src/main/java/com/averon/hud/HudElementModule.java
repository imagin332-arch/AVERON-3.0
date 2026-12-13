package com.averon.hud;

import com.averon.core.Category;
import com.averon.core.Module;
import com.averon.gui.HudLayout;
import com.averon.gui.Theme;
import com.averon.render.Render2D;
import com.averon.setting.BoolSetting;
import com.averon.setting.ModeSetting;
import com.averon.setting.NumberSetting;

/**
 * Базовый класс HUD-элемента. Это обычный модуль категории HUD, поэтому:
 *  - вкл/выкл = показать/скрыть элемент (состояние сохраняется в конфиге);
 *  - общие настройки (масштаб, фон, цвет, тень, обводка, рамка, плавность) есть у каждого элемента;
 *  - позиция хранится в HudLayout (перетаскивание в чате).
 *
 * Контракт:
 *  layout(r, preview) — подготовить кэш содержимого и задать cw/ch (в НЕмасштабированных px).
 *                       Вернуть false, если показывать нечего. При false кэш НЕ очищать
 *                       (нужен для плавного исчезновения).
 *  draw(r)            — нарисовать кэш от точки (0,0) размером cw x ch.
 */
public abstract class HudElementModule extends Module {
    protected static final int PAD = 3;

    public final HudLayout.Element el;

    protected final NumberSetting scale = add(new NumberSetting("Scale", 1.0, 0.5, 2.5, 0.05));
    protected final NumberSetting bg = add(new NumberSetting("Background", 55, 0, 100, 5));
    protected final ModeSetting color = add(new ModeSetting("Color", "Accent",
            "Accent", "White", "Red", "Green", "Blue", "Gold", "Violet", "Chroma"));
    protected final BoolSetting shadow = add(new BoolSetting("Shadow", true));
    protected final BoolSetting outline = add(new BoolSetting("Text outline", false));
    protected final BoolSetting border = add(new BoolSetting("Border", false));
    protected final BoolSetting rounded = add(new BoolSetting("Rounded", true));
    protected final BoolSetting animate = add(new BoolSetting("Smooth fade", true));

    protected int cw, ch;
    /** Текущая видимость 0..1 (плавное появление/исчезновение). */
    public double fade;
    /** Partial tick текущего кадра (выставляет Hud перед layout). */
    public float pt;

    protected HudElementModule(String name, String description, String id,
                               boolean alignRight, double defX, double defY, boolean defaultOn) {
        super(name, description, Category.HUD);
        el = new HudLayout.Element(id, name, alignRight, defX, defY);
        el.onHide = () -> setEnabled(false);
        HudLayout.register(el);
        setEnabled(defaultOn);
    }

    @Override
    public boolean persistEnabled() {
        return true;
    }

    public abstract boolean layout(Render2D r, boolean preview);

    public abstract void draw(Render2D r);

    public float scaleF() {
        return scale.f();
    }

    public int contentW() { return cw; }
    public int contentH() { return ch; }

    /** Шаг анимации видимости. */
    public void stepFade(double dt, boolean show) {
        double target = show ? 1.0 : 0.0;
        if (!animate.get()) {
            fade = target;
            return;
        }
        fade += (target - fade) * (1.0 - Math.exp(-14.0 * dt));
        if (Math.abs(target - fade) < 0.01) fade = target;
    }

    // ---------------------------------------------------------------- помощники рисования
    protected int mainColor(int offset) {
        return switch (color.get()) {
            case "White" -> 0xFFFFFFFF;
            case "Red" -> 0xFFFF5566;
            case "Green" -> 0xFF55FF88;
            case "Blue" -> 0xFF55AAFF;
            case "Gold" -> 0xFFFFC857;
            case "Violet" -> 0xFF8C7CFF;
            case "Chroma" -> hsv((float) (((System.currentTimeMillis() / 25.0) + offset * 4.0) % 360.0) / 360f, 0.55f, 1f);
            default -> Theme.HUD_ACCENT;
        };
    }

    protected static int hsv(float h, float s, float v) {
        int i = (int) (h * 6f);
        float f = h * 6f - i, p = v * (1 - s), q = v * (1 - f * s), t = v * (1 - (1 - f) * s);
        float r, g, b;
        switch (((i % 6) + 6) % 6) {
            case 0 -> { r = v; g = t; b = p; }
            case 1 -> { r = q; g = v; b = p; }
            case 2 -> { r = p; g = v; b = t; }
            case 3 -> { r = p; g = q; b = v; }
            case 4 -> { r = t; g = p; b = v; }
            default -> { r = v; g = p; b = q; }
        }
        return 0xFF000000 | ((int) (r * 255) << 16) | ((int) (g * 255) << 8) | (int) (b * 255);
    }

    /** Текст с учётом настроек Shadow / Text outline. */
    protected void text(Render2D r, String s, int x, int y, int argb) {
        if (outline.get()) {
            r.text(s, x - 1, y, 0xFF000000);
            r.text(s, x + 1, y, 0xFF000000);
            r.text(s, x, y - 1, 0xFF000000);
            r.text(s, x, y + 1, 0xFF000000);
        }
        r.text(s, x, y, argb, shadow.get());
    }

    /** Фон + рамка по настройкам Background / Border / Rounded. */
    protected void panel(Render2D r, int w, int h) {
        int a = (int) Math.round(bg.d() * 2.55);
        if (a > 0) {
            int col = a << 24;
            if (rounded.get()) r.roundRect(0, 0, w, h, 3, col);
            else r.rect(0, 0, w, h, col);
        }
        if (border.get()) r.outline(0, 0, w, h, mainColor(0));
    }

    protected static String time(int ticks) {
        int sec = Math.max(0, ticks) / 20;
        return (sec / 60) + ":" + String.format("%02d", sec % 60);
    }

    protected static String roman(int n) {
        return switch (n) {
            case 1 -> "I"; case 2 -> "II"; case 3 -> "III"; case 4 -> "IV"; case 5 -> "V";
            case 6 -> "VI"; case 7 -> "VII"; case 8 -> "VIII"; case 9 -> "IX"; case 10 -> "X";
            default -> String.valueOf(n);
        };
    }
}
