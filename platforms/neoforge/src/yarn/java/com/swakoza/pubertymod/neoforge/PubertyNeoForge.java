/*
 * Copyright (c) 2023-2026 swakoza
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.swakoza.pubertymod.neoforge;

import com.swakoza.pubertymod.main.SwakozaPubertyMod;
import com.swakoza.pubertymod.main.SwakozaSounds;
import com.swakoza.pubertymod.main.entitydata.PlayerConfig;
import com.swakoza.pubertymod.main.networking.ExtraSyncToClientPacket;
import com.swakoza.pubertymod.main.networking.ExtraSyncToServerPacket;
import com.swakoza.pubertymod.main.networking.RequestPlayerDataPacket;
import com.swakoza.pubertymod.main.networking.SwakozaSync;
import com.swakoza.pubertymod.main.networking.SyncToClientPacket;
import com.swakoza.pubertymod.main.networking.SyncToServerPacket;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.neoforged.neoforge.registries.RegisterEvent;

/** NeoForge entry point; does what SwakozaPubertyModServer and FabricClientEntrypoint do on Fabric. */
@Mod(SwakozaPubertyMod.MODID)
public final class PubertyNeoForge {
    public PubertyNeoForge(IEventBus modBus, ModContainer container, Dist dist) {
        modBus.addListener(RegisterEvent.class, PubertyNeoForge::register);
        modBus.addListener(RegisterPayloadHandlersEvent.class, PubertyNeoForge::registerPayloads);
        NeoForge.EVENT_BUS.addListener(PlayerEvent.StartTracking.class, PubertyNeoForge::onStartTracking);
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedInEvent.class, event -> {
            if (event.getEntity() instanceof ServerPlayerEntity player) SwakozaSync.sendKnownPlayersToClient(player);
        });
        if (dist.isClient()) PubertyNeoForgeClient.init(modBus, container);
    }

    private static void register(RegisterEvent event) {
        event.register(RegistryKeys.SOUND_EVENT, helper -> helper.register(SwakozaSounds.FEMALE_HURT_ID, SwakozaSounds.FEMALE_HURT));
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        // optional(): players without the mod, and servers without it, can still connect.
        PayloadRegistrar registrar = event.registrar("1").optional();
        registrar.playToServer(SyncToServerPacket.PACKET_ID, SyncToServerPacket.CODEC,
                (packet, context) -> packet.handle((ServerPlayerEntity) context.player()));
        registrar.playToServer(RequestPlayerDataPacket.PACKET_ID, RequestPlayerDataPacket.CODEC,
                (packet, context) -> packet.handle((ServerPlayerEntity) context.player()));
        registrar.playToServer(ExtraSyncToServerPacket.PACKET_ID, ExtraSyncToServerPacket.CODEC,
                (packet, context) -> packet.handle((ServerPlayerEntity) context.player()));
        registrar.playToClient(SyncToClientPacket.PACKET_ID, SyncToClientPacket.CODEC,
                (packet, context) -> packet.handle(context.player()));
        registrar.playToClient(ExtraSyncToClientPacket.PACKET_ID, ExtraSyncToClientPacket.CODEC,
                (packet, context) -> packet.handle(context.player()));
    }

    private static void onStartTracking(PlayerEvent.StartTracking event) {
        if (!(event.getEntity() instanceof ServerPlayerEntity syncTo)) return;
        if (!(event.getTarget() instanceof PlayerEntity toSync)) return;
        PlayerConfig config = SwakozaPubertyMod.getPlayerById(toSync.getUuid());
        if (config != null) SwakozaSync.sendToClient(syncTo, config);
    }
}
