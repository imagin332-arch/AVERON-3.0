package com.averon.modules.combat;

import com.averon.core.Category;
import com.averon.core.Module;
import com.averon.setting.BoolSetting;
import com.averon.setting.NumberSetting;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.EntityHitResult;

import java.util.concurrent.ThreadLocalRandom;

public class AutoClickerModule extends Module {
    private final NumberSetting minCps = add(new NumberSetting("Min CPS", 8, 1, 20, 1));
    private final NumberSetting maxCps = add(new NumberSetting("Max CPS", 12, 1, 20, 1));
    private final BoolSetting respectCooldown = add(new BoolSetting("Respect cooldown", true));

    private int ticks;
    private int nextDelay = 2;

    public AutoClickerModule() {
        super("AutoClicker", "Attacks the targeted entity while LMB is held.", Category.COMBAT);
    }

    @Override
    public void onTick() {
        var p = mc.player;
        if (p == null || mc.gameMode == null || mc.screen != null) return;
        ticks++;
        if (!mc.options.keyAttack.isDown()) return;
        if (!(mc.hitResult instanceof EntityHitResult hit)) return;
        if (ticks < nextDelay) return;
        if (respectCooldown.get() && p.getAttackStrengthScale(0.5f) < 0.9f) return;

        mc.gameMode.attack(p, hit.getEntity());
        p.swing(InteractionHand.MAIN_HAND);

        ticks = 0;
        double lo = Math.min(minCps.d(), maxCps.d());
        double hi = Math.max(minCps.d(), maxCps.d());
        double cps = lo == hi ? lo : ThreadLocalRandom.current().nextDouble(lo, hi);
        nextDelay = Math.max(1, (int) Math.round(20.0 / cps));
    }
}
