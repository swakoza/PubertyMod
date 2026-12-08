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

package com.swakoza.pubertymod.main.networking;

import com.swakoza.pubertymod.main.entitydata.PlayerConfig;
import com.swakoza.pubertymod.compat.EntityCompat;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import com.swakoza.pubertymod.platform.Network;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public class SwakozaSync {
	private static final Set<UUID> REQUESTED_PLAYER_DATA = new HashSet<>();


	/** Send the detailed physics/body values of {@code toSync} to every other player that understands them. */
	public static void sendExtraToAllClients(ServerPlayerEntity toSync, PlayerConfig playerConfig) {
		if(playerConfig == null) return;
		ExtraSyncToClientPacket packet = new ExtraSyncToClientPacket(playerConfig);
		EntityCompat.getWorld(toSync).getServer().getPlayerManager().getPlayerList().forEach((sendTo) -> {
			if (!sendTo.getUuid().equals(toSync.getUuid()) && Network.canSendToPlayer(sendTo, ExtraSyncToClientPacket.PACKET_ID)) {
				Network.sendToPlayer(sendTo, packet);
			}
		});
	}

	private static void sendExtraToClient(ServerPlayerEntity sendTo, PlayerConfig toSync) {
		if (Network.canSendToPlayer(sendTo, ExtraSyncToClientPacket.PACKET_ID)) {
			Network.sendToPlayer(sendTo, new ExtraSyncToClientPacket(toSync));
		}
	}

	/**
	 * Sync a player's configuration to all connected players
	 *
	 * @param toSync       The {@link ServerPlayerEntity player} to sync
	 * @param playerConfig The {@link PlayerConfig configuration} for the target player
	 */
	public static void sendToAllClients(ServerPlayerEntity toSync, PlayerConfig playerConfig) {
		if(playerConfig == null) return;

		SyncToClientPacket syncPacket = new SyncToClientPacket(playerConfig);
		EntityCompat.getWorld(toSync).getServer().getPlayerManager().getPlayerList().forEach((sendTo) -> {
            if (!sendTo.getUuid().equals(toSync.getUuid()) && Network.canSendToPlayer(sendTo, SyncToClientPacket.PACKET_ID)) {
                Network.sendToPlayer(sendTo, syncPacket);
            }
        });
	}

	/**
	 * A player left: a dedicated server forgets their look (they upload it again when they come back), so the
	 * server does not keep one entry for every player that ever joined. The integrated server shares the cache
	 * with its own client, so it keeps them.
	 */
	public static void onPlayerLeft(ServerPlayerEntity player) {
		MinecraftServer server = EntityCompat.getWorld(player).getServer();
		if (server != null && server.isDedicated()) com.swakoza.pubertymod.main.SwakozaPubertyMod.PLAYER_CACHE.remove(player.getUuid());
	}

	public static void sendKnownPlayersToClient(ServerPlayerEntity sendTo) {
		MinecraftServer server = EntityCompat.getWorld(sendTo).getServer();
		server.getPlayerManager().getPlayerList().forEach((player) -> {
			if (player.getUuid().equals(sendTo.getUuid())) {
				return;
			}

			PlayerConfig playerConfig = com.swakoza.pubertymod.main.SwakozaPubertyMod.getPlayerById(player.getUuid());
			if (playerConfig != null && Network.canSendToPlayer(sendTo, SyncToClientPacket.PACKET_ID)) {
				Network.sendToPlayer(sendTo, new SyncToClientPacket(playerConfig));
				sendExtraToClient(sendTo, playerConfig);
			}
		});
	}

	/**
	 * Sync a player's configuration to another connected player
	 *
	 * @param sendTo The {@link ServerPlayerEntity player} to send the sync to
	 * @param toSync The {@link PlayerConfig configuration} for the player being synced
	 */
	public static void sendToClient(ServerPlayerEntity sendTo, PlayerConfig toSync) {
		if(Network.canSendToPlayer(sendTo, SyncToClientPacket.PACKET_ID)) {
			Network.sendToPlayer(sendTo, new SyncToClientPacket(toSync));
			sendExtraToClient(sendTo, toSync);
		}
	}

	/**
	 * Send the client player's configuration to the server for syncing to other players
	 *
	 * @param plr The {@link PlayerConfig configuration} for the client player
	 */
	@Environment(EnvType.CLIENT)
	public static void sendToServer(PlayerConfig plr) {
	    if(plr == null || !plr.needsSync) return;
	    // A server plugin speaking the server API gets one packet; everything else gets the original two.
	    // The look as the player chose it, not as a server's limits show it to them.
	    com.swakoza.pubertymod.main.serverapi.ServerRules.withoutLimits(() -> {
	        if (!com.swakoza.pubertymod.main.serverapi.ClientServerApi.upload(plr)) {
	            Network.sendToServer(new SyncToServerPacket(plr));
	            if (Network.canSendToServer(ExtraSyncToServerPacket.PACKET_ID)) {
	                Network.sendToServer(new ExtraSyncToServerPacket(plr));
	            }
	        }
	    });
	    plr.needsSync = false;
	}

	@Environment(EnvType.CLIENT)
	public static void requestPlayerData(UUID uuid) {
		if (!com.swakoza.pubertymod.main.serverapi.ServerRules.followsServer()) return;
		if (!Network.canSendToServer(RequestPlayerDataPacket.PACKET_ID)) {
			return;
		}

		if (!REQUESTED_PLAYER_DATA.add(uuid)) {
			return;
		}

		Network.sendToServer(new RequestPlayerDataPacket(uuid));
	}

	@Environment(EnvType.CLIENT)
	public static void clearRequestedPlayerData() {
		REQUESTED_PLAYER_DATA.clear();
	}

	@Environment(EnvType.CLIENT)
	public static void markPlayerDataReceived(UUID uuid) {
		REQUESTED_PLAYER_DATA.remove(uuid);
	}
}
