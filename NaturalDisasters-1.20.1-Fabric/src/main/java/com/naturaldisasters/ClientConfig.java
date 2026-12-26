package com.naturaldisasters;

import net.minecraftforge.common.ForgeConfigSpec;

public final class ClientConfig {
    private static final ForgeConfigSpec.Builder B = new ForgeConfigSpec.Builder();

    public static final ForgeConfigSpec.DoubleValue PARTICLE_DENSITY = B
            .comment("Multiplier for tornado and sandstorm particle density.")
            .defineInRange("particleDensity", 1.0, 0.0, 3.0);
    public static final ForgeConfigSpec.BooleanValue CAMERA_SHAKE = B
            .comment("Shake the camera during earthquakes and near tornadoes.")
            .define("cameraShake", true);
    public static final ForgeConfigSpec.DoubleValue SHAKE_STRENGTH = B
            .comment("Camera shake strength multiplier.")
            .defineInRange("shakeStrength", 1.0, 0.0, 3.0);
    public static final ForgeConfigSpec.BooleanValue STORM_CLOUDS = B
            .comment("Render wall clouds and storm bases in the sky.")
            .define("stormClouds", true);

    public static final ForgeConfigSpec.BooleanValue REPLACE_VANILLA_CLOUDS = B
            .comment("Replace the flat vanilla clouds with the mod's volumetric clouds (white in fair weather, grey in rain, dark in storms).")
            .define("replaceVanillaClouds", true);
    public static final ForgeConfigSpec.DoubleValue CLOUD_COVER = B
            .comment("Fair-weather cloud coverage (0 = clear sky, 1 = overcast).")
            .defineInRange("cloudCover", 0.35, 0.0, 1.0);
    public static final ForgeConfigSpec.IntValue CLOUD_RANGE = B
            .comment("How far (blocks) fair-weather clouds are drawn around the camera.")
            .defineInRange("cloudRange", 640, 128, 2048);
    public static final ForgeConfigSpec.EnumValue<ShaderMode> SHADER_COMPAT = B
            .comment("Shader pack (Iris) compatibility. AUTO detects an active Iris shader pack and switches to rendering",
                    "paths that shader packs light and shadow correctly. ON forces it, OFF disables it.")
            .defineEnum("shaderCompatibility", ShaderMode.AUTO);

    public static final ForgeConfigSpec.BooleanValue LAST_VOLCANOES = B
            .comment("Last choice of the Volcanoes button on the Create World screen (remembered for the next world).")
            .define("lastVolcanoesChoice", true);
    public static final ForgeConfigSpec.EnumValue<GraphicsPreset> GRAPHICS_PRESET = B
            .comment("Last graphics preset picked in the settings screen (CUSTOM once an option is changed by hand).")
            .defineEnum("graphicsPreset", GraphicsPreset.HIGH);
    public static final ForgeConfigSpec.IntValue FUNNEL_DETAIL = B
            .comment("Tornado funnel detail: 1 = low, 2 = medium, 3 = high, 4 = cinematic (soft volumetric funnel, debris sheath,",
                    "striated wall cloud, rain curtains and inflow scud - the Ultra preset).")
            .defineInRange("funnelDetail", 3, 1, 4);
    public static final ForgeConfigSpec.BooleanValue BLOCK_DEBRIS = B
            .comment("Debris particles with the texture of the ground torn up by tornadoes.")
            .define("blockDebris", true);
    public static final ForgeConfigSpec.BooleanValue GROUND_PARTICLES = B
            .comment("Ground effects around tornadoes: kicked-up dirt and inflow dust.")
            .define("groundParticles", true);
    public static final ForgeConfigSpec.DoubleValue DUST_CLOUD_DENSITY = B
            .comment("Density of the billowing dust cloud at the base of tornadoes.")
            .defineInRange("dustCloudDensity", 1.0, 0.0, 2.0);
    public static final ForgeConfigSpec.BooleanValue ADAPTIVE = B
            .comment("Automatically lower particles and effects when the frame rate drops (recommended on weaker PCs).")
            .define("adaptivePerformance", true);

    public enum ShaderMode { AUTO, ON, OFF }

    /** Graphics presets applied from the in-game settings screen. */
    public enum GraphicsPreset {
        LOW(0.3, 0.35, 1, false, false, 320),
        MEDIUM(0.6, 0.65, 2, true, false, 480),
        HIGH(1.0, 1.0, 3, true, true, 640),
        ULTRA(2.0, 1.6, 4, true, true, 1536),
        CUSTOM(1.0, 1.0, 3, true, true, 640);

        public final double particles, dustCloud;
        public final int funnelDetail, cloudRange;
        public final boolean blockDebris, groundParticles;

        GraphicsPreset(double particles, double dustCloud, int funnelDetail, boolean blockDebris, boolean groundParticles, int cloudRange) {
            this.particles = particles;
            this.dustCloud = dustCloud;
            this.funnelDetail = funnelDetail;
            this.blockDebris = blockDebris;
            this.groundParticles = groundParticles;
            this.cloudRange = cloudRange;
        }

        public void apply() {
            if (this == CUSTOM) return;
            PARTICLE_DENSITY.set(particles);
            DUST_CLOUD_DENSITY.set(dustCloud);
            FUNNEL_DETAIL.set(funnelDetail);
            BLOCK_DEBRIS.set(blockDebris);
            GROUND_PARTICLES.set(groundParticles);
            CLOUD_RANGE.set(cloudRange);
            GRAPHICS_PRESET.set(this);
            SPEC.save();
        }
    }

    public static final ForgeConfigSpec SPEC = B.build();

    private ClientConfig() {}
}
