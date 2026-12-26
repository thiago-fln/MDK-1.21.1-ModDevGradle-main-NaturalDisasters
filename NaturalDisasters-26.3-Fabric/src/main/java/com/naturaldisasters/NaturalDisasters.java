package com.naturaldisasters;

import com.mojang.logging.LogUtils;
import com.naturaldisasters.gametest.GameTestRegistration;
import com.naturaldisasters.network.ModNetwork;
import com.naturaldisasters.registry.ModRegistry;
import fuzs.forgeconfigapiport.fabric.api.v5.ConfigRegistry;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import net.neoforged.fml.config.ModConfig;
import org.slf4j.Logger;

public class NaturalDisasters implements ModInitializer {
    public static final String MODID = "naturaldisasters";
    public static final Logger LOGGER = LogUtils.getLogger();

    @Override
    public void onInitialize() {
        ConfigRegistry.INSTANCE.register(MODID, ModConfig.Type.COMMON, Config.SPEC);
        ConfigRegistry.INSTANCE.register(MODID, ModConfig.Type.CLIENT, ClientConfig.SPEC);
        ModRegistry.init();
        GameTestRegistration.register();
        ModNetwork.register();
        CommonEvents.register();
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MODID, path);
    }
}
