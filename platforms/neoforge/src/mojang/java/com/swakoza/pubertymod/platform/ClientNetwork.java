/*
 * Copyright (c) 2023-2026 swakoza
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.swakoza.pubertymod.platform;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client half of Network (NeoForge). */
final class ClientNetwork {
    private ClientNetwork() {}

    static boolean canSendToServer(CustomPacketPayload.Type<?> id) {
        ClientPacketListener handler = Minecraft.getInstance().getConnection();
        return handler != null && handler.hasChannel(id);
    }

    static void sendToServer(CustomPacketPayload payload) {
        ClientPacketListener handler = Minecraft.getInstance().getConnection();
        if (handler != null) handler.send(payload);
    }
}
