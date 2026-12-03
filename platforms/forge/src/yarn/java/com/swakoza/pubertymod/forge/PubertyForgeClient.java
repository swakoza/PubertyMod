/*
 * Copyright (c) 2023-2026 swakoza
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.swakoza.pubertymod.forge;

import com.swakoza.pubertymod.gui.screen.SwakozaPlayerListScreen;
import com.swakoza.pubertymod.main.SwakozaEventHandler;
import com.swakoza.pubertymod.main.SwakozaPubertyMod;
import net.minecraft.client.MinecraftClient;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

/** Client half of the Forge entry point. */
final class PubertyForgeClient {
    private PubertyForgeClient() {}

    static void init(FMLJavaModLoadingContext context) {
        SwakozaPubertyMod.initClient();
        // getBus(BusGroup) works on every EventBus 7 Forge (the static BUS only exists from Forge 60).
        RegisterKeyMappingsEvent.getBus(context.getModBusGroup()).addListener(event -> {
            event.register(SwakozaEventHandler.toggleEditGUI);
            event.register(SwakozaEventHandler.editTargetPlayerGUI);
        });
        // "Config" button in the mod list opens the player list, like the G key.
        context.registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
                () -> new ConfigScreenHandler.ConfigScreenFactory((client, parent) -> new SwakozaPlayerListScreen(parent)));

        TickEvent.ClientTickEvent.Post.BUS.addListener(event -> SwakozaEventHandler.onClientTick(MinecraftClient.getInstance()));
        EntityJoinLevelEvent.BUS.addListener(event -> {
            if (event.getLevel().isClient()) SwakozaEventHandler.onEntityLoad(event.getEntity(), event.getLevel());
        });
        EntityLeaveLevelEvent.BUS.addListener(event -> {
            if (event.getLevel().isClient()) SwakozaEventHandler.onEntityUnload(event.getEntity(), event.getLevel());
        });
        ClientPlayerNetworkEvent.LoggingOut.BUS.addListener(event -> {
            MinecraftClient client = MinecraftClient.getInstance();
            SwakozaEventHandler.disconnect(client.getNetworkHandler(), client);
        });
    }
}
