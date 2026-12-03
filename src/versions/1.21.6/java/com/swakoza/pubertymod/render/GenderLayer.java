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

package com.swakoza.pubertymod.render;

import com.swakoza.pubertymod.api.IGenderArmor;
import com.swakoza.pubertymod.compat.EntityCompat;
import com.swakoza.pubertymod.compat.TorsoPhysicsCompat;
import com.swakoza.pubertymod.compat.PalPhysicsCompat;
import com.swakoza.pubertymod.gui.SwakozaPreviewPlayerEntity;
import com.swakoza.pubertymod.compat.ModelPartCompat;
import com.swakoza.pubertymod.compat.RenderTickCompat;
import com.swakoza.pubertymod.main.SwakozaPubertyMod;
import com.swakoza.pubertymod.main.SwakozaHelper;
import com.swakoza.pubertymod.main.entitydata.Breasts;
import com.swakoza.pubertymod.main.entitydata.EntityConfig;
import com.swakoza.pubertymod.physics.BreastPhysics;
import com.swakoza.pubertymod.render.SwakozaModelRenderer.BreastModelBox;
import com.swakoza.pubertymod.render.SwakozaModelRenderer.OverlayModelBox;
import com.swakoza.pubertymod.render.SwakozaModelRenderer.PositionTextureVertex;
import java.util.ConcurrentModificationException;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.ArmorStandEntityRenderer;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.ArmorStandEntityRenderState;
import net.minecraft.client.render.entity.state.BipedEntityRenderState;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.effect.StatusEffectUtil;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ColorHelper;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector4f;

public class GenderLayer<S extends BipedEntityRenderState, M extends BipedEntityModel<S>> extends FeatureRenderer<S, M> {
    private BreastModelBox lBreast;
    private BreastModelBox rBreast;
    private final OverlayModelBox lBreastWear;
    private final OverlayModelBox rBreastWear;
    private float preBreastSize = 0f;
    private int previousDepth = -1;
    protected BreastDeformation.Displacement deformation = BreastDeformation.Displacement.ZERO;
    protected BreastDeformation.BackPlane backPlane;
    protected float lPhysPositionZ, rPhysPositionZ;
    protected float renderTickProgress;
    protected float rawBustSize;
    private Breasts breasts;
    protected ItemStack armorStack = ItemStack.EMPTY;
    protected IGenderArmor genderArmor;
    protected boolean isChestplateOccupied;
    protected boolean bounceEnabled;
    protected boolean breathingAnimation;
    protected float breastOffsetX;
    protected float breastOffsetY;
    protected float breastOffsetZ;
    protected float lPhysPositionY;
    protected float lPhysPositionX;
    protected float rPhysPositionY;
    protected float rTotalX;
    protected float lPhysBounceRotation;
    protected float rPhysBounceRotation;
    protected float breastSize;
    protected float zOffset;
    protected float outwardAngle;
    protected EntityConfig entityConfig;

    public GenderLayer(FeatureRendererContext<S, M> render) {
        super(render);
        this.lBreast = new BreastModelBox(64, 64, 16, 17, -4F, 0.0F, 0F, 4, 5, 4, 0.0F, false);
        this.rBreast = new BreastModelBox(64, 64, 20, 17, 0, 0.0F, 0F, 4, 5, 4, 0.0F, false);
        this.lBreastWear = new OverlayModelBox(true, 64, 64, 17, 34, -4F, 0.0F, 0F, 4, 5, 3, 0.0F, false);
        this.rBreastWear = new OverlayModelBox(false, 64, 64, 21, 34, 0, 0.0F, 0F, 4, 5, 3, 0.0F, false);
        // Players: the breasts are drawn inside the body's own render pass (see BodyAttachment),
        // so they follow every animation mod. Armor layers keep the feature path.
        if (!(this instanceof GenderArmorLayer) && render.getModel() instanceof PlayerEntityModel playerModel) {
            BodyAttachment.attach(playerModel, this::renderAttached);
        }
    }

