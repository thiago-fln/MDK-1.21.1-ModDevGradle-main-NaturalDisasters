package com.naturaldisasters.network;

import com.naturaldisasters.client.ClientHooks;
import com.naturaldisasters.machine.DisasterMachine;
import com.naturaldisasters.registry.ModRegistry;
import com.naturaldisasters.settings.ServerSettingsHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class ModNetwork {
    private ModNetwork() {}

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        // Lambdas keep the client class from being resolved on dedicated servers.
        registrar.playToClient(ShakePayload.TYPE, ShakePayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> ClientHooks.handleShake(payload)));
        registrar.playToClient(WindPayload.TYPE, WindPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> ClientHooks.handleWind(payload)));
        registrar.playToClient(WeatherSyncPayload.TYPE, WeatherSyncPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> ClientHooks.handleWeatherSync(payload)));
        registrar.playToClient(RadarGridPayload.TYPE, RadarGridPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> ClientHooks.handleRadarGrid(payload)));
        registrar.playToClient(ServerSettingsPayload.TYPE, ServerSettingsPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> ClientHooks.handleServerSettings(payload)));
        registrar.playToServer(SettingChangePayload.TYPE, SettingChangePayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer player) ServerSettingsHandler.handle(player, payload);
                }));
        registrar.playToServer(MachineInvokePayload.TYPE, MachineInvokePayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer player) handleMachine(player, payload);
                }));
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
