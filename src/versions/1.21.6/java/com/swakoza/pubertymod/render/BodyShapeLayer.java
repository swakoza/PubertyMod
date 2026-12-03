/*
 * Copyright (c) 2023-2026 swakoza
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.swakoza.pubertymod.render;

import javax.annotation.Nonnull;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;

/**
 * The shaped body is drawn inside the model's own render pass by {@link BodyAttachment}, so this layer
 * draws nothing. It stays because the shared renderer mixin adds it.
 */
public class BodyShapeLayer extends FeatureRenderer<PlayerEntityRenderState, PlayerEntityModel> {
    public BodyShapeLayer(FeatureRendererContext<PlayerEntityRenderState, PlayerEntityModel> context) {
        super(context);
    }

    @Override
    public void render(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light, @Nonnull PlayerEntityRenderState state,
                       float limbAngle, float limbDistance) {
    }
}
