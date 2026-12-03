/*
 * Copyright (c) 2023-2026 swakoza
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.swakoza.pubertymod.render;

import com.swakoza.pubertymod.compat.TorsoPhysicsCompat;
import com.swakoza.pubertymod.main.entitydata.EntityConfig;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;

import javax.annotation.Nullable;

/**
 * 1.21.1: draws the shaped torso, thighs and the breasts <b>inside</b> the player model's own render pass,
 * so they follow every animation mod (see the 1.21.11 version for the full description). 1.21.1 has no
 * render states, so the drawn entity comes from {@code PlayerEntityModel.setAngles}.
 */
public final class BodyAttachment {
    public static final byte NONE = 0, BODY = 1, JACKET = 2, LEFT_LEG = 3, LEFT_PANTS = 4, RIGHT_LEG = 5, RIGHT_PANTS = 6;

    /** Draws the breasts of the entity being rendered into the body's buffer. Implemented by GenderLayer. */
    public interface BreastRenderer {
        void renderAttached(LivingEntity entity, MatrixStack.Entry body, VertexConsumer consumer, int light, int overlay, int color);
    }

    private final PlayerEntityModel<?> model;
    private final BreastRenderer breasts;
    private @Nullable LivingEntity entity;
    private @Nullable BodyShape shape;

    private BodyAttachment(PlayerEntityModel<?> model, BreastRenderer breasts) {
        this.model = model;
        this.breasts = breasts;
    }

    public static void attach(PlayerEntityModel<?> model, BreastRenderer breasts) {
        BodyAttachment owner = new BodyAttachment(model, breasts);
        tag(model.body, owner, BODY);
        tag(model.jacket, owner, JACKET);
        tag(model.leftLeg, owner, LEFT_LEG);
        tag(model.leftPants, owner, LEFT_PANTS);
        tag(model.rightLeg, owner, RIGHT_LEG);
        tag(model.rightPants, owner, RIGHT_PANTS);
    }

    private static void tag(ModelPart part, BodyAttachment owner, byte role) {
        ((SwakozaModelPart) (Object) part).swakozapuberty$attach(owner, role);
    }

    public static @Nullable BodyAttachment of(PlayerEntityModel<?> model) {
        return ((SwakozaModelPart) (Object) model.body).swakozapuberty$owner();
    }

    /** True while the parts are still vanilla parts (no resource-pack model replaced them). */
    public boolean ownsBody() {
        return this.model.body.getClass() == ModelPart.class;
    }

    /** From {@code PlayerEntityModel.setAngles}: remember what is about to be drawn. */
    public void prepare(LivingEntity entity) {
        this.entity = entity;
        this.shape = ownsBody() ? BodyShape.of(entity, entity.getEquippedStack(EquipmentSlot.LEGS)) : null;
    }

    /** Replaces (or follows) vanilla's {@code renderCuboids} for a tagged part. */
    public void render(byte role, MatrixStack.Entry entry, VertexConsumer consumer, int light, int overlay, int color, Runnable original) {
        BodyShape shape = this.shape;
        LivingEntity entity = this.entity;
        switch (role) {
            case BODY -> {
                if (entity != null && ownsBody()) {
                    // Physics follows the torso as drawn, after every animation mod posed it.
                    EntityConfig config = EntityConfig.getEntity(entity);
                    if (config != null) TorsoPhysicsCompat.capture(entity, config, this.model.body);
                }
                if (shape != null) {
                    BodyShapeMesh.torso(shape).emit(BodyShapeMesh.BODY_U, BodyShapeMesh.BODY_V, 0, entry, consumer, light, overlay, color);
                } else {
                    original.run();
                }
                if (entity != null && ownsBody()) this.breasts.renderAttached(entity, entry, consumer, light, overlay, color);
            }
            case JACKET -> {
                if (shape != null) {
                    BodyShapeMesh.torso(shape).emit(BodyShapeMesh.JACKET_U, BodyShapeMesh.JACKET_V, BodyShapeMesh.OVERLAY_DILATION, entry, consumer, light, overlay, color);
                } else {
                    original.run();
                }
            }
            case LEFT_LEG, RIGHT_LEG, LEFT_PANTS, RIGHT_PANTS -> {
                if (shape == null || !shape.shapesLegs()) {
                    original.run();
                    return;
                }
                boolean left = role == LEFT_LEG || role == LEFT_PANTS;
                boolean pants = role == LEFT_PANTS || role == RIGHT_PANTS;
                BodyShapeMesh.ProfiledBox leg = BodyShapeMesh.leg(shape, left);
                if (left) {
                    leg.emit(pants ? BodyShapeMesh.LEFT_PANTS_U : BodyShapeMesh.LEFT_LEG_U, pants ? BodyShapeMesh.LEFT_PANTS_V : BodyShapeMesh.LEFT_LEG_V,
                            pants ? BodyShapeMesh.OVERLAY_DILATION : 0, entry, consumer, light, overlay, color);
                } else {
                    leg.emit(pants ? BodyShapeMesh.RIGHT_PANTS_U : BodyShapeMesh.RIGHT_LEG_U, pants ? BodyShapeMesh.RIGHT_PANTS_V : BodyShapeMesh.RIGHT_LEG_V,
                            pants ? BodyShapeMesh.OVERLAY_DILATION : 0, entry, consumer, light, overlay, color);
                }
            }
            default -> original.run();
        }
    }
}
