/*
 * Copyright (c) 2023-2026 swakoza
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.swakoza.pubertymod.main.serverapi;

import com.swakoza.pubertymod.main.SwakozaPubertyMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client → server, once per connection: "this client speaks server API version N". */
public record HelloPacket(int protocolVersion) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<HelloPacket> PACKET_ID = new CustomPacketPayload.Type<>(SwakozaPubertyMod.id("hello"));
    public static final StreamCodec<RegistryFriendlyByteBuf, HelloPacket> CODEC = CustomPacketPayload.codec(HelloPacket::write, HelloPacket::read);

    private static HelloPacket read(RegistryFriendlyByteBuf buffer) {
        return new HelloPacket(buffer.readVarInt());
    }

    private void write(RegistryFriendlyByteBuf buffer) {
        buffer.writeVarInt(this.protocolVersion);
    }

    @Override
    public CustomPacketPayload.Type<HelloPacket> type() {
        return PACKET_ID;
    }
}