    /** True when this player's breasts are drawn by the body itself instead of by this feature layer. */
    private boolean drawnWithBody(S state) {
        if (this instanceof GenderArmorLayer || !(state instanceof PlayerEntityRenderState)) return false;
        if (!(getContextModel() instanceof PlayerEntityModel playerModel)) return false;
        BodyAttachment owner = BodyAttachment.of(playerModel);
        return owner != null && owner.ownsBody();
    }

    @SuppressWarnings("unchecked")
    private void renderAttached(PlayerEntityRenderState playerState, MatrixStack.Entry body, VertexConsumer consumer, int light, int overlay, int color) {
        S state = (S) playerState;
        LivingEntity entity = getEntity(state);
        if (entity == null) return;
        this.entityConfig = getConfig(entity);
        if (this.entityConfig == null) return;
        float tickProgress = RenderTickCompat.getTickProgress(MinecraftClient.getInstance(), true);
        this.renderTickProgress = tickProgress;
        if (!setupRender(entity, state, tickProgress)) return;
        float alpha = ((color >>> 24) & 0xFF) / 255.0F;
        for (BreastSide side : BreastSide.values()) {
            MatrixStack matrices = new MatrixStack();
            matrices.peek().getPositionMatrix().set(body.getPositionMatrix());
            matrices.peek().getNormalMatrix().set(body.getNormalMatrix());
            setupTransformations(entity, state, null, matrices, side, false);
            renderBox(side == BreastSide.LEFT ? this.lBreast : this.rBreast, matrices.peek(), consumer, light, overlay, 1f, 1f, 1f, alpha);
            if (hasJacketLayer(state, entity)) {
                matrices.translate(0, 0, -0.015f);
                matrices.scale(1.05f, 1.05f, 1.05f);
                renderBox(side == BreastSide.LEFT ? this.lBreastWear : this.rBreastWear, matrices.peek(), consumer, light, overlay, 1f, 1f, 1f, alpha);
            }
        }
    }

    @Override
    public void render(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light, @Nonnull S state, float limbAngle, float limbDistance) {
        LivingEntity entity = getEntity(state);
        if (entity == null) return;

        this.entityConfig = getConfig(entity);
        if (this.entityConfig == null) return;

            float tickProgress = RenderTickCompat.getTickProgress(MinecraftClient.getInstance(), true);
        this.renderTickProgress = tickProgress;
        try {
            if (!setupRender(entity, state, tickProgress)) return;

            int overlay = LivingEntityRenderer.getOverlay(state, 0.0F);
            ModelPart body = getContextModel().body;
            TorsoPhysicsCompat.capture(entity, this.entityConfig, body);
            if (drawnWithBody(state)) return;

            matrices.push();
            try {
                setupTransformations(entity, state, body, matrices, BreastSide.LEFT);
                renderBreast(state, matrices, vertexConsumers, light, overlay, BreastSide.LEFT);
            } finally {
                matrices.pop();
            }

            matrices.push();
            try {
                setupTransformations(entity, state, body, matrices, BreastSide.RIGHT);
                renderBreast(state, matrices, vertexConsumers, light, overlay, BreastSide.RIGHT);
            } finally {
                matrices.pop();
            }
        } catch (Exception e) {
            SwakozaPubertyMod.LOGGER.error("Failed to render breast layer", e);
        }
    }

    protected @Nullable LivingEntity getEntity(S state) {
        if (state instanceof SwakozaEntityRenderState accessor) {
            return accessor.swakozapuberty$getEntity();
        }
        return null;
    }

    protected @Nullable Identifier getTexture(S state) {
        if (state instanceof PlayerEntityRenderState playerState) {
            return playerState.skinTextures.texture();
        }
        if (state instanceof ArmorStandEntityRenderState) {
            return ArmorStandEntityRenderer.TEXTURE;
        }
        return null;
    }

