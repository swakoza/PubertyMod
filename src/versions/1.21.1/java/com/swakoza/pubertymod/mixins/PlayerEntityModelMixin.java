/*
 * Copyright (c) 2023-2026 swakoza
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.swakoza.pubertymod.mixins;

import com.swakoza.pubertymod.render.BodyAttachment;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Tells the body attachment which player is about to be drawn. Runs at the very end of {@code setAngles},
 * after vanilla and most animation mods; nothing here changes any part's transform.
 */
@Environment(EnvType.CLIENT)
@Mixin(value = PlayerEntityModel.class, priority = 1500)
public abstract class PlayerEntityModelMixin<T extends LivingEntity> {
	@Inject(method = "setAngles(Lnet/minecraft/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
	private void swakozapuberty$prepareBody(T entity, float limbAngle, float limbDistance, float animationProgress,
	                                        float headYaw, float headPitch, CallbackInfo ci) {
		BodyAttachment owner = BodyAttachment.of((PlayerEntityModel<?>) (Object) this);
		if (owner != null) owner.prepare(entity);
	}
}
