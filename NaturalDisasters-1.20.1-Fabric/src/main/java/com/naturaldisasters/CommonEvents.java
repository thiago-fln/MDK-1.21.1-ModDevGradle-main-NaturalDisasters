package com.naturaldisasters;

import com.naturaldisasters.command.DisasterCommand;
import com.naturaldisasters.disaster.VolcanoManager;
import com.naturaldisasters.weather.DisasterData;
import com.naturaldisasters.weather.WeatherEngine;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

public final class CommonEvents {
    /** Chunks generated for the first time and not loaded into their level yet (see LevelChunkMixin). */
    private static final Set<LevelChunk> GENERATED = Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));

    private CommonEvents() {}

    public static void markGenerated(LevelChunk chunk) {
        GENERATED.add(chunk);
    }

    public static void register() {
        ServerTickEvents.END_WORLD_TICK.register(level -> {
            if (WeatherEngine.isSupported(level)) WeatherEngine.tick(level);
        });
        // volcanoes are only placed in terrain generated for the first time
        ServerChunkEvents.CHUNK_LOAD.register((level, chunk) -> {
            if (GENERATED.remove(chunk) && WeatherEngine.isSupported(level)) {
                VolcanoManager.onNewChunk(level, DisasterData.get(level), chunk.getPos());
            }
        });
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> DisasterCommand.register(dispatcher));
    }
}
