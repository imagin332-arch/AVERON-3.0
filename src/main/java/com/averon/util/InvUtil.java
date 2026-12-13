package com.averon.util;

import net.minecraft.client.Minecraft;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Подсчёт предметов в собственном инвентаре игрока (основные 36 слотов + вторая рука). */
public final class InvUtil {
    private InvUtil() {}

    public static int count(Item item) {
        var p = Minecraft.getInstance().player;
        if (p == null) return 0;
        int n = 0;
        for (int i = 0; i < 36; i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (s.is(item)) n += s.getCount();
        }
        ItemStack off = p.getOffhandItem();
        if (off.is(item)) n += off.getCount();
        return n;
    }

    /** Первый стек этого предмета или новый «пустышка»-стек (для запроса перезарядки). */
    public static ItemStack find(Item item) {
        var p = Minecraft.getInstance().player;
        if (p != null) {
            for (int i = 0; i < 36; i++) {
                ItemStack s = p.getInventory().getItem(i);
                if (s.is(item)) return s;
            }
            if (p.getOffhandItem().is(item)) return p.getOffhandItem();
        }
        return new ItemStack(item);
    }
}
