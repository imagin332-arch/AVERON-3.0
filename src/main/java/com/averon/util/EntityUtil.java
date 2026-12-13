package com.averon.util;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class EntityUtil {
    private EntityUtil() {}

    /** Максимальная дальность кэша. Все модули берут сущности из него, а не сканируют мир сами. */
    public static final double CACHE_RANGE = 128.0;

    private static Method setSharedFlag;
    private static boolean reflectionFailed;

    private static final List<Entity> CACHE = new ArrayList<>(128);

    /** Раз в тик (вызывает ModuleManager): один скан мира вместо десятка. */
    public static void refresh() {
        Minecraft mc = Minecraft.getInstance();
        CACHE.clear();
        if (mc.player == null || mc.level == null) return;
        AABB box = mc.player.getBoundingBox().inflate(CACHE_RANGE);
        for (Entity e : mc.level.getEntities(mc.player, box, x -> x instanceof LivingEntity)) CACHE.add(e);
    }

    public static void clear() {
        CACHE.clear();
    }

    /** Живые сущности в радиусе range (из кэша, без обращения к миру). */
    public static List<Entity> nearby(double range) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || CACHE.isEmpty()) return Collections.emptyList();
        double r2 = range * range;
        List<Entity> out = new ArrayList<>(Math.min(CACHE.size(), 64));
        for (Entity e : CACHE) {
            if (e.isRemoved()) continue;
            if (mc.player.distanceToSqr(e) <= r2) out.add(e);
        }
        return out;
    }

    public static boolean valid(Entity e, boolean players, boolean hostile, boolean passive) {
        Minecraft mc = Minecraft.getInstance();
        if (!(e instanceof LivingEntity) || !e.isAlive() || e == mc.player) return false;
        if (e == mc.getCameraEntity() && e != mc.player) return false;
        if (e.getType() == EntityType.ARMOR_STAND) return false;
        if (e instanceof Player) return players;
        if (e instanceof Enemy) return hostile;
        return passive;
    }

    /** Клиентское свечение (флаг 6). Метод protected, поэтому через рефлексию: игра без обфускации. */
    public static boolean setGlow(Entity e, boolean glow) {
        if (reflectionFailed) return false;
        try {
            if (setSharedFlag == null) {
                setSharedFlag = Entity.class.getDeclaredMethod("setSharedFlag", int.class, boolean.class);
                setSharedFlag.setAccessible(true);
            }
            setSharedFlag.invoke(e, 6, glow);
            return true;
        } catch (Throwable t) {
            reflectionFailed = true;
            System.err.println("[AVERON] Glow reflection failed: " + t);
            return false;
        }
    }
}
