package com.averon.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.Map;

/**
 * Единственная точка контакта с 2D-API Minecraft. Если в новой версии что-то
 * переименуют (fill / text / pose / FontDescription), править нужно только этот файл.
 *
 * Шрифт: assets/averon/font/ui.json (Fira Sans). Если не компилируется строка с
 * FontDescription — замени UI_STYLE на Style.EMPTY (тогда будет обычный шрифт).
 */
public final class Render2D {
    private static final Style UI_STYLE =
            Style.EMPTY.withFont(new FontDescription.Resource(Identifier.fromNamespaceAndPath("averon", "ui")));
    private static final Map<String, Component> CACHE = new HashMap<>();

    private final GuiGraphicsExtractor g;
    private final Font font;
    /** Общая прозрачность вывода (0..1) — для плавного появления HUD. */
    private double ga = 1.0;

    public Render2D(GuiGraphicsExtractor g) {
        this.g = g;
        this.font = Minecraft.getInstance().font;
    }

    private static Component comp(String s) {
        Component c = CACHE.get(s);
        if (c == null) {
            if (CACHE.size() > 1500) CACHE.clear();
            c = Component.literal(s).withStyle(UI_STYLE);
            CACHE.put(s, c);
        }
        return c;
    }

    public void setAlpha(double a) { ga = Math.max(0, Math.min(1, a)); }
    public double getAlpha() { return ga; }

    private int c(int argb) {
        return ga >= 0.999 ? argb : alpha(argb, ga);
    }

    /** Начать блок со сдвигом и масштабом (для HUD-элементов). Закрывать end(). */
    public void begin(double x, double y, float scale) {
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate((float) x, (float) y);
        if (scale != 1f) pose.scale(scale, scale);
    }

    public void end() {
        g.pose().popMatrix();
    }

    /**
     * Иконка предмета 16x16. Если не компилируется — в 26.1.x метод мог называться иначе
     * (renderItem / item). Это единственное место, где HUD рисует предметы.
     */
    public void item(ItemStack stack, int x, int y) {
        if (stack == null || stack.isEmpty() || ga < 0.45) return;
        g.item(stack, x, y);
    }

    // ---------------------------------------------------------------- размеры
    public int width() { return g.guiWidth(); }
    public int height() { return g.guiHeight(); }

    // ---------------------------------------------------------------- цвет
    public static int alpha(int argb, double a) {
        int al = (int) Math.round(((argb >>> 24) & 0xFF) * Math.max(0, Math.min(1, a)));
        return (al << 24) | (argb & 0xFFFFFF);
    }

    public static int lerpColor(int a, int b, double t) {
        t = Math.max(0, Math.min(1, t));
        int aa = (int) (((a >>> 24) & 0xFF) + (((b >>> 24) & 0xFF) - ((a >>> 24) & 0xFF)) * t);
        int ar = (int) (((a >> 16) & 0xFF) + (((b >> 16) & 0xFF) - ((a >> 16) & 0xFF)) * t);
        int ag = (int) (((a >> 8) & 0xFF) + (((b >> 8) & 0xFF) - ((a >> 8) & 0xFF)) * t);
        int ab = (int) ((a & 0xFF) + ((b & 0xFF) - (a & 0xFF)) * t);
        return (aa << 24) | (ar << 16) | (ag << 8) | ab;
    }

    // ---------------------------------------------------------------- фигуры
    public void rect(int x1, int y1, int x2, int y2, int argb) {
        argb = c(argb);
        g.fill(x1, y1, x2, y2, argb);
    }

    public void outline(int x1, int y1, int x2, int y2, int argb) {
        argb = c(argb);
        g.fill(x1, y1, x2, y1 + 1, argb);
        g.fill(x1, y2 - 1, x2, y2, argb);
        g.fill(x1, y1 + 1, x1 + 1, y2 - 1, argb);
        g.fill(x2 - 1, y1 + 1, x2, y2 - 1, argb);
    }

