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
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

/** Client half of the Forge entry point (Forge 52-54, EventBus 6). */
final class PubertyForgeClient {
    private PubertyForgeClient() {}

    static void init(FMLJavaModLoadingContext context) {
        SwakozaPubertyMod.initClient();
        context.getModEventBus().addListener((RegisterKeyMappingsEvent event) -> {
            event.register(SwakozaEventHandler.toggleEditGUI);
            event.register(SwakozaEventHandler.editTargetPlayerGUI);
        });
        // "Config" button in the mod list opens the player list, like the G key.
        context.registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
                () -> new ConfigScreenHandler.ConfigScreenFactory((client, parent) -> new SwakozaPlayerListScreen(parent)));

        MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent event) -> {
            if (event.phase == TickEvent.Phase.END) SwakozaEventHandler.onClientTick(MinecraftClient.getInstance());
        });
        MinecraftForge.EVENT_BUS.addListener((EntityJoinLevelEvent event) -> {
            if (event.getLevel().isClient()) SwakozaEventHandler.onEntityLoad(event.getEntity(), event.getLevel());
        });
        MinecraftForge.EVENT_BUS.addListener((EntityLeaveLevelEvent event) -> {
            if (event.getLevel().isClient()) SwakozaEventHandler.onEntityUnload(event.getEntity(), event.getLevel());
        });
        MinecraftForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> {
            MinecraftClient client = MinecraftClient.getInstance();
            SwakozaEventHandler.disconnect(client.getNetworkHandler(), client);
        });
    }
}
