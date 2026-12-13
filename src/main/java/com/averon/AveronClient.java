package com.averon;

import com.averon.config.Config;
import com.averon.core.ModuleManager;
import com.averon.gui.Hud;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import com.averon.gui.AveronTitleScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.resources.Identifier;

public class AveronClient implements ClientModInitializer {
    public static final String MOD_ID = "averon";

    @Override
    public void onInitializeClient() {
        ModuleManager mm = ModuleManager.init();
        Config.load(mm);

        ClientTickEvents.START_CLIENT_TICK.register(client -> mm.startTick());
        ClientTickEvents.END_CLIENT_TICK.register(client -> mm.endTick());

        // Подмена ванильного главного меню нашим (без Mixin).
        // 26.2+: client.gui.screen() / client.gui.setScreen(...)
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.level == null && client.screen != null && client.screen.getClass() == TitleScreen.class) {
                client.setScreen(new AveronTitleScreen());
            }
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> mm.disconnect());

        HudElementRegistry.addLast(
                Identifier.fromNamespaceAndPath(MOD_ID, "hud"),
                (graphics, deltaTracker) -> Hud.render(graphics, deltaTracker.getGameTimeDeltaPartialTick(false))
        );

        Runtime.getRuntime().addShutdownHook(new Thread(() -> Config.save(mm)));
    }
}
