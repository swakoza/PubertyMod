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

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Future;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import com.mojang.logging.LogUtils;
import com.swakoza.pubertymod.main.entitydata.PlayerConfig;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import org.slf4j.Logger;

/** Shared client state. Loader entry points: FabricClientEntrypoint, and the NeoForge / Forge mod classes. */
public class SwakozaPubertyMod {
	public static final String VERSION = "3.1";
  	public static final String MODID = "swakozas_puberty_mod";
	public static final Logger LOGGER = LogUtils.getLogger();
	public static final Map<UUID, PlayerConfig> PLAYER_CACHE = new java.util.concurrent.ConcurrentHashMap<>(); // client and integrated server share it

  	public static void initClient() {
		CustomHurtSoundManager.ensureSoundDirectory();
    }

	public static @Nullable PlayerConfig getPlayerById(UUID id) {
		  return PLAYER_CACHE.get(id);
	}

	public static @Nonnull PlayerConfig getOrAddPlayerById(UUID id) {
		return PLAYER_CACHE.computeIfAbsent(id, PlayerConfig::new);
	}

	/**
	 * For data that arrives over the network: like {@link #getOrAddPlayerById}, but returns null instead of adding
	 * a new player once the cache is full, so a server cannot grow it without bound with made-up UUIDs.
	 */
	public static @Nullable PlayerConfig getOrAddRemotePlayer(UUID id) {
		PlayerConfig known = PLAYER_CACHE.get(id);
		if (known != null) return known;
		if (PLAYER_CACHE.size() >= com.swakoza.pubertymod.main.serverapi.ServerApi.MAX_REMOTE_PLAYERS) return null;
		return getOrAddPlayerById(id);
	}

  	public static Future<Optional<PlayerConfig>> loadGenderInfo(UUID uuid, boolean markForSync) {
	    return CompletableFuture.supplyAsync(() -> Optional.ofNullable(PlayerConfig.loadCachedPlayer(uuid, markForSync)), Util.ioPool());
  	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MODID, path);
	}
}
