package com.naturaldisasters;

import com.naturaldisasters.command.DisasterCommand;
import com.naturaldisasters.disaster.VolcanoManager;
import com.naturaldisasters.weather.DisasterData;
import com.naturaldisasters.weather.WeatherEngine;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = NaturalDisasters.MODID)
public final class CommonEvents {
    private CommonEvents() {}

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.level instanceof ServerLevel level && WeatherEngine.isSupported(level)) {
            WeatherEngine.tick(level);
        }
    }

    /** Volcanoes are only placed in terrain generated for the first time. */
    @SubscribeEvent
    public static void onChunkLoad(ChunkEvent.Load event) {
        if (event.isNewChunk() && event.getLevel() instanceof ServerLevel level && WeatherEngine.isSupported(level)
                && !(level.getServer() instanceof net.minecraft.gametest.framework.GameTestServer)) { // tests build their own
            VolcanoManager.onNewChunk(level, DisasterData.get(level), event.getChunk().getPos());
        }
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        DisasterCommand.register(event.getDispatcher());
    }
}
