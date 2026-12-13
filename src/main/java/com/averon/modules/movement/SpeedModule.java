package com.averon.modules.movement;

import com.averon.core.Category;
import com.averon.core.Module;
import com.averon.setting.BoolSetting;
import com.averon.setting.NumberSetting;
import com.averon.util.MoveUtil;
import net.minecraft.world.phys.Vec3;

public class SpeedModule extends Module {
    private final NumberSetting speed = add(new NumberSetting("Speed", 0.30, 0.10, 1.5, 0.01));
    private final BoolSetting groundOnly = add(new BoolSetting("Ground only", false));

    public SpeedModule() {
        super("Speed", "Sets horizontal movement speed.", Category.MOVEMENT);
    }

    @Override
    public void onTick() {
        var p = mc.player;
        if (p == null || p.isShiftKeyDown() || p.isFallFlying()) return;
        if (groundOnly.get() && !p.onGround()) return;
        double[] dir = MoveUtil.direction(p);
        if (dir == null) return;
        Vec3 v = p.getDeltaMovement();
        p.setDeltaMovement(new Vec3(dir[0] * speed.d(), v.y, dir[1] * speed.d()));
    }
}
