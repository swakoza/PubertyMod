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
 * Sending packets: Forge version. The payloads share two optional channels (see PubertyForge), so the
 * "can send" checks ask whether the other side has the payload's channel.
 */
public final class Network {
    private Network() {}

    public static boolean canSendToPlayer(ServerPlayerEntity player, CustomPayload.Id<?> id) {
        return player.networkHandler != null && PubertyForge.channelOf(id).isRemotePresent(player.networkHandler.getConnection());
    }

    public static void sendToPlayer(ServerPlayerEntity player, CustomPayload payload) {
        PubertyForge.channelOf(payload.getId()).send(payload, PacketDistributor.PLAYER.with(player));
    }

    // Client-only classes live in ClientNetwork, so this class also loads on dedicated servers.
    public static boolean canSendToServer(CustomPayload.Id<?> id) {
        return ClientNetwork.canSendToServer(id);
    }

    public static void sendToServer(CustomPayload payload) {
        PubertyForge.channelOf(payload.getId()).send(payload, PacketDistributor.SERVER.noArg());
    }
}
