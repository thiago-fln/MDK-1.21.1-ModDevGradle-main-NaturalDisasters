package com.naturaldisasters.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.naturaldisasters.NaturalDisasters;
import com.naturaldisasters.block.AnemometerBlockEntity;
import com.naturaldisasters.block.SirenBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * Draws the moving part of a block (the siren horn, the anemometer cups) spun around the block's vertical axis.
 * The parts are built from textured cuboids, the same boxes as the item models; the static part of each block is
 * a normal block model.
 */
public abstract class RotorRenderer<T extends BlockEntity> implements BlockEntityRenderer<T, RotorRenderer.State> {
    /** A box in model pixels (0-16) with one texture, optionally a different east face, tilted around Z. */
    private record Box(float x0, float y0, float z0, float x1, float y1, float z1, String texture,
                       @Nullable String eastTexture, float tiltZ, float ox, float oy) {
        Box(float x0, float y0, float z0, float x1, float y1, float z1, String texture) {
            this(x0, y0, z0, x1, y1, z1, texture, null, 0f, 0f, 0f);
        }
    }

    public static class State extends BlockEntityRenderState {
        float yaw;
    }

    private static final Box[] SIREN_HORN = sirenHorn();
    private static final Box[] ANEMOMETER_CUPS = {
            new Box(7, 14, 7, 9, 15.5f, 9, "anemometer"),
            new Box(2, 14.5f, 7.75f, 14, 15, 8.25f, "siren_metal"),
            new Box(7.75f, 14.5f, 2, 8.25f, 15, 14, "siren_metal"),
            new Box(13, 13.75f, 8, 15, 15.75f, 10, "anemometer"),
            new Box(1, 13.75f, 6, 3, 15.75f, 8, "anemometer"),
            new Box(6, 13.75f, 13, 8, 15.75f, 15, "anemometer"),
            new Box(8, 13.75f, 1, 10, 15.75f, 3, "anemometer")
    };

    private static Box[] sirenHorn() {
        // horn axis at y = 13.5, z = 8, flaring out along +X: {x0, x1, half-size}
        float[][] segments = {{10, 14, 1.25f}, {14, 18, 1.75f}, {18, 21.5f, 2.5f}, {21.5f, 24.5f, 3.5f},
                {24.5f, 27, 4.75f}, {27, 29, 6}, {29, 30, 7}};
        Box[] boxes = new Box[3 + segments.length];
        boxes[0] = new Box(6, 11, 6, 10, 14, 10, "siren_metal");
        boxes[1] = new Box(3.5f, 12, 6.5f, 6, 15, 9.5f, "siren_metal");
        boxes[2] = new Box(10, 9.5f, 7.5f, 19, 10.5f, 8.5f, "siren_metal", null, 22.5f, 10, 10);
        for (int i = 0; i < segments.length; i++) {
            float[] s = segments[i];
            boolean mouth = i == segments.length - 1;
            boxes[3 + i] = new Box(s[0], 13.5f - s[2], 8 - s[2], s[1], 13.5f + s[2], 8 + s[2], "siren_horn",
                    mouth ? "siren_mouth" : null, 0f, 0f, 0f);
        }
        return boxes;
    }

    private final Box[] boxes;
    private final double reach;

    protected RotorRenderer(Box[] boxes, double reach) {
        this.boxes = boxes;
        this.reach = reach;
    }

