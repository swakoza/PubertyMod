/*
 * Copyright (c) 2023-2026 swakoza
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.swakoza.pubertymod.platform;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.CustomPayload;

/** Client half of Network (NeoForge). */
final class ClientNetwork {
    private ClientNetwork() {}

    static boolean canSendToServer(CustomPayload.Id<?> id) {
        ClientPlayNetworkHandler handler = MinecraftClient.getInstance().getNetworkHandler();
        return handler != null && handler.hasChannel(id);
    }

    static void sendToServer(CustomPayload payload) {
        ClientPlayNetworkHandler handler = MinecraftClient.getInstance().getNetworkHandler();
        if (handler != null) handler.send(payload);
    }
}
