package com.naturaldisasters.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.naturaldisasters.NaturalDisasters;
import com.naturaldisasters.block.AnemometerBlockEntity;
import com.naturaldisasters.block.SirenBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.model.data.ModelData;

/**
 * Draws a separately baked block model (the siren horn, the anemometer cups) spun around the block's vertical
 * axis. The static part of each block is a normal block model; only the moving part goes through here.
 */
public abstract class RotorRenderer<T extends BlockEntity> implements BlockEntityRenderer<T> {
    public static final ModelResourceLocation SIREN_HORN = ModelResourceLocation.standalone(NaturalDisasters.id("block/tornado_siren_horn"));
    public static final ModelResourceLocation ANEMOMETER_CUPS = ModelResourceLocation.standalone(NaturalDisasters.id("block/anemometer_cups"));

    private final ModelResourceLocation model;
    private final double reach;

    protected RotorRenderer(ModelResourceLocation model, double reach) {
        this.model = model;
        this.reach = reach;
    }

    /** Yaw in degrees, 0 = the model's +X side faces east, increasing clockwise seen from above. */
    protected abstract float yaw(T be, float partialTick);

    @Override
    public void render(T be, float partialTick, PoseStack ps, MultiBufferSource buffers, int light, int overlay) {
        BakedModel baked = Minecraft.getInstance().getModelManager().getModel(model);
        ps.pushPose();
        ps.translate(0.5, 0, 0.5);
        ps.mulPose(Axis.YP.rotationDegrees(-yaw(be, partialTick)));
        ps.translate(-0.5, 0, -0.5);
        Minecraft.getInstance().getBlockRenderer().getModelRenderer().renderModel(ps.last(),
                buffers.getBuffer(Sheets.cutoutBlockSheet()), be.getBlockState(), baked, 1f, 1f, 1f, light, overlay,
                ModelData.EMPTY, RenderType.cutout());
        ps.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(T be) {
        return new AABB(be.getBlockPos()).inflate(reach);
    }

    public static class Siren extends RotorRenderer<SirenBlockEntity> {
        public Siren(BlockEntityRendererProvider.Context context) {
            super(SIREN_HORN, 1.5);
        }

        @Override
        protected float yaw(SirenBlockEntity be, float partialTick) {
            if (Float.isNaN(be.hornAngle)) return SirenBlockEntity.facingAngle(be.getBlockState());
            return Mth.lerp(partialTick, be.hornAnglePrev, be.hornAngle);
        }
    }

    public static class Anemometer extends RotorRenderer<AnemometerBlockEntity> {
        public Anemometer(BlockEntityRendererProvider.Context context) {
            super(ANEMOMETER_CUPS, 0.5);
        }

        @Override
        protected float yaw(AnemometerBlockEntity be, float partialTick) {
            return Mth.lerp(partialTick, be.rotorPrev, be.rotor);
        }
    }
}
