/*
 * Copyright (c) 2023-2026 swakoza
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.swakoza.pubertymod.platform;

import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.network.ServerPlayerEntity;

/** Sending packets: NeoForge version. Packet types are registered in PubertyNeoForge. */
public final class Network {
    private Network() {}

    public static boolean canSendToPlayer(ServerPlayerEntity player, CustomPayload.Id<?> id) {
        return player.networkHandler != null && player.networkHandler.hasChannel(id);
    }

    public static void sendToPlayer(ServerPlayerEntity player, CustomPayload payload) {
        if (player.networkHandler != null) player.networkHandler.send(payload);
    }

    // Client-only classes live in ClientNetwork, so this class also loads on dedicated servers.
    public static boolean canSendToServer(CustomPayload.Id<?> id) {
        return ClientNetwork.canSendToServer(id);
    }

    public static void sendToServer(CustomPayload payload) {
        ClientNetwork.sendToServer(payload);
    }
}
