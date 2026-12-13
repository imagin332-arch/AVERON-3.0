package com.averon.modules.movement;

import com.averon.core.Category;
import com.averon.core.Module;
import com.averon.setting.BoolSetting;
import com.averon.util.MoveUtil;

public class SprintModule extends Module {
    private final BoolSetting omni = add(new BoolSetting("Omni (all directions)", false));

    public SprintModule() {
        super("Sprint", "Automatic sprinting while moving.", Category.MOVEMENT);
    }

    @Override
    public void onStartTick() {
        var p = mc.player;
        if (p == null) return;
        boolean wants = omni.get() ? MoveUtil.isMoving() : mc.options.keyUp.isDown();
        if (wants && !p.isShiftKeyDown() && !p.isUsingItem() && !p.horizontalCollision
                && p.getFoodData().getFoodLevel() > 6) {
            p.setSprinting(true);
        }
    }
}
