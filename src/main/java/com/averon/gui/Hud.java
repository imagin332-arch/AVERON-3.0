package com.averon.gui;

import com.averon.config.Config;
import com.averon.core.ModuleManager;
import com.averon.gui.HudLayout.Element;
import com.averon.hud.HudElementModule;
import com.averon.render.Render2D;
import com.averon.util.Cps;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ChatScreen;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/**
 * Отрисовка HUD и редактор. Все элементы — HudElementModule (категория HUD).
 * Редактор открывается вместе с чатом: перетаскивание ЛКМ, ПКМ — сброс элемента,
 * «x» — скрыть, чипы «Скрыто» — вернуть, кнопки 1/2/3 — раскладки, «Сбросить всё».
 */
public final class Hud {
    private Hud() {}

    private static final int SNAP = 4;

    private static Element dragging;
    private static double grabDx, grabDy;
    private static boolean wasLeft, wasRight;
    private static boolean snapV, snapH;
    private static long lastNs = System.nanoTime();

    /** Кнопки редактора, пересчитываются при отрисовке: {x, y, w, h, тип, аргумент}. Тип: 0 сброс, 1 раскладка, 2 вернуть элемент. */
    private static final List<int[]> buttons = new ArrayList<>();
    private static List<HudElementModule> hiddenCache = new ArrayList<>();

    public static void render(GuiGraphicsExtractor graphics, float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;

        Render2D r = new Render2D(graphics);
        ModuleManager mm = ModuleManager.get();
        if (mm == null) return;

        long now = System.nanoTime();
        double dt = Math.min(0.1, (now - lastNs) / 1_000_000_000.0);
        lastNs = now;

        Cps.poll();

        // 1) оверлеи модулей (ESP / Tracers / XRay)
        mm.render2D(r, partialTick);

        boolean editing = mc.screen instanceof ChatScreen;
        int sw = r.width(), sh = r.height();

        // 2) измерение элементов
        List<HudElementModule> hms = mm.hudModules();
        hiddenCache = new ArrayList<>();
        for (HudElementModule hm : hms) {
            Element e = hm.el;
            boolean has = false;
            if (hm.isEnabled()) {
                hm.pt = partialTick;
                try {
                    has = hm.layout(r, editing);
                } catch (Throwable t) {
                    System.err.println("[AVERON] HUD " + hm.name + " layout failed, disabling: " + t);
                    hm.setEnabled(false);
                }
            } else {
                hiddenCache.add(hm);
            }
            hm.stepFade(dt, hm.isEnabled() && has);
            float s = hm.scaleF();
            e.w = Math.max(1, Math.round(hm.contentW() * s));
            e.h = Math.max(1, Math.round(hm.contentH() * s));
            e.visible = hm.isEnabled() && has;
            e.place(sw, sh);
        }

        // 3) ввод редактора
        if (editing) handleInput(mc, r, mm);
        else endDrag();

        // 4) отрисовка
        for (HudElementModule hm : hms) {
            if (hm.fade < 0.02 || hm.contentW() <= 0) continue;
            Element e = hm.el;
            try {
                r.setAlpha(hm.fade);
                r.begin(e.x, e.y, hm.scaleF());
                hm.draw(r);
                r.end();
            } catch (Throwable t) {
                r.setAlpha(1.0);
                System.err.println("[AVERON] HUD " + hm.name + " draw failed, disabling: " + t);
                hm.setEnabled(false);
            }
            r.setAlpha(1.0);
        }

        if (editing) drawEditorOverlay(r, sw, sh);
    }

