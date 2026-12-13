package com.averon.modules.player;

import com.averon.core.Category;
import com.averon.core.Module;
import com.averon.setting.NumberSetting;
import net.minecraft.client.Minecraft;

import java.lang.reflect.Field;

public class FastPlaceModule extends Module {
    private final NumberSetting delay = add(new NumberSetting("Delay (ticks)", 0, 0, 4, 1));
    private Field field;
    private boolean failed;

    public FastPlaceModule() {
        super("FastPlace", "Removes the delay between block placements.", Category.WORLD);
    }

    @Override
    public void onTick() {
        if (failed) return;
        try {
            if (field == null) {
                field = Minecraft.class.getDeclaredField("rightClickDelay");
                field.setAccessible(true);
            }
            if (field.getInt(mc) > delay.i()) field.setInt(mc, delay.i());
        } catch (Throwable t) {
            failed = true;
            System.err.println("[AVERON] FastPlace: cannot access Minecraft.rightClickDelay: " + t);
            setEnabled(false);
        }
    }
}