    /** Yaw in degrees, 0 = the part's +X side faces east, increasing clockwise seen from above. */
    protected abstract float yaw(T be, float partialTick);

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(T be, State state, float partialTicks, Vec3 cameraPosition,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTicks, cameraPosition, breakProgress);
        state.yaw = yaw(be, partialTicks);
    }

    @Override
    public void submit(State state, PoseStack ps, SubmitNodeCollector collector, CameraRenderState camera) {
        TextureAtlas atlas = Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(net.minecraft.data.AtlasIds.BLOCKS);
        int light = state.lightCoords;
        ps.pushPose();
        ps.translate(0.5, 0, 0.5);
        ps.rotateDegrees(Axis.YP, -state.yaw);
        ps.translate(-0.5, 0, -0.5);
        collector.submitCustomGeometry(ps, RenderTypes.entityCutout(TextureAtlas.LOCATION_BLOCKS), (pose, vc) -> {
            for (Box b : boxes) box(vc, pose, b, atlas, light);
        });
        ps.popPose();
    }

    private static TextureAtlasSprite sprite(TextureAtlas atlas, String name) {
        return atlas.getSprite(NaturalDisasters.id("block/" + name));
    }

    private static void box(VertexConsumer vc, PoseStack.Pose pose, Box b, TextureAtlas atlas, int light) {
        TextureAtlasSprite tex = sprite(atlas, b.texture());
        TextureAtlasSprite east = b.eastTexture() != null ? sprite(atlas, b.eastTexture()) : tex;
        float x0 = b.x0() / 16f, y0 = b.y0() / 16f, z0 = b.z0() / 16f, x1 = b.x1() / 16f, y1 = b.y1() / 16f, z1 = b.z1() / 16f;
        Vector3f[] c = {
                new Vector3f(x0, y0, z0), new Vector3f(x1, y0, z0), new Vector3f(x1, y1, z0), new Vector3f(x0, y1, z0),
                new Vector3f(x0, y0, z1), new Vector3f(x1, y0, z1), new Vector3f(x1, y1, z1), new Vector3f(x0, y1, z1)
        };
        Vector3f[] n = {new Vector3f(0, 0, -1), new Vector3f(1, 0, 0), new Vector3f(0, 0, 1), new Vector3f(-1, 0, 0),
                new Vector3f(0, 1, 0), new Vector3f(0, -1, 0)};
        if (b.tiltZ() != 0) {
            float a = b.tiltZ() * Mth.DEG_TO_RAD, cos = Mth.cos(a), sin = Mth.sin(a), ox = b.ox() / 16f, oy = b.oy() / 16f;
            for (Vector3f v : c) {
                float dx = v.x - ox, dy = v.y - oy;
                v.set(ox + dx * cos - dy * sin, oy + dx * sin + dy * cos, v.z);
            }
            for (Vector3f v : n) v.set(v.x * cos - v.y * sin, v.x * sin + v.y * cos, v.z);
        }
        face(vc, pose, c[1], c[0], c[3], c[2], n[0], tex, light); // north
        face(vc, pose, c[5], c[1], c[2], c[6], n[1], east, light); // east
        face(vc, pose, c[4], c[5], c[6], c[7], n[2], tex, light); // south
        face(vc, pose, c[0], c[4], c[7], c[3], n[3], tex, light); // west
        face(vc, pose, c[3], c[7], c[6], c[2], n[4], tex, light); // up
        face(vc, pose, c[0], c[1], c[5], c[4], n[5], tex, light); // down
    }

    /** One quad, corners counter-clockwise from bottom-left as seen from outside. */
    private static void face(VertexConsumer vc, PoseStack.Pose pose, Vector3f a, Vector3f b, Vector3f c, Vector3f d,
                             Vector3f normal, TextureAtlasSprite s, int light) {
        vertex(vc, pose, a, s.getU0(), s.getV1(), normal, light);
        vertex(vc, pose, b, s.getU1(), s.getV1(), normal, light);
        vertex(vc, pose, c, s.getU1(), s.getV0(), normal, light);
        vertex(vc, pose, d, s.getU0(), s.getV0(), normal, light);
    }

    private static void vertex(VertexConsumer vc, PoseStack.Pose pose, Vector3f p, float u, float v, Vector3f n, int light) {
        vc.addVertex(pose, p.x, p.y, p.z).setColor(1f, 1f, 1f, 1f).setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, n.x, n.y, n.z);
    }

    /** Long rotors stick out of their block, so they must not be culled with it. */
    @Override
    public boolean shouldRenderOffScreen() {
        return reach > 1;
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
