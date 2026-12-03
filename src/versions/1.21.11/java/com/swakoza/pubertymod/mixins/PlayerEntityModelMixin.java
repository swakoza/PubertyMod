/*
 * Copyright (c) 2023-2026 swakoza
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.swakoza.pubertymod.mixins;

import com.swakoza.pubertymod.render.BodyAttachment;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 1.21.10+: tells the body attachment which player is about to be drawn. Runs at the very end of
 * {@code setAngles}, after vanilla — and, with normal priority, after most animation mods — so nothing
 * here changes any part's transform: the parts are drawn wherever those mods put them.
 */
@Environment(EnvType.CLIENT)
@Mixin(value = PlayerEntityModel.class, priority = 1500)
public abstract class PlayerEntityModelMixin {
	@Inject(method = "setAngles(Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;)V", at = @At("TAIL"))
	private void swakozapuberty$prepareBody(PlayerEntityRenderState state, CallbackInfo ci) {
		BodyAttachment owner = BodyAttachment.of((PlayerEntityModel) (Object) this);
		if (owner != null) owner.prepare(state);
	}
}
