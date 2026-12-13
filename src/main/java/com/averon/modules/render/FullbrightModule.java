package com.averon.modules.render;

import com.averon.core.Category;
import com.averon.core.Module;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

public class FullbrightModule extends Module {
    private boolean addedByUs;

    public FullbrightModule() {
        super("Fullbright", "Maximum brightness (client-side night vision).", Category.RENDER);
    }

    @Override
    public void onTick() {
        var p = mc.player;
        if (p == null) return;
        MobEffectInstance cur = p.getEffect(MobEffects.NIGHT_VISION);
        if (cur == null || (addedByUs && cur.getDuration() < 400)) {
            p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 1200, 0, false, false, false));
            addedByUs = true;
        }
    }

    @Override
    public void onDisable() {
        if (mc.player != null && addedByUs) mc.player.removeEffect(MobEffects.NIGHT_VISION);
        addedByUs = false;
    }
}
