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
 * Sending packets: Forge version. All payloads share one optional channel (see PubertyForge), so the
 * "can send" checks ask whether the other side has that channel.
 */
public final class Network {
    private Network() {}

    public static boolean canSendToPlayer(ServerPlayer player, CustomPacketPayload.Type<?> id) {
        return player.connection != null && PubertyForge.CHANNEL.isRemotePresent(player.connection.getConnection());
    }

    public static void sendToPlayer(ServerPlayer player, CustomPacketPayload payload) {
        PubertyForge.CHANNEL.send(payload, PacketDistributor.PLAYER.with(player));
    }

    // Client-only classes live in ClientNetwork, so this class also loads on dedicated servers.
    public static boolean canSendToServer(CustomPacketPayload.Type<?> id) {
        return ClientNetwork.canSendToServer();
    }

    public static void sendToServer(CustomPacketPayload payload) {
        PubertyForge.CHANNEL.send(payload, PacketDistributor.SERVER.noArg());
    }
}
