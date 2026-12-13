package com.averon.modules.movement;

import com.averon.core.Category;
import com.averon.core.Module;
import com.averon.setting.NumberSetting;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;

public class NoFallModule extends Module {
    private final NumberSetting threshold = add(new NumberSetting("Fall speed trigger", 0.5, 0.2, 1.5, 0.05));

    public NoFallModule() {
        super("NoFall", "Prevents fall damage (sends on-ground packets).", Category.MOVEMENT);
    }

    @Override
    public void onTick() {
        var p = mc.player;
        var conn = mc.getConnection();
        if (p == null || conn == null) return;
        if (p.isFallFlying() || p.getAbilities().flying) return;
        if (!p.onGround() && p.getDeltaMovement().y < -threshold.d()) {
            conn.send(new ServerboundMovePlayerPacket.StatusOnly(true, p.horizontalCollision));
        }
    }
}
