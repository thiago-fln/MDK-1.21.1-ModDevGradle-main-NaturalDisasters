package com.naturaldisasters.network;

import com.naturaldisasters.NaturalDisasters;
import com.naturaldisasters.client.ClientHooks;
import com.naturaldisasters.machine.DisasterMachine;
import com.naturaldisasters.registry.ModRegistry;
import com.naturaldisasters.settings.ServerSettingsHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

public final class ModNetwork {
    private static final String VERSION = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(NaturalDisasters.id("main"),
            () -> VERSION, VERSION::equals, VERSION::equals);
    private static int nextId;

    private ModNetwork() {}

    public static void register() {
        // Lambdas keep the client class from being resolved on dedicated servers.
        toClient(ShakePayload.class, ShakePayload.STREAM_CODEC, p -> ClientHooks.handleShake(p));
        toClient(WindPayload.class, WindPayload.STREAM_CODEC, p -> ClientHooks.handleWind(p));
        toClient(WeatherSyncPayload.class, WeatherSyncPayload.STREAM_CODEC, p -> ClientHooks.handleWeatherSync(p));
        toClient(RadarGridPayload.class, RadarGridPayload.STREAM_CODEC, p -> ClientHooks.handleRadarGrid(p));
        toClient(ServerSettingsPayload.class, ServerSettingsPayload.STREAM_CODEC, p -> ClientHooks.handleServerSettings(p));
        toServer(SettingChangePayload.class, SettingChangePayload.STREAM_CODEC, ServerSettingsHandler::handle);
        toServer(MachineInvokePayload.class, MachineInvokePayload.STREAM_CODEC, ModNetwork::handleMachine);
    }

    private static <T extends Payload> void toClient(Class<T> type, PacketCodec<T> codec, java.util.function.Consumer<T> handler) {
        CHANNEL.registerMessage(nextId++, type, codec.encoder(), codec.decoder(), (T msg, Supplier<NetworkEvent.Context> ctx) -> {
            ctx.get().enqueueWork(() -> handler.accept(msg));
            ctx.get().setPacketHandled(true);
        }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    private static <T extends Payload> void toServer(Class<T> type, PacketCodec<T> codec, BiConsumer<ServerPlayer, T> handler) {
        CHANNEL.registerMessage(nextId++, type, codec.encoder(), codec.decoder(), (T msg, Supplier<NetworkEvent.Context> ctx) -> {
            ServerPlayer player = ctx.get().getSender();
            if (player != null) ctx.get().enqueueWork(() -> handler.accept(player, msg));
            ctx.get().setPacketHandled(true);
        }, Optional.of(NetworkDirection.PLAY_TO_SERVER));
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
