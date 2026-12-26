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
import org.lwjgl.glfw.GLFW;
import com.naturaldisasters.registry.ModRegistry;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.world.level.dimension.BuiltinDimensionTypes;
import org.joml.Matrix4f;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;

import java.util.function.Consumer;

import fuzs.forgeconfigapiport.fabric.api.neoforge.v4.client.ConfigScreenFactoryRegistry;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.core.particles.ParticleType;

public class NaturalDisastersClient implements ClientModInitializer {
    /** Opens the in-game settings screen (graphics + realism). */
    public static final KeyMapping OPEN_SETTINGS = new KeyMapping("key.naturaldisasters.settings",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_N, "key.categories.naturaldisasters");

    @Override
    public void onInitializeClient() {
        ConfigScreenFactoryRegistry.INSTANCE.register(NaturalDisasters.MODID, (id, parent) -> new SettingsScreen(parent));
        KeyBindingHelper.registerKeyBinding(OPEN_SETTINGS);
        ClientNetwork.register();
        ClientGameEvents.register();
        WorldCreationHooks.register();

        // flood water: the biome's water colour turned muddy brown-green, like real floodwater full of silt
        ColorProviderRegistry.BLOCK.register((state, getter, pos, tint) -> {
            int c = getter != null && pos != null ? BiomeColors.getAverageWaterColor(getter, pos) : 0x3F76E4;
            int r = (c >> 16) & 0xFF, g = (c >> 8) & 0xFF, b = c & 0xFF;
            r = (int) (r * 0.25f + 0x8E * 0.75f);
            g = (int) (g * 0.25f + 0x86 * 0.75f);
            b = (int) (b * 0.25f + 0x5E * 0.75f);
            return (r << 16) | (g << 8) | b;
        }, ModRegistry.FLOOD_BLOCK.get(), ModRegistry.FLOOD_FILLER.get());

        EntityRendererRegistry.register(ModRegistry.TORNADO.get(), TornadoRenderer::new);
        EntityRendererRegistry.register(ModRegistry.MULTIVORTEX.get(), TornadoRenderer::new);
        EntityRendererRegistry.register(ModRegistry.FIRENADO.get(), TornadoRenderer::new);
        EntityRendererRegistry.register(ModRegistry.WATERSPOUT.get(), TornadoRenderer::new);
        EntityRendererRegistry.register(ModRegistry.ROPE.get(), TornadoRenderer::new);
        EntityRendererRegistry.register(ModRegistry.WEDGE.get(), TornadoRenderer::new);
        EntityRendererRegistry.register(ModRegistry.LANDSPOUT.get(), TornadoRenderer::new);
        EntityRendererRegistry.register(ModRegistry.EL_RENO.get(), TornadoRenderer::new);
        BlockEntityRenderers.register(ModRegistry.SIREN_BE.get(), RotorRenderer.Siren::new);
        BlockEntityRenderers.register(ModRegistry.ANEMOMETER_BE.get(), RotorRenderer.Anemometer::new);

        // moving parts drawn by RotorRenderer: baked on their own, not tied to any block state
        ModelLoadingPlugin.register(ctx -> ctx.addModels(RotorRenderer.SIREN_HORN, RotorRenderer.ANEMOMETER_CUPS));

        MenuScreens.register(ModRegistry.RADAR_MENU.get(), RadarScreen::new);

        // Fabric ignores "render_type" in block models: set the layers here
        net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap.INSTANCE.putBlocks(net.minecraft.client.renderer.RenderType.translucent(),
                ModRegistry.DISASTER_MACHINE.get(), ModRegistry.FLOOD_BLOCK.get(), ModRegistry.FLOOD_FILLER.get());
        net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap.INSTANCE.putBlocks(net.minecraft.client.renderer.RenderType.cutout(),
                ModRegistry.REINFORCED_CONCRETE.get(), ModRegistry.REINFORCED_STONE_BRICKS.get(), ModRegistry.REINFORCED_BRICKS.get(),
                ModRegistry.REINFORCED_PLANKS.get(), ModRegistry.REINFORCED_GLASS.get(), ModRegistry.ANEMOMETER.get(),
                ModRegistry.TORNADO_SIREN.get(), ModRegistry.STORM_DOOR.get(), ModRegistry.STORM_HATCH.get());

        particle(ModRegistry.FUNNEL_DUST.get(), s -> ParticleSprites.DUST = s, 0.5f, 0.47f, 0.43f, 1.5f);
        particle(ModRegistry.FUNNEL_DEBRIS.get(), s -> ParticleSprites.DEBRIS = s, 0.33f, 0.27f, 0.2f, 0.25f);
        particle(ModRegistry.FUNNEL_FLAME.get(), s -> ParticleSprites.FLAME = s, 1f, 1f, 1f, 0.8f);
        particle(ModRegistry.FUNNEL_SPRAY.get(), s -> ParticleSprites.SPRAY = s, 0.85f, 0.92f, 1f, 0.5f);
        particle(ModRegistry.SAND_GUST.get(), s -> ParticleSprites.SAND = s, 0.86f, 0.74f, 0.5f, 0.18f);
    }

    private static void particle(SimpleParticleType type, Consumer<SpriteSet> sink, float r, float g, float b, float size) {
        ParticleFactoryRegistry.getInstance().register(type, sprites -> provider(sprites, sink, r, g, b, size));
    }

    /** Stores the sprite set for direct use and returns a provider so the particle also works with /particle. */
    private static ParticleProvider<SimpleParticleType> provider(SpriteSet sprites, Consumer<SpriteSet> sink,
                                                                float r, float g, float b, float size) {
        sink.accept(sprites);
        return (type, level, x, y, z, dx, dy, dz) -> new WindParticle(level, x, y, z, dx, dy, dz, sprites, r, g, b, size);
    }
}
