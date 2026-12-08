/*
 * Copyright (c) 2023-2026 swakoza
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.swakoza.pubertymod.main.serverapi;

import com.swakoza.pubertymod.main.SwakozaPubertyMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server → client: what this player may edit (see {@link ServerApi#POLICY_EDIT_SELF} and friends). */
/** From protocol 2 on also the server's {@link ServerLimits limits}. */
public record PolicyPacket(int protocolVersion, int flags, ServerLimits limits) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<PolicyPacket> PACKET_ID = new CustomPacketPayload.Type<>(SwakozaPubertyMod.id("policy"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PolicyPacket> CODEC = CustomPacketPayload.codec(PolicyPacket::write, PolicyPacket::read);

    private static PolicyPacket read(RegistryFriendlyByteBuf buffer) {
        int version = buffer.readVarInt();
        int flags = buffer.readUnsignedByte();
        ServerLimits limits = version < 2 ? ServerLimits.NONE : ServerLimits.read(new ServerLimits.Source() {
            public int readVarInt() { return buffer.readVarInt(); }
            public String readString() { return buffer.readUtf(ServerLimits.MAX_KEY_LENGTH); }
            public float readFloat() { return buffer.readFloat(); }
        });
        return new PolicyPacket(version, flags, limits);
    }

    private void write(RegistryFriendlyByteBuf buffer) {
        buffer.writeVarInt(this.protocolVersion);
        buffer.writeByte(this.flags);
        if (this.protocolVersion >= 2) this.limits.write(new ServerLimits.Sink() {
            public void writeVarInt(int value) { buffer.writeVarInt(value); }
            public void writeString(String value) { buffer.writeUtf(value, ServerLimits.MAX_KEY_LENGTH); }
            public void writeFloat(float value) { buffer.writeFloat(value); }
        });
    }

    public boolean allowEditSelf() {
        return (this.flags & ServerApi.POLICY_EDIT_SELF) != 0;
    }

    public boolean allowEditOthers() {
        return (this.flags & ServerApi.POLICY_EDIT_OTHERS) != 0;
    }

    @Override
    public CustomPacketPayload.Type<PolicyPacket> type() {
        return PACKET_ID;
    }
}
