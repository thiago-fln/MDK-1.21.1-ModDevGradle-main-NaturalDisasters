package com.naturaldisasters;

import com.naturaldisasters.command.DisasterCommand;
import com.naturaldisasters.disaster.VolcanoManager;
import com.naturaldisasters.weather.DisasterData;
import com.naturaldisasters.weather.WeatherEngine;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

public final class CommonEvents {
    private CommonEvents() {}

    public static void register() {
        ServerTickEvents.END_LEVEL_TICK.register(level -> {
            if (WeatherEngine.isSupported(level)) WeatherEngine.tick(level);
        });
        // volcanoes are only placed in terrain generated for the first time
        ServerChunkEvents.CHUNK_GENERATE.register((level, chunk) -> {
            if (WeatherEngine.isSupported(level)) VolcanoManager.onNewChunk(level, DisasterData.get(level), chunk.getPos());
        });
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> DisasterCommand.register(dispatcher));
    }
}
