package com.naturaldisasters.client;

import com.naturaldisasters.network.RadarGridPayload;
import com.naturaldisasters.network.ServerSettingsPayload;
import com.naturaldisasters.network.ShakePayload;
import com.naturaldisasters.network.WeatherSyncPayload;
import com.naturaldisasters.network.WindPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

/** Client-bound payload handlers (they run on the client thread). */
public final class ClientNetwork {
    private ClientNetwork() {}

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(ShakePayload.TYPE, (p, ctx) -> ClientHooks.handleShake(p));
        ClientPlayNetworking.registerGlobalReceiver(WindPayload.TYPE, (p, ctx) -> ClientHooks.handleWind(p));
        ClientPlayNetworking.registerGlobalReceiver(WeatherSyncPayload.TYPE, (p, ctx) -> ClientHooks.handleWeatherSync(p));
        ClientPlayNetworking.registerGlobalReceiver(RadarGridPayload.TYPE, (p, ctx) -> ClientHooks.handleRadarGrid(p));
        ClientPlayNetworking.registerGlobalReceiver(ServerSettingsPayload.TYPE, (p, ctx) -> ClientHooks.handleServerSettings(p));
    }
}
