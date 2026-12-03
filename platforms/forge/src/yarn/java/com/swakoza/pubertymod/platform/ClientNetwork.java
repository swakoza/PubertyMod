/*
 * Copyright (c) 2023-2026 swakoza
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.swakoza.pubertymod.platform;

import com.swakoza.pubertymod.forge.PubertyForge;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;

/** Client half of Network (Forge). */
final class ClientNetwork {
    private ClientNetwork() {}

    static boolean canSendToServer() {
        ClientPlayNetworkHandler handler = MinecraftClient.getInstance().getNetworkHandler();
        return handler != null && PubertyForge.CHANNEL.isRemotePresent(handler.getConnection());
    }
}
