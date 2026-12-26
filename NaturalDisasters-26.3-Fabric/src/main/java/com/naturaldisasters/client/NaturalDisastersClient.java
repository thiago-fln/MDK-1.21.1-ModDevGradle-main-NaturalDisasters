package com.naturaldisasters.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.naturaldisasters.ClientConfig;
import com.naturaldisasters.NaturalDisasters;
import com.naturaldisasters.client.particle.ParticleSprites;
import com.naturaldisasters.client.particle.WindParticle;
import com.naturaldisasters.client.render.RotorRenderer;
import com.mojang.blaze3d.platform.InputConstants;
import com.naturaldisasters.client.screen.RadarScreen;
import com.naturaldisasters.client.screen.SettingsScreen;
import net.minecraft.client.KeyMapping;
import com.naturaldisasters.registry.ModRegistry;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.client.renderer.entity.NoopRenderer;
import com.naturaldisasters.client.render.ModRenderTypes;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;

import fuzs.forgeconfigapiport.fabric.api.v5.client.ConfigScreenFactoryRegistry;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.BlockColorRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.core.particles.ParticleType;

import java.util.function.Consumer;

public class NaturalDisastersClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ConfigScreenFactoryRegistry.INSTANCE.register(NaturalDisasters.MODID, (mod, parent) -> new SettingsScreen(parent));
        KeyMappingHelper.registerKeyMapping(OPEN_SETTINGS);
        ClientNetwork.register();
        ClientGameEvents.register();
        WorldCreationHooks.register();
        // vanilla clouds are skipped (zero alpha) when the mod's own clouds replace them
        LevelRenderEvents.END_EXTRACTION.register(ctx -> {
            if (ClientConfig.REPLACE_VANILLA_CLOUDS.get()) ctx.levelState().cloudColor = 0;
        });
        registerBlockColors();
        registerRenderers();
        MenuScreens.register(ModRegistry.RADAR_MENU.get(), RadarScreen::new);
        registerParticles();
    }

    /** Opens the in-game settings screen (graphics + realism). */
    public static final KeyMapping.Category KEY_CATEGORY = new KeyMapping.Category(NaturalDisasters.id("main"));
    public static final KeyMapping OPEN_SETTINGS = new KeyMapping("key.naturaldisasters.settings",
            InputConstants.Type.KEYBOARD, InputConstants.KEY_N, KEY_CATEGORY);

    private static void registerBlockColors() {
        BlockColorRegistry.register(java.util.List.of(new BlockTintSource() {
            @Override
            public int color(BlockState state) {
                return murky(0x3F76E4);
            }

            @Override
            public int colorInWorld(BlockState state, BlockAndTintGetter level, BlockPos pos) {
                return murky(BiomeColors.getAverageWaterColor(level, pos));
            }
        }), ModRegistry.FLOOD_BLOCK.get(), ModRegistry.FLOOD_FILLER.get());
    }

    /** Biome water colour turned muddy brown-green, like real floodwater full of silt (opaque ARGB). */
    private static int murky(int c) {
        int r = (c >> 16) & 0xFF, g = (c >> 8) & 0xFF, b = c & 0xFF;
        r = (int) (r * 0.25f + 0x8E * 0.75f);
        g = (int) (g * 0.25f + 0x86 * 0.75f);
        b = (int) (b * 0.25f + 0x5E * 0.75f);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private static void registerRenderers() {
        EntityRendererRegistry.register(ModRegistry.TORNADO.get(), NoopRenderer::new);
        EntityRendererRegistry.register(ModRegistry.MULTIVORTEX.get(), NoopRenderer::new);
        EntityRendererRegistry.register(ModRegistry.FIRENADO.get(), NoopRenderer::new);
        EntityRendererRegistry.register(ModRegistry.WATERSPOUT.get(), NoopRenderer::new);
        EntityRendererRegistry.register(ModRegistry.ROPE.get(), NoopRenderer::new);
        EntityRendererRegistry.register(ModRegistry.WEDGE.get(), NoopRenderer::new);
        EntityRendererRegistry.register(ModRegistry.LANDSPOUT.get(), NoopRenderer::new);
        EntityRendererRegistry.register(ModRegistry.EL_RENO.get(), NoopRenderer::new);
        BlockEntityRendererRegistry.register(ModRegistry.SIREN_BE.get(), RotorRenderer.Siren::new);
        BlockEntityRendererRegistry.register(ModRegistry.ANEMOMETER_BE.get(), RotorRenderer.Anemometer::new);
    }

    private static void registerParticles() {
        particle(ModRegistry.FUNNEL_DUST.get(), sprites -> provider(sprites, s -> ParticleSprites.DUST = s, 0.5f, 0.47f, 0.43f, 1.5f));
        particle(ModRegistry.FUNNEL_DEBRIS.get(), sprites -> provider(sprites, s -> ParticleSprites.DEBRIS = s, 0.33f, 0.27f, 0.2f, 0.25f));
        particle(ModRegistry.FUNNEL_FLAME.get(), sprites -> provider(sprites, s -> ParticleSprites.FLAME = s, 1f, 1f, 1f, 0.8f));
        particle(ModRegistry.FUNNEL_SPRAY.get(), sprites -> provider(sprites, s -> ParticleSprites.SPRAY = s, 0.85f, 0.92f, 1f, 0.5f));
        particle(ModRegistry.SAND_GUST.get(), sprites -> provider(sprites, s -> ParticleSprites.SAND = s, 0.86f, 0.74f, 0.5f, 0.18f));
    }

    private static void particle(ParticleType<SimpleParticleType> type, java.util.function.Function<SpriteSet, ParticleProvider<SimpleParticleType>> factory) {
        ParticleProviderRegistry.getInstance().register(type, factory::apply);
    }

    /** Stores the sprite set for direct use and returns a provider so the particle also works with /particle. */
    private static ParticleProvider<SimpleParticleType> provider(SpriteSet sprites, Consumer<SpriteSet> sink,
                                                                float r, float g, float b, float size) {
        sink.accept(sprites);
        return (type, level, x, y, z, dx, dy, dz, random) -> new WindParticle(level, x, y, z, dx, dy, dz, sprites, r, g, b, size);
    }
}
