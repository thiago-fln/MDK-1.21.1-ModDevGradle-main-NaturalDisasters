package com.naturaldisasters.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.naturaldisasters.ClientConfig;
import com.naturaldisasters.NaturalDisasters;
import com.naturaldisasters.client.ClientWeatherState;
import com.naturaldisasters.client.IrisCompat;
import com.naturaldisasters.entity.TornadoEntity;
import com.naturaldisasters.entity.TornadoVariant;
import com.naturaldisasters.network.WeatherSyncPayload;
import com.naturaldisasters.weather.StormStage;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Volumetric-looking storm clouds built from hundreds of camera-facing cloud puffs, sorted back to front:
 * a dark flat base, a cumulonimbus tower lit from above, an anvil spreading downwind, rain shafts under the
 * forward flank and, on supercells, a lowered rotating wall cloud. Tornado funnels hang from a rotating
 * cloud collar. Puff layouts are seeded by storm id so they stay stable from frame to frame.
 */
public final class StormCloudRenderer {
    public static final ResourceLocation PUFF = NaturalDisasters.id("textures/environment/cloud_puff.png");
    /** Cinematic: HD atlas, left half four billowy cumulus puffs, right half surface detail for 3D puffs. */
    public static final ResourceLocation CLOUD_ATLAS = NaturalDisasters.id("textures/environment/cloud_atlas_hd.png");
    /** Cinematic: puffs closer than this are real 3D volumes instead of camera-facing cards. */
    private static final double SOLID_RANGE = 420;
    private static final float BASE_Y = TornadoEntity.CLOUD_BASE_Y;
    private static final float GROUND_Y = 63f;
    private static final double MAX_DISTANCE = 1100;

    /** One billboard. {@code upright} puffs only face the camera horizontally (rain shafts). */
    private record Puff(double x, double y, double z, float w, float h, float r, float g, float b, float a,
                        int variant, float rot, boolean upright, double dist, boolean solid) {}

    private static final List<Puff> PUFFS = new ArrayList<>();
    /** Cinematic (Ultra) rendering this frame. */
    private static boolean cine;
    /** Sun direction (unit, z = 0), daylight 0..1 and golden-hour warmth 0..1 for this frame. */
    private static float sunDX, sunDY = 1f, dayK = 1f, sunsetK;
    /** Current in-cloud lightning flash: strength (0 = none), centre and reach. */
    private static float flashStrength, flashRadius;
    private static double flashX, flashY, flashZ;

    private StormCloudRenderer() {}

    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Camera camera = event.getCamera();
        Vec3 cam = camera.getPosition();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        PoseStack ps = event.getPoseStack();

        float time = mc.level.getGameTime() + partial;

        // 1) tsunami fronts
        TsunamiRenderer.render(ps, buffers, cam, ClientWeatherState.latest,
                Math.max(0f, Math.min(60f, time - ClientWeatherState.lastSyncTime)), time);

        // 2) clouds around tornadoes. Puffs farther away than the nearest funnel are drawn before it and the
        // rest after it, so dust and cloud wrap around the funnel instead of being painted over it.
        PUFFS.clear();
        float sunAngle = mc.level.getSunAngle(partial);
        TornadoRenderer.sunAngle = sunAngle;
        cine = TornadoRenderer.cinematic();
        // sun direction (it travels east to west over the x axis), daylight and the golden-hour factor
        sunDX = -Mth.sin(sunAngle);
        sunDY = Mth.cos(sunAngle);
        dayK = Mth.clamp(sunDY * 2f + 0.3f, 0f, 1f);
        sunsetK = cine && sunDY > -0.3f ? Mth.clamp(1f - Math.abs(sunDY) * 3.2f, 0f, 1f) : 0f;
        TornadoRenderer.tintR = 1f;
        TornadoRenderer.tintG = 1f - 0.22f * sunsetK;
        TornadoRenderer.tintB = 1f - 0.4f * sunsetK;
        Vec3 sky = daylight(sunAngle); // day/night only: darkness comes from the clouds themselves
        flashStrength = 0f;

        // aerial perspective: distant clouds and funnels fade towards a pale, bluish horizon haze
        TornadoRenderer.hazeR = (float) sky.x * 0.74f;
        TornadoRenderer.hazeG = (float) sky.y * 0.81f;
        TornadoRenderer.hazeB = (float) sky.z * 0.92f;
        double split = -1;
        boolean cinematic = TornadoRenderer.cinematic();
        for (TornadoEntity t : TornadoRenderer.queued()) {
            if (t.isRemoved()) continue;
            addTornadoCollar(t, cam, time, sky, partial);
            addDebrisCloud(t, cam, time, sky, partial);
            if (cinematic) addCinematic(t, cam, time, sky, partial);
            double x = Mth.lerp(partial, t.xo, t.getX()), y = Mth.lerp(partial, t.yo, t.getY()), z = Mth.lerp(partial, t.zo, t.getZ());
            double d = cam.distanceToSqr(x, Mth.clamp(cam.y, y, t.getFunnelTopY()), z);
            if (split < 0 || d < split) split = d;
        }

