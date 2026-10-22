package com.naturaldisasters;

import com.naturaldisasters.command.DisasterCommand;
import com.naturaldisasters.disaster.VolcanoManager;
import com.naturaldisasters.weather.DisasterData;
import com.naturaldisasters.weather.WeatherEngine;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

@EventBusSubscriber(modid = NaturalDisasters.MODID)
public final class CommonEvents {
    private CommonEvents() {}

    @SubscribeEvent
    static void onLevelTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level && WeatherEngine.isSupported(level)) {
            WeatherEngine.tick(level);
        }
    }

    /** Volcanoes are only placed in terrain generated for the first time. */
    @SubscribeEvent
    static void onChunkLoad(ChunkEvent.Load event) {
        if (event.isNewChunk() && event.getLevel() instanceof ServerLevel level && WeatherEngine.isSupported(level)) {
            VolcanoManager.onNewChunk(level, DisasterData.get(level), event.getChunk().getPos());
        }
    }

    @SubscribeEvent
    static void onRegisterCommands(RegisterCommandsEvent event) {
        DisasterCommand.register(event.getDispatcher());
    }
}
