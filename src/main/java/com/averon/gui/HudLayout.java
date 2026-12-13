package com.averon.gui;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Расположение перетаскиваемых элементов HUD. Элементы регистрируются сами (HudElementModule).
 * Позиция хранится в долях экрана (0..1): не ломается при смене разрешения / GUI scale.
 * Есть SLOTS сохранённых раскладок; переключаются в редакторе (открой чат).
 */
public final class HudLayout {
    private HudLayout() {}

    /** Отступ от краёв экрана, px GUI. */
    public static final int MARGIN = 2;
    public static final int SLOTS = 3;

    public static final class Element {
        public final String id;
        public final String title;
        /** true — опорная точка по X это ПРАВЫЙ край (список растёт влево). */
        public final boolean alignRight;
        public final double defX, defY;
        /** Вызывается кнопкой «x» в редакторе (скрыть элемент). */
        public Runnable onHide;

        public double fx, fy;
        // вычисляется каждый кадр (уже с учётом масштаба)
        public int x, y, w, h;
        public boolean visible;

        public Element(String id, String title, boolean alignRight, double defX, double defY) {
            this.id = id;
            this.title = title;
            this.alignRight = alignRight;
            this.defX = defX;
            this.defY = defY;
            this.fx = defX;
            this.fy = defY;
        }

        public void reset() {
            fx = defX;
            fy = defY;
        }

        public boolean contains(double mx, double my) {
            return visible && mx >= x && mx < x + w && my >= y && my < y + h;
        }

        /** Пересчитать x/y из долей для экрана sw x sh (w/h уже заданы). */
        public void place(int sw, int sh) {
            double refX = MARGIN + fx * Math.max(1, sw - 2 * MARGIN);
            double px = alignRight ? refX - w : refX;
            double py = MARGIN + fy * Math.max(1, sh - 2 * MARGIN);
            x = (int) Math.round(Math.max(0, Math.min(px, Math.max(0, sw - w - MARGIN))));
            y = (int) Math.round(Math.max(0, Math.min(py, Math.max(0, sh - h - MARGIN))));
        }

        /** Запомнить позицию левого верхнего угла (nx, ny) в долях. */
        public void setFromTopLeft(double nx, double ny, int sw, int sh) {
            double refX = alignRight ? nx + w : nx;
            fx = clamp01((refX - MARGIN) / Math.max(1, sw - 2 * MARGIN));
            fy = clamp01((ny - MARGIN) / Math.max(1, sh - 2 * MARGIN));
        }
    }

    /** Порядок = порядок отрисовки; верхний (последний) элемент ловит клик первым. */
    public static final List<Element> ALL = new ArrayList<>();

    private static final List<Map<String, double[]>> STORE = new ArrayList<>();
    public static int active = 0;

    static {
        for (int i = 0; i < SLOTS; i++) STORE.add(new HashMap<>());
    }

    public static void register(Element e) {
        if (!ALL.contains(e)) ALL.add(e);
    }

    public static void resetAll() {
        for (Element e : ALL) e.reset();
    }

    // ---------------------------------------------------------------- раскладки
    private static void saveCurrent() {
        Map<String, double[]> m = STORE.get(active);
        for (Element e : ALL) m.put(e.id, new double[]{e.fx, e.fy});
    }

    private static void applyActive() {
        Map<String, double[]> m = STORE.get(active);
        for (Element e : ALL) {
            double[] v = m.get(e.id);
            if (v != null) {
                e.fx = clamp01(v[0]);
                e.fy = clamp01(v[1]);
            } else {
                e.reset();
            }
        }
    }

    public static void switchTo(int slot) {
        if (slot < 0 || slot >= SLOTS || slot == active) return;
        saveCurrent();
        active = slot;
        applyActive();
    }

    private static double clamp01(double v) {
        return Math.max(0, Math.min(1, v));
    }

    // ---------------------------------------------------------------- конфиг
    public static JsonObject save() {
        saveCurrent();
        JsonObject o = new JsonObject();
        o.addProperty("active", active);
        JsonArray arr = new JsonArray();
        for (int i = 0; i < SLOTS; i++) {
            JsonObject s = new JsonObject();
            for (Map.Entry<String, double[]> en : STORE.get(i).entrySet()) {
                JsonObject p = new JsonObject();
                p.addProperty("x", en.getValue()[0]);
                p.addProperty("y", en.getValue()[1]);
                s.add(en.getKey(), p);
            }
            arr.add(s);
        }
        o.add("layouts", arr);
        return o;
    }

    public static void load(JsonObject o) {
        if (o == null) return;
        for (Map<String, double[]> m : STORE) m.clear();
        if (o.has("layouts") && o.get("layouts").isJsonArray()) {
            JsonArray arr = o.getAsJsonArray("layouts");
            for (int i = 0; i < SLOTS && i < arr.size(); i++) {
                if (arr.get(i).isJsonObject()) readSlot(arr.get(i).getAsJsonObject(), STORE.get(i));
            }
            if (o.has("active")) active = Math.max(0, Math.min(SLOTS - 1, o.get("active").getAsInt()));
        } else {
            // формат 0.2.1: id элементов лежат прямо в __hud
            readSlot(o, STORE.get(0));
            active = 0;
        }
        applyActive();
    }

    private static void readSlot(JsonObject s, Map<String, double[]> into) {
        for (Map.Entry<String, JsonElement> en : s.entrySet()) {
            if (!en.getValue().isJsonObject()) continue;
            JsonObject p = en.getValue().getAsJsonObject();
            if (p.has("x") && p.has("y")) {
                into.put(en.getKey(), new double[]{p.get("x").getAsDouble(), p.get("y").getAsDouble()});
            }
        }
    }
}
