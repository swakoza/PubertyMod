/*
 * Copyright (c) 2023-2026 swakoza
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.swakoza.pubertymod.render;

import com.swakoza.pubertymod.compat.PalPhysicsCompat;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;

import javax.annotation.Nullable;

/**
 * Draws the shaped torso, thighs and the breasts <b>inside</b> the player model's own render pass.
 *
 * <p>Animation mods (PlayerAnimator / PAL, Emotecraft, Better Combat, Not Enough Animations, …),
 * resource-pack models and anything else that moves the body does so either through the model parts'
 * transforms or around the call that draws them. Because this code runs exactly where vanilla draws the
 * body's cubes, with the same matrix, vertex buffer, light, overlay and colour, it follows every such
 * change automatically, including outlines (glowing) and translucency (invisibility).</p>
 *
 * <p>If another mod draws the body geometry itself — a resource-pack model (EMF / Fresh Animations
 * replaces the parts with its own classes) or a bending animation (bendable_cuboids) — the vanilla
 * body is left to that mod and only the breasts are added, still attached to that body.</p>
 */
public final class BodyAttachment {
    public static final byte NONE = 0, BODY = 1, JACKET = 2, LEFT_LEG = 3, LEFT_PANTS = 4, RIGHT_LEG = 5, RIGHT_PANTS = 6,
            ARMOR_BODY = 7;

    /**
     * Draws into the buffer of the part being rendered. GenderLayer draws the breasts into the skin pass of
     * the player model; GenderArmorLayer draws the breast plates into every pass of the chestplate model
     * (armor texture, dyed overlay, trim, enchantment glint), so each pass gets its own texture and colour.
     */
    public interface BreastRenderer {
        void renderAttached(PlayerEntityRenderState state, MatrixStack.Entry body, VertexConsumer consumer, int light, int overlay, int color);
    }

    private final PlayerEntityModel model;
    private final BreastRenderer breasts;
    private final boolean armor;
    // Per render: setAngles runs right before the model is drawn, on the render thread.
    private @Nullable PlayerEntityRenderState state;
    private @Nullable BodyShape shape;

    private BodyAttachment(PlayerEntityModel model, BreastRenderer breasts, boolean armor) {
        this.model = model;
        this.breasts = breasts;
        this.armor = armor;
    }

    /** Called once for the main model of each player renderer (not for armor models). */
    public static void attach(PlayerEntityModel model, BreastRenderer breasts) {
        BodyAttachment owner = new BodyAttachment(model, breasts, false);
        tag(model.body, owner, BODY);
        tag(model.jacket, owner, JACKET);
        tag(model.leftLeg, owner, LEFT_LEG);
        tag(model.leftPants, owner, LEFT_PANTS);
        tag(model.rightLeg, owner, RIGHT_LEG);
        tag(model.rightPants, owner, RIGHT_PANTS);
    }

    /** Called once for the chestplate model of each player renderer's armor layer. */
    public static BodyAttachment attachArmor(PlayerEntityModel chestplateModel, BreastRenderer plates) {
        BodyAttachment owner = new BodyAttachment(chestplateModel, plates, true);
        tag(chestplateModel.body, owner, ARMOR_BODY);
        return owner;
    }

    private static void tag(ModelPart part, BodyAttachment owner, byte role) {
        ((SwakozaModelPart) (Object) part).swakozapuberty$attach(owner, role);
    }

    public static @Nullable BodyAttachment of(PlayerEntityModel model) {
        return ((SwakozaModelPart) (Object) model.body).swakozapuberty$owner();
    }

    /**
     * True when the body of this model can be drawn by us: the parts are still vanilla parts
     * (no resource-pack model replaced them). Otherwise the old feature-layer path is used.
     */
    public boolean ownsBody() {
        return this.model.body.getClass() == ModelPart.class;
    }

    /** From {@code PlayerEntityModel.setAngles}: remember what is about to be drawn. */
    public void prepare(PlayerEntityRenderState state) {
        this.state = state;
        if (this.armor) {
            this.shape = null;
            return;
        }
        BodyShape shape = null;
        if (ownsBody() && state instanceof SwakozaEntityRenderState accessor) {
            LivingEntity entity = accessor.swakozapuberty$getEntity();
            shape = BodyShape.of(entity, state.equippedLegsStack);
            if (shape != null && entity != null && PalPhysicsCompat.isBending(entity)) shape = null;
        }
        this.shape = shape;
    }

    /**
     * Physics follows the torso as it is actually drawn: this runs after every animation mod has posed
     * the model (PAL, Emotecraft, Punchy Moves, Better Combat, …), unlike the capture made when the
     * frame is prepared. Without PAL (e.g. on Forge) this is what tilts the breasts' gravity and inertia
     * with the animated torso.
     */
    private void captureTorsoPose(@Nullable PlayerEntityRenderState state) {
        if (state == null || !ownsBody() || !(state instanceof SwakozaEntityRenderState accessor)) return;
        LivingEntity entity = accessor.swakozapuberty$getEntity();
        if (entity == null) return;
        com.swakoza.pubertymod.main.entitydata.EntityConfig config = com.swakoza.pubertymod.main.entitydata.EntityConfig.getEntity(entity);
        if (config != null) com.swakoza.pubertymod.compat.TorsoPhysicsCompat.capture(entity, config, this.model.body);
    }

    /**
     * Replaces (or follows) vanilla's {@code renderCuboids} for a tagged part.
     *
     * @param original draws the vanilla cubes
     */
    public void render(byte role, MatrixStack.Entry entry, VertexConsumer consumer, int light, int overlay, int color, Runnable original) {
        BodyShape shape = this.shape;
        PlayerEntityRenderState state = this.state;
        switch (role) {
            case BODY -> {
                captureTorsoPose(state);
                if (shape != null) {
                    BodyShapeMesh.torso(shape).emit(BodyShapeMesh.BODY_U, BodyShapeMesh.BODY_V, 0, entry, consumer, light, overlay, color);
                } else {
                    original.run();
                }
                if (state != null && ownsBody()) {
                    this.breasts.renderAttached(state, entry, consumer, light, overlay, color);
                }
            }
            case ARMOR_BODY -> {
                original.run();
                if (state != null && ownsBody()) {
                    this.breasts.renderAttached(state, entry, consumer, light, overlay, color);
                }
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
