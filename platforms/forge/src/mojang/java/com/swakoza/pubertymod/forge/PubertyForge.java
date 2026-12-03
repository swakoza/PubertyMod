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
            .addMain(SyncToServerPacket.PACKET_ID, SyncToServerPacket.CODEC, (packet, context) -> packet.handle(context.getSender()))
            .addMain(RequestPlayerDataPacket.PACKET_ID, RequestPlayerDataPacket.CODEC, (packet, context) -> packet.handle(context.getSender()))
            .addMain(ExtraSyncToServerPacket.PACKET_ID, ExtraSyncToServerPacket.CODEC, (packet, context) -> packet.handle(context.getSender()))
            .clientbound()
            .addMain(SyncToClientPacket.PACKET_ID, SyncToClientPacket.CODEC, (packet, context) -> packet.handle(ClientAccess.player()))
            .addMain(ExtraSyncToClientPacket.PACKET_ID, ExtraSyncToClientPacket.CODEC, (packet, context) -> packet.handle(ClientAccess.player()))
            .build();

    public PubertyForge(FMLJavaModLoadingContext context) {
        RegisterEvent.getBus(context.getModBusGroup()).addListener(PubertyForge::register);
        PlayerEvent.StartTracking.BUS.addListener(PubertyForge::onStartTracking);
        PlayerEvent.PlayerLoggedInEvent.BUS.addListener(event -> {
            if (event.getEntity() instanceof ServerPlayer player) SwakozaSync.sendKnownPlayersToClient(player);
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
