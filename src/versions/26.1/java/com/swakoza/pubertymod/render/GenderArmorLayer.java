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

package com.swakoza.pubertymod.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.swakoza.pubertymod.main.SwakozaPubertyMod;
import com.swakoza.pubertymod.render.SwakozaModelRenderer.BreastModelBox;
import javax.annotation.Nonnull;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.ArmorModelSet;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.util.ARGB;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.EquipmentAssetManager;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.CommonColors;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.item.equipment.trim.ArmorTrim;

public class GenderArmorLayer<S extends HumanoidRenderState, M extends HumanoidModel<S>> extends GenderLayer<S, M> {
	private final EquipmentAssetManager equipmentModelLoader;
	protected final BreastModelBox lBoobArmor;
	protected final BreastModelBox rBoobArmor;
	protected final BreastModelBox lTrim;
	protected final BreastModelBox rTrim;
	/** Chestplate models of the player's armor layer that draw the breast plates inside their body pass. */
	private final List<BodyAttachment> attachedChestplates = new ArrayList<>();

	public GenderArmorLayer(RenderLayerParent<S, M> render, EquipmentAssetManager equipmentModelLoader) {
		super(render);
		this.equipmentModelLoader = equipmentModelLoader;
		this.lBoobArmor = new BreastModelBox(64, 32, 16, 17, -4F, 0.0F, 0F, 4, 5, 3, 0.0F, false);
		this.rBoobArmor = new BreastModelBox(64, 32, 20, 17, 0, 0.0F, 0F, 4, 5, 3, 0.0F, false);
		this.lTrim = new BreastModelBox(64, 32, 16, 17, -4F, 0.0F, 0F, 4, 5, 4, 0.001F, false);
		this.rTrim = new BreastModelBox(64, 32, 20, 17, 0, 0.0F, 0F, 4, 5, 4, 0.001F, false);
		attachToChestplateModels(render);
	}

	/**
	 * Players: the breast plates are drawn inside the chestplate model's body pass, so they follow every
	 * animation of the armor and are drawn in each of its passes (texture, dyed overlay, trim, glint) with
	 * that pass's texture and colour.
	 */
	private void attachToChestplateModels(RenderLayerParent<S, M> render) {
		if(!(render instanceof LivingEntityRenderer<?, ?, ?>)) return;
		try {
			for(RenderLayer<?, ?> layer : layers(render)) {
				if(!(layer instanceof HumanoidArmorLayer<?, ?, ?>)) continue;
				for(Field field : HumanoidArmorLayer.class.getDeclaredFields()) {
					if(field.getType() != ArmorModelSet.class) continue;
					field.setAccessible(true);
					if(field.get(layer) instanceof ArmorModelSet<?> models && models.chest() instanceof PlayerModel chestplate) {
						this.attachedChestplates.add(BodyAttachment.attachArmor(chestplate, this::renderAttachedPlates));
					}
				}
			}
		} catch(ReflectiveOperationException | RuntimeException e) {
			SwakozaPubertyMod.LOGGER.warn("Breast armor stays a separate layer: the armor models were not found", e);
		}
	}

	@SuppressWarnings("unchecked")
	private static List<RenderLayer<?, ?>> layers(Object renderer) throws IllegalAccessException {
		for(Field field : LivingEntityRenderer.class.getDeclaredFields()) {
			if(List.class.isAssignableFrom(field.getType())) {
				field.setAccessible(true);
				return (List<RenderLayer<?, ?>>) field.get(renderer);
			}
		}
		return List.of();
	}

	/** True when this player's breast plates are drawn by the chestplate model itself. */
	private boolean platesDrawnWithArmor(S state) {
		if(!(state instanceof AvatarRenderState)) return false;
		for(BodyAttachment chestplate : this.attachedChestplates) {
			if(!chestplate.ownsBody()) return false;
		}
		return !this.attachedChestplates.isEmpty();
	}

	@Override
	public void submit(PoseStack matrices, SubmitNodeCollector queue, int light, @Nonnull S state, float limbAngle, float limbDistance) {
		if(state.chestEquipment.isEmpty()) return;
		if(platesDrawnWithArmor(state)) return;
		super.submit(matrices, queue, light, state, limbAngle, limbDistance);
	}

	/** Draws both breast plates into one pass of the chestplate model (see BodyAttachment). */
	@SuppressWarnings("unchecked")
	private void renderAttachedPlates(AvatarRenderState playerState, PoseStack.Pose body, VertexConsumer consumer, int light, int overlay, int color) {
		S state = (S) playerState;
		if(state.chestEquipment.isEmpty()) return;
		LivingEntity entity = getEntity(state);
		if(entity == null) return;
		this.entityConfig = getConfig(entity);
		if(this.entityConfig == null) return;
		float tickProgress = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true);
		this.renderTickProgress = tickProgress;
		if(!setupRender(entity, state, tickProgress)) return;
		Equippable equippable = this.armorStack.get(DataComponents.EQUIPPABLE);
		if(equippable == null || equippable.slot() != EquipmentSlot.CHEST) return;