    protected @Nullable RenderLayer getRenderLayer(S state) {
        Identifier texture = getTexture(state);
        if (texture == null) return null;
        boolean bodyVisible = !state.invisible;
        boolean translucent = !bodyVisible && !state.invisibleToPlayer;
        if (translucent) return RenderLayerCompat.itemEntityTranslucentCull(texture);
        if (bodyVisible) return RenderLayerCompat.entityTranslucent(texture);
        return state.hasOutline ? RenderLayerCompat.outlineNoCull(texture) : null;
    }

    protected @Nullable EntityConfig getConfig(LivingEntity entity) {
        try {
            return EntityConfig.getEntity(entity);
        } catch (ConcurrentModificationException e) {
            return null;
        }
    }

    protected boolean setupRender(LivingEntity entity, S state, float tickProgress) {
        if (entity.isBaby()) return false;

        this.armorStack = state.equippedChestStack;
        this.genderArmor = SwakozaHelper.getArmorConfig(this.armorStack);
        this.isChestplateOccupied = this.genderArmor.coversBreasts() && !this.entityConfig.getArmorPhysicsOverride();
        if (this.genderArmor.alwaysHidesBreasts() || !this.entityConfig.showBreastsInArmor() && this.isChestplateOccupied) return false;

        RenderLayer renderLayer = getRenderLayer(state);
        if (renderLayer == null && !this.isChestplateOccupied) return false;

        this.breasts = this.entityConfig.getBreasts();
        this.breastOffsetX = Math.round((Math.round(this.breasts.getXOffset() * 100f) / 100f) * 10) / 10f;
        this.breastOffsetY = -Math.round((Math.round(this.breasts.getYOffset() * 100f) / 100f) * 10) / 10f;
        this.breastOffsetZ = -Math.round((Math.round(this.breasts.getZOffset() * 100f) / 100f) * 10) / 10f;

        BreastPhysics leftBreastPhysics = this.entityConfig.getLeftBreastPhysics();
        boolean staticPreview = entity instanceof SwakozaPreviewPlayerEntity;
        final float bSize = staticPreview
                ? (this.entityConfig.getGender().canHaveBreasts() ? this.entityConfig.getBustSize()
                    * (1 - 0.15F * (this.entityConfig.getArmorPhysicsOverride() ? 0 : MathHelper.clamp(this.genderArmor.tightness(), 0, 1))) : 0)
                : leftBreastPhysics.getBreastSize(tickProgress);
        this.rawBustSize = bSize;
        this.outwardAngle = Math.min((Math.round(this.breasts.getCleavage() * 100f) / 100f) * 100f, 30);

        float reducer = -1;
        if (bSize < 0.84f) reducer++;
        if (bSize < 0.72f) reducer++;

        int depth = Math.max(1, (int)(4 - this.breastOffsetZ - reducer));
        if (this.previousDepth != depth) {
            this.lBreast = new BreastModelBox(64, 64, 16, 17, -4F, 0.0F, 0F, 4, 5, depth, 0.0F, false);
            this.rBreast = new BreastModelBox(64, 64, 20, 17, 0, 0.0F, 0F, 4, 5, depth, 0.0F, false);
            this.preBreastSize = bSize;
            this.previousDepth = depth;
        }

        this.lPhysPositionY = MathHelper.lerp(tickProgress, leftBreastPhysics.getPrePositionY(), leftBreastPhysics.getPositionY());
        this.lPhysPositionX = MathHelper.lerp(tickProgress, leftBreastPhysics.getPrePositionX(), leftBreastPhysics.getPositionX());
        this.lPhysPositionZ = MathHelper.lerp(tickProgress, leftBreastPhysics.getPrePositionZ(), leftBreastPhysics.getPositionZ());
        this.lPhysBounceRotation = MathHelper.lerp(tickProgress, leftBreastPhysics.getPreBounceRotation(), leftBreastPhysics.getBounceRotation());
        if (this.breasts.isUniboob()) {
            this.rPhysPositionY = this.lPhysPositionY;
            this.rTotalX = this.lPhysPositionX;
                this.rPhysPositionZ = this.lPhysPositionZ;
            this.rPhysBounceRotation = this.lPhysBounceRotation;
        } else {
            BreastPhysics rightBreastPhysics = this.entityConfig.getRightBreastPhysics();
            this.rPhysPositionY = MathHelper.lerp(tickProgress, rightBreastPhysics.getPrePositionY(), rightBreastPhysics.getPositionY());
            this.rTotalX = MathHelper.lerp(tickProgress, rightBreastPhysics.getPrePositionX(), rightBreastPhysics.getPositionX());
            this.rPhysPositionZ = MathHelper.lerp(tickProgress, rightBreastPhysics.getPrePositionZ(), rightBreastPhysics.getPositionZ());
            this.rPhysBounceRotation = MathHelper.lerp(tickProgress, rightBreastPhysics.getPreBounceRotation(), rightBreastPhysics.getBounceRotation());
        }

        this.breastSize = bSize * 1.5f;
        if (this.breastSize > 0.7f) this.breastSize = 0.7f;
        if (bSize > 0.7f) this.breastSize = bSize;
        if (this.breastSize < 0.02f) return false;

        this.zOffset = 0.0625f - (bSize * 0.0625f);
        this.breastSize = bSize + 0.5f * Math.abs(bSize - 0.7f) * 2f;

        float resistance = MathHelper.clamp(this.genderArmor.physicsResistance(), 0, 1);
        this.breathingAnimation = ((this.entityConfig.getArmorPhysicsOverride() || resistance <= 0.5F)
                && (!entity.isSubmergedInWater()
                || StatusEffectUtil.hasWaterBreathing(entity)
                || EntityCompat.getWorld(entity).getBlockState(new BlockPos(entity.getBlockX(), entity.getBlockY(), entity.getBlockZ())).isOf(Blocks.BUBBLE_COLUMN)));
        this.bounceEnabled = !staticPreview && this.entityConfig.hasBreastPhysics() && (!this.isChestplateOccupied || resistance < 1);
        return true;
    }

