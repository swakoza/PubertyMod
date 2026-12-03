/*
 * Copyright (c) 2023-2026 swakoza
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.swakoza.pubertymod.mixins;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.swakoza.pubertymod.main.SwakozaPubertyMod;
import com.swakoza.pubertymod.render.BodyAttachment;
import com.swakoza.pubertymod.render.SwakozaModelPart;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import javax.annotation.Nullable;

/**
 * Hooks the exact place where a model part draws its cubes. Wrapping (not redirecting) the call keeps
 * other mods' hooks on the same call working; untagged parts cost one byte comparison.
 */
@Mixin(ModelPart.class)
public abstract class ModelPartMixin implements SwakozaModelPart {
	@Unique private byte swakozapuberty$role;
	@Unique private @Nullable BodyAttachment swakozapuberty$owner;
	@Unique private static boolean swakozapuberty$reported;

	@Override
	public byte swakozapuberty$role() {
		return this.swakozapuberty$role;
	}

	@Override
	public @Nullable BodyAttachment swakozapuberty$owner() {
		return this.swakozapuberty$owner;
	}

	@Override
	public void swakozapuberty$attach(BodyAttachment owner, byte role) {
		this.swakozapuberty$owner = owner;
		this.swakozapuberty$role = role;
	}

	@WrapOperation(method = "render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumer;III)V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/ModelPart;renderCuboids(Lnet/minecraft/client/util/math/MatrixStack$Entry;Lnet/minecraft/client/render/VertexConsumer;III)V"))
	private void swakozapuberty$drawShapedBody(ModelPart part, MatrixStack.Entry entry, VertexConsumer consumer, int light, int overlay, int color,
	                                           Operation<Void> original) {
		BodyAttachment owner = this.swakozapuberty$owner;
		if (owner == null || this.swakozapuberty$role == BodyAttachment.NONE) {
			original.call(part, entry, consumer, light, overlay, color);
			return;
		}
		boolean[] drawn = {false};
		Runnable vanilla = () -> {
			drawn[0] = true;
			original.call(part, entry, consumer, light, overlay, color);
		};
		try {
			owner.render(this.swakozapuberty$role, entry, consumer, light, overlay, color, vanilla);
		} catch (RuntimeException e) {
			if (!swakozapuberty$reported) {
				swakozapuberty$reported = true;
				SwakozaPubertyMod.LOGGER.error("Failed to draw the shaped body; falling back to the vanilla model", e);
			}
			if (!drawn[0]) original.call(part, entry, consumer, light, overlay, color);
		}
	}
}
