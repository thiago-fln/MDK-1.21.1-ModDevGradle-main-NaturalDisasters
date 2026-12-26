package com.naturaldisasters.client;

import com.naturaldisasters.network.ModNetwork;
import com.naturaldisasters.network.Payload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import java.util.function.Consumer;

/** Client-bound message handlers (they run on the client thread). */
public final class ClientNetwork {
    private ClientNetwork() {}

    public static void register() {
        receive(ModNetwork.SHAKE, ClientHooks::handleShake);
        receive(ModNetwork.WIND, ClientHooks::handleWind);
        receive(ModNetwork.WEATHER_SYNC, ClientHooks::handleWeatherSync);
        receive(ModNetwork.RADAR_GRID, ClientHooks::handleRadarGrid);
        receive(ModNetwork.SERVER_SETTINGS, ClientHooks::handleServerSettings);
    }

    private static <T extends Payload> void receive(ModNetwork.Type<T> type, Consumer<T> handler) {
        ClientPlayNetworking.registerGlobalReceiver(type.id(), (client, listener, buf, sender) -> {
            T msg = type.codec().decoder().apply(buf);
            client.execute(() -> handler.accept(msg));
        });
    }
}
