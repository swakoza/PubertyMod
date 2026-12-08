/*
 * Copyright (c) 2023-2026 swakoza
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.swakoza.pubertymod.main.networking;

import com.swakoza.pubertymod.main.SwakozaPubertyMod;
import com.swakoza.pubertymod.main.serverapi.ServerRules;
import com.swakoza.pubertymod.main.entitydata.PlayerConfig;
import net.minecraft.world.entity.player.Player;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public class ExtraSyncToClientPacket extends ExtraSyncPacket {
    public static final CustomPacketPayload.Type<ExtraSyncToClientPacket> PACKET_ID = new CustomPacketPayload.Type<>(SwakozaPubertyMod.id("sync_extra"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ExtraSyncToClientPacket> CODEC = CustomPacketPayload.codec(ExtraSyncToClientPacket::write, ExtraSyncToClientPacket::new);

    protected ExtraSyncToClientPacket(PlayerConfig plr) {
        super(plr);
    }

    private ExtraSyncToClientPacket(RegistryFriendlyByteBuf buffer) {
        super(buffer);
    }

    @Override
    public CustomPacketPayload.Type<ExtraSyncToClientPacket> type() {
        return PACKET_ID;
    }

    public void handle(Player player) {
        if (!ServerRules.followsServer()) return; // the player chose to see everyone as set on this computer
        if (player == null || player.getUUID().equals(uuid) || ServerRules.isLocked(uuid)) return;
        PlayerConfig plr = SwakozaPubertyMod.getOrAddRemotePlayer(uuid);
        if (plr == null) return;
        // A local file for this player takes precedence (when the server allows it), like the main sync packet.
        if (!(ServerRules.allowLocalOverrides() && plr.hasLocalConfig())) {
            updatePlayerFromPacket(plr);
        }
    }
}
