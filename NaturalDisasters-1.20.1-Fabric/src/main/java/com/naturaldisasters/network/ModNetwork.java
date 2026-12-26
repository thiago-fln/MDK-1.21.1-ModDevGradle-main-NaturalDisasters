package com.naturaldisasters.network;

import com.naturaldisasters.NaturalDisasters;
import com.naturaldisasters.machine.DisasterMachine;
import com.naturaldisasters.registry.ModRegistry;
import com.naturaldisasters.settings.ServerSettingsHandler;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;

public final class ModNetwork {
    /** Channel id and codec of every message type. */
    public record Type<T extends Payload>(ResourceLocation id, PacketCodec<T> codec) {}

    static final Map<Class<?>, Type<?>> TYPES = new HashMap<>();

    public static final Type<ShakePayload> SHAKE = type("shake", ShakePayload.class, ShakePayload.STREAM_CODEC);
    public static final Type<WindPayload> WIND = type("wind", WindPayload.class, WindPayload.STREAM_CODEC);
    public static final Type<WeatherSyncPayload> WEATHER_SYNC = type("weather_sync", WeatherSyncPayload.class, WeatherSyncPayload.STREAM_CODEC);
    public static final Type<RadarGridPayload> RADAR_GRID = type("radar_grid", RadarGridPayload.class, RadarGridPayload.STREAM_CODEC);
    public static final Type<ServerSettingsPayload> SERVER_SETTINGS = type("server_settings", ServerSettingsPayload.class, ServerSettingsPayload.STREAM_CODEC);
    public static final Type<SettingChangePayload> SETTING_CHANGE = type("setting_change", SettingChangePayload.class, SettingChangePayload.STREAM_CODEC);
    public static final Type<MachineInvokePayload> MACHINE_INVOKE = type("machine_invoke", MachineInvokePayload.class, MachineInvokePayload.STREAM_CODEC);

    private ModNetwork() {}

    private static <T extends Payload> Type<T> type(String name, Class<T> cls, PacketCodec<T> codec) {
        Type<T> type = new Type<>(NaturalDisasters.id(name), codec);
        TYPES.put(cls, type);
        return type;
    }

    @SuppressWarnings("unchecked")
    static <T extends Payload> Type<T> typeOf(T payload) {
        return (Type<T>) TYPES.get(payload.getClass());
    }

    /** Server-bound handlers; the client handlers are in ClientNetwork. */
    public static void register() {
        toServer(SETTING_CHANGE, ServerSettingsHandler::handle);
        toServer(MACHINE_INVOKE, ModNetwork::handleMachine);
    }

    private static <T extends Payload> void toServer(Type<T> type, BiConsumer<ServerPlayer, T> handler) {
        ServerPlayNetworking.registerGlobalReceiver(type.id(), (server, player, listener, buf, sender) -> {
            T msg = type.codec().decoder().apply(buf);
            server.execute(() -> handler.accept(player, msg));
        });
    }

    private static void handleMachine(ServerPlayer player, MachineInvokePayload payload) {
        BlockPos pos = payload.pos();
        if (!player.level().isLoaded(pos) || !player.level().getBlockState(pos).is(ModRegistry.DISASTER_MACHINE.get())) return;
        double range = DisasterMachine.USE_RANGE;
        if (player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) > range * range) return;
        DisasterMachine.invoke(player, pos, DisasterMachine.Kind.byId(payload.kind()), payload.variant(), payload.intensity(),
                payload.distance());
    }
}
