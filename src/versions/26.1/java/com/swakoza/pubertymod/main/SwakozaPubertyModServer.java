/*
    Wildfire's Female Gender Mod is a female gender mod created for Minecraft.
    Copyright (C) 2023 WildfireRomeo

    This program is free software; you can redistribute it and/or
    modify it under the terms of the GNU Lesser General Public
    License as published by the Free Software Foundation; either
    version 3 of the License, or (at your option) any later version.

    This program is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU
    Lesser General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <https://www.gnu.org/licenses/>.
*/

/*
 * Copyright (c) 2023-2026 swakoza
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.swakoza.pubertymod.main;

import com.swakoza.pubertymod.main.entitydata.PlayerConfig;
import com.swakoza.pubertymod.main.networking.RequestPlayerDataPacket;
import com.swakoza.pubertymod.main.networking.SyncToServerPacket;
import com.swakoza.pubertymod.main.networking.SwakozaSync;
import com.swakoza.pubertymod.main.networking.ExtraSyncToClientPacket;
import com.swakoza.pubertymod.main.networking.ExtraSyncToServerPacket;
import com.swakoza.pubertymod.main.networking.SyncToClientPacket;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

public class SwakozaPubertyModServer implements ModInitializer {
    public void onInitialize() {
        // while this class is named 'Server', this is actually a common code path,
        // so we can safely register here for both sides.
        SwakozaSounds.register();
        PayloadTypeRegistry.clientboundPlay().register(SyncToClientPacket.PACKET_ID, SyncToClientPacket.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(SyncToServerPacket.PACKET_ID, SyncToServerPacket.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(RequestPlayerDataPacket.PACKET_ID, RequestPlayerDataPacket.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(ExtraSyncToClientPacket.PACKET_ID, ExtraSyncToClientPacket.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(ExtraSyncToServerPacket.PACKET_ID, ExtraSyncToServerPacket.CODEC);
        // Server API (docs/SERVER_API.md). Only the types are registered here: the mod's own server keeps using the
        // original packets, so it registers no receivers and clients only use these with a server plugin.
        PayloadTypeRegistry.serverboundPlay().register(com.swakoza.pubertymod.main.serverapi.HelloPacket.PACKET_ID,
                com.swakoza.pubertymod.main.serverapi.HelloPacket.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(com.swakoza.pubertymod.main.serverapi.AppearancePacket.PACKET_ID,
                com.swakoza.pubertymod.main.serverapi.AppearancePacket.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(com.swakoza.pubertymod.main.serverapi.PolicyPacket.PACKET_ID,
                com.swakoza.pubertymod.main.serverapi.PolicyPacket.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(com.swakoza.pubertymod.main.serverapi.AppearancePacket.PACKET_ID,
                com.swakoza.pubertymod.main.serverapi.AppearancePacket.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(SyncToServerPacket.PACKET_ID, (packet, context) -> packet.handle(context.player()));
        ServerPlayNetworking.registerGlobalReceiver(RequestPlayerDataPacket.PACKET_ID, (packet, context) -> packet.handle(context.player()));
        ServerPlayNetworking.registerGlobalReceiver(com.swakoza.pubertymod.main.networking.ExtraSyncToServerPacket.PACKET_ID, (packet, context) -> packet.handle(context.player()));
        EntityTrackingEvents.START_TRACKING.register(this::onBeginTracking);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> SwakozaSync.sendKnownPlayersToClient(handler.player));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> SwakozaSync.onPlayerLeft(handler.player));
    }

    private void onBeginTracking(Entity tracked, ServerPlayer syncTo) {
        if(tracked instanceof Player toSync) {
            PlayerConfig genderToSync = SwakozaPubertyMod.getPlayerById(toSync.getUUID());
            if(genderToSync == null) return;
            // Note that we intentionally don't check if we've previously synced a player with this code path;
            // because we use entity tracking to sync, it's entirely possible that one player would leave the
            // tracking distance of another, change their settings, and then re-enter their tracking distance;
            // we wouldn't sync while they're out of tracking distance, and as such, their settings would be out
            // of sync until they relog.
            SwakozaSync.sendToClient(syncTo, genderToSync);
        }
    }
}
