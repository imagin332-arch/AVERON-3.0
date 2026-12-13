package com.averon.util;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

public final class MoveUtil {
    private MoveUtil() {}

    public static boolean isMoving() {
        var o = Minecraft.getInstance().options;
        return o.keyUp.isDown() || o.keyDown.isDown() || o.keyLeft.isDown() || o.keyRight.isDown();
    }

    /** Нормализованное направление {x, z} по нажатым WASD и повороту игрока, либо null. */
    public static double[] direction(float yawDegrees) {
        var o = Minecraft.getInstance().options;
        double forward = (o.keyUp.isDown() ? 1 : 0) - (o.keyDown.isDown() ? 1 : 0);
        double strafe = (o.keyLeft.isDown() ? 1 : 0) - (o.keyRight.isDown() ? 1 : 0);
        if (forward == 0 && strafe == 0) return null;
        double len = Math.sqrt(forward * forward + strafe * strafe);
        forward /= len;
        strafe /= len;
        double yaw = Math.toRadians(yawDegrees);
        double sin = Math.sin(yaw), cos = Math.cos(yaw);
        return new double[]{-sin * forward + cos * strafe, cos * forward + sin * strafe};
    }

    public static double[] direction(LocalPlayer p) {
        return direction(p.getYRot());
    }
}
