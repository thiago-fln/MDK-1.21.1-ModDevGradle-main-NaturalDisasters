package com.naturaldisasters.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.naturaldisasters.NaturalDisasters;
import com.naturaldisasters.ClientConfig;
import com.naturaldisasters.client.IrisCompat;
import com.naturaldisasters.entity.MultivortexEntity;
import com.naturaldisasters.entity.TornadoEntity;
import com.naturaldisasters.entity.TornadoVariant;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Renders the funnel as several translucent, procedurally built shells that widen from the ground into the cloud
 * base. Rotation is shown by scrolling the texture at different speeds per shell, so no real blocks ever spin.
 *
 * The entity pass only queues visible tornadoes; the geometry is drawn later in {@link #drawQueued} (after
 * translucent terrain and particles) without writing depth, so water and fire behind the funnel stay visible.
 */
public class TornadoRenderer extends EntityRenderer<TornadoEntity> {
    public static final ResourceLocation TEXTURE = NaturalDisasters.id("textures/entity/tornado_funnel.png");
    /** Cinematic: 256px tileable texture with helical striations. */
    public static final ResourceLocation TEXTURE_HD = NaturalDisasters.id("textures/entity/tornado_funnel_hd.png");
    /** Funnel mesh resolution (vertical rings, segments around, shells) per detail level 1-4. */
    private static final int[][] DETAIL = {{14, 12, 2}, {22, 18, 3}, {32, 24, 3}, {64, 48, 4}};
    /** Turns of the striations around the funnel from the ground to the cloud base (cinematic). */
    private static final float TWIST = 1.6f;
    /** Colour distant things fade towards (aerial perspective), set each frame by {@link StormCloudRenderer}. */
    static float hazeR = 0.7f, hazeG = 0.78f, hazeB = 0.9f;
    /** Sun angle (radians) of the frame being drawn, set by {@link StormCloudRenderer}. */
    static float sunAngle;
    /** Golden-hour tint of the funnel, set each frame by {@link StormCloudRenderer}. */
    static float tintR = 1f, tintG = 1f, tintB = 1f;
    /** Per-tornado lighting while drawing: overall brightness (sun in front / behind) and haze amount. */
    private static float lookLight = 1f, lookHaze = 0f;
    private static final float[] SHELL_RADIUS = {0.72f, 1.0f, 1.28f};
    private static final float[] SHELL_ALPHA = {0.55f, 0.38f, 0.16f};
    private static final float[] SHELL_SPIN = {1.5f, 1.0f, 0.6f};
    /** Cinematic shells: a dense core wrapped in progressively thinner, slower vapour layers. */
    private static final float[] CINE_RADIUS = {0.62f, 0.86f, 1.06f, 1.32f};
    private static final float[] CINE_ALPHA = {0.84f, 0.5f, 0.27f, 0.1f};
    private static final float[] CINE_SPIN = {1.8f, 1.25f, 0.85f, 0.55f};
    private static final int SKY_LIGHT = LightTexture.pack(0, 15);

    private static final List<TornadoEntity> QUEUE = new ArrayList<>();

    private record Palette(float br, float bg, float bb, float tr, float tg, float tb,
                           float dr, float dg, float db, float alpha, boolean glowingCore) {}

    private static final Palette CLASSIC = new Palette(0.42f, 0.37f, 0.31f, 0.55f, 0.56f, 0.58f, 0.40f, 0.33f, 0.25f, 1f, false);
    private static final Palette FIRE = new Palette(1f, 0.55f, 0.15f, 0.25f, 0.2f, 0.18f, 0.2f, 0.16f, 0.14f, 1f, true);
    private static final Palette WATER = new Palette(0.72f, 0.84f, 0.95f, 0.66f, 0.72f, 0.8f, 0.9f, 0.95f, 1f, 0.65f, false);
    private static final Palette ROPE = new Palette(0.62f, 0.62f, 0.64f, 0.66f, 0.67f, 0.7f, 0.5f, 0.45f, 0.38f, 0.9f, false);
    private static final Palette WEDGE = new Palette(0.24f, 0.22f, 0.2f, 0.32f, 0.33f, 0.36f, 0.3f, 0.25f, 0.2f, 1.25f, false);
    private static final Palette LANDSPOUT = new Palette(0.66f, 0.55f, 0.4f, 0.72f, 0.68f, 0.62f, 0.62f, 0.5f, 0.36f, 0.7f, false);
    private static final Palette EL_RENO = new Palette(0.4f, 0.42f, 0.45f, 0.5f, 0.52f, 0.56f, 0.38f, 0.36f, 0.33f, 0.85f, false);

