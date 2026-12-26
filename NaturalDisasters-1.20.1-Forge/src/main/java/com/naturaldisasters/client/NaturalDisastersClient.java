package com.naturaldisasters.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.naturaldisasters.ClientConfig;
import com.naturaldisasters.NaturalDisasters;
import com.naturaldisasters.client.particle.ParticleSprites;
import com.naturaldisasters.client.particle.WindParticle;
import com.naturaldisasters.client.render.RotorRenderer;
import com.naturaldisasters.client.render.TornadoRenderer;
import com.mojang.blaze3d.platform.InputConstants;
import com.naturaldisasters.client.screen.RadarScreen;
import com.naturaldisasters.client.screen.SettingsScreen;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import org.lwjgl.glfw.GLFW;
import com.naturaldisasters.registry.ModRegistry;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraft.world.level.dimension.BuiltinDimensionTypes;
import net.minecraftforge.client.event.RegisterDimensionSpecialEffectsEvent;
import org.joml.Matrix4f;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraft.client.gui.screens.MenuScreens;

import java.util.function.Consumer;

@EventBusSubscriber(modid = NaturalDisasters.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public class NaturalDisastersClient {
    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        ModLoadingContext.get().registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
                () -> new ConfigScreenHandler.ConfigScreenFactory((mc, parent) -> new SettingsScreen(parent)));
        event.enqueueWork(() -> MenuScreens.register(ModRegistry.RADAR_MENU.get(), RadarScreen::new));
    }

    /** Opens the in-game settings screen (graphics + realism). */
    public static final KeyMapping OPEN_SETTINGS = new KeyMapping("key.naturaldisasters.settings",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_N, "key.categories.naturaldisasters");

    @SubscribeEvent
    public static void onRegisterKeys(RegisterKeyMappingsEvent event) {
        event.register(OPEN_SETTINGS);
    }

    /** Overworld sky effects whose vanilla clouds are skipped when the mod's own clouds replace them. */
    @SubscribeEvent
    public static void onRegisterSkyEffects(RegisterDimensionSpecialEffectsEvent event) {
        event.register(BuiltinDimensionTypes.OVERWORLD_EFFECTS, new DimensionSpecialEffects.OverworldEffects() {
            @Override
            public boolean renderClouds(ClientLevel level, int ticks, float partialTick, PoseStack poseStack,
                                        double camX, double camY, double camZ, Matrix4f projection) {
                return ClientConfig.REPLACE_VANILLA_CLOUDS.get();
            }
        });
    }

    /** Flood water: the biome's water colour turned muddy brown-green, like real floodwater full of silt. */
    @SubscribeEvent
    public static void onBlockColors(RegisterColorHandlersEvent.Block event) {
        event.register((state, getter, pos, tint) -> {
            int c = getter != null && pos != null ? BiomeColors.getAverageWaterColor(getter, pos) : 0x3F76E4;
            int r = (c >> 16) & 0xFF, g = (c >> 8) & 0xFF, b = c & 0xFF;
            r = (int) (r * 0.25f + 0x8E * 0.75f);
            g = (int) (g * 0.25f + 0x86 * 0.75f);
            b = (int) (b * 0.25f + 0x5E * 0.75f);
            return (r << 16) | (g << 8) | b;
        }, ModRegistry.FLOOD_BLOCK.get(), ModRegistry.FLOOD_FILLER.get());
    }

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModRegistry.TORNADO.get(), TornadoRenderer::new);
        event.registerEntityRenderer(ModRegistry.MULTIVORTEX.get(), TornadoRenderer::new);
        event.registerEntityRenderer(ModRegistry.FIRENADO.get(), TornadoRenderer::new);
        event.registerEntityRenderer(ModRegistry.WATERSPOUT.get(), TornadoRenderer::new);
        event.registerEntityRenderer(ModRegistry.ROPE.get(), TornadoRenderer::new);
        event.registerEntityRenderer(ModRegistry.WEDGE.get(), TornadoRenderer::new);
        event.registerEntityRenderer(ModRegistry.LANDSPOUT.get(), TornadoRenderer::new);
        event.registerEntityRenderer(ModRegistry.EL_RENO.get(), TornadoRenderer::new);
        event.registerBlockEntityRenderer(ModRegistry.SIREN_BE.get(), RotorRenderer.Siren::new);
        event.registerBlockEntityRenderer(ModRegistry.ANEMOMETER_BE.get(), RotorRenderer.Anemometer::new);
    }

    /** Moving parts drawn by {@link RotorRenderer}: baked on their own, not tied to any block state. */
    @SubscribeEvent
    public static void onRegisterModels(ModelEvent.RegisterAdditional event) {
        event.register(RotorRenderer.SIREN_HORN);
        event.register(RotorRenderer.ANEMOMETER_CUPS);
    }

    @SubscribeEvent
    public static void onRegisterParticles(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(ModRegistry.FUNNEL_DUST.get(), sprites -> provider(sprites, s -> ParticleSprites.DUST = s, 0.5f, 0.47f, 0.43f, 1.5f));
        event.registerSpriteSet(ModRegistry.FUNNEL_DEBRIS.get(), sprites -> provider(sprites, s -> ParticleSprites.DEBRIS = s, 0.33f, 0.27f, 0.2f, 0.25f));
        event.registerSpriteSet(ModRegistry.FUNNEL_FLAME.get(), sprites -> provider(sprites, s -> ParticleSprites.FLAME = s, 1f, 1f, 1f, 0.8f));
        event.registerSpriteSet(ModRegistry.FUNNEL_SPRAY.get(), sprites -> provider(sprites, s -> ParticleSprites.SPRAY = s, 0.85f, 0.92f, 1f, 0.5f));
        event.registerSpriteSet(ModRegistry.SAND_GUST.get(), sprites -> provider(sprites, s -> ParticleSprites.SAND = s, 0.86f, 0.74f, 0.5f, 0.18f));
    }

    /** Stores the sprite set for direct use and returns a provider so the particle also works with /particle. */
    private static ParticleProvider<SimpleParticleType> provider(SpriteSet sprites, Consumer<SpriteSet> sink,
                                                                float r, float g, float b, float size) {
        sink.accept(sprites);
        return (type, level, x, y, z, dx, dy, dz) -> new WindParticle(level, x, y, z, dx, dy, dz, sprites, r, g, b, size);
    }
}