    // ================================================================ ввод редактора
    private static void handleInput(Minecraft mc, Render2D r, ModuleManager mm) {
        long win = mc.getWindow().handle();
        double[] cx = new double[1], cy = new double[1];
        int[] ww = new int[1], wh = new int[1];
        GLFW.glfwGetCursorPos(win, cx, cy);
        GLFW.glfwGetWindowSize(win, ww, wh);
        if (ww[0] <= 0 || wh[0] <= 0) return;
        double mx = cx[0] * r.width() / ww[0];
        double my = cy[0] * r.height() / wh[0];

        boolean left = GLFW.glfwGetMouseButton(win, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
        boolean right = GLFW.glfwGetMouseButton(win, GLFW.GLFW_MOUSE_BUTTON_RIGHT) == GLFW.GLFW_PRESS;
        boolean leftPressed = left && !wasLeft;
        boolean rightPressed = right && !wasRight;
        wasLeft = left;
        wasRight = right;

        int sw = r.width(), sh = r.height();
        int fh = r.fontHeight();

        if (leftPressed && dragging == null) {
            // кнопки панели
            for (int[] b : buttons) {
                if (mx >= b[0] && mx < b[0] + b[2] && my >= b[1] && my < b[1] + b[3]) {
                    if (b[4] == 0) HudLayout.resetAll();
                    else if (b[4] == 1) HudLayout.switchTo(b[5]);
                    else if (b[4] == 2 && b[5] < hiddenCache.size()) hiddenCache.get(b[5]).setEnabled(true);
                    saveNow();
                    return;
                }
            }
            // «x» у элемента
            for (int i = HudLayout.ALL.size() - 1; i >= 0; i--) {
                Element e = HudLayout.ALL.get(i);
                if (!e.visible) continue;
                int[] c = closeRect(e, fh);
                if (mx >= c[0] && mx < c[0] + c[2] && my >= c[1] && my < c[1] + c[3]) {
                    if (e.onHide != null) e.onHide.run();
                    saveNow();
                    return;
                }
            }
            // захват элемента (верхний — последний)
            for (int i = HudLayout.ALL.size() - 1; i >= 0; i--) {
                Element e = HudLayout.ALL.get(i);
                if (e.contains(mx, my)) {
                    dragging = e;
                    grabDx = mx - e.x;
                    grabDy = my - e.y;
                    break;
                }
            }
        }

        if (rightPressed && dragging == null) {
            for (int i = HudLayout.ALL.size() - 1; i >= 0; i--) {
                Element e = HudLayout.ALL.get(i);
                if (e.contains(mx, my)) {
                    e.reset();
                    e.place(sw, sh);
                    saveNow();
                    break;
                }
            }
        }

        if (dragging != null) {
            if (!left) {
                endDrag();
                return;
            }
            Element e = dragging;
            double nx = Math.max(0, Math.min(mx - grabDx, sw - e.w));
            double ny = Math.max(0, Math.min(my - grabDy, sh - e.h));

            snapV = snapH = false;
            int m = HudLayout.MARGIN;
            if (Math.abs(nx + e.w / 2.0 - sw / 2.0) < SNAP) { nx = sw / 2.0 - e.w / 2.0; snapV = true; }
            else if (Math.abs(nx - m) < SNAP) nx = m;
            else if (Math.abs(nx + e.w - (sw - m)) < SNAP) nx = sw - m - e.w;
            if (Math.abs(ny + e.h / 2.0 - sh / 2.0) < SNAP) { ny = sh / 2.0 - e.h / 2.0; snapH = true; }
            else if (Math.abs(ny - m) < SNAP) ny = m;
            else if (Math.abs(ny + e.h - (sh - m)) < SNAP) ny = sh - m - e.h;

            e.setFromTopLeft(nx, ny, sw, sh);
            e.place(sw, sh);
        }
    }

    private static int[] closeRect(Element e, int fh) {
        int size = fh + 2;
        int cx = e.x + e.w + 2 - size;
        int cy = e.y - size - 2 >= 0 ? e.y - size - 2 : e.y + e.h + 2;
        return new int[]{cx, cy, size, size};
    }

    private static void endDrag() {
        wasLeft = false;
        wasRight = false;
        snapV = snapH = false;
        if (dragging != null) {
            dragging = null;
            saveNow();
        }
    }

    private static void saveNow() {
        ModuleManager mm = ModuleManager.get();
        if (mm != null) Config.save(mm);
    }

    // ================================================================ оверлей редактора
    private static void drawEditorOverlay(Render2D r, int sw, int sh) {
        int fh = r.fontHeight();
        if (snapV) r.rect(sw / 2, 0, sw / 2 + 1, sh, 0x60FFFFFF);
        if (snapH) r.rect(0, sh / 2, sw, sh / 2 + 1, 0x60FFFFFF);

        for (Element e : HudLayout.ALL) {
            if (!e.visible) continue;
            boolean act = e == dragging;
            int col = act ? 0xFFFFFFFF : Theme.HUD_ACCENT;
            r.outline(e.x - 2, e.y - 2, e.x + e.w + 2, e.y + e.h + 2, Render2D.alpha(col, act ? 1.0 : 0.7));
            int[] c = closeRect(e, fh);
            r.rect(c[0], c[1], c[0] + c[2], c[1] + c[3], 0xC0802030);
            r.textCentered("x", c[0] + c[2] / 2, c[1] + 1, 0xFFFFFFFF);
            int ty = e.y - fh - 4 >= 0 ? e.y - fh - 4 : e.y + e.h + 4;
            r.text(e.title, e.x, ty, col);
        }

        // панель сверху по центру
        buttons.clear();
        String hint = "HUD: тащи элементы мышью  •  ПКМ — сбросить  •  x — скрыть";
        int hw = r.textWidth(hint) + 12;
        int y = 2;
        r.rect(sw / 2 - hw / 2, y, sw / 2 + hw / 2, y + fh + 4, 0xA0000000);
        r.text(hint, sw / 2 - hw / 2 + 6, y + 2, 0xFFFFFFFF);
        y += fh + 7;

        // ряд: раскладки + сброс
        String lbl = "Раскладка:";
        String reset = "Сбросить всё";
        int bh = fh + 4;
        int sq = bh + 4;
        int rw = r.textWidth(reset) + 12;
        int total = r.textWidth(lbl) + 6 + HudLayout.SLOTS * (sq + 3) + 6 + rw;
        int x = sw / 2 - total / 2;
        r.text(lbl, x, y + 2, 0xFFFFFFFF);
        x += r.textWidth(lbl) + 6;
        for (int i = 0; i < HudLayout.SLOTS; i++) {
            boolean on = i == HudLayout.active;
            r.rect(x, y, x + sq, y + bh, on ? Render2D.alpha(Theme.HUD_ACCENT, 0.85) : 0xA0000000);
            r.outline(x, y, x + sq, y + bh, Theme.HUD_ACCENT);
            r.textCentered(String.valueOf(i + 1), x + sq / 2, y + 2, on ? 0xFF101018 : 0xFFFFFFFF);
            buttons.add(new int[]{x, y, sq, bh, 1, i});
            x += sq + 3;
        }
        x += 6;
        r.rect(x, y, x + rw, y + bh, 0xA0000000);
        r.outline(x, y, x + rw, y + bh, Theme.HUD_ACCENT);
        r.text(reset, x + 6, y + 2, 0xFFFFFFFF);
        buttons.add(new int[]{x, y, rw, bh, 0, 0});
        y += bh + 4;

        // ряд: скрытые элементы (клик — вернуть)
        if (!hiddenCache.isEmpty()) {
            String hl = "Скрыто:";
            int cxp = 6;
            int rowY = y;
            r.text(hl, cxp, rowY + 2, 0xFFAAAAAA);
            cxp += r.textWidth(hl) + 6;
            for (int i = 0; i < hiddenCache.size(); i++) {
                String n = hiddenCache.get(i).name;
                int cwid = r.textWidth(n) + 10;
                if (cxp + cwid > sw - 6) {
                    cxp = 6;
                    rowY += bh + 3;
                }
                r.rect(cxp, rowY, cxp + cwid, rowY + bh, 0xA0000000);
                r.outline(cxp, rowY, cxp + cwid, rowY + bh, 0xFF666677);
                r.text(n, cxp + 5, rowY + 2, 0xFFDDDDDD);
                buttons.add(new int[]{cxp, rowY, cwid, bh, 2, i});
                cxp += cwid + 3;
            }
        }
    }
}