    /** Скруглённый прямоугольник (радиус в пикселях GUI). */
    public void roundRect(int x1, int y1, int x2, int y2, int radius, int argb) {
        argb = c(argb);
        int r = Math.max(0, Math.min(radius, Math.min((x2 - x1) / 2, (y2 - y1) / 2)));
        if (r == 0) {
            g.fill(x1, y1, x2, y2, argb);
            return;
        }
        g.fill(x1, y1 + r, x2, y2 - r, argb);
        for (int i = 0; i < r; i++) {
            double dy = r - i - 0.5;
            int inset = r - (int) Math.round(Math.sqrt(r * r - dy * dy));
            g.fill(x1 + inset, y1 + i, x2 - inset, y1 + i + 1, argb);
            g.fill(x1 + inset, y2 - 1 - i, x2 - inset, y2 - i, argb);
        }
    }

    /** Круг со сглаженным краем и вертикальным градиентом top -> bottom. */
    public void circle(double cx, double cy, double r, int top, int bottom) {
        top = c(top);
        bottom = c(bottom);
        int y0 = (int) Math.floor(cy - r), y1 = (int) Math.ceil(cy + r);
        double span = Math.max(1, y1 - y0);
        for (int y = y0; y < y1; y++) {
            double dy = (y + 0.5) - cy;
            if (Math.abs(dy) >= r) continue;
            double hw = Math.sqrt(r * r - dy * dy);
            int color = lerpColor(top, bottom, (y - y0) / span);
            int core = (int) Math.floor(hw);
            int xs = (int) Math.round(cx);
            g.fill(xs - core, y, xs + core, y + 1, color);
            double edge = hw - core;
            if (edge > 0.05) {
                int ec = alpha(color, edge * 0.9);
                g.fill(xs - core - 1, y, xs - core, y + 1, ec);
                g.fill(xs + core, y, xs + core + 1, y + 1, ec);
            }
        }
    }

    public void circle(double cx, double cy, double r, int color) {
        circle(cx, cy, r, color, color);
    }

    /** Обрезка вывода прямоугольником (для прокрутки). */
    public void scissor(int x1, int y1, int x2, int y2) {
        g.enableScissor(x1, y1, x2, y2);
    }

    public void endScissor() {
        g.disableScissor();
    }

    // ---------------------------------------------------------------- текст
    public void text(String s, int x, int y, int argb) {
        g.text(font, comp(s), x, y, c(argb), false);
    }

    public void text(String s, int x, int y, int argb, boolean shadow) {
        g.text(font, comp(s), x, y, c(argb), shadow);
    }

    public void textCentered(String s, int cx, int y, int argb) {
        text(s, cx - textWidth(s) / 2, y, argb);
    }

    public int textWidth(String s) {
        return font.width(comp(s));
    }

    public int fontHeight() {
        return font.lineHeight;
    }

    // ---------------------------------------------------------------- линия
    /**
     * Гладкая линия: ОДИН повёрнутый прямоугольник вместо сотен квадратиков.
     * Это и убирает "пиксели", и снимает основную нагрузку с трейсеров.
     */
    public void line(double x1, double y1, double x2, double y2, int argb, float thickness) {
        argb = c(argb);
        // обрезка по экрану (Liang–Barsky), чтобы не рисовать гигантские прямоугольники
        double minX = -40, minY = -40, maxX = width() + 40, maxY = height() + 40;
        double dx = x2 - x1, dy = y2 - y1;
        double t0 = 0, t1 = 1;
        double[] p = {-dx, dx, -dy, dy};
        double[] q = {x1 - minX, maxX - x1, y1 - minY, maxY - y1};
        for (int i = 0; i < 4; i++) {
            if (p[i] == 0) {
                if (q[i] < 0) return;
            } else {
                double t = q[i] / p[i];
                if (p[i] < 0) {
                    if (t > t1) return;
                    if (t > t0) t0 = t;
                } else {
                    if (t < t0) return;
                    if (t < t1) t1 = t;
                }
            }
        }
        double ax = x1 + dx * t0, ay = y1 + dy * t0;
        double bx = x1 + dx * t1, by = y1 + dy * t1;
        double len = Math.hypot(bx - ax, by - ay);
        if (len < 0.5) return;

        float th = Math.max(0.5f, thickness);
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate((float) ax, (float) ay);
        pose.rotate((float) Math.atan2(by - ay, bx - ax));
        pose.translate(0f, -th / 2f);
        g.fill(0, 0, (int) Math.ceil(len), Math.max(1, Math.round(th)), argb);
        pose.popMatrix();
    }

    public void line(double x1, double y1, double x2, double y2, int argb, int thickness) {
        line(x1, y1, x2, y2, argb, (float) thickness);
    }
}