        WeatherSyncPayload weather = ClientWeatherState.latest;
        float sinceSync = Math.max(0f, Math.min(60f, time - ClientWeatherState.lastSyncTime));
        if (ClientConfig.STORM_CLOUDS.get() && weather != null) {
            float dir = weather.southern() ? -1f : 1f;
            for (WeatherSyncPayload.Storm s : weather.storms()) addStorm(s, cam, time, sinceSync, sky, dir);
            for (WeatherSyncPayload.Cyclone c : weather.hurricanes()) addHurricane(c, cam, time, sinceSync, sky);
            for (WeatherSyncPayload.Vent v : weather.volcanoes()) addVolcanoPlume(v, cam, time, sky);
            for (WeatherSyncPayload.Front f : weather.fronts()) addFront(f, cam, sinceSync, sky);
        }
        if (cine && weather != null) {
            for (WeatherSyncPayload.Wave w : weather.tsunamis()) addTsunamiSpray(w, cam, time, sinceSync, sky);
        }
        if (ClientConfig.REPLACE_VANILLA_CLOUDS.get()) {
            addFairWeather(weather, cam, time, sinceSync, sky, mc.level.getRainLevel(partial));
        }
        PUFFS.sort((a, b) -> Double.compare(b.dist, a.dist)); // back to front
        boolean shaders = IrisCompat.shaderPackActive();
        ResourceLocation puffTexture = cine ? CLOUD_ATLAS : PUFF;
        RenderType type = shaders ? RenderType.entityTranslucent(puffTexture) : ModRenderTypes.cloud(puffTexture);
        Vector3f left = camera.getLeftVector(), up = camera.getUpVector();
        boolean atlas = cine;
        int i = 0;
        if (split >= 0 && !shaders) {
            // 3a) everything behind the funnels
            VertexConsumer vc = buffers.getBuffer(type);
            for (; i < PUFFS.size() && PUFFS.get(i).dist > split; i++) emit(vc, ps.last(), cam, left, up, PUFFS.get(i), false, atlas);
            buffers.endBatch(type);
            // 3b) tornado funnels (no depth write, so water/fire behind them stay visible)
            RenderType vapor = ModRenderTypes.vapor(TornadoRenderer.texture());
            TornadoRenderer.drawQueued(ps, buffers.getBuffer(vapor), cam, partial);
            buffers.endBatch(vapor);
        }
        TornadoRenderer.clearQueue();
        // 3c) everything in front of them
        if (i < PUFFS.size()) {
            VertexConsumer vc = buffers.getBuffer(type);
            for (; i < PUFFS.size(); i++) emit(vc, ps.last(), cam, left, up, PUFFS.get(i), shaders, atlas);
            buffers.endBatch(type);
        }
    }

    /** Vanilla-like day/night cloud tint, without the rain darkening (storm darkness is per cloud). */
    private static Vec3 daylight(float sunAngle) {
        float day = Mth.clamp(Mth.cos(sunAngle) * 2f + 0.5f, 0f, 1f);
        // cinematic golden hour: low sunlight turns the clouds warm orange
        return new Vec3(day * 0.9f + 0.1f, (day * 0.9f + 0.1f) * (1f - 0.26f * sunsetK), (day * 0.85f + 0.15f) * (1f - 0.45f * sunsetK));
    }

    /** Shade of the cloud base for a storm: light grey for plain rain, darker and darker as storms intensify. */
    private static float stormShade(StormStage stage, float energy) {
        if (stage == StormStage.RAIN) return 0.92f - energy * 0.15f;
        return Math.max(0.45f, 0.74f - (energy - 0.3f) * 0.4f);
    }

    // ------------------------------------------------------------------ fair-weather cloud field (replaces vanilla clouds)

    private static final int CELL = 40;
    private static final float FAIR_Y = 192f;

    /**
     * A drifting field of cumulus clouds anchored to cells that move with the wind. Pure white in fair weather,
     * light grey where it rains and dark under thunderstorms; denser close to storms.
     */
    private static void addFairWeather(WeatherSyncPayload weather, Vec3 cam, float time, float sinceSync,
                                       Vec3 sky, float vanillaRain) {
        float windAngle = ClientWeatherState.windAngle();
        double driftX = Math.cos(windAngle) * time * 0.04, driftZ = Math.sin(windAngle) * time * 0.04;
        int range = ClientConfig.CLOUD_RANGE.get();
        float cover = ClientConfig.CLOUD_COVER.get().floatValue();
        float forcedShade = 1f;
        if (weather != null) {
            switch (com.naturaldisasters.weather.ForcedWeather.byId(weather.forcedWeather())) {
                case SUN -> cover = 0.12f;
                case CLOUDY -> { cover = 0.9f; forcedShade = 0.9f; }
                case RAIN -> { cover = 0.97f; forcedShade = 0.8f; }
                case THUNDER -> { cover = 1.1f; forcedShade = 0.52f; }
                default -> {}
            }
        }
        int c0x = Mth.floor((cam.x - driftX - range) / CELL), c1x = Mth.floor((cam.x - driftX + range) / CELL);
        int c0z = Mth.floor((cam.z - driftZ - range) / CELL), c1z = Mth.floor((cam.z - driftZ + range) / CELL);
        double range2 = (double) range * range;
        for (int i = c0x; i <= c1x; i++) {
            for (int j = c0z; j <= c1z; j++) {
                double cx = i * CELL + CELL / 2.0 + driftX, cz = j * CELL + CELL / 2.0 + driftZ;
                double dx = cx - cam.x, dz = cz - cam.z;
                if (dx * dx + dz * dz > range2) continue;

                Random rnd = new Random(i * 341873128712L + j * 132897987541L + 0x5DEECE66DL);
                // clustered coverage: big clear patches and cloudy bands
                float local = cover + 0.3f * (float) (Math.sin(i * 0.23 + Math.cos(j * 0.17)) * Math.cos(j * 0.21 - i * 0.07));
                float shade = Math.min(forcedShade, 1f - vanillaRain * 0.15f);
                if (weather != null) {
                    for (WeatherSyncPayload.Storm s : weather.storms()) {
                        double sx = s.x() + s.vx() * sinceSync, sz = s.z() + s.vz() * sinceSync;
                        double reach = Math.max(40, s.radius()) * 1.7;
                        double d2 = (cx - sx) * (cx - sx) + (cz - sz) * (cz - sz);
                        if (d2 > reach * reach) continue;
                        float f = 1f - (float) (Math.sqrt(d2) / reach);
                        local = Math.max(local, 0.5f + f * 0.5f);
                        shade = Math.min(shade, Mth.lerp(f, 1f, stormShade(StormStage.byId(s.stage()), s.energy()) + 0.08f));
                    }
                }
                for (WeatherSyncPayload.Cyclone h : weather == null ? java.util.List.<WeatherSyncPayload.Cyclone>of() : weather.hurricanes()) {
                    double hx = h.x() + h.vx() * sinceSync, hz = h.z() + h.vz() * sinceSync;
                    double hd = Math.sqrt((cx - hx) * (cx - hx) + (cz - hz) * (cz - hz));
                    if (hd < h.eye() * 1.3) local = -1; // the eye is clear
                    else if (hd < h.radius()) {
                        float f = 1f - (float) (hd / h.radius());
                        local = Math.max(local, 0.6f + f * 0.4f);
                        shade = Math.min(shade, Mth.lerp(Math.min(1f, f * 2f), 1f, 0.55f));
                    }
                }
                if (rnd.nextFloat() >= local) continue;

                double ox = cx + (rnd.nextDouble() - 0.5) * CELL * 0.6, oz = cz + (rnd.nextDouble() - 0.5) * CELL * 0.6;
                int puffs = 3 + rnd.nextInt(5);
                float size = 10 + rnd.nextFloat() * 8;
                for (int k = 0; k < puffs; k++) {
                    double px = ox + (rnd.nextDouble() - 0.5) * size * 2.2, pz = oz + (rnd.nextDouble() - 0.5) * size * 2.2;
                    double py = FAIR_Y + rnd.nextDouble() * 6 + (k == 0 ? 4 : 0);
                    float puffSize = size * (0.7f + rnd.nextFloat() * 0.6f);
                    add(cam, px, py, pz, puffSize * 1.25f, puffSize, sky, shade * (0.94f + rnd.nextFloat() * 0.08f), 0.9f, rnd);
                }
            }
        }
    }

    // ------------------------------------------------------------------ cloud structures

    private static void addStorm(WeatherSyncPayload.Storm s, Vec3 cam, float time, float sinceSync, Vec3 sky, float dir) {
        double cx = s.x() + s.vx() * sinceSync, cz = s.z() + s.vz() * sinceSync;
        double dx = cx - cam.x, dz = cz - cam.z;
        if (dx * dx + dz * dz > MAX_DISTANCE * MAX_DISTANCE) return;

        Random rnd = new Random(s.id() * 341873128712L + 132897987541L);
        float radius = Math.max(30f, s.radius());
        float e = s.energy();
        StormStage stage = StormStage.byId(s.stage());
        double speed = Math.sqrt(s.vx() * s.vx() + s.vz() * s.vz());
        double fx = speed < 1e-4 ? 1 : s.vx() / speed, fz = speed < 1e-4 ? 0 : s.vz() / speed; // forward
        double px = -fz, pz = fx; // right of motion
        float baseShade = stormShade(stage, e); // light grey rain, darker as storms strengthen
        float spin = s.supercell() ? time * 0.0006f * dir : 0f; // the whole supercell base slowly rotates
        if (cine && stage.ordinal() >= StormStage.THUNDERSTORM.ordinal()) lightning(s.id(), cx, cz, radius, e, time);

        // flat, dark base
        int baseCount = Math.min(140, 35 + (int) (radius * 0.6f));
        for (int i = 0; i < baseCount; i++) {
            double a = rnd.nextDouble() * Mth.TWO_PI + spin, d = Math.sqrt(rnd.nextDouble()) * radius;
            float size = 16 + rnd.nextFloat() * 16 + radius * 0.06f;
            float shade = baseShade * (0.88f + rnd.nextFloat() * 0.18f);
            add(cam, cx + Math.cos(a) * d, BASE_Y + rnd.nextFloat() * 9, cz + Math.sin(a) * d, size * 1.4f, size,
                    sky, shade, 0.82f, rnd);
        }

        // rain shafts below the forward flank
        int shafts = 2 + (int) (e * 4);
        for (int i = 0; i < shafts; i++) {
            double off = (rnd.nextDouble() * 0.6 + 0.05) * radius, side = (rnd.nextDouble() - 0.5) * radius * 0.9;
            double x = cx + fx * off + px * side, z = cz + fz * off + pz * side;
            float h = (BASE_Y - GROUND_Y) / 2f;
            float shade = baseShade * 0.9f;
            addUpright(cam, x, GROUND_Y + h, z, radius * (0.18f + rnd.nextFloat() * 0.15f), h, sky, shade, 0.18f + e * 0.17f, rnd);
        }

        if (stage.ordinal() >= StormStage.THUNDERSTORM.ordinal()) {
            // cumulonimbus tower, lit from the top, slightly tilted downwind
            float towerH = 45 + e * 110;
            float towerR = radius * 0.42f;
            int towerCount = 25 + (int) (e * 55);
            for (int i = 0; i < towerCount; i++) {
                float hf = (float) Math.pow(rnd.nextDouble(), 0.8);
                double a = rnd.nextDouble() * Mth.TWO_PI, d = Math.sqrt(rnd.nextDouble()) * towerR * (0.65f + 0.35f * hf);
                double tilt = hf * towerH * 0.25;
                float size = 18 + rnd.nextFloat() * 22;
                float shade = Mth.lerp(hf, baseShade * 1.15f, 1.0f) * (0.9f + rnd.nextFloat() * 0.12f);
                add(cam, cx + Math.cos(a) * d + fx * tilt, BASE_Y + 10 + hf * towerH, cz + Math.sin(a) * d + fz * tilt,
                        size, size, sky, shade, 0.9f, rnd);
            }
            // anvil spreading downwind at the top
            if (e > 0.4f) {
                int anvilCount = 25 + (int) (e * 35);
                double ax = cx + fx * radius * 0.6, az = cz + fz * radius * 0.6;
                for (int i = 0; i < anvilCount; i++) {
                    double along = (rnd.nextDouble() - 0.35) * radius * 1.6, across = (rnd.nextDouble() - 0.5) * radius * 1.2;
                    float size = 24 + rnd.nextFloat() * 22;
                    add(cam, ax + fx * along + px * across, BASE_Y + 10 + towerH + rnd.nextFloat() * 8,
                            az + fz * along + pz * across, size * 1.6f, size * 0.7f, sky, 0.9f + rnd.nextFloat() * 0.1f, 0.72f, rnd);
                }
                // cinematic: mammatus - rounded pouches hanging under the downwind anvil of strong storms
                if (cine && e > 0.6f) {
                    Random mr = new Random(s.id() * 7703L + 11L); // own sequence, so the rest of the storm keeps its layout
                    int mammatus = (int) (18 + e * 22);
                    for (int i = 0; i < mammatus; i++) {
                        double along = (0.15 + mr.nextDouble() * 0.9) * radius * 1.3, across = (mr.nextDouble() - 0.5) * radius;
                        float size = 7 + mr.nextFloat() * 6;
                        add(cam, ax + fx * along + px * across, BASE_Y + 6 + towerH - mr.nextFloat() * 4,
                                az + fz * along + pz * across, size, size * 0.9f, sky, 0.62f + mr.nextFloat() * 0.1f, 0.68f, mr);
                    }
                }
            }
        }

        if (stage.ordinal() >= StormStage.WALL_CLOUD.ordinal()) {
            // lowered, visibly rotating wall cloud in the rear flank
            double wx = cx - fx * radius * 0.35 + px * radius * 0.15, wz = cz - fz * radius * 0.35 + pz * radius * 0.15;
            float wr = Math.max(20f, radius * 0.28f);
            float rotation = time * 0.012f * dir;
            for (int i = 0; i < 40; i++) {
                double a = i / 40.0 * Mth.TWO_PI + rotation + rnd.nextDouble() * 0.3;
                double d = wr * (0.25 + 0.75 * rnd.nextDouble());
                double lower = 4 + rnd.nextDouble() * 10 + (1 - d / wr) * 9;
                float size = 10 + rnd.nextFloat() * 10;
                add(cam, wx + Math.cos(a) * d, BASE_Y - lower, wz + Math.sin(a) * d, size, size * 0.8f,
                        sky, baseShade * 0.85f, 0.92f, rnd);
            }
        }
        flashStrength = 0f;
    }

    /**
     * Cinematic: white spray torn off the tsunami crest by the wind, streaming back over the wave.
     */
    private static void addTsunamiSpray(WeatherSyncPayload.Wave w, Vec3 cam, float time, float sinceSync, Vec3 sky) {
        double fx = w.x() + w.dirX() * w.speed() * sinceSync, fz = w.z() + w.dirZ() * w.speed() * sinceSync;
        double px = -w.dirZ(), pz = w.dirX();
        float sea = w.seaY() + 0.9f;
        int n = (int) (w.width() / 6);
        for (int i = 0; i <= n; i++) {
            double t = i / (double) n - 0.5;
            double bx = fx + px * t * w.width(), bz = fz + pz * t * w.width();
            if (cam.distanceToSqr(bx, cam.y, bz) > 500 * 500) continue;
            float ends = (float) Math.min(1.0, (0.5 - Math.abs(t)) * 6);
            float crest = sea + w.height() * ends;
            Random rnd = new Random(i * 7919L + w.seaY() * 31L); // stable while the wave moves
            for (int k = 0; k < 3; k++) {
                float phase = Mth.frac(time / 40f + rnd.nextFloat());
                double back = -2 - phase * 9, up = 1 + phase * 4 + rnd.nextFloat() * 2;
                float size = (2.5f + rnd.nextFloat() * 3f) * (0.6f + phase);
                float alpha = 0.6f * (1f - phase) * ends;
                if (alpha < 0.03f) continue;
                puff(cam, bx + w.dirX() * back + px * (rnd.nextDouble() - 0.5) * 6, crest + up, bz + w.dirZ() * back + pz * (rnd.nextDouble() - 0.5) * 6,
                        size * 1.3f, size, sky, 0.97, 1.03, alpha, rnd.nextInt(4), (rnd.nextFloat() - 0.5f) * 0.6f, false, true);
            }
        }
    }

    /**
     * A cold front seen from the ground: along its leading edge a long, low shelf cloud in tiers that step back and
     * up (dark underneath, slightly lighter leading lip), behind it a dark rain-filled base with rain curtains. Only
     * the stretch of the front near the camera is built; it isn't perfectly straight.
     */
    private static void addFront(WeatherSyncPayload.Front f, Vec3 cam, float sinceSync, Vec3 sky) {
        float st = f.strength();
        if (st < 0.05f) return;
        double fx = f.x() + f.dirX() * f.speed() * sinceSync, fz = f.z() + f.dirZ() * f.speed() * sinceSync;
        double lx = -f.dirZ(), lz = f.dirX(); // along the front
        if (Math.abs((cam.x - fx) * f.dirX() + (cam.z - fz) * f.dirZ()) > MAX_DISTANCE) return;
        double camAlong = (cam.x - fx) * lx + (cam.z - fz) * lz;
        int seg = 24;
        int i0 = (int) Math.floor((camAlong - 700) / seg), i1 = (int) Math.ceil((camAlong + 700) / seg);
        float darken = 1f - 0.25f * st;
        for (int i = i0; i <= i1; i++) {
            Random rnd = new Random(f.id() * 9973L + i * 31337L);
            double a = i * seg + (rnd.nextDouble() - 0.5) * 8;
            if (Math.abs(a - (camAlong)) > 700 || 2 * a > f.length() || 2 * a < -f.length()) continue;
            double wobble = Math.sin(i * 0.37 + f.id()) * 18 + Math.sin(i * 0.11) * 30;
            double bx = fx + lx * a + f.dirX() * wobble, bz = fz + lz * a + f.dirZ() * wobble;
            // shelf cloud tiers
            for (int tier = 0; tier < 3; tier++) {
                double back = 6 + tier * 16 + rnd.nextDouble() * 4;
                float size = 14 + tier * 4 + rnd.nextFloat() * 6;
                float shade = (0.5f + tier * 0.06f) * (0.9f + rnd.nextFloat() * 0.15f) * darken;
                addFlat(cam, bx - f.dirX() * back, BASE_Y - 10 + tier * 6 + rnd.nextFloat() * 2, bz - f.dirZ() * back,
                        size * 1.5f, size * 0.36f, sky, shade, 0.92f, rnd);
            }
            // dark, rain-filled base behind it
            for (int k = 0; k < 2; k++) {
                double back = 50 + rnd.nextDouble() * 220;
                float size = 22 + rnd.nextFloat() * 14;
                add(cam, bx - f.dirX() * back, BASE_Y + rnd.nextFloat() * 8, bz - f.dirZ() * back, size * 1.4f, size,
                        sky, (0.48f + rnd.nextFloat() * 0.1f) * darken, 0.85f, rnd);
            }
            if ((i & 1) == 0) {
                double back = 30 + rnd.nextDouble() * 160;
                float h = (BASE_Y - GROUND_Y) / 2f;
                addUpright(cam, bx - f.dirX() * back, GROUND_Y + h, bz - f.dirZ() * back, 26 + rnd.nextFloat() * 14, h,
                        sky, 0.55f, 0.16f + 0.14f * st, rnd);
            }
        }
    }

    /**
     * Cinematic in-cloud lightning: now and then a storm flickers, lighting up the clouds around a random point
     * inside it for a few ticks (a bright stroke, then a fading afterglow). More energetic storms flash more often.
     */
    private static void lightning(int id, double cx, double cz, float radius, float energy, float time) {
        long bucket = (long) (time / 3f);
        float chance = 0.02f + 0.05f * energy;
        float f = 0f;
        long struck = -1;
        for (int back = 0; back < 3 && f == 0f; back++) {
            if (hash01(id, bucket - back) < chance) {
                f = back == 0 ? 1f : back == 1 ? 0.45f : 0.18f;
                struck = bucket - back;
            }
        }
        flashStrength = f;
        if (f <= 0f) return;
        double a = hash01(id + 17, struck) * Mth.TWO_PI, d = Math.sqrt(hash01(id + 31, struck)) * radius * 0.7;
        flashX = cx + Math.cos(a) * d;
        flashZ = cz + Math.sin(a) * d;
        flashY = BASE_Y + 12 + hash01(id + 53, struck) * 40 * energy;
        flashRadius = radius * 0.55f + 25f;
    }

    /** Deterministic pseudo-random number in [0, 1) for (seed, n). */
    private static float hash01(long seed, long n) {
        long h = seed * 0x9E3779B97F4A7C15L + n * 0xC2B2AE3D27D4EB4FL;
        h ^= (h >>> 31);
        h *= 0xBF58476D1CE4E5B9L;
        h ^= (h >>> 29);
        return (h >>> 40) / (float) (1L << 24);
    }

    /**
     * The billowing dust / debris cloud at the base of the tornado: a wide dome of puffs that is constantly
     * reborn near the ground, swirls with the vortex, rises and spreads outwards as it fades. Its size grows
     * with the tornado's category; colour depends on what is being lifted (dust, smoke, sea spray).
     */
    private static void addDebrisCloud(TornadoEntity t, Vec3 cam, float time, Vec3 sky, float partial) {
        TornadoVariant v = t.getVariant();
        float r, g, b;
        switch (v) {
            case FIRENADO -> { r = 0.22f; g = 0.19f; b = 0.17f; }
            case WATERSPOUT -> { r = 0.92f; g = 0.95f; b = 1f; }
            case LANDSPOUT -> { r = 0.78f; g = 0.66f; b = 0.5f; }
            default -> { r = 0.62f; g = 0.5f; b = 0.37f; }
        }
        float scale = t.getScale();
        if (scale < 0.05f) return;
        double x = Mth.lerp(partial, t.xo, t.getX()), y = Mth.lerp(partial, t.yo, t.getY()), z = Mth.lerp(partial, t.zo, t.getZ());
        float core = t.getCoreRadius();
        float intensity = t.getIntensity();
        boolean small = v == TornadoVariant.ROPE || v == TornadoVariant.LANDSPOUT;
        float domeR = core * (1.6f + intensity * 0.35f) * (small ? 0.6f : 1f);   // how far out it spreads
        float domeH = core * (0.8f + intensity * 0.3f) * (small ? 0.5f : 1f);    // how high it climbs
        int count = (int) ((40 + intensity * 22) * (small ? 0.5f : 1f) * Math.min(1f, scale * 1.5f)
                * ClientConfig.DUST_CLOUD_DENSITY.get().floatValue() * com.naturaldisasters.client.Perf.quality());
        float dir = t.spinDirection();
        double axisDist = Math.sqrt(cam.distanceToSqr(x, cam.y, z));
        for (int i = 0; i < count; i++) {
            Random rnd = new Random(t.getId() * 7919L + i * 104729L + 31L); // per puff, so skipped puffs don't shift the rest
            float seed = rnd.nextFloat();
            float period = 60f + rnd.nextFloat() * 50f;            // ticks for one rise-and-spread cycle
            float p = Mth.frac(time / period + seed);               // 0 = born at the ground, 1 = dissipated
            float r0 = core * (0.5f + rnd.nextFloat() * 0.8f);
            float radius = r0 + p * (domeR - r0);
            // rotates fast near the funnel, slower as it spreads out
            float angle = rnd.nextFloat() * Mth.TWO_PI + dir * (time * t.getSpinSpeed() * 0.35f * (core / Math.max(core, radius)) + p * 2f);
            float rise = domeH * (float) Math.sqrt(p) * (0.6f + rnd.nextFloat() * 0.6f);
            double px = x + Mth.cos(angle) * radius, pz = z + Mth.sin(angle) * radius;
            double py = y + 0.5 + rise * (1f - 0.35f * (radius / domeR));
            float size = (core * 0.35f + 3f) * (0.5f + p * 1.3f) * (0.8f + rnd.nextFloat() * 0.5f);
            float alpha = 0.85f * Math.min(1f, p * 6f) * (1f - p) * (1f - p * 0.3f) * Math.min(1f, scale * 1.5f);
            // with a shader pack the funnel is drawn in the entity pass, before every puff: keep the ones
            // behind it faint so they don't cover it (otherwise they are simply drawn before the funnel)
            if (IrisCompat.shaderPackActive() && Math.sqrt(cam.distanceToSqr(px, cam.y, pz)) > axisDist + core * 0.5) alpha *= 0.45f;
            if (alpha < 0.02f) continue;
            float shade = (0.75f + 0.25f * (float) (py - y) / Math.max(1f, domeH)) * (0.9f + rnd.nextFloat() * 0.15f);
            Vec3 tint = new Vec3(sky.x * r, sky.y * g, sky.z * b);
            add(cam, px, py, pz, size * 1.15f, size, tint, shade, alpha, rnd);
        }
    }

    /**
     * A hurricane seen from the ground or from far away: a tall, dark eyewall ring around a clear eye, a bright
     * central dense overcast with a dark rainy base, and spiral rain bands, all rotating with the storm.
     */
    private static void addHurricane(WeatherSyncPayload.Cyclone c, Vec3 cam, float time, float sinceSync, Vec3 sky) {
        double cx = c.x() + c.vx() * sinceSync, cz = c.z() + c.vz() * sinceSync;
        double dx = cx - cam.x, dz = cz - cam.z;
        if (Math.sqrt(dx * dx + dz * dz) > MAX_DISTANCE + c.radius()) return;
        float dir = c.southern() ? -1f : 1f;
        float rot = time * 0.004f * dir;
        float eye = c.eye(), radius = c.radius();
        float strength = Math.min(1f, 0.3f + c.intensity() / 5f);
        float q = com.naturaldisasters.client.Perf.quality();

        // eyewall: a tall "stadium" of dark cloud around the clear eye, spinning faster than the rest
        int wall = (int) (70 * strength * q);
        for (int k = 0; k < wall; k++) {
            Random rnd = new Random(c.id() * 92821L + k * 7919L + 1);
            double a = k / (double) Math.max(1, wall) * Mth.TWO_PI + rot * 2.5 + rnd.nextDouble() * 0.15;
            double r = eye * (1.15 + rnd.nextDouble() * 0.5);
            float hf = rnd.nextFloat();
            float size = 16 + rnd.nextFloat() * 12;
            add(cam, cx + Math.cos(a) * r, 165 + hf * 55, cz + Math.sin(a) * r, size, size * 1.2f, sky,
                    Mth.lerp(hf, 0.42f, 0.85f), 0.92f, rnd);
        }
        // central dense overcast: bright top, dark rainy base
        int cdo = (int) (130 * q);
        for (int k = 0; k < cdo; k++) {
            Random rnd = new Random(c.id() * 13007L + k * 104729L + 2);
            double a = rnd.nextDouble() * Mth.TWO_PI + rot;
            double r = eye * 1.8 + Math.sqrt(rnd.nextDouble()) * (radius * 0.45 - eye * 1.8);
            float size = 30 + rnd.nextFloat() * 18;
            add(cam, cx + Math.cos(a) * r, 205 + rnd.nextFloat() * 12, cz + Math.sin(a) * r, size * 1.3f, size,
                    sky, 0.85f + rnd.nextFloat() * 0.1f, 0.85f, rnd);
            double rb = eye * 1.7 + Math.sqrt(rnd.nextDouble()) * (radius * 0.5 - eye * 1.7);
            double ab = rnd.nextDouble() * Mth.TWO_PI + rot;
            add(cam, cx + Math.cos(ab) * rb, 175 + rnd.nextFloat() * 6, cz + Math.sin(ab) * rb, size * 1.2f, size * 0.8f,
                    sky, 0.42f + rnd.nextFloat() * 0.08f, 0.9f, rnd);
        }
        // spiral rain bands wrapping into the centre
        int perArm = (int) (55 * q);
        for (int arm = 0; arm < 3; arm++) {
            for (int k = 0; k < perArm; k++) {
                Random rnd = new Random(c.id() * 31337L + arm * 1000003L + k * 7L + 3);
                double theta = k * 0.11;
                double r = eye * 2.5 * Math.exp(0.28 * theta);
                if (r > radius) break;
                double a = theta * dir + arm * Mth.TWO_PI / 3 + rot + (rnd.nextDouble() - 0.5) * 0.12;
                r *= 0.9 + rnd.nextDouble() * 0.2;
                float size = 20 + rnd.nextFloat() * 14;
                add(cam, cx + Math.cos(a) * r, 185 + rnd.nextFloat() * 15, cz + Math.sin(a) * r, size * 1.2f, size,
                        sky, 0.55f + rnd.nextFloat() * 0.15f, 0.85f, rnd);
            }
        }
    }

    /**
     * Smoke and ash rising from an active volcano: grey dust while it rumbles, a black column of gas, then a huge
     * dark ash plume spreading at the top during the eruption, lit orange from below; white steam while it cools.
     */
    private static void addVolcanoPlume(WeatherSyncPayload.Vent v, Vec3 cam, float time, Vec3 sky) {
        com.naturaldisasters.disaster.Volcano.Phase phase = com.naturaldisasters.disaster.Volcano.Phase.values()[
                Math.max(0, Math.min(com.naturaldisasters.disaster.Volcano.Phase.values().length - 1, v.phase()))];
        int count;
        float height, spread, shade, alpha;
        switch (phase) {
            case TREMOR -> { count = 14; height = 25; spread = 0.4f; shade = 0.7f; alpha = 0.5f; }
            case GASES -> { count = 40; height = 70; spread = 0.6f; shade = 0.18f; alpha = 0.85f; }
            case LAVA -> { count = 120; height = 140; spread = 1.6f; shade = 0.22f; alpha = 0.9f; }
            case REST -> { count = 20; height = 35; spread = 0.5f; shade = 0.95f; alpha = 0.45f; }
            default -> { return; }
        }
        double dx = v.x() - cam.x, dz = v.z() - cam.z;
        if (dx * dx + dz * dz > MAX_DISTANCE * MAX_DISTANCE) return;
        count = (int) (count * com.naturaldisasters.client.Perf.quality());
        float wind = ClientWeatherState.windAngle();
        for (int i = 0; i < count; i++) {
            Random rnd = new Random(v.x() * 31L + v.z() * 17L + i * 7919L);
            float period = 80f + rnd.nextFloat() * 60f;
            float p = Mth.frac(time / period + rnd.nextFloat());
            float rise = height * p;
            // the top of the column spreads out and drifts downwind (umbrella cloud)
            float drift = Math.max(0, p - 0.6f) * height * 0.8f;
            double r = (v.crater() * 0.6 + rise * 0.25 * spread * (0.4 + rnd.nextDouble())) * (p > 0.7f ? 1.8 : 1);
            double a = rnd.nextDouble() * Mth.TWO_PI + time * 0.002;
            double px = v.x() + 0.5 + Math.cos(a) * r + Math.cos(wind) * drift;
            double pz = v.z() + 0.5 + Math.sin(a) * r + Math.sin(wind) * drift;
            float size = (6 + v.crater() + rise * 0.18f) * (0.7f + rnd.nextFloat() * 0.6f);
            float al = alpha * Math.min(1f, p * 5f) * (1 - p * p);
            if (al < 0.02f) continue;
            add(cam, px, v.rimY() + 2 + rise, pz, size, size, sky, shade * (0.85f + rnd.nextFloat() * 0.3f), al, rnd);
            // lava glow at the base of the column
            if (phase == com.naturaldisasters.disaster.Volcano.Phase.LAVA && p < 0.25f) {
                add(cam, px, v.rimY() + 2 + rise, pz, size * 0.8f, size * 0.8f, new Vec3(1.0, 0.45, 0.12), 1f, al * 0.6f, rnd);
            }
        }
    }

    /**
     * Cinematic (Ultra) supercell structure around a tornado, modelled on storm-chasing photos: a striated, stacked
     * mesocyclone above the wall cloud, a dark lowering that blends the funnel into the cloud base, a dusty debris
     * sheath hugging the lower funnel, rain curtains wrapping around the circulation and inflow scud spiralling in.
     */
    private static void addCinematic(TornadoEntity t, Vec3 cam, float time, Vec3 sky, float partial) {
        float scale = t.getScale();
        if (scale < 0.05f) return;
        TornadoVariant v = t.getVariant();
        float fade = t.visibility();
        float q = com.naturaldisasters.client.Perf.quality();
        double x = Mth.lerp(partial, t.xo, t.getX()), y = Mth.lerp(partial, t.yo, t.getY()), z = Mth.lerp(partial, t.zo, t.getZ());
        double top = t.getFunnelTopY();
        float height = (float) Math.max(8, top - y);
        float dir = t.spinDirection();
        float spin = t.getSpinSpeed();
        float intensity = t.getIntensity();
        float core = t.getCoreRadius();
        boolean small = v == TornadoVariant.ROPE || v == TornadoVariant.LANDSPOUT;
        boolean water = v == TornadoVariant.WATERSPOUT;
        Vec3 offTop = t.funnelOffset(1, time);
        double cx = x + offTop.x, cz = z + offTop.z;
        float wall = Math.max(14f, t.funnelRadius(1) * 1.25f);
        Random rnd = new Random(t.getId() * 6151L + 4049L);

        // 1) striated mesocyclone: stacked, flattened rotating bands, each tier wider and slower than the one below,
        // with a lit upper edge and a dark underside - the "mothership" look
        int tiers = small ? 2 : 4;
        for (int k = 0; k < tiers; k++) {
            float tr = wall * (1.25f + k * 0.6f);
            double ty = top + 2 + k * 5.5;
            float rot = time * spin * dir * 0.05f / (1 + k * 0.6f);
            int n = (int) ((22 + k * 8) * q);
            for (int i = 0; i < n; i++) {
                double a = i / (double) n * Mth.TWO_PI + rot + rnd.nextDouble() * 0.25;
                double d = tr * (0.85 + rnd.nextDouble() * 0.3);
                float size = 9 + rnd.nextFloat() * 6 + tr * 0.1f;
                float shade = (0.42f + k * 0.07f) * (0.92f + rnd.nextFloat() * 0.12f);
                double px = cx + Math.cos(a) * d, pz = cz + Math.sin(a) * d;
                // flattened 3D lumps: stacked plates with a lit rim and a dark underside, like a "mothership"
                float bandAlpha = (small ? 0.55f : 0.85f) * fade;
                addFlat(cam, px, ty + rnd.nextFloat(), pz, size * 1.3f, size * 0.24f, sky, shade, bandAlpha, rnd);
                addFlat(cam, px, ty - 1.8, pz, size * 1.2f, size * 0.2f, sky, shade * 0.7f, bandAlpha * 0.9f, rnd);
            }
        }

        // 2) lowering: dark vapour merging the top of the funnel smoothly into the cloud base
        int lowering = (int) ((small ? 12 : 26) * q);
        double lowest = Math.max(0.72, t.funnelBottom()); // only around the part of the funnel already out of the cloud
        for (int i = 0; i < lowering; i++) {
            double tt = lowest + rnd.nextDouble() * (1 - lowest);
            Vec3 o = t.funnelOffset(tt, time);
            float r = t.funnelRadius(tt) * (0.9f + rnd.nextFloat() * 0.5f);
            double a = rnd.nextDouble() * Mth.TWO_PI + time * spin * dir * 0.06f;
            float size = Math.min(10f, r * 0.6f + 2.5f); // hugs the funnel instead of forming a ball under thin funnels
            float alpha = (0.2f + 0.45f * (float) ((tt - 0.72) / 0.28)) * fade;
            add(cam, x + o.x + Math.cos(a) * r, y + tt * height, z + o.z + Math.sin(a) * r, size * 1.2f, size,
                    sky, 0.42f + rnd.nextFloat() * 0.08f, alpha, rnd);
        }

        // 3) debris sheath: dust and debris churned up around the lower funnel, rising and wrapping around it
        if (!water) {
            float dr, dg, db;
            switch (v) {
                case FIRENADO -> { dr = 0.2f; dg = 0.17f; db = 0.15f; }
                case LANDSPOUT -> { dr = 0.7f; dg = 0.6f; db = 0.46f; }
                default -> { dr = 0.47f; dg = 0.4f; db = 0.32f; }
            }
            Vec3 tint = new Vec3(sky.x * dr, sky.y * dg, sky.z * db);
            float sheathH = height * (0.1f + 0.05f * Math.min(5f, intensity)) * (small ? 0.6f : 1f);
            if (t.getFormation() < 1f) sheathH = Math.min(sheathH, Math.max(1f, t.whirlTop() * height)); // rising with the whirl
            int m = (int) ((30 + intensity * 14) * (small ? 0.5f : 1f) * q * ClientConfig.DUST_CLOUD_DENSITY.get().floatValue());
            for (int i = 0; i < m; i++) {
                Random r2 = new Random(t.getId() * 31L + i * 7907L + 5L);
                float period = 40f + r2.nextFloat() * 30f;
                float p = Mth.frac(time / period + r2.nextFloat());
                double tt = p * sheathH / height;
                Vec3 o = t.funnelOffset(tt, time);
                float fr = t.funnelRadius(tt) * (1.0f + r2.nextFloat() * 0.6f) + p * core * 0.4f;
                double a = r2.nextDouble() * Mth.TWO_PI + dir * (time * spin * 0.25f + p * 3f);
                float size = (fr * 0.7f + 2.5f) * (0.7f + p * 0.6f);
                float alpha = 0.75f * Math.min(1f, p * 5f) * (float) Math.pow(1f - p, 0.7) * fade;
                if (alpha < 0.02f) continue;
                add(cam, x + o.x + Math.cos(a) * fr, y + 0.5 + p * sheathH, z + o.z + Math.sin(a) * fr,
                        size * 1.1f, size, tint, 0.7f + 0.3f * p, alpha, r2);
            }
        }

        // 4) rain curtains: rain falls on the forward flank and wraps cyclonically around the circulation;
        // big wedges and El Reno are almost completely rain-wrapped
        float fwd = ClientWeatherState.windAngle();
        int shafts = (int) ((v == TornadoVariant.EL_RENO ? 22 : v == TornadoVariant.WEDGE ? 16 : small ? 5 : 10) * q);
        float span = v == TornadoVariant.EL_RENO ? Mth.TWO_PI * 0.95f : v == TornadoVariant.WEDGE ? Mth.PI * 1.3f : Mth.PI * 0.9f;
        float rainH = height / 2f;
        float rainAlpha = (0.1f + 0.12f * Math.min(1f, intensity / 4f)) * fade * (v == TornadoVariant.EL_RENO ? 1.6f : 1f);
        for (int i = 0; i < shafts; i++) {
            Random r3 = new Random(t.getId() * 131L + i * 15485863L);
            double a = fwd + dir * (i / (double) Math.max(1, shafts) * span + time * 0.0015f) + (r3.nextDouble() - 0.5) * 0.3;
            double d = wall * (1.1 + r3.nextDouble() * 1.6) + core;
            float w = wall * (0.35f + r3.nextFloat() * 0.3f);
            addUpright(cam, cx + Math.cos(a) * d, y + rainH, cz + Math.sin(a) * d, w, rainH, sky,
                    0.62f + r3.nextFloat() * 0.12f, rainAlpha, r3);
        }

        // 5) inflow scud: ragged cloud fragments racing low into the wall cloud along a spiral
        if (!small) {
            int s = (int) (18 * q);
            for (int i = 0; i < s; i++) {
                Random r4 = new Random(t.getId() * 977L + i * 49157L);
                float period = 200f + r4.nextFloat() * 120f;
                float p = Mth.frac(time / period + r4.nextFloat());
                double a = fwd + Mth.HALF_PI * dir + (r4.nextDouble() - 0.5) * 0.8 + dir * p * 1.6;
                double d = wall * (3.2 - 2.4 * p);
                float size = 5 + r4.nextFloat() * 5;
                addFlat(cam, cx + Math.cos(a) * d, top - 6 + p * 5 + r4.nextFloat() * 3, cz + Math.sin(a) * d,
                        size * 1.8f, size * 0.6f, sky, 0.55f + r4.nextFloat() * 0.1f, 0.6f * Mth.sin(p * Mth.PI) * fade, r4);
            }
        }
    }

    /** Rotating cloud collar the funnel hangs from. */
    private static void addTornadoCollar(TornadoEntity t, Vec3 cam, float time, Vec3 sky, float partial) {
        Random rnd = new Random(t.getId() * 9182371L + 77L);
        double x = Mth.lerp(partial, t.xo, t.getX()), z = Mth.lerp(partial, t.zo, t.getZ());
        Vec3 off = t.funnelOffset(1, time);
        double top = t.getFunnelTopY();
        float r = Math.max(14f, t.funnelRadius(1) * 1.25f);
        float rotation = time * t.getSpinSpeed() * t.spinDirection() * 0.08f;
        boolean small = t.getVariant() == TornadoVariant.LANDSPOUT || t.getVariant() == TornadoVariant.ROPE;
        int count = small ? 24 : 48;
        float alpha = 0.92f * t.visibility();
        for (int i = 0; i < count; i++) {
            double a = rnd.nextDouble() * Mth.TWO_PI + rotation;
            double d = r * (0.3 + rnd.nextDouble() * 1.3);
            double lower = (1 - Math.min(1, d / (r * 1.6))) * 10 + rnd.nextDouble() * 4;
            float size = 10 + rnd.nextFloat() * 10 + r * 0.12f;
            add(cam, x + off.x + Math.cos(a) * d, top - lower, z + off.z + Math.sin(a) * d, size, size * 0.8f,
                    sky, 0.48f + rnd.nextFloat() * 0.08f, alpha, rnd);
        }
    }

    // ------------------------------------------------------------------ puff helpers

    private static void add(Vec3 cam, double x, double y, double z, float w, float h, Vec3 sky, float shade, float alpha, Random rnd) {
        puff(cam, x, y, z, w, h, sky, shade, 1.0, alpha, rnd.nextInt(4), (rnd.nextFloat() - 0.5f) * 0.6f, false);
    }

    /**
     * Adds one puff. In cinematic mode its colour also picks up nearby in-cloud lightning and fades into the
     * haze with distance (aerial perspective), so far storms look bluish and soft instead of pasted on the sky.
     */
    private static void puff(Vec3 cam, double x, double y, double z, float w, float h, Vec3 sky, double shade,
                             double blue, float alpha, int variant, float rot, boolean upright) {
        puff(cam, x, y, z, w, h, sky, shade, blue, alpha, variant, rot, upright, false);
    }

    /** {@code card}: always a flat camera-facing card, never a 3D volume (wispy spray, mist). */
    private static void puff(Vec3 cam, double x, double y, double z, float w, float h, Vec3 sky, double shade,
                             double blue, float alpha, int variant, float rot, boolean upright, boolean card) {
        double dist2 = cam.distanceToSqr(x, y, z);
        double r = sky.x * shade, g = sky.y * shade, b = sky.z * shade * blue;
        if (cine) {
            if (flashStrength > 0f) {
                double fx = x - flashX, fy = y - flashY, fz = z - flashZ;
                double k = flashStrength * Math.exp(-(fx * fx + fy * fy + fz * fz) / (flashRadius * flashRadius));
                r += k * 0.85;
                g += k * 0.88;
                b += k;
            }
            double haze = (1 - Math.exp(-Math.max(0, Math.sqrt(dist2) - 80) / 1300.0)) * 0.7;
            r += (TornadoRenderer.hazeR - r) * haze;
            g += (TornadoRenderer.hazeG - g) * haze;
            b += (TornadoRenderer.hazeB - b) * haze;
        }
        double solid = SOLID_RANGE * com.naturaldisasters.client.Perf.quality();
        PUFFS.add(new Puff(x, y, z, w, h, c(r), c(g), c(b), alpha, variant, rot, upright, dist2,
                cine && !upright && !card && dist2 < solid * solid));
    }

    /**
     * Clamps a colour channel to [0, 1]. Vertex colours are packed into bytes, so a value even slightly above 1
     * wraps around to nearly 0 - that is what made some puffs render pitch black.
     */
    private static float c(double v) {
        return (float) Math.max(0.0, Math.min(1.0, v));
    }

    /** Wide, nearly level puff for cloud bands and scud (no random tilt). */
    private static void addFlat(Vec3 cam, double x, double y, double z, float w, float h, Vec3 sky, float shade, float alpha, Random rnd) {
        puff(cam, x, y, z, w, h, sky, shade, 1.0, alpha, rnd.nextInt(4), (rnd.nextFloat() - 0.5f) * 0.08f, false);
    }

    private static void addUpright(Vec3 cam, double x, double y, double z, float w, float h, Vec3 sky, float shade, float alpha, Random rnd) {
        puff(cam, x, y, z, w, h, sky, shade, 1.05, alpha, rnd.nextInt(4), 0f, true);
    }

    private static void emit(VertexConsumer vc, PoseStack.Pose pose, Vec3 cam, Vector3f left, Vector3f up, Puff p, boolean entity, boolean atlas) {
        if (p.solid && !entity) { // shader packs get the plain cards
            emitSolid(vc, pose, cam, p);
            return;
        }
        float x = (float) (p.x - cam.x), y = (float) (p.y - cam.y), z = (float) (p.z - cam.z);
        float ax, ay, az, bx, by, bz;
        if (p.upright) {
            // cylindrical billboard: horizontal axis faces the camera, vertical axis stays vertical
            float lx = left.x(), lz = left.z(), len = Mth.sqrt(lx * lx + lz * lz);
            if (len < 1e-4f) { lx = 1; lz = 0; len = 1; }
            ax = lx / len * p.w; ay = 0; az = lz / len * p.w;
            bx = 0; by = p.h; bz = 0;
        } else {
            float c = Mth.cos(p.rot), s = Mth.sin(p.rot);
            ax = (left.x() * c + up.x() * s) * p.w; ay = (left.y() * c + up.y() * s) * p.w; az = (left.z() * c + up.z() * s) * p.w;
            bx = (up.x() * c - left.x() * s) * p.h; by = (up.y() * c - left.y() * s) * p.h; bz = (up.z() * c - left.z() * s) * p.h;
        }
        float cell = atlas ? 0.25f : 0.5f; // the HD atlas keeps its card variants in its left half
        float u0 = (p.variant % 2) * cell, v0 = (p.variant / 2) * 0.5f, u1 = u0 + cell, v1 = v0 + 0.5f;
        // left is +u on screen-left, so start from the right edge
        vertex(vc, pose, x - ax - bx, y - ay - by, z - az - bz, u1, v1, p, entity);
        vertex(vc, pose, x + ax - bx, y + ay - by, z + az - bz, u0, v1, p, entity);
        vertex(vc, pose, x + ax + bx, y + ay + by, z + az + bz, u0, v0, p, entity);
        vertex(vc, pose, x - ax + bx, y - ay + by, z - az + bz, u1, v0, p, entity);
    }

    /**
     * A cinematic 3D puff: a lumpy ellipsoid with a flattened, darker base, lit by the sun (warm at golden hour),
     * brighter on top, with soft edges where the surface turns away from the camera and billowy surface detail.
     * Only the faces turned towards the camera are emitted, so it costs half and never shows its far side through
     * itself.
     */
    private static void emitSolid(VertexConsumer vc, PoseStack.Pose pose, Vec3 cam, Puff p) {
        float cx = (float) (p.x - cam.x), cy = (float) (p.y - cam.y), cz = (float) (p.z - cam.z);
        boolean near = p.dist < 170 * 170;
        int lat = near ? 7 : 5, lon = near ? 12 : 8;
        float rx = p.w * 0.66f, ry = p.h * 0.66f;
        float seed = p.variant * 1.7f + (float) Math.abs((p.x * 0.37 + p.z * 0.61) % 6.283);
        float[] vx = new float[(lat + 1) * (lon + 1)], vy = new float[vx.length], vz = new float[vx.length];
        float[] nx = new float[vx.length], ny = new float[vx.length], nz = new float[vx.length];
        for (int i = 0; i <= lat; i++) {
            float theta = Mth.PI * i / lat, sr = Mth.sin(theta), cr = Mth.cos(theta);
            for (int j = 0; j <= lon; j++) {
                float phi = Mth.TWO_PI * j / lon;
                float ex = sr * Mth.cos(phi), ez = sr * Mth.sin(phi);
                // cauliflower lumps; the seam (j = lon) must match j = 0
                int jj = j % lon;
                float bump = 1f + 0.13f * Mth.sin(i * 2.1f + seed) * Mth.cos(jj * 1.9f + seed * 1.3f)
                        + 0.08f * Mth.sin(jj * 3.3f - i * 1.7f + seed * 2.3f);
                int k = i * (lon + 1) + j;
                vx[k] = cx + ex * rx * bump;
                vy[k] = cy + cr * ry * bump * (cr < 0 ? 0.55f : 1f); // flat cloud base
                vz[k] = cz + ez * rx * bump;
                nx[k] = ex;
                ny[k] = cr;
                nz[k] = ez;
            }
        }
        for (int i = 0; i < lat; i++) {
            for (int j = 0; j < lon; j++) {
                int a = i * (lon + 1) + j, b = a + 1, c = a + lon + 2, d = a + lon + 1;
                // skip faces turned away from the camera (the camera is at the origin)
                float mx = (vx[a] + vx[c]) * 0.5f, my = (vy[a] + vy[c]) * 0.5f, mz = (vz[a] + vz[c]) * 0.5f;
                float fnx = nx[a] + nx[c], fny = ny[a] + ny[c], fnz = nz[a] + nz[c];
                if (fnx * -mx + fny * -my + fnz * -mz <= 0f) continue;
                solidVertex(vc, pose, vx, vy, vz, nx, ny, nz, a, (float) j / lon, (float) i / lat, seed, p);
                solidVertex(vc, pose, vx, vy, vz, nx, ny, nz, b, (float) (j + 1) / lon, (float) i / lat, seed, p);
                solidVertex(vc, pose, vx, vy, vz, nx, ny, nz, c, (float) (j + 1) / lon, (float) (i + 1) / lat, seed, p);
                solidVertex(vc, pose, vx, vy, vz, nx, ny, nz, d, (float) j / lon, (float) (i + 1) / lat, seed, p);
            }
        }
    }

    private static void solidVertex(VertexConsumer vc, PoseStack.Pose pose, float[] vx, float[] vy, float[] vz,
                                    float[] nx, float[] ny, float[] nz, int k, float u, float v, float seed, Puff p) {
        float x = vx[k], y = vy[k], z = vz[k];
        float sunDot = Math.max(0f, nx[k] * sunDX + ny[k] * sunDY);
        // sky light from above, a dark shaded base, direct sun on the side facing it
        float light = 0.6f + 0.22f * ny[k] + 0.36f * sunDot * dayK;
        float warm = sunsetK * sunDot;
        float r = Math.min(1f, p.r * light), g = Math.min(1f, p.g * light * (1f - 0.18f * warm)),
                b = Math.min(1f, p.b * light * (1f - 0.35f * warm));
        // soft silhouette: fade where the surface turns edge-on to the camera
        float len = Mth.sqrt(x * x + y * y + z * z);
        float facing = len < 1e-3f ? 1f : -(nx[k] * x + ny[k] * y + nz[k] * z) / len;
        float edge = Mth.clamp(facing / 0.5f, 0f, 1f);
        float alpha = p.a * edge * edge * (3f - 2f * edge);
        // surface detail lives in the right half of the atlas; mirrored so the wrap has no seam
        float su = 0.5f + 0.5f * tri(u * 2f + seed * 0.1f), sv = tri(v + seed * 0.13f);
        vc.addVertex(pose, x, y, z).setUv(su, sv).setColor(r, g, b, alpha);
    }

    /** Triangle wave in [0, 1]: mirrored tiling without seams. */
    private static float tri(float t) {
        float f = t - (float) Math.floor(t);
        return 1f - Math.abs(f * 2f - 1f);
    }

    private static void vertex(VertexConsumer vc, PoseStack.Pose pose, float x, float y, float z, float u, float v, Puff p) {
        vc.addVertex(pose, x, y, z).setUv(u, v).setColor(p.r, p.g, p.b, p.a);
    }

    private static void vertex(VertexConsumer vc, PoseStack.Pose pose, float x, float y, float z, float u, float v, Puff p, boolean entity) {
        if (entity) {
            // shader-pack path: regular entity vertex format, fully lit so the pack decides the shading
            FunnelMesh.vertex(vc, pose, x, y, z, p.r, p.g, p.b, p.a, u, v, LightTexture.FULL_BRIGHT, 0, 1, 0);
        } else {
            vc.addVertex(pose, x, y, z).setUv(u, v).setColor(p.r, p.g, p.b, p.a);
        }
    }
}