    protected void setupTransformations(LivingEntity entity, S state, ModelPart body, MatrixStack matrices, BreastSide side) {
        setupTransformations(entity, state, body, matrices, side, true);
    }

    /** @param applyBody false when {@code matrices} already carries the body's transform (drawn inside the body) */
    protected void setupTransformations(LivingEntity entity, S state, @Nullable ModelPart body, MatrixStack matrices, BreastSide side, boolean applyBody) {
        boolean left = side == BreastSide.LEFT;
        if (applyBody && body != null) ModelPartCompat.applyTransform(body, matrices);
        PalPhysicsCompat.applyTorsoBend(entity, matrices, this.renderTickProgress,
                BreastTorsoAttachment.followsUpperHalf(this.breastOffsetY, this.rawBustSize,
                        this.lBreast.posZ2 - this.lBreast.posZ1));
        this.backPlane = BreastDeformation.BackPlane.atTorsoBack(matrices.peek().getPositionMatrix(), matrices.peek().getNormalMatrix());

        this.deformation = this.bounceEnabled ? new BreastDeformation.Displacement(
                MathHelper.clamp((left ? this.lPhysPositionX : this.rTotalX) * 0.4F
                        + (left ? this.lPhysBounceRotation : this.rPhysBounceRotation) * 0.08F, -2.6F, 2.6F),
                MathHelper.clamp((left ? this.lPhysPositionY : this.rPhysPositionY) * 0.5F, -2.3F, 3.1F),
                MathHelper.clamp((left ? this.lPhysPositionZ : this.rPhysPositionZ) * 0.25F, -1.7F, 1.7F))
                : BreastDeformation.Displacement.ZERO;
        float totalRotation = Math.min(this.breastSize, 1.0F);
        float pitch = (float)(-35f * totalRotation * (Math.PI / 180f));
        if (this.breathingAnimation) {
            float breathing = -MathHelper.cos((entity.age + this.renderTickProgress) * 0.09F) * 0.45F + 0.45F;
            pitch += (float)(breathing * (Math.PI / 180f));
        }
        float extraSize = Math.max(0.0F, Math.min(1.2F, this.rawBustSize - 0.8F));
        float scaleY = 1.0F + extraSize * 0.25F;
        float scaleZ = 1.0F + extraSize * 0.7F;
        float originY = BreastDeformation.clampOriginY(0.05625f + this.breastOffsetY * 0.0625f,
                pitch, scaleY, scaleZ, this.lBreast.posZ2 - this.lBreast.posZ1,
                this.deformation.y(), this.deformation.z(), hasJacketLayer(state, entity), this instanceof GenderArmorLayer);
        matrices.translate((left ? this.breastOffsetX : -this.breastOffsetX) * 0.0625f,
                originY, this.zOffset - 0.125f + this.breastOffsetZ * 0.0625f);
        if (this.isChestplateOccupied) matrices.translate(0, 0, 0.01f);
        matrices.multiply(new Quaternionf().rotationXYZ(0, (float)((left ? this.outwardAngle : -this.outwardAngle) * (Math.PI / 180f)), 0));
        matrices.multiply(new Quaternionf().rotationXYZ(pitch, 0, 0));
        matrices.scale(0.9995f, scaleY, scaleZ);
    }

