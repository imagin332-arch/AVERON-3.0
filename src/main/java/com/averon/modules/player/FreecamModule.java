package com.averon.modules.player;

import com.averon.core.Category;
import com.averon.core.Module;
import com.averon.render.Render2D;
import com.averon.setting.BoolSetting;
import com.averon.setting.NumberSetting;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.RemotePlayer;

/**
 * Свободная камера. Камера — клиентский "двойник" (RemotePlayer), настоящий игрок
 * замораживается подменой ввода.
 *
 * Исправление дёрганья: позиция и поворот камеры теперь обновляются КАЖДЫЙ КАДР
 * (а не раз в тик, 20 Гц), с ускорением/торможением и временем кадра (dt),
 * а интерполяция по тикам отключена (xo = x, yRotO = yRot).
 */
public class FreecamModule extends Module {
    private final NumberSetting speed = add(new NumberSetting("Speed", 1.0, 0.1, 5.0, 0.1));
    private final NumberSetting smooth = add(new NumberSetting("Smoothness", 10, 2, 30, 1));
    private final BoolSetting flyLook = add(new BoolSetting("Move along look", true));

    private RemotePlayer camera;
    private ClientInput savedInput;
    private long lastNs;
    private double vx, vy, vz;
    private double cx, cy, cz;

    public FreecamModule() {
        super("Freecam", "Fly the camera around while your body stays put.", Category.PLAYER);
    }

    @Override
    public void onEnable() {
        var p = mc.player;
        if (p == null || mc.level == null) {
            setEnabled(false);
            return;
        }
        camera = new RemotePlayer(mc.level, p.getGameProfile());
        cx = p.getX();
        cy = p.getY();
        cz = p.getZ();
        vx = vy = vz = 0;
        placeCamera(p.getYRot(), p.getXRot());

        try {
            savedInput = p.input;
            p.input = new ClientInput(); // пустой ввод: игрок стоит на месте
        } catch (Throwable t) {
            savedInput = null;
            System.err.println("[AVERON] Freecam input lock failed: " + t);
        }
        lastNs = System.nanoTime();
        mc.setCameraEntity(camera);
    }

    /** Ставит камеру без межтиковой интерполяции: позиция и поворот "как есть". */
    private void placeCamera(float yaw, float pitch) {
        camera.setPos(cx, cy, cz);
        camera.xo = cx;
        camera.yo = cy;
        camera.zo = cz;
        camera.setYRot(yaw);
        camera.setXRot(pitch);
        camera.yRotO = yaw;
        camera.xRotO = pitch;
    }

    /** Вызывается каждый кадр (HUD-хук). */
    @Override
    public void onRender2D(Render2D r, float pt) {
        var p = mc.player;
        if (p == null || camera == null) return;

        long now = System.nanoTime();
        double dt = Math.min(0.1, (now - lastNs) / 1_000_000_000.0);
        lastNs = now;

        float yaw = p.getYRot(), pitch = p.getXRot();
        double yr = Math.toRadians(yaw), pr = Math.toRadians(pitch);
        double cosP = flyLook.get() ? Math.cos(pr) : 1.0;
        double sinP = flyLook.get() ? -Math.sin(pr) : 0.0;

        double forward = (mc.options.keyUp.isDown() ? 1 : 0) - (mc.options.keyDown.isDown() ? 1 : 0);
        double left = (mc.options.keyLeft.isDown() ? 1 : 0) - (mc.options.keyRight.isDown() ? 1 : 0);
        double up = (mc.options.keyJump.isDown() ? 1 : 0) - (mc.options.keyShift.isDown() ? 1 : 0);

        // направление: вперёд по взгляду, вбок по yaw
        double dx = (-Math.sin(yr) * cosP) * forward + Math.cos(yr) * left;
        double dy = sinP * forward + up;
        double dz = (Math.cos(yr) * cosP) * forward + Math.sin(yr) * left;
        double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        double target = 10.0 * speed.d(); // блоков в секунду
        if (len > 1e-6) {
            dx = dx / len * target;
            dy = dy / len * target;
            dz = dz / len * target;
        }

        // плавный разгон / торможение
        double k = 1.0 - Math.exp(-smooth.d() * dt);
        vx += (dx - vx) * k;
        vy += (dy - vy) * k;
        vz += (dz - vz) * k;

        cx += vx * dt;
        cy += vy * dt;
        cz += vz * dt;
        placeCamera(yaw, pitch);
    }

    @Override
    public void onDisable() {
        restore();
    }

    @Override
    public void onDisconnect() {
        restore();
        setEnabled(false);
    }

    private void restore() {
        var p = mc.player;
        if (p != null) {
            if (savedInput != null) p.input = savedInput;
            mc.setCameraEntity(p);
        }
        savedInput = null;
        camera = null;
    }
}
