package com.aincrad.ui.client;

import com.aincrad.ui.entity.SaoDummyEntity;
import net.minecraft.client.model.ArmorStandModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.ArmorStandRenderState;
import net.minecraft.resources.ResourceLocation;

/**
 * Renders the SAO Training Dummy using the ArmorStand model & texture in Fabric 1.21.4.
 */
public class SaoDummyRenderer extends LivingEntityRenderer<SaoDummyEntity, ArmorStandRenderState, ArmorStandModel> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.withDefaultNamespace("textures/entity/armorstand/wood.png");

    public SaoDummyRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new ArmorStandModel(ctx.bakeLayer(ModelLayers.ARMOR_STAND)), 0.5F);
    }

    @Override
    public ArmorStandRenderState createRenderState() {
        return new ArmorStandRenderState();
    }

    @Override
    public void extractRenderState(SaoDummyEntity entity, ArmorStandRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.yRot = entity.getYRot();
        state.xRot = 0.0F;
        state.isSmall = false;
        state.showArms = true;
        state.showBasePlate = true;
        state.wiggle = entity.hurtTime > 0 ? entity.hurtTime / 10.0F : 0.0F;
    }

    @Override
    public ResourceLocation getTextureLocation(ArmorStandRenderState state) {
        return TEXTURE;
    }
}
