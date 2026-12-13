package com.averon.modules.combat;

import com.averon.core.Category;
import com.averon.core.Module;
import com.averon.setting.NumberSetting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;

/**
 * Меняет атрибуты дальности взаимодействия. В одиночной игре применяется
 * и к серверному игроку. На обычных серверах сервер проверяет дальность сам.
 */
public class ReachModule extends Module {
    private static final double DEFAULT_ENTITY = 3.0;
    private static final double DEFAULT_BLOCK = 4.5;

    private final NumberSetting entityReach = add(new NumberSetting("Entity reach", 4.5, 3.0, 8.0, 0.1));
    private final NumberSetting blockReach = add(new NumberSetting("Block reach", 5.5, 4.5, 8.0, 0.1));

    public ReachModule() {
        super("Reach", "Extends attack and block interaction range.", Category.COMBAT);
    }

    @Override
    public void onTick() {
        var p = mc.player;
        if (p == null) return;
        apply(p, entityReach.d(), blockReach.d());
        var server = mc.getSingleplayerServer();
        if (server != null) {
            double e = entityReach.d(), b = blockReach.d();
            server.execute(() -> {
                ServerPlayer sp = server.getPlayerList().getPlayer(p.getUUID());
                if (sp != null) apply(sp, e, b);
            });
        }
    }

    private static void apply(Player player, double entity, double block) {
        AttributeInstance a = player.getAttribute(Attributes.ENTITY_INTERACTION_RANGE);
        if (a != null && a.getBaseValue() != entity) a.setBaseValue(entity);
        AttributeInstance b = player.getAttribute(Attributes.BLOCK_INTERACTION_RANGE);
        if (b != null && b.getBaseValue() != block) b.setBaseValue(block);
    }

    @Override
    public void onDisable() {
        var p = mc.player;
        if (p == null) return;
        apply(p, DEFAULT_ENTITY, DEFAULT_BLOCK);
        var server = mc.getSingleplayerServer();
        if (server != null) {
            server.execute(() -> {
                ServerPlayer sp = server.getPlayerList().getPlayer(p.getUUID());
                if (sp != null) apply(sp, DEFAULT_ENTITY, DEFAULT_BLOCK);
            });
        }
    }
}