		float red = ARGB.redFloat(color), green = ARGB.greenFloat(color);
		float blue = ARGB.blueFloat(color), alpha = ARGB.alphaFloat(color);
		for(BreastSide side : BreastSide.values()) {
			PoseStack matrices = new PoseStack();
			matrices.last().pose().set(body.pose());
			matrices.last().normal().set(body.normal());
			setupTransformations(entity, state, null, matrices, side, false);
			applyPlateTransform(state, matrices, side);
			renderBox(side == BreastSide.LEFT ? this.lBoobArmor : this.rBoobArmor, matrices.last(), consumer, light, overlay,
					red, green, blue, alpha, this.deformation, this.backPlane);
		}
	}

	/** The plate sits just over the breast (and over the jacket layer when it is shown). */
	private void applyPlateTransform(S state, PoseStack matrices, BreastSide side) {
		if(getEntity(state) instanceof net.minecraft.world.entity.decoration.ArmorStand && this.entityConfig.hasJacketLayer()
				|| state instanceof AvatarRenderState playerState && playerState.showJacket) {
			matrices.translate(0, 0, -0.015f);
			matrices.scale(1.05f, 1.05f, 1.05f);
		}
		matrices.translate(side == BreastSide.LEFT ? 0.001f : -0.001f, 0.015f, -0.015f);
		matrices.scale(1.05f, 1f, 1f);
	}

	@Override
	protected void renderBreast(S state, PoseStack matrices, SubmitNodeCollector queue, int light, int overlay, BreastSide side) {
		LivingEntity entity = getEntity(state);
		if(entity == null) return;
		if(entity instanceof net.minecraft.world.entity.decoration.ArmorStand && !this.genderArmor.armorStandsCopySettings()) return;
		renderBreastArmor(state, matrices, queue, light, side);
	}

	protected void renderBreastArmor(S state, PoseStack matrices, SubmitNodeCollector queue, int light, BreastSide side) {
        BreastDeformation.Displacement deformation = this.deformation;
        BreastDeformation.BackPlane backPlane = this.backPlane;
		Equippable equippable = this.armorStack.get(DataComponents.EQUIPPABLE);
		if(equippable == null || equippable.slot() != EquipmentSlot.CHEST) return;

		ResourceKey<EquipmentAsset> assetKey = equippable.assetId().orElse(null);
		if(assetKey == null) return;

		boolean hasGlint = this.armorStack.hasFoil();
		matrices.pushPose();
		try {
			applyPlateTransform(state, matrices, side);

			BreastModelBox armorBox = side == BreastSide.LEFT ? this.lBoobArmor : this.rBoobArmor;
			EquipmentClientInfo equipmentModel = this.equipmentModelLoader.get(assetKey);
			for(EquipmentClientInfo.Layer layer : equipmentModel.getLayers(EquipmentClientInfo.LayerType.HUMANOID)) {
				Identifier texture = layer.usePlayerTexture() ? getTexture(state) : layer.getTextureLocation(EquipmentClientInfo.LayerType.HUMANOID);
				if(texture == null) continue;
				int color = getLayerColor(layer, this.armorStack);
				queue.submitCustomGeometry(matrices, RenderLayerCompat.armorCutoutNoCull(texture), (entry, vertexConsumer) -> renderBox(armorBox, entry, vertexConsumer, light, OverlayTexture.NO_OVERLAY,
						net.minecraft.util.ARGB.redFloat(color),
						net.minecraft.util.ARGB.greenFloat(color),
						net.minecraft.util.ARGB.blueFloat(color),
						net.minecraft.util.ARGB.alphaFloat(color), deformation, backPlane));
				if(hasGlint) {
					queue.submitCustomGeometry(matrices, ArmorRenderCompat.layerGlint(texture), (entry, vertexConsumer) -> renderBox(armorBox, entry, vertexConsumer, light, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, 1f, deformation, backPlane));
				}
			}

			ArmorTrim trim = this.armorStack.get(DataComponents.TRIM);
			if(trim != null) {
				renderArmorTrim(assetKey, equipmentModel, matrices, queue, light, trim, hasGlint, side);
			}
		} catch(Exception e) {
			SwakozaPubertyMod.LOGGER.error("Failed to render breast armor", e);
		} finally {
			matrices.popPose();
		}
	}

	private static int getLayerColor(EquipmentClientInfo.Layer layer, ItemStack stack) {
		if(layer.dyeable().isEmpty()) return CommonColors.WHITE;
		int defaultColor = layer.dyeable().get().colorWhenUndyed().orElse(-6265536);
		return DyedItemColor.getOrDefault(stack, defaultColor);
	}

	protected void renderArmorTrim(ResourceKey<EquipmentAsset> assetKey, EquipmentClientInfo equipmentModel, PoseStack matrices,
			SubmitNodeCollector queue, int light, ArmorTrim trim, boolean hasGlint, BreastSide side) {
        BreastDeformation.Displacement deformation = this.deformation;
        BreastDeformation.BackPlane backPlane = this.backPlane;
		BreastModelBox trimBox = side == BreastSide.LEFT ? this.lTrim : this.rTrim;
		ArmorRenderCompat.submitTrim(queue, matrices, trim, assetKey, equipmentModel,
				(entry, vertexConsumer) -> renderBox(trimBox, entry, vertexConsumer, light, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, 1f, deformation, backPlane));
		if(hasGlint) {
			queue.submitCustomGeometry(matrices, ArmorRenderCompat.trimGlint(), (entry, vertexConsumer) -> renderBox(trimBox, entry, vertexConsumer, light, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, 1f, deformation, backPlane));
		}
	}
}
