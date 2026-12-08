/*
 * Copyright (c) 2023-2026 swakoza
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.swakoza.pubertymod.main.serverapi;

import com.swakoza.pubertymod.main.SwakozaPubertyMod;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/**
 * A player's look, in both directions. Client → server: "this is how I look" (the lock flag is ignored).
 * Server → client: "this is how player X looks"; with the lock flag the server forces it on everyone,
 * the player included, and editing it is disabled.
 */
public record AppearancePacket(AppearanceData data) implements CustomPayload {
    public static final CustomPayload.Id<AppearancePacket> PACKET_ID = new CustomPayload.Id<>(SwakozaPubertyMod.id("appearance"));
    public static final PacketCodec<RegistryByteBuf, AppearancePacket> CODEC = CustomPayload.codecOf(AppearancePacket::write, AppearancePacket::read);

    private static AppearancePacket read(RegistryByteBuf buffer) {
        return new AppearancePacket(AppearanceData.read(buffer));
    }

    private void write(RegistryByteBuf buffer) {
        this.data.write(buffer);
    }

    @Override
    public Id<AppearancePacket> getId() {
        return PACKET_ID;
    }
}
