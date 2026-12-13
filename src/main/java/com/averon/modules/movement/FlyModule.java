package com.averon.modules.movement;

import com.averon.core.Category;
import com.averon.core.Module;
import com.averon.setting.ModeSetting;
import com.averon.setting.NumberSetting;
import com.averon.util.MoveUtil;
import net.minecraft.world.phys.Vec3;

public class FlyModule extends Module {
    private final ModeSetting mode = add(new ModeSetting("Mode", "Abilities", "Abilities", "Velocity"));
    private final NumberSetting speed = add(new NumberSetting("Speed", 0.10, 0.02, 1.0, 0.01));
    private final NumberSetting vertical = add(new NumberSetting("Vertical speed", 0.4, 0.1, 1.5, 0.05));

    public FlyModule() {
        super("Fly", "Creative-style flight (Abilities) or velocity flight.", Category.MOVEMENT);
    }

    @Override
    public void onTick() {
        var p = mc.player;
        if (p == null) return;

        if (mode.is("Abilities")) {
            p.getAbilities().mayfly = true;
            p.getAbilities().flying = true;
            p.getAbilities().setFlyingSpeed(speed.f());
        } else {
            double[] dir = MoveUtil.direction(p);
            double vy = 0;
            if (mc.options.keyJump.isDown()) vy += vertical.d();
            if (mc.options.keyShift.isDown()) vy -= vertical.d();
            double s = speed.d() * 5.0; // Velocity-режим: примерно blocks/tick
            double vx = dir == null ? 0 : dir[0] * s;
            double vz = dir == null ? 0 : dir[1] * s;
            p.setDeltaMovement(new Vec3(vx, vy, vz));
        }
    }

    @Override
    public void onDisable() {
        var p = mc.player;
        if (p == null) return;
        if (!p.isCreative() && !p.isSpectator()) {
            p.getAbilities().mayfly = false;
            p.getAbilities().flying = false;
        }
        p.getAbilities().setFlyingSpeed(0.05f);
    }
}
