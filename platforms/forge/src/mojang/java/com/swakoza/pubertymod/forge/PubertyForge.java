/*
 * Copyright (c) 2023-2026 swakoza
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.swakoza.pubertymod.forge;

import com.swakoza.pubertymod.main.SwakozaPubertyMod;
import com.swakoza.pubertymod.main.SwakozaSounds;
import com.swakoza.pubertymod.main.entitydata.PlayerConfig;
import com.swakoza.pubertymod.main.networking.ExtraSyncToClientPacket;
import com.swakoza.pubertymod.main.networking.ExtraSyncToServerPacket;
import com.swakoza.pubertymod.main.networking.RequestPlayerDataPacket;
import com.swakoza.pubertymod.main.networking.SwakozaSync;
import com.swakoza.pubertymod.main.networking.SyncToClientPacket;
import com.swakoza.pubertymod.main.networking.SyncToServerPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import com.swakoza.pubertymod.main.serverapi.AppearancePacket;
import com.swakoza.pubertymod.main.serverapi.ClientServerApi;
import com.swakoza.pubertymod.main.serverapi.HelloPacket;
import com.swakoza.pubertymod.main.serverapi.PolicyPacket;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.network.Channel;
import net.minecraftforge.network.ChannelBuilder;
import net.minecraftforge.registries.RegisterEvent;

/** Forge entry point; does what SwakozaPubertyModServer and FabricClientEntrypoint do on Fabric. */
@Mod(SwakozaPubertyMod.MODID)
public final class PubertyForge {
    /** One optional channel for all payloads: players and servers without the mod can still connect. */
    public static final Channel<CustomPacketPayload> CHANNEL = ChannelBuilder.named(SwakozaPubertyMod.id("main"))
            .networkProtocolVersion(1)
            .optional()
            .payloadChannel()
            .play()
            .serverbound()
            .addMain(SyncToServerPacket.PACKET_ID, SyncToServerPacket.CODEC, (packet, context) -> context.enqueueWork(() -> packet.handle(context.getSender())))
            .addMain(RequestPlayerDataPacket.PACKET_ID, RequestPlayerDataPacket.CODEC, (packet, context) -> context.enqueueWork(() -> packet.handle(context.getSender())))
            .addMain(ExtraSyncToServerPacket.PACKET_ID, ExtraSyncToServerPacket.CODEC, (packet, context) -> context.enqueueWork(() -> packet.handle(context.getSender())))
            .clientbound()
            .addMain(SyncToClientPacket.PACKET_ID, SyncToClientPacket.CODEC, (packet, context) -> context.enqueueWork(() -> packet.handle(ClientAccess.player())))
            .addMain(ExtraSyncToClientPacket.PACKET_ID, ExtraSyncToClientPacket.CODEC, (packet, context) -> context.enqueueWork(() -> packet.handle(ClientAccess.player())))
            .build();

    /**
     * The server API (docs/SERVER_API.md) on a channel of its own: Forge only uses a channel when the other side
     * knows all of its packets, so servers without the API still get the main channel. Only server plugins answer
     * it; a server with the mod ignores hello and never sends a policy.
     */
    public static final Channel<CustomPacketPayload> API = ChannelBuilder.named(SwakozaPubertyMod.id("api"))
            .networkProtocolVersion(1)
            .optional()
            .payloadChannel()
            .play()
            .serverbound()
            .addMain(HelloPacket.PACKET_ID, HelloPacket.CODEC, (packet, context) -> {})
            .clientbound()
            .addMain(PolicyPacket.PACKET_ID, PolicyPacket.CODEC, (packet, context) -> context.enqueueWork(() -> ClientServerApi.onPolicy(packet)))
            .bidirectional()
            .addMain(AppearancePacket.PACKET_ID, AppearancePacket.CODEC, (packet, context) -> {
                if (context.isClientSide()) context.enqueueWork(() -> ClientServerApi.onAppearance(packet, ClientAccess.player()));
            })
            .build();

    /** The channel a payload travels on. */
    public static Channel<CustomPacketPayload> channelOf(CustomPacketPayload.Type<?> id) {
        return id == HelloPacket.PACKET_ID || id == PolicyPacket.PACKET_ID || id == AppearancePacket.PACKET_ID ? API : CHANNEL;
    }

    public PubertyForge(FMLJavaModLoadingContext context) {
        RegisterEvent.getBus(context.getModBusGroup()).addListener(PubertyForge::register);
        PlayerEvent.StartTracking.BUS.addListener(PubertyForge::onStartTracking);
        PlayerEvent.PlayerLoggedInEvent.BUS.addListener(event -> {
            if (event.getEntity() instanceof ServerPlayer player) SwakozaSync.sendKnownPlayersToClient(player);
        });
        PlayerEvent.PlayerLoggedOutEvent.BUS.addListener(event -> {
            if (event.getEntity() instanceof ServerPlayer player) SwakozaSync.onPlayerLeft(player);
        });
        if (FMLEnvironment.dist == Dist.CLIENT) PubertyForgeClient.init(context);
    }

    private static void register(RegisterEvent event) {
        event.register(Registries.SOUND_EVENT, helper -> helper.register(SwakozaSounds.FEMALE_HURT_ID, SwakozaSounds.FEMALE_HURT));
    }

    private static void onStartTracking(PlayerEvent.StartTracking event) {
        if (!(event.getEntity() instanceof ServerPlayer syncTo)) return;
        if (!(event.getTarget() instanceof Player toSync)) return;
        PlayerConfig config = SwakozaPubertyMod.getPlayerById(toSync.getUUID());
        if (config != null) SwakozaSync.sendToClient(syncTo, config);
    }

    /** Keeps the client class out of the server's handler lambdas. */
    private static final class ClientAccess {
        static Player player() {
            return Minecraft.getInstance().player;
        }
    }
}
