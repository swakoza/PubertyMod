/*
 * Copyright (c) 2023-2026 swakoza
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.swakoza.pubertymod.platform;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.network.ServerPlayerEntity;

/**
 * Sending packets. This is the Fabric version (Fabric Networking API); the NeoForge and Forge builds
 * replace this file with their own class of the same name. Packet types are registered by each
 * loader's entry point.
 */
public final class Network {
    private Network() {}

    public static boolean canSendToPlayer(ServerPlayerEntity player, CustomPayload.Id<?> id) {
        return ServerPlayNetworking.canSend(player, id);
    }

    public static void sendToPlayer(ServerPlayerEntity player, CustomPayload payload) {
        ServerPlayNetworking.send(player, payload);
    }

    @Environment(EnvType.CLIENT)
    public static boolean canSendToServer(CustomPayload.Id<?> id) {
        return ClientPlayNetworking.canSend(id);
    }

    @Environment(EnvType.CLIENT)
    public static void sendToServer(CustomPayload payload) {
        ClientPlayNetworking.send(payload);
    }
}
