package com.naturaldisasters.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.naturaldisasters.NaturalDisasters;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;

import java.util.function.Function;

/**
 * Translucent entity shading that does NOT write to the depth buffer. A depth-writing translucent funnel made
 * water, fire and other translucent things behind it disappear, because they were drawn later and failed the
 * depth test. Cloud puffs use an unlit, unfogged position/texture/colour pipeline so distant storms stay visible.
 * Both pipelines are registered in {@code RegisterRenderPipelinesEvent}.
 */
public final class ModRenderTypes {
    /** Depth test (reversed Z) without depth writes. */
    private static final DepthStencilState TEST_NO_WRITE = new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false);

    public static final RenderPipeline VAPOR_PIPELINE = RenderPipeline.builder(RenderPipelines.ENTITY_SNIPPET)
            .withLocation(NaturalDisasters.id("pipeline/vapor"))
            .withBindGroupLayout(BindGroupLayouts.SAMPLER1)
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .withDepthStencilState(TEST_NO_WRITE)
            .withCull(false)
            .build();

    public static final RenderPipeline CLOUD_PIPELINE = RenderPipeline.builder(RenderPipelines.GUI_TEXTURED_SNIPPET)
            .withLocation(NaturalDisasters.id("pipeline/cloud"))
            .withDepthStencilState(TEST_NO_WRITE)
            .withCull(false)
            .build();

    private static final Function<Identifier, RenderType> VAPOR = Util.memoize(texture -> RenderType.create(
            "naturaldisasters_vapor", RenderSetup.builder(VAPOR_PIPELINE)
                    .withTexture("Sampler0", texture)
                    .useLightmap()
                    .useOverlay()
                    .createRenderSetup()));

    private static final Function<Identifier, RenderType> CLOUD = Util.memoize(texture -> RenderType.create(
            "naturaldisasters_cloud", RenderSetup.builder(CLOUD_PIPELINE)
                    // linear filtering: the puffs are drawn many times larger than their texture
                    .withTexture("Sampler0", texture, () -> RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR))
                    .createRenderSetup()));

    private ModRenderTypes() {}

    public static RenderType cloud(Identifier texture) {
        return CLOUD.apply(texture);
    }

    public static RenderType vapor(Identifier texture) {
        return VAPOR.apply(texture);
    }
}
