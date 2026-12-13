package com.averon.gui;

import com.averon.render.Render2D;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/**
 * Главное меню: чёрный космос, мерцающие звёзды и большая белая звезда с личиком.
 * Звезда моргает, светится, и от неё разлетаются искры по всему экрану.
 * Кнопки нарисованы вручную (скруглённые), без виджетов Minecraft.
 */
public class AveronTitleScreen extends Screen {
    private static final String[] KEYS = {"menu.singleplayer", "menu.multiplayer", "menu.options", "menu.quit"};
    private static final int[] SPARK_COLORS = {0xFFFFFFFF, 0xFFFFF2B0, 0xFFBFD4FF, 0xFFFFC8E8, 0xFFD8C8FF};
    private static final int FACE = 0xFF1B1830;

    private final long start = System.nanoTime();
    private long last = start;
    private final Random rnd = new Random();

    // фоновые звёзды
    private double[] sx, sy, sPhase, sSpeed;
    private int[] sSize;
    private int starW = -1, starH = -1;

    // искры
    private static final class Spark {
        double x, y, vx, vy, age, life;
        int size, color;
    }

    private final List<Spark> sparks = new ArrayList<>();
    private double spawnAcc;
    private boolean wasBlinking;
    private boolean warmed;

    public AveronTitleScreen() {
        super(Component.literal("AVERON"));
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    // =====================================================================
    // Геометрия
    // =====================================================================
    private double k() {
        return Math.min(1.3, Math.max(0.8, this.height / 270.0));
    }

    private int btnW() { return 190; }
    private int btnH() { return 22; }
    private int btnTop() { return (int) (this.height * 0.52); }

    private int btnX() { return (this.width - btnW()) / 2; }
    private int btnY(int i) { return btnTop() + i * (btnH() + 6); }

    private double starCx() { return this.width / 2.0; }

    private double starBaseCy() {
        double R = 38 * k();
        return Math.max(R + 14, btnTop() - R - 30);
    }

    private void initStars() {
        Random g = new Random(1337);
        int n = Math.max(60, this.width * this.height / 2200);
        sx = new double[n];
        sy = new double[n];
        sPhase = new double[n];
        sSpeed = new double[n];
        sSize = new int[n];
        for (int i = 0; i < n; i++) {
            sx[i] = g.nextDouble() * this.width;
            sy[i] = g.nextDouble() * this.height;
            sPhase[i] = g.nextDouble() * Math.PI * 2;
            sSpeed[i] = 0.8 + g.nextDouble() * 2.2;
            sSize[i] = g.nextDouble() < 0.82 ? 1 : (g.nextDouble() < 0.7 ? 2 : 3);
        }
        starW = this.width;
        starH = this.height;
    }

    // =====================================================================
    // Искры
    // =====================================================================
    private void spawn(double cx, double cy, boolean randomAge) {
        Spark s = new Spark();
        double ang = rnd.nextDouble() * Math.PI * 2;
        double speed = 40 + rnd.nextDouble() * 210;
        s.x = cx;
        s.y = cy;
        s.vx = Math.cos(ang) * speed;
        s.vy = Math.sin(ang) * speed;
        s.life = 2.5 + rnd.nextDouble() * 4.5;
        s.age = randomAge ? rnd.nextDouble() * s.life : 0;
        if (randomAge) {
            s.x += s.vx * s.age;
            s.y += s.vy * s.age;
        }
        s.size = rnd.nextDouble() < 0.7 ? 1 : 2;
        s.color = SPARK_COLORS[rnd.nextInt(SPARK_COLORS.length)];
        sparks.add(s);
    }

    private void updateSparks(double dt, double cx, double cy) {
        if (!warmed) {
            for (int i = 0; i < 140; i++) spawn(cx, cy, true);
            warmed = true;
        }
        spawnAcc += dt * 55;
        while (spawnAcc >= 1 && sparks.size() < 260) {
            spawn(cx, cy, false);
            spawnAcc -= 1;
        }
        for (int i = sparks.size() - 1; i >= 0; i--) {
            Spark s = sparks.get(i);
            s.age += dt;
            s.x += s.vx * dt;
            s.y += s.vy * dt;
            boolean out = s.x < -10 || s.y < -10 || s.x > this.width + 10 || s.y > this.height + 10;
            if (s.age >= s.life || out) sparks.remove(i);
        }
    }

    // =====================================================================
    // Рисование
    // =====================================================================
    private static int withAlpha(int rgb, int a) {
        return (Math.max(0, Math.min(255, a)) << 24) | (rgb & 0xFFFFFF);
    }

    private void drawStar(Render2D r, double cx, double cy, double R, double inner, int color) {
        double[] vx = new double[10], vy = new double[10];
        for (int i = 0; i < 10; i++) {
            double ang = -Math.PI / 2 + i * Math.PI / 5;
            double rad = (i % 2 == 0) ? R : R * inner;
            vx[i] = cx + Math.cos(ang) * rad;
            vy[i] = cy + Math.sin(ang) * rad;
        }
        int yTop = (int) Math.floor(cy - R);
        int yBot = (int) Math.ceil(cy + R);
        double[] xs = new double[10];
        for (int y = yTop; y <= yBot; y++) {
            double yy = y + 0.5;
            int n = 0;
            for (int i = 0; i < 10; i++) {
                int j = (i + 1) % 10;
                double y1 = vy[i], y2 = vy[j];
                if ((y1 <= yy && y2 > yy) || (y2 <= yy && y1 > yy)) {
                    xs[n++] = vx[i] + (yy - y1) / (y2 - y1) * (vx[j] - vx[i]);
                }
            }
            Arrays.sort(xs, 0, n);
            for (int k = 0; k + 1 < n; k += 2) {
                r.rect((int) Math.round(xs[k]), y, (int) Math.round(xs[k + 1]), y + 1, color);
            }
        }
    }

    private void drawSpark(Render2D r, Spark s) {
        double p = s.age / s.life;
        double fade = Math.sin(Math.PI * p);
        double tw = 0.65 + 0.35 * Math.sin(s.age * 9 + s.x);
        int a = (int) (255 * fade * tw);
        if (a < 8) return;
        int col = withAlpha(s.color, a);
        int x = (int) s.x, y = (int) s.y;
        r.rect(x, y, x + s.size, y + s.size, col);
        int arm = s.size + 1 + (int) (2 * tw);
        int soft = withAlpha(s.color, a / 2);
        r.rect(x - arm, y, x + arm + s.size, y + 1, soft);
        r.rect(x, y - arm, x + 1, y + arm + s.size, soft);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partialTick) {
        Render2D r = new Render2D(g);
        if (starW != this.width || starH != this.height) initStars();

        long now = System.nanoTime();
        double dt = Math.min(0.05, (now - last) / 1e9);
        last = now;
        double t = (now - start) / 1e9;

        double k = k();
        double R = 38 * k;
        double cx = starCx();
        double cy = starBaseCy() + Math.sin(t * 1.4) * 3 * k;

        // моргание и вспышка искр
        double ph = t % 4.2;
        boolean blink = ph > 3.9 && ph < 4.08;
        if (blink && !wasBlinking) for (int i = 0; i < 28; i++) spawn(cx, cy, false);
        wasBlinking = blink;

        updateSparks(dt, cx, cy);

        // ---- космос ----
        r.rect(0, 0, this.width, this.height, 0xFF02020A);

        for (int i = 0; i < sx.length; i++) {
            double tw = 0.5 + 0.5 * Math.sin(t * sSpeed[i] + sPhase[i]);
            int a = (int) (70 + 185 * tw);
            int rgb = (i % 7 == 0) ? 0xBFD4FF : (i % 11 == 0 ? 0xFFF2B0 : 0xFFFFFF);
            int x = (int) sx[i], y = (int) sy[i], s = sSize[i];
            r.rect(x, y, x + s, y + s, withAlpha(rgb, a));
            if (s == 3) {
                int c2 = withAlpha(rgb, (int) (a * 0.5));
                r.rect(x - 2, y + 1, x + 5, y + 2, c2);
                r.rect(x + 1, y - 2, x + 2, y + 5, c2);
            }
        }

        // ---- искры ----
        for (Spark s : sparks) drawSpark(r, s);

        // ---- сияние вокруг звезды ----
        double pulse = 1.0 + 0.06 * Math.sin(t * 2.2);
        for (int i = 0; i < 14; i++) {
            double rad = R * (1.05 + i * 0.2) * pulse;
            int a = (int) (22 * (1 - i / 14.0) + 2);
            int rgb = i < 5 ? 0xFFF4D0 : 0xA898FF;
            r.roundRect((int) (cx - rad), (int) (cy - rad), (int) (cx + rad), (int) (cy + rad), (int) rad, withAlpha(rgb, a));
        }

        // лучи-блики
        double flare = R * (2.6 + 0.5 * Math.sin(t * 1.7));
        int len = (int) flare;
        for (int i = 0; i < len; i += 1) {
            double f = 1 - i / (double) len;
            int a = (int) (170 * f * f);
            int c = withAlpha(0xFFFFFF, a);
            int xi = (int) cx, yi = (int) cy;
            r.rect(xi + i, yi - 1, xi + i + 1, yi + 1, c);
            r.rect(xi - i - 1, yi - 1, xi - i, yi + 1, c);
            r.rect(xi - 1, yi + i, xi + 1, yi + i + 1, c);
            r.rect(xi - 1, yi - i - 1, xi + 1, yi - i, c);
        }

        // ---- звезда ----
        drawStar(r, cx, cy + 2 * k, R * 1.07, 0.56, 0xFFBFD4FF); // кайма
        drawStar(r, cx, cy + 2 * k, R, 0.56, 0xFFFFFFFF);
        drawStar(r, cx, cy + 2 * k, R * 0.62, 0.56, 0xFFFFF8E8); // тёплый центр

        // ---- личико ----
        int fx = (int) cx, fy = (int) (cy + 4 * k);
        int ex = (int) Math.round(9 * k);
        int ew = Math.max(3, (int) Math.round(4 * k));
        int eh = Math.max(5, (int) Math.round(8 * k));
        for (int side = -1; side <= 1; side += 2) {
            int x = fx + side * ex;
            if (blink) {
                r.rect(x - ew, fy + 1, x + ew, fy + 3, FACE);
            } else {
                r.roundRect(x - ew, fy - eh / 2, x + ew, fy + eh / 2 + 1, ew, FACE);
                r.rect(x - ew + 1, fy - eh / 2 + 1, x - ew + 3, fy - eh / 2 + 3, 0xFFFFFFFF);
            }
            // щёчки
            int cxk = fx + side * (int) Math.round(16 * k);
            r.roundRect(cxk - 4, fy + (int) (5 * k), cxk + 4, fy + (int) (5 * k) + 4, 2, 0xB0FF8FB1);
        }
        // улыбка
        int my0 = fy + (int) Math.round(6 * k);
        int half = Math.max(4, (int) Math.round(5 * k));
        for (int dx = -half; dx <= half; dx++) {
            int dy = (int) Math.round(dx * dx / (2.5 * k * 1.6));
            r.rect(fx + dx, my0 + dy, fx + dx + 1, my0 + dy + 2, FACE);
        }

        // ---- кнопки ----
        for (int i = 0; i < KEYS.length; i++) {
            int x = btnX(), y = btnY(i), w = btnW(), h = btnH();
            boolean hover = mx >= x && mx < x + w && my >= y && my < y + h;
            r.roundRect(x, y, x + w, y + h, 5, hover ? Theme.TITLE_ACCENT : Theme.TITLE_BORDER);
            r.roundRect(x + 1, y + 1, x + w - 1, y + h - 1, 4, hover ? 0xF03A2E7A : 0xE0121226);
            String label = Component.translatable(KEYS[i]).getString();
            r.textCentered(label, x + w / 2, y + (h - r.fontHeight()) / 2 + 1, hover ? 0xFFFFFFFF : Theme.TITLE_TEXT);
        }

        r.text("AveronClient  |  Right Shift: menu", 6, this.height - 12, withAlpha(0xFFFFFF, 90));
    }

    // =====================================================================
    // Ввод
    // =====================================================================
    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0) {
            double mx = event.x(), my = event.y();
            for (int i = 0; i < KEYS.length; i++) {
                int x = btnX(), y = btnY(i);
                if (mx >= x && mx < x + btnW() && my >= y && my < y + btnH()) {
                    press(i);
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    private void press(int i) {
        Minecraft mc = Minecraft.getInstance();
        switch (i) {
            case 0 -> mc.setScreen(new SelectWorldScreen(this));
            case 1 -> mc.setScreen(new JoinMultiplayerScreen(this));
            case 2 -> mc.setScreen(new OptionsScreen(this, mc.options, false));
            case 3 -> mc.stop();
            default -> {}
        }
    }
}
