package com.naturaldisasters.network;

import com.naturaldisasters.machine.DisasterMachine;
import com.naturaldisasters.registry.ModRegistry;
import com.naturaldisasters.settings.ServerSettingsHandler;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

public final class ModNetwork {
    private ModNetwork() {}

    /** Payload types (both sides) and the server-bound handlers; the client handlers are in ClientNetwork. */
    public static void register() {
        PayloadTypeRegistry.clientboundPlay().register(ShakePayload.TYPE, ShakePayload.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(WindPayload.TYPE, WindPayload.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(WeatherSyncPayload.TYPE, WeatherSyncPayload.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(RadarGridPayload.TYPE, RadarGridPayload.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(ServerSettingsPayload.TYPE, ServerSettingsPayload.STREAM_CODEC);
        PayloadTypeRegistry.serverboundPlay().register(SettingChangePayload.TYPE, SettingChangePayload.STREAM_CODEC);
        PayloadTypeRegistry.serverboundPlay().register(MachineInvokePayload.TYPE, MachineInvokePayload.STREAM_CODEC);

        ServerPlayNetworking.registerGlobalReceiver(SettingChangePayload.TYPE,
                (payload, ctx) -> ServerSettingsHandler.handle(ctx.player(), payload));
        ServerPlayNetworking.registerGlobalReceiver(MachineInvokePayload.TYPE,
                (payload, ctx) -> handleMachine(ctx.player(), payload));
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
