/*
 * Copyright (c) 2023-2026 swakoza
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.swakoza.pubertymod.platform;

import com.swakoza.pubertymod.forge.PubertyForge;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.PacketDistributor;

/**
 * Sending packets: Forge version. The payloads share two optional channels (see PubertyForge), so the
 * "can send" checks ask whether the other side has the payload's channel.
 */
public final class Network {
    private Network() {}

    public static boolean canSendToPlayer(ServerPlayer player, CustomPacketPayload.Type<?> id) {
        return player.connection != null && PubertyForge.channelOf(id).isRemotePresent(player.connection.getConnection());
    }

    public static void sendToPlayer(ServerPlayer player, CustomPacketPayload payload) {
        PubertyForge.channelOf(payload.type()).send(payload, PacketDistributor.PLAYER.with(player));
    }

    // Client-only classes live in ClientNetwork, so this class also loads on dedicated servers.
    public static boolean canSendToServer(CustomPacketPayload.Type<?> id) {
        return ClientNetwork.canSendToServer(id);
    }

    public static void sendToServer(CustomPacketPayload payload) {
        PubertyForge.channelOf(payload.type()).send(payload, PacketDistributor.SERVER.noArg());
    }
}
