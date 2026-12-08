/*
 * Copyright (c) 2023-2026 swakoza
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.swakoza.pubertymod.platform;

import com.swakoza.pubertymod.forge.PubertyForge;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client half of Network (Forge). */
final class ClientNetwork {
    private ClientNetwork() {}

    static boolean canSendToServer(CustomPacketPayload.Type<?> id) {
        ClientPacketListener handler = Minecraft.getInstance().getConnection();
        return handler != null && PubertyForge.channelOf(id).isRemotePresent(handler.getConnection());
    }
}
