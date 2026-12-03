/*
 * Copyright (c) 2023-2026 swakoza
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.swakoza.pubertymod.neoforge;

import com.swakoza.pubertymod.gui.screen.SwakozaPlayerListScreen;
import com.swakoza.pubertymod.main.SwakozaEventHandler;
import com.swakoza.pubertymod.main.SwakozaPubertyMod;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;

/** Client half of the NeoForge entry point. */
final class PubertyNeoForgeClient {
    private PubertyNeoForgeClient() {}

    static void init(IEventBus modBus, ModContainer container) {
        SwakozaPubertyMod.initClient();
        modBus.addListener(RegisterKeyMappingsEvent.class, PubertyNeoForgeClient::registerKeys);
        // "Config" button in the mod list opens the player list, like the G key.
        container.registerExtensionPoint(IConfigScreenFactory.class, (mod, parent) -> new SwakozaPlayerListScreen(parent));

        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class,
                event -> SwakozaEventHandler.onClientTick(MinecraftClient.getInstance()));
        NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class, event -> {
            if (event.getLevel().isClient()) SwakozaEventHandler.onEntityLoad(event.getEntity(), event.getLevel());
        });
        NeoForge.EVENT_BUS.addListener(EntityLeaveLevelEvent.class, event -> {
            if (event.getLevel().isClient()) SwakozaEventHandler.onEntityUnload(event.getEntity(), event.getLevel());
        });
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingOut.class, event -> {
            MinecraftClient client = MinecraftClient.getInstance();
            SwakozaEventHandler.disconnect(client.getNetworkHandler(), client);
        });
    }

    private static void registerKeys(RegisterKeyMappingsEvent event) {
        registerCategory(event, SwakozaEventHandler.toggleEditGUI);
        event.register(SwakozaEventHandler.toggleEditGUI);
        event.register(SwakozaEventHandler.editTargetPlayerGUI);
    }

    /**
     * 1.21.9+ key categories must be registered with NeoForge; older versions have no categories.
     * Found by signature so this compiles and runs on every version.
     */
    private static void registerCategory(RegisterKeyMappingsEvent event, KeyBinding key) {
        for (java.lang.reflect.Method register : event.getClass().getMethods()) {
            if (!register.getName().equals("registerCategory") || register.getParameterCount() != 1) continue;
            Class<?> categoryType = register.getParameterTypes()[0];
            for (java.lang.reflect.Method getter : KeyBinding.class.getMethods()) {
                if (getter.getParameterCount() != 0 || getter.getReturnType() != categoryType) continue;
                try {
                    register.invoke(event, getter.invoke(key));
                } catch (ReflectiveOperationException | RuntimeException alreadyRegistered) {
                    // The shared KeyBindingCompat may already have added the category.
                }
                return;
            }
        }
    }
}
