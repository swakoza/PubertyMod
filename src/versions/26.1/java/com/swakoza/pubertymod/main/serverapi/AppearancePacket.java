/*
 * Copyright (c) 2023-2026 swakoza
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.swakoza.pubertymod.main.serverapi;

import com.swakoza.pubertymod.main.SwakozaPubertyMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * A player's look, in both directions. Client → server: "this is how I look" (the lock flag is ignored).
 * Server → client: "this is how player X looks"; with the lock flag the server forces it on everyone,
 * the player included, and editing it is disabled.
 */
public record AppearancePacket(AppearanceData data) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<AppearancePacket> PACKET_ID = new CustomPacketPayload.Type<>(SwakozaPubertyMod.id("appearance"));
    public static final StreamCodec<RegistryFriendlyByteBuf, AppearancePacket> CODEC = CustomPacketPayload.codec(AppearancePacket::write, AppearancePacket::read);

    private static AppearancePacket read(RegistryFriendlyByteBuf buffer) {
        return new AppearancePacket(AppearanceData.read(buffer));
    }

    private void write(RegistryFriendlyByteBuf buffer) {
        this.data.write(buffer);
    }

    @Override
    public CustomPacketPayload.Type<AppearancePacket> type() {
        return PACKET_ID;
    }
}
