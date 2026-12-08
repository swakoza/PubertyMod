/*
 * Copyright (c) 2023-2026 swakoza
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.swakoza.pubertymod.main.networking;

import com.swakoza.pubertymod.main.serverapi.ServerRules;
import com.swakoza.pubertymod.main.SwakozaPubertyMod;
import com.swakoza.pubertymod.main.entitydata.PlayerConfig;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

public class ExtraSyncToClientPacket extends ExtraSyncPacket {
    public static final CustomPayload.Id<ExtraSyncToClientPacket> PACKET_ID = new CustomPayload.Id<>(SwakozaPubertyMod.id("sync_extra"));
    public static final PacketCodec<RegistryByteBuf, ExtraSyncToClientPacket> CODEC = CustomPayload.codecOf(ExtraSyncToClientPacket::write, ExtraSyncToClientPacket::new);

    protected ExtraSyncToClientPacket(PlayerConfig plr) {
        super(plr);
    }

    private ExtraSyncToClientPacket(RegistryByteBuf buffer) {
        super(buffer);
    }

    @Override
    public CustomPayload.Id<ExtraSyncToClientPacket> getId() {
        return PACKET_ID;
    }

    public void handle(PlayerEntity player) {
        if (!ServerRules.followsServer()) return; // the player chose to see everyone as set on this computer
        if (player == null || player.getUuid().equals(uuid) || ServerRules.isLocked(uuid)) return;
        PlayerConfig plr = SwakozaPubertyMod.getOrAddRemotePlayer(uuid);
        if (plr == null) return;
        // A local file for this player takes precedence (when the server allows it), like the main sync packet.
        if (!(ServerRules.allowLocalOverrides() && plr.hasLocalConfig())) {
            updatePlayerFromPacket(plr);
        }
    }
}
