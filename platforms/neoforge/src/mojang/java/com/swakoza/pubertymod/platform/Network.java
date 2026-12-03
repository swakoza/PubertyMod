/*
 * Copyright (c) 2023-2026 swakoza
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.swakoza.pubertymod.platform;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/** Sending packets: NeoForge version. Packet types are registered in PubertyNeoForge. */
public final class Network {
    private Network() {}

    public static boolean canSendToPlayer(ServerPlayer player, CustomPacketPayload.Type<?> id) {
        return player.connection != null && player.connection.hasChannel(id);
    }

    public static void sendToPlayer(ServerPlayer player, CustomPacketPayload payload) {
        if (player.connection != null) player.connection.send(payload);
    }

    // Client-only classes live in ClientNetwork, so this class also loads on dedicated servers.
    public static boolean canSendToServer(CustomPacketPayload.Type<?> id) {
        return ClientNetwork.canSendToServer(id);
    }

    public static void sendToServer(CustomPacketPayload payload) {
        ClientNetwork.sendToServer(payload);
    }
}
