package com.naturaldisasters.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.naturaldisasters.client.event.ViewportEvent;

import com.mojang.blaze3d.shaders.FogShape;
import com.naturaldisasters.ClientConfig;
import com.naturaldisasters.NaturalDisasters;
import com.naturaldisasters.block.AbstractFloodBlock;
import com.naturaldisasters.client.particle.ParticleSprites;
import com.naturaldisasters.client.particle.WindParticle;
import com.naturaldisasters.client.render.StormCloudRenderer;
import com.naturaldisasters.client.sound.SandstormSound;
import com.naturaldisasters.client.sound.HurricaneSound;
import com.naturaldisasters.client.sound.TsunamiSound;
import com.naturaldisasters.registry.ModRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;

public final class ClientGameEvents {
    public static void register() {
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(mc -> onClientTick());
        net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.AFTER_TRANSLUCENT.register(ClientGameEvents::onRenderLevel);
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register((handler, mc) -> onLogout());
    }

    /** Camera roll of the current shake, in degrees (applied by GameRendererMixin). */
    public static float cameraRoll;

    private static SandstormSound sandstormSound;
    private static TsunamiSound tsunamiSound;
    private static HurricaneSound hurricaneSound;

    private ClientGameEvents() {}

    public static void onClientTick() {
        Minecraft mc = Minecraft.getInstance();
        while (NaturalDisastersClient.OPEN_SETTINGS.consumeClick()) {
            mc.setScreen(new com.naturaldisasters.client.screen.SettingsScreen(mc.screen));
        }
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) return;
        Perf.tick();
        MobEffectInstance sand = player.getEffect(ModRegistry.SAND_BLINDNESS);
        ClientWeatherState.tick(sand != null, sand == null ? 0 : sand.getAmplifier());

        if (ClientWeatherState.latest != null && !ClientWeatherState.latest.tsunamis().isEmpty()
                && (tsunamiSound == null || tsunamiSound.isStopped())) {
            tsunamiSound = new TsunamiSound();
            mc.getSoundManager().play(tsunamiSound);
        }

        if (!mc.isPaused()) ClientWeatherState.applyWind(player);

        boolean exposed = mc.level.canSeeSky(BlockPos.containing(player.getX(), player.getEyeY(), player.getZ()));
        float sinceSync = Math.max(0f, Math.min(60f, mc.level.getGameTime() - ClientWeatherState.lastSyncTime));
        ClientWeatherState.tickHurricane(player.getX(), player.getZ(), exposed, sinceSync);
        float wind = ClientWeatherState.hurricaneWind;
        if (wind > 0.03f && !mc.isPaused()) {
            if (hurricaneSound == null || hurricaneSound.isStopped()) {
                hurricaneSound = new HurricaneSound();
                mc.getSoundManager().play(hurricaneSound);
            }
            if (exposed) spawnHurricaneRain(mc, player, wind);
        }

