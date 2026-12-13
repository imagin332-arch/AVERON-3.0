package com.averon.util;

import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayDeque;

/** Счётчик кликов: опрос кнопок мыши раз в кадр (вызывает Hud.render). Считает только клики вне экранов. */
public final class Cps {
    private Cps() {}

    private static final ArrayDeque<Long> LEFT = new ArrayDeque<>();
    private static final ArrayDeque<Long> RIGHT = new ArrayDeque<>();
    private static boolean wasL, wasR, downL, downR;

    public static void poll() {
        Minecraft mc = Minecraft.getInstance();
        long win = mc.getWindow().handle();
        boolean open = mc.screen == null;
        boolean l = open && GLFW.glfwGetMouseButton(win, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
        boolean r = open && GLFW.glfwGetMouseButton(win, GLFW.GLFW_MOUSE_BUTTON_RIGHT) == GLFW.GLFW_PRESS;
        long now = System.currentTimeMillis();
        if (l && !wasL) LEFT.addLast(now);
        if (r && !wasR) RIGHT.addLast(now);
        wasL = l;
        wasR = r;
        downL = l;
        downR = r;
        prune(LEFT, now);
        prune(RIGHT, now);
    }

    private static void prune(ArrayDeque<Long> q, long now) {
        while (!q.isEmpty() && now - q.peekFirst() > 1000) q.pollFirst();
    }

    public static int left() { return LEFT.size(); }
    public static int right() { return RIGHT.size(); }
    public static boolean leftDown() { return downL; }
    public static boolean rightDown() { return downR; }
}
