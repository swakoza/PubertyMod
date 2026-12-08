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
import com.swakoza.pubertymod.main.serverapi.AppearancePacket;
import com.swakoza.pubertymod.main.serverapi.ClientServerApi;
import com.swakoza.pubertymod.main.serverapi.HelloPacket;
import com.swakoza.pubertymod.main.serverapi.PolicyPacket;
import net.minecraft.network.NetworkSide;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.neoforged.neoforge.network.handling.IPayloadHandler;
import java.lang.reflect.Method;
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
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedOutEvent.class, event -> {
            if (event.getEntity() instanceof ServerPlayerEntity player) SwakozaSync.onPlayerLeft(player);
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

        // Server API (docs/SERVER_API.md). Only server plugins answer it; a server with the mod ignores hello and
        // never sends a policy, so its clients keep using the packets above.
        registrar.playToServer(HelloPacket.PACKET_ID, HelloPacket.CODEC, (packet, context) -> {});
        registrar.playToClient(PolicyPacket.PACKET_ID, PolicyPacket.CODEC, (packet, context) -> ClientServerApi.onPolicy(packet));
        playBidirectional(registrar, AppearancePacket.PACKET_ID, AppearancePacket.CODEC, (packet, context) -> {
            if (context.flow() == NetworkSide.CLIENTBOUND) ClientServerApi.onAppearance(packet, context.player());
        });
    }

    /**
     * Registers {@code handler} for both directions. NeoForge 21.9+ takes the client handler as a 4th argument (its
     * 3-argument version only covers the server side and the client then refuses to start); older versions only
     * have the 3-argument version, which covers both. Found by signature so one jar runs on every version.
     */
    private static <T extends CustomPayload> void playBidirectional(PayloadRegistrar registrar, CustomPayload.Id<T> id,
            PacketCodec<? super RegistryByteBuf, T> codec, IPayloadHandler<T> handler) {
        for (Method method : PayloadRegistrar.class.getMethods()) {
            Class<?>[] types = method.getParameterTypes();
            if (method.getName().equals("playBidirectional") && types.length == 4
                    && types[2] == IPayloadHandler.class && types[3] == IPayloadHandler.class) {
                try {
                    method.invoke(registrar, id, codec, handler, handler);
                    return;
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException("Could not register " + id.id(), e);
                }
            }
        }
        registrar.playBidirectional(id, codec, handler);
    }

    private static void onStartTracking(PlayerEvent.StartTracking event) {
        if (!(event.getEntity() instanceof ServerPlayerEntity syncTo)) return;
        if (!(event.getTarget() instanceof PlayerEntity toSync)) return;
        PlayerConfig config = SwakozaPubertyMod.getPlayerById(toSync.getUuid());
        if (config != null) SwakozaSync.sendToClient(syncTo, config);
    }
}
