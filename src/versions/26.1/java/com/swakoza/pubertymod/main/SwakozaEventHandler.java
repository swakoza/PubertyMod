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

import com.swakoza.pubertymod.gui.screen.SwakozaPlayerListScreen;
import com.swakoza.pubertymod.gui.screen.WardrobeBrowserScreen;
import com.mojang.blaze3d.platform.InputConstants;
import com.swakoza.pubertymod.compat.KeyBindingCompat;
import com.swakoza.pubertymod.main.entitydata.EntityConfig;
import com.swakoza.pubertymod.main.entitydata.PlayerConfig;
import com.swakoza.pubertymod.main.networking.SyncToServerPacket;
import com.swakoza.pubertymod.main.networking.SwakozaSync;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.UUID;

@Environment(EnvType.CLIENT)
public class SwakozaEventHandler {
	public static final KeyMapping toggleEditGUI = KeyBindingCompat.create("key.swakozas_puberty_mod.gender_menu", com.swakoza.pubertymod.compat.KeyBindingCompat.keyboardType(), InputConstants.KEY_G, SwakozaPubertyMod.id("generic"));
	public static final KeyMapping editTargetPlayerGUI = KeyBindingCompat.create("key.swakozas_puberty_mod.target_player_menu", com.swakoza.pubertymod.compat.KeyBindingCompat.keyboardType(), InputConstants.KEY_H, SwakozaPubertyMod.id("generic"));
	private static long timer = 0;
	/** The connection we last ticked on; a proxy moving us to another server opens a new one without a disconnect. */
	private static Object lastConnection;

	public static void onEntityLoad(Entity entity, Level world) {
		if(!world.isClientSide() || Minecraft.getInstance().player == null) return;
		if(entity instanceof AbstractClientPlayer plr) {
			UUID uuid = plr.getUUID();
			PlayerConfig aPlr = SwakozaPubertyMod.getPlayerById(plr.getUUID());
			if(aPlr == null) {
				aPlr = new PlayerConfig(uuid);
				SwakozaPubertyMod.PLAYER_CACHE.put(uuid, aPlr);
				SwakozaPubertyMod.loadGenderInfo(uuid, uuid.equals(Minecraft.getInstance().player.getUUID()));
			}
		}
	}

	public static void onEntityUnload(Entity entity, Level world) {
		// note that we don't attempt to unload players; they're instead only ever unloaded once we leave a world
		EntityConfig.ENTITY_CACHE.remove(entity.getUUID());
	}

	public static void onClientTick(Minecraft client) {
		if(client.level == null || client.player == null) return;
		Object connection = client.getConnection();
		if (connection != lastConnection) {
			if (lastConnection != null) com.swakoza.pubertymod.main.serverapi.ClientServerApi.onServerChanged(client.player.getUUID());
			lastConnection = connection;
		}

		// Only attempt to sync if the server will accept the packet, and only once every 5 ticks, or around 4 times a second
		com.swakoza.pubertymod.main.serverapi.ClientServerApi.tick(client);
		if((com.swakoza.pubertymod.platform.Network.canSendToServer(SyncToServerPacket.PACKET_ID)
				|| com.swakoza.pubertymod.platform.Network.canSendToServer(com.swakoza.pubertymod.main.serverapi.AppearancePacket.PACKET_ID)) && timer++ % 5 == 0) {
			PlayerConfig aPlr = SwakozaPubertyMod.getPlayerById(client.player.getUUID());
			// sendToServer will only actually send a packet if any changes have been made that need to be synced,
			// or if we haven't synced before.
			if(aPlr != null) SwakozaSync.sendToServer(aPlr);
		}

		if(toggleEditGUI.consumeClick() && com.swakoza.pubertymod.compat.ScreenCompat.current() == null) {
			com.swakoza.pubertymod.compat.ScreenCompat.set(new SwakozaPlayerListScreen());
		}

		if(editTargetPlayerGUI.consumeClick() && com.swakoza.pubertymod.compat.ScreenCompat.current() == null) {
			openTargetPlayerMenu(client);
		}
	}

	private static void openTargetPlayerMenu(Minecraft client) {
		HitResult target = client.hitResult;
		if(!(target instanceof EntityHitResult entityHitResult)) return;
		if(!(entityHitResult.getEntity() instanceof Player targetPlayer)) return;

		PlayerConfig targetConfig = SwakozaPubertyMod.getOrAddPlayerById(targetPlayer.getUUID());
		if(!targetPlayer.getUUID().equals(client.player.getUUID()) && targetConfig.getSyncStatus() == PlayerConfig.SyncStatus.UNKNOWN) {
			SwakozaSync.requestPlayerData(targetPlayer.getUUID());
		}
		String blocked = com.swakoza.pubertymod.main.serverapi.ServerRules.editBlockedReason(targetPlayer.getUUID(), client.player.getUUID());
		if (blocked != null) {
			client.player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable(blocked));
			return;
		}
		com.swakoza.pubertymod.compat.ScreenCompat.set(new WardrobeBrowserScreen(null, targetPlayer.getUUID()));
	}

	public static void disconnect(ClientPacketListener networkHandler, Minecraft client) {
		SwakozaPubertyMod.PLAYER_CACHE.clear();
		SwakozaSync.clearRequestedPlayerData();
		com.swakoza.pubertymod.main.serverapi.ServerRules.reset();
		EntityConfig.ENTITY_CACHE.clear();
		lastConnection = null;
	}
}
