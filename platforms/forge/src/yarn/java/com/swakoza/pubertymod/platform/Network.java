/*
 * Copyright (c) 2023-2026 swakoza
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.swakoza.pubertymod.platform;

import com.swakoza.pubertymod.forge.PubertyForge;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraftforge.network.PacketDistributor;

/**
 * Sending packets: Forge version. All payloads share one optional channel (see PubertyForge), so the
 * "can send" checks ask whether the other side has that channel.
 */
public final class Network {
    private Network() {}

    public static boolean canSendToPlayer(ServerPlayerEntity player, CustomPayload.Id<?> id) {
        return player.networkHandler != null && PubertyForge.CHANNEL.isRemotePresent(player.networkHandler.getConnection());
    }

    public static void sendToPlayer(ServerPlayerEntity player, CustomPayload payload) {
        PubertyForge.CHANNEL.send(payload, PacketDistributor.PLAYER.with(player));
    }

    // Client-only classes live in ClientNetwork, so this class also loads on dedicated servers.
    public static boolean canSendToServer(CustomPayload.Id<?> id) {
        return ClientNetwork.canSendToServer();
    }

    public static void sendToServer(CustomPayload payload) {
        PubertyForge.CHANNEL.send(payload, PacketDistributor.SERVER.noArg());
    }
}
