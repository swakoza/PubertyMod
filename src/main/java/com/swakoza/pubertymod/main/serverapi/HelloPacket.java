/*
 * Copyright (c) 2023-2026 swakoza
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.swakoza.pubertymod.main.serverapi;

import com.swakoza.pubertymod.main.SwakozaPubertyMod;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** Client → server, once per connection: "this client speaks server API version N". */
public record HelloPacket(int protocolVersion) implements CustomPayload {
    public static final CustomPayload.Id<HelloPacket> PACKET_ID = new CustomPayload.Id<>(SwakozaPubertyMod.id("hello"));
    public static final PacketCodec<RegistryByteBuf, HelloPacket> CODEC = CustomPayload.codecOf(HelloPacket::write, HelloPacket::read);

    private static HelloPacket read(RegistryByteBuf buffer) {
        return new HelloPacket(buffer.readVarInt());
    }

    private void write(RegistryByteBuf buffer) {
        buffer.writeVarInt(this.protocolVersion);
    }

    @Override
    public Id<HelloPacket> getId() {
        return PACKET_ID;
    }
}