        float fog = ClientWeatherState.sandFog;
        if (fog > 0.02f && !mc.isPaused()) {
            if (sandstormSound == null || sandstormSound.isStopped()) {
                sandstormSound = new SandstormSound();
                mc.getSoundManager().play(sandstormSound);
            }
            spawnSandParticles(mc, player, fog);
        }
    }

    /** Sheets of rain driven sideways by the hurricane wind. */
    private static void spawnHurricaneRain(Minecraft mc, LocalPlayer player, float wind) {
        if (ParticleSprites.SPRAY == null) return;
        RandomSource r = player.getRandom();
        double wx = ClientWeatherState.hurricaneDirX, wz = ClientWeatherState.hurricaneDirZ;
        int count = Perf.take(Math.round(60 * wind * ClientConfig.PARTICLE_DENSITY.get().floatValue()));
        for (int i = 0; i < count; i++) {
            double x = player.getX() + (r.nextDouble() - 0.5) * 28 - wx * 8;
            double y = player.getY() + (r.nextDouble() - 0.2) * 10;
            double z = player.getZ() + (r.nextDouble() - 0.5) * 28 - wz * 8;
            double speed = 0.8 + wind * 1.6 + r.nextDouble() * 0.4;
            mc.particleEngine.add(new WindParticle(mc.level, x, y, z, wx * speed, -0.35 - r.nextDouble() * 0.2, wz * speed,
                    ParticleSprites.SPRAY, 0.75f, 0.8f, 0.88f, 0.12f));
        }
    }

    private static void spawnSandParticles(Minecraft mc, LocalPlayer player, float fog) {
        if (ParticleSprites.SAND == null) return;
        RandomSource r = player.getRandom();
        float wind = ClientWeatherState.windAngle();
        double wx = Math.cos(wind), wz = Math.sin(wind);
        int count = Math.round(40 * fog * ClientConfig.PARTICLE_DENSITY.get().floatValue());
        for (int i = 0; i < count; i++) {
            double x = player.getX() + (r.nextDouble() - 0.5) * 24 - wx * 6;
            double y = player.getY() + (r.nextDouble() - 0.3) * 6;
            double z = player.getZ() + (r.nextDouble() - 0.5) * 24 - wz * 6;
            double speed = 0.5 + r.nextDouble() * 0.6;
            mc.particleEngine.add(new WindParticle(mc.level, x, y, z, wx * speed, (r.nextDouble() - 0.5) * 0.05, wz * speed,
                    ParticleSprites.SAND, 0.86f, 0.74f, 0.5f, 0.18f));
        }
    }

    public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        if (!ClientConfig.CAMERA_SHAKE.get()) return;
        float partial = (float) event.getPartialTick();
        float shake = ClientWeatherState.shake(partial);
        if (shake <= 0.001f) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        float t = mc.level.getGameTime() + partial;
        float amp = shake * ClientConfig.SHAKE_STRENGTH.get().floatValue() * 4f;
        event.setPitch(event.getPitch() + (Mth.sin(t * 1.9f) * 0.6f + Mth.sin(t * 4.3f + 1.3f) * 0.4f) * amp);
        event.setYaw(event.getYaw() + (Mth.cos(t * 2.3f) * 0.6f + Mth.sin(t * 5.1f + 0.7f) * 0.4f) * amp * 0.7f);
        event.setRoll(event.getRoll() + Mth.sin(t * 3.1f + 2.1f) * amp * 0.5f);
    }

    /** True while the camera is below the surface of a flood block. */
    private static boolean cameraInFlood(ViewportEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return false;
        Vec3 cam = event.getCamera().getPosition();
        BlockPos pos = BlockPos.containing(cam);
        BlockState state = mc.level.getBlockState(pos);
        return state.getBlock() instanceof AbstractFloodBlock && cam.y < AbstractFloodBlock.surface(pos, state);
    }

    public static void onRenderFog(ViewportEvent.RenderFog event) {
        if (cameraInFlood(event)) {
            event.setNearPlaneDistance(0f);
            event.setFarPlaneDistance(24f);
            event.setFogShape(FogShape.SPHERE);
            event.setCanceled(true);
            return;
        }
        float partial = (float) event.getPartialTick();
        float storm = ClientWeatherState.hurricaneWind(partial);
        if (storm > 0.02f && storm > ClientWeatherState.sandFog(partial)) {
            float far = 64f - ClientWeatherState.hurricaneCategory * 8f;
            event.setNearPlaneDistance(Mth.lerp(storm, event.getNearPlaneDistance(), 0f));
            event.setFarPlaneDistance(Mth.lerp(Math.min(1f, storm * 1.3f), event.getFarPlaneDistance(), far));
            event.setFogShape(FogShape.SPHERE);
            event.setCanceled(true);
            return;
        }
        float fog = ClientWeatherState.sandFog(partial);
        if (fog <= 0.001f) return;
        float target = ClientWeatherState.sandAmplifier >= 1 ? 3.5f : 7f;
        event.setNearPlaneDistance(Mth.lerp(fog, event.getNearPlaneDistance(), 0f));
        event.setFarPlaneDistance(Mth.lerp(fog, event.getFarPlaneDistance(), target));
        event.setFogShape(FogShape.SPHERE);
        event.setCanceled(true);
    }

    public static void onFogColor(ViewportEvent.ComputeFogColor event) {
        if (cameraInFlood(event)) {
            event.setRed(0.22f);
            event.setGreen(0.36f);
            event.setBlue(0.5f);
            return;
        }
        float partial = (float) event.getPartialTick();
        float storm = ClientWeatherState.hurricaneWind(partial);
        if (storm > 0.02f && storm > ClientWeatherState.sandFog(partial)) {
            float f = Math.min(1f, storm * 1.3f);
            event.setRed(Mth.lerp(f, event.getRed(), 0.36f));
            event.setGreen(Mth.lerp(f, event.getGreen(), 0.38f));
            event.setBlue(Mth.lerp(f, event.getBlue(), 0.42f));
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (com.naturaldisasters.client.render.TornadoRenderer.cinematic() && mc.level != null) {
            // cinematic: under a thunderstorm the horizon goes dark, with the greenish cast of supercell skies
            Vec3 cam = event.getCamera().getPosition();
            float[] sky = ClientWeatherState.stormDarkness(cam.x, cam.z, mc.level.getGameTime() + partial);
            if (sky[0] > 0.001f) {
                float d = sky[0], g = sky[1];
                event.setRed(event.getRed() * (1f - 0.5f * d - 0.08f * g));
                event.setGreen(event.getGreen() * (1f - 0.42f * d + 0.04f * g));
                event.setBlue(event.getBlue() * (1f - 0.45f * d - 0.06f * g));
            }
        }
        float fog = ClientWeatherState.sandFog(partial);
        if (fog <= 0.001f) return;
        event.setRed(Mth.lerp(fog, event.getRed(), 0.78f));
        event.setGreen(Mth.lerp(fog, event.getGreen(), 0.66f));
        event.setBlue(Mth.lerp(fog, event.getBlue(), 0.45f));
    }

    public static void onRenderLevel(net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext ctx) {
        PoseStack ps = new PoseStack();
        ps.mulPose(ctx.positionMatrix());
        StormCloudRenderer.render(ctx.tickCounter(), ctx.camera(), ps);
    }

    public static void onLogout() {
        ClientWeatherState.reset();
        sandstormSound = null;
        tsunamiSound = null;
        hurricaneSound = null;
    }
}
