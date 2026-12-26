package com.naturaldisasters.network;

import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;

/** Sending helpers (same shape as NeoForge's, so the shared code stays the same on every loader). */
public final class PacketDistributor {
    private PacketDistributor() {}

    static <T extends Payload> FriendlyByteBuf encode(ModNetwork.Type<T> type, T payload) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        type.codec().encoder().accept(payload, buf);
        return buf;
    }

    public static <T extends Payload> void sendToPlayer(ServerPlayer player, T payload) {
        ModNetwork.Type<T> type = ModNetwork.typeOf(payload);
        if (ServerPlayNetworking.canSend(player, type.id())) ServerPlayNetworking.send(player, type.id(), encode(type, payload));
    }

    /** Client side only. */
    public static <T extends Payload> void sendToServer(T payload) {
        ModNetwork.Type<T> type = ModNetwork.typeOf(payload);
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(type.id(), encode(type, payload));
    }
}
