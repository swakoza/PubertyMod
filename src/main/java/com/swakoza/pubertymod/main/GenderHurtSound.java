/*
 * Copyright (c) 2023-2026 swakoza
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.swakoza.pubertymod.main;

import com.swakoza.pubertymod.compat.EntityCompat;
import com.swakoza.pubertymod.main.entitydata.PlayerConfig;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.sound.SoundEvent;

/** Plays a player's gender hurt sound (custom sounds on the client). Used by LivingEntityMixin. */
public final class GenderHurtSound {
	private GenderHurtSound() {}

	public static void play(PlayerEntity player) {
		PlayerConfig genderPlayer = SwakozaPubertyMod.getPlayerById(player.getUuid());
		if(genderPlayer == null || !genderPlayer.hasHurtSounds()) return;

		SoundEvent hurtSound = genderPlayer.getGender().getHurtSound();
		if(hurtSound != null) {
			if(EntityCompat.getWorld(player).isClient() && CustomHurtSoundManager.playRandom(player, genderPlayer.getCustomHurtSounds(), genderPlayer.getHurtSoundVolume(), genderPlayer.shouldOverlayHurtSounds())) {
				return;
			}
			float pitch = (player.getRandom().nextFloat() - player.getRandom().nextFloat()) * 0.2F + 1.0F;
			player.playSound(hurtSound, genderPlayer.getHurtSoundVolume(), pitch);
		}
	}
}