    protected boolean hasJacketLayer(S state, LivingEntity entity) {
        if (state instanceof PlayerEntityRenderState playerState) {
            return playerState.jacketVisible;
        }
        return entity instanceof ArmorStandEntity && this.entityConfig.hasJacketLayer();
    }

    protected void renderBreast(S state, MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light, int overlay, BreastSide side) {
        LivingEntity entity = getEntity(state);
        RenderLayer renderLayer = getRenderLayer(state);
        if (entity == null || renderLayer == null) return;

        float alpha = state.invisible ? 0.15F : 1f;
        SwakozaModelRenderer.ModelBox box = side == BreastSide.LEFT ? this.lBreast : this.rBreast;
        renderBox(box, matrices.peek(), vertexConsumers.getBuffer(renderLayer), light, overlay, 1f, 1f, 1f, alpha);

        if (hasJacketLayer(state, entity)) {
            matrices.push();
            try {
                matrices.translate(0, 0, -0.015f);
                matrices.scale(1.05f, 1.05f, 1.05f);
                SwakozaModelRenderer.ModelBox wearBox = side == BreastSide.LEFT ? this.lBreastWear : this.rBreastWear;
                renderBox(wearBox, matrices.peek(), vertexConsumers.getBuffer(renderLayer), light, overlay, 1f, 1f, 1f, alpha);
            } finally {
                matrices.pop();
            }
        }
    }

    protected void renderBox(SwakozaModelRenderer.ModelBox model, MatrixStack.Entry matrixEntry, VertexConsumer consumer, int light, int overlay,
            float red, float green, float blue, float alpha) {
        Matrix4f positionMatrix = matrixEntry.getPositionMatrix();
        Matrix3f normalMatrix = matrixEntry.getNormalMatrix();
        int color = ColorHelper.fromFloats(alpha, red, green, blue);
        for (SwakozaModelRenderer.TexturedQuad quad : model.quads) {
            Vector3f normal = new Vector3f(quad.normal.x, quad.normal.y, quad.normal.z);
            float depth = Math.max(0.001F, model.posZ2 - model.posZ1);
            BreastDeformation.transformNormal(normal, depth, deformation.x(), deformation.y(), deformation.z());
            normal.mul(normalMatrix).normalize();
            for (PositionTextureVertex vertex : quad.vertexPositions) {
                float weight = BreastDeformation.weight(vertex.z(), model.posZ2, depth);
                Vector4f transformed = new Vector4f((vertex.x() + deformation.x() * weight) / 16.0F,
                        (vertex.y() + deformation.y() * weight) / 16.0F,
                        (vertex.z() + deformation.z() * weight) / 16.0F, 1.0F);
                transformed.mul(positionMatrix);
                backPlane.keepInside(transformed);
                consumer.vertex(transformed.x, transformed.y, transformed.z, color, vertex.texturePositionX(), vertex.texturePositionY(), overlay, light, normal.x, normal.y, normal.z);
            }
        }
    }
}