    public TornadoRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0;
    }

    @Override
    public ResourceLocation getTextureLocation(TornadoEntity entity) {
        return TEXTURE;
    }

    @Override
    public void render(TornadoEntity e, float yaw, float partialTicks, PoseStack ps, MultiBufferSource buffers, int packedLight) {
        if (e.getScale() <= 0.01f) return;
        if (!QUEUE.contains(e)) QUEUE.add(e); // the cloud collar is always drawn with the clouds
        if (IrisCompat.shaderPackActive()) {
            // shader packs light and shadow entities properly, so draw the funnel in the normal entity pass
            double y = Mth.lerp(partialTicks, e.yo, e.getY());
            Vec3 cam = net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
            Vec3 rel = cam.subtract(Mth.lerp(partialTicks, e.xo, e.getX()), y, Mth.lerp(partialTicks, e.zo, e.getZ()));
            draw(e, ps.last(), buffers.getBuffer(RenderType.entityTranslucent(texture())), partialTicks, y, rel);
        }
    }

    /** Draws every tornado queued during the entity pass. Called from the level stage event. */
    public static void drawQueued(PoseStack ps, VertexConsumer vc, Vec3 cam, float partialTicks) {
        if (IrisCompat.shaderPackActive()) return; // already drawn in the entity pass
        for (TornadoEntity e : QUEUE) {
            if (e.isRemoved()) continue;
            double x = Mth.lerp(partialTicks, e.xo, e.getX());
            double y = Mth.lerp(partialTicks, e.yo, e.getY());
            double z = Mth.lerp(partialTicks, e.zo, e.getZ());
            ps.pushPose();
            ps.translate(x - cam.x, y - cam.y, z - cam.z);
            draw(e, ps.last(), vc, partialTicks, y, cam.subtract(x, y, z));
            ps.popPose();
        }
    }

    public static List<TornadoEntity> queued() {
        return QUEUE;
    }

    /** Funnel detail 4 (the Ultra preset): soft volumetric funnels and full supercell surroundings. */
    public static boolean cinematic() {
        return ClientConfig.FUNNEL_DETAIL.get() >= 4;
    }

    /** Funnel texture for the current detail level. */
    public static ResourceLocation texture() {
        return cinematic() ? TEXTURE_HD : TEXTURE;
    }

    /**
     * Cinematic lighting of a whole funnel as seen from the camera. Looking towards the sun the funnel is a dark
     * backlit silhouette; with the sun behind you it is front-lit and pale. Far away it fades into the haze.
     */
    private static void look(Vec3 camRel) {
        if (!cinematic()) {
            lookLight = 1f;
            lookHaze = 0f;
            return;
        }
        double dx = -camRel.x, dz = -camRel.z, len = Math.sqrt(dx * dx + dz * dz);
        float daylight = Mth.clamp(Mth.cos(sunAngle) * 2f + 0.3f, 0f, 1f);
        float sunX = -Mth.sin(sunAngle); // horizontal sun direction along +x (east), strongest when it is low
        float towardSun = len < 1e-3 ? 0f : (float) (dx / len) * sunX;
        lookLight = 1f - 0.32f * towardSun * daylight;
        lookHaze = (float) (1 - Math.exp(-Math.max(0, len - 80) / 1300.0)) * 0.7f;
    }

    public static void clearQueue() {
        QUEUE.clear();
    }

    private static Palette palette(TornadoVariant v) {
        return switch (v) {
            case FIRENADO -> FIRE;
            case WATERSPOUT -> WATER;
            case ROPE -> ROPE;
            case WEDGE -> WEDGE;
            case LANDSPOUT -> LANDSPOUT;
            case EL_RENO -> EL_RENO;
            default -> CLASSIC;
        };
    }

    private static void draw(TornadoEntity e, PoseStack.Pose pose, VertexConsumer vc, float partialTicks, double y, Vec3 camRel) {
        float scale = e.getScale();
        float time = e.level().getGameTime() + partialTicks;
        float height = (float) (e.getFunnelTopY() - y);
        float core = e.getCoreRadius();
        TornadoVariant variant = e.getVariant();
        Palette pal = palette(variant);
        float fade = e.visibility() * pal.alpha;
        look(camRel);
        // touchdown: the funnel lowers out of the cloud while the debris whirl climbs to meet it
        boolean forming = e.getFormation() < 1f;
        float bottom = e.funnelBottom();

        if (e instanceof MultivortexEntity m && m.getSubVortexCount() > 0 && !forming) {
            drawFunnel(vc, pose, e, core * 0.9f, height, time, pal, fade * 0.6f, 0, 0, 1f, false, 0f, camRel);
            float orbit = m.getSubOrbitRadius();
            for (int i = 0; i < m.getSubVortexCount(); i++) {
                float a = m.getSubVortexAngle(i, time);
                drawFunnel(vc, pose, e, m.getSubVortexCore(), height * 0.55f, time * 1.4f, pal, fade * 0.95f,
                        Mth.cos(a) * orbit, Mth.sin(a) * orbit, 0.55f, true, 0f, camRel);
            }
        } else {
            drawFunnel(vc, pose, e, core, height, time, pal, fade, 0, 0, 1f, false, bottom, camRel);
        }

        float spinW = -time * e.getSpinSpeed() * e.spinDirection() * 0.5f;
        if (forming) {
            float whirl = e.whirlTop() * height;
            if (whirl > 1f) {
                float a = pal.alpha * (0.35f + 0.4f * Math.min(1f, e.getFormation() / TornadoEntity.MEET_AT));
                FunnelMesh.cylinder(vc, pose, 0, -0.5f, 0, whirl, core * 1.25f, core * 0.75f,
                        pal.dr, pal.dg, pal.db, 0.6f * a, 0f, spinW, time * 0.02f, SKY_LIGHT);
                FunnelMesh.cylinder(vc, pose, 0, -0.5f, 0, whirl * 0.75f, core * 0.8f, core * 0.5f,
                        pal.dr * 0.85f, pal.dg * 0.85f, pal.db * 0.85f, 0.7f * a, 0.05f * a, spinW * 1.7f, time * 0.03f, SKY_LIGHT);
            }
        }

        // debris / spray cloud wrapping the base (landspouts and ropes kick up much less)
        float debrisMul = variant == TornadoVariant.ROPE || variant == TornadoVariant.LANDSPOUT ? 0.5f : 1f;
        float ground = Math.min(1f, scale * 1.5f) * pal.alpha; // the ground circulation builds up with the vortex
        if (cinematic()) debrisMul *= 0.45f; // the billowing puff sheath does most of the work there
        float spinU = -time * e.getSpinSpeed() * e.spinDirection() * 0.4f;
        FunnelMesh.cylinder(vc, pose, 0, -0.5f, 0, core * 0.9f, core * 1.35f, core * 1.75f,
                pal.dr, pal.dg, pal.db, 0.32f * ground * debrisMul, 0f, spinU, time * 0.01f, SKY_LIGHT);
        FunnelMesh.cylinder(vc, pose, 0, -0.5f, 0, core * 0.5f, core * 1.1f, core * 1.3f,
                pal.dr, pal.dg, pal.db, 0.4f * ground * debrisMul, 0.05f, spinU * 1.6f, time * 0.02f, SKY_LIGHT);

        // ground effects: a shadow on the ground and a dust skirt racing around the base
        if (variant != TornadoVariant.WATERSPOUT) {
            FunnelMesh.annulus(vc, pose, 0, 0.08f, 0, 0, core * 2.6f, 0f, 0f, 0f, 0f, 0.3f * ground, 0f, SKY_LIGHT);
            float skirtU = -time * e.getSpinSpeed() * e.spinDirection() * 0.6f;
            FunnelMesh.annulus(vc, pose, 0, 0.45f, 0, core * 0.6f, core * 2.4f, -0.6f,
                    pal.dr, pal.dg, pal.db, 0.5f * ground * debrisMul, skirtU, SKY_LIGHT);
            FunnelMesh.annulus(vc, pose, 0, 1.6f, 0, core * 0.8f, core * 2.0f, -1.2f,
                    pal.dr * 1.1f, pal.dg * 1.1f, pal.db * 1.1f, 0.3f * ground * debrisMul, skirtU * 1.5f, SKY_LIGHT);
        }

        if (variant == TornadoVariant.EL_RENO) {
            // rain curtain wrapping the circulation: you rarely get a clear view of it
            FunnelMesh.cylinder(vc, pose, 0, -0.5f, 0, height, core * 1.9f, core * 2.6f,
                    0.55f, 0.58f, 0.62f, 0.28f * fade, 0.12f * fade, -time * 0.002f, -time * 0.03f, SKY_LIGHT);
        }
    }

    private static void drawFunnel(VertexConsumer vc, PoseStack.Pose pose, TornadoEntity e, float coreR, float height,
                                   float time, Palette pal, float alphaMul, float baseX, float baseZ, float swayMul,
                                   boolean defaultProfile, float bottom, Vec3 camRel) {
        float coreScale = coreR / Math.max(0.01f, e.getCoreRadius());
        boolean cine = cinematic();
        int[] detail = DETAIL[Mth.clamp(ClientConfig.FUNNEL_DETAIL.get(), 1, 4) - 1];
        final int SEG_V = detail[0], SEG_A = detail[1], shells = detail[2];
        float[] shellRadius = cine ? CINE_RADIUS : SHELL_RADIUS, shellAlpha = cine ? CINE_ALPHA : SHELL_ALPHA,
                shellSpin = cine ? CINE_SPIN : SHELL_SPIN;
        // cinematic: dust colour soaks the lower funnel, and the top darkens into the cloud base
        float sheathTop = cine && !pal.glowingCore && e.getVariant() != TornadoVariant.WATERSPOUT
                ? 0.12f + 0.06f * Math.min(5f, e.getIntensity()) : 0f;
        float dir = e.spinDirection();
        // horizontal component of the sun direction (+x = east): the sunlit side of the funnel is brighter
        float sunX = -Mth.sin(e.level().getSunAngle(Mth.frac(time)));
        // weak tornadoes: the condensation funnel often doesn't reach the ground, only the debris whirl does
        float gap = defaultProfile ? 0f : Math.max(0f, (3f - e.getIntensity()) / 3f) * 0.22f;
        gap = Math.max(gap, bottom);
        for (int s = 0; s < shells; s++) {
            float spin = time * e.getSpinSpeed() * dir * shellSpin[s];
            float uScroll = -spin / Mth.TWO_PI * 2f;
            float vScroll = -time * 0.012f * (s + 1);
            boolean glow = pal.glowingCore && s == 0;
            int light = glow ? LightTexture.FULL_BRIGHT : SKY_LIGHT;
            for (int i = 0; i < SEG_V; i++) {
                double t0 = i / (double) SEG_V, t1 = (i + 1) / (double) SEG_V;
                float r0 = (defaultProfile ? TornadoEntity.funnelRadius(coreR, t0) : e.funnelRadius(t0) * coreScale) * shellRadius[s];
                float r1 = (defaultProfile ? TornadoEntity.funnelRadius(coreR, t1) : e.funnelRadius(t1) * coreScale) * shellRadius[s];
                if (bottom > 0f) {
                    // the lowering funnel narrows to a point
                    r0 *= taper(t0, bottom);
                    r1 *= taper(t1, bottom);
                }
                Vec3 o0 = e.funnelOffset(t0, time).scale(swayMul), o1 = e.funnelOffset(t1, time).scale(swayMul);
                float y0 = (float) (t0 * height), y1 = (float) (t1 * height);
                float a0 = Math.min(1f, shellAlpha[s] * alphaMul * heightAlpha(t0) * gapAlpha(t0, gap));
                float a1 = Math.min(1f, shellAlpha[s] * alphaMul * heightAlpha(t1) * gapAlpha(t1, gap));
                if (a0 <= 0.003f && a1 <= 0.003f) continue;
                float[] col0 = colour(pal, (float) t0, sheathTop, cine), col1 = colour(pal, (float) t1, sheathTop, cine);
                float cr0 = col0[0], cg0 = col0[1], cb0 = col0[2], cr1 = col1[0], cg1 = col1[1], cb1 = col1[2];
                float v0 = (float) t0 * 4 + vScroll, v1 = (float) t1 * 4 + vScroll;
                // cinematic: striations wind round the funnel in a helix that follows the rotation
                float tw0 = cine ? (float) t0 * TWIST * dir : 0f, tw1 = cine ? (float) t1 * TWIST * dir : 0f;
                float x0 = baseX + (float) o0.x, z0 = baseZ + (float) o0.z;
                float x1 = baseX + (float) o1.x, z1 = baseZ + (float) o1.z;
                for (int j = 0; j < SEG_A; j++) {
                    float ang0 = j / (float) SEG_A * Mth.TWO_PI, ang1 = (j + 1) / (float) SEG_A * Mth.TWO_PI;
                    float c0 = Mth.cos(ang0), s0 = Mth.sin(ang0), c1 = Mth.cos(ang1), s1 = Mth.sin(ang1);
                    float u0 = j / (float) SEG_A * 2 + uScroll, u1 = (j + 1) / (float) SEG_A * 2 + uScroll;
                    float u0b = u0 + tw1, u1b = u1 + tw1;
                    u0 += tw0;
                    u1 += tw0;
                    // turbulent, rotating bulges so the column is never a perfect cylinder
                    float r00 = r0 * turbulence(ang0, t0, time, dir, cine), r01 = r0 * turbulence(ang1, t0, time, dir, cine);
                    float r11 = r1 * turbulence(ang1, t1, time, dir, cine), r10 = r1 * turbulence(ang0, t1, time, dir, cine);
                    float l0 = 0.84f + 0.16f * c0 * sunX, l1 = 0.84f + 0.16f * c1 * sunX;
                    float e00 = 1, e01 = 1, e11 = 1, e10 = 1;
                    if (cine) {
                        // stronger sun/shadow side and soft edges: a column of vapour is thin at its silhouette
                        // and dense where you look through its middle, so it never shows a hard outline
                        l0 = 0.68f + 0.32f * c0 * sunX;
                        l1 = 0.68f + 0.32f * c1 * sunX;
                        e00 = edge(camRel, x0 + c0 * r00, y0, z0 + s0 * r00, c0, s0);
                        e01 = edge(camRel, x0 + c1 * r01, y0, z0 + s1 * r01, c1, s1);
                        e11 = edge(camRel, x1 + c1 * r11, y1, z1 + s1 * r11, c1, s1);
                        e10 = edge(camRel, x1 + c0 * r10, y1, z1 + s0 * r10, c0, s0);
                    }
                    FunnelMesh.vertex(vc, pose, x0 + c0 * r00, y0, z0 + s0 * r00, hz(cr0 * l0, hazeR, tintR), hz(cg0 * l0, hazeG, tintG), hz(cb0 * l0, hazeB, tintB), a0 * e00, u0, v0, light, c0, 0, s0);
                    FunnelMesh.vertex(vc, pose, x0 + c1 * r01, y0, z0 + s1 * r01, hz(cr0 * l1, hazeR, tintR), hz(cg0 * l1, hazeG, tintG), hz(cb0 * l1, hazeB, tintB), a0 * e01, u1, v0, light, c1, 0, s1);
                    FunnelMesh.vertex(vc, pose, x1 + c1 * r11, y1, z1 + s1 * r11, hz(cr1 * l1, hazeR, tintR), hz(cg1 * l1, hazeG, tintG), hz(cb1 * l1, hazeB, tintB), a1 * e11, u1b, v1, light, c1, 0, s1);
                    FunnelMesh.vertex(vc, pose, x1 + c0 * r10, y1, z1 + s0 * r10, hz(cr1 * l0, hazeR, tintR), hz(cg1 * l0, hazeG, tintG), hz(cb1 * l0, hazeB, tintB), a1 * e10, u0b, v1, light, c0, 0, s0);
                }
            }
        }
    }

    /** Funnel colour at height t: palette gradient, plus (cinematic) a dusty sheath low down and a dark cloud-base top. */
    private static float[] colour(Palette pal, float t, float sheathTop, boolean cine) {
        float r = Mth.lerp(t, pal.br, pal.tr), g = Mth.lerp(t, pal.bg, pal.tg), b = Mth.lerp(t, pal.bb, pal.tb);
        if (cine) {
            if (sheathTop > 0 && t < sheathTop) {
                float k = 1f - t / sheathTop;
                k = k * k * (3 - 2 * k) * 0.75f;
                r = Mth.lerp(k, r, pal.dr * 0.8f);
                g = Mth.lerp(k, g, pal.dg * 0.8f);
                b = Mth.lerp(k, b, pal.db * 0.8f);
            }
            // palest in the middle, where light scatters through the vapour; darkening into the cloud base on top
            float mid = 1f + 0.12f * Mth.sin(Mth.clamp(t, 0f, 1f) * Mth.PI);
            float top = 1f - 0.35f * Mth.clamp((t - 0.8f) / 0.2f, 0f, 1f);
            r *= mid * top;
            g *= mid * top;
            b *= mid * top;
        }
        return new float[]{Math.min(1f, r), Math.min(1f, g), Math.min(1f, b)};
    }

    /** Alpha factor for soft silhouettes: 1 facing the camera, fading towards grazing angles. */
    private static float edge(Vec3 camRel, float x, float y, float z, float nx, float nz) {
        double vx = camRel.x - x, vy = camRel.y - y, vz = camRel.z - z;
        double len = Math.sqrt(vx * vx + vy * vy + vz * vz);
        if (len < 1e-3) return 1f;
        float facing = (float) Math.abs((vx * nx + vz * nz) / len);
        return 0.12f + 0.88f * (float) Math.sqrt(facing);
    }

    private static float turbulence(float angle, double t, float time, float dir, boolean cine) {
        // a real condensation funnel is a fairly smooth, laminar tube: cinematic keeps the bulges subtle
        double k = cine ? 0.55 : 1.0;
        double v = 1.0 + k * (
                0.07 * Math.sin(angle * 3 + t * 9 - time * 0.08 * dir)
                + 0.05 * Math.sin(angle * 7 - t * 21 + time * 0.13 * dir)
                + 0.04 * Math.sin(t * 31 + time * 0.05));
        if (cine) {
            // ripples travelling up the funnel (vortex waves) and fine, fast-spinning ragged lobes
            v += 0.045 * Math.sin(t * 46 - time * 0.22) * (0.6 + 0.4 * Math.sin(angle * 2 + time * 0.05 * dir))
                    + 0.025 * Math.sin(angle * 11 + t * 37 - time * 0.3 * dir);
        }
        return (float) v;
    }

    /** Applies the per-tornado lighting and aerial-perspective haze to one colour channel. */
    private static float hz(float v, float haze, float tint) {
        v *= lookLight * tint;
        return v + (haze - v) * lookHaze;
    }

    /** Fades the funnel out below {@code gap} (fraction of the height) so weak funnels hang above the ground. */
    private static float gapAlpha(double t, float gap) {
        if (gap <= 0) return 1f;
        float f = (float) Mth.clamp((t - gap) / 0.08, 0, 1);
        return f * f * (3 - 2 * f);
    }

    /** Width of a lowering funnel near its tip (bottom = height fraction of the tip). */
    private static float taper(double t, float bottom) {
        float f = (float) Mth.clamp((t - bottom) / 0.3, 0, 1);
        return 0.25f + 0.75f * f * (2 - f);
    }

    private static float heightAlpha(double t) {
        float bottom = (float) Mth.clamp(t / 0.03, 0, 1);
        float top = (float) Mth.clamp((t - 0.8) / 0.2, 0, 1);
        return bottom * (1f - 0.55f * top * top * (3 - 2 * top));
    }
}
