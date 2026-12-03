/*
 * Copyright (c) 2023-2026 swakoza
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.swakoza.pubertymod.main;

import com.swakoza.pubertymod.compat.EntityCompat;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;

/**
 * Client side of the hurt sound. Kept out of LivingEntityMixin so that the code merged into LivingEntity
 * never mentions client classes: Forge and NeoForge, unlike Fabric, do not strip client-only methods on
 * dedicated servers.
 */
@Environment(EnvType.CLIENT)
public final class ClientHurtSound {
	private ClientHurtSound() {}

	public static void onDamaged(LivingEntity entity) {
		MinecraftClient client = MinecraftClient.getInstance();
		if(client == null || client.player == null || client.world == null) return;
		if(entity instanceof PlayerEntity player && EntityCompat.getWorld(player).isClient()) {
			GenderHurtSound.play(player);
		}
	}
}
