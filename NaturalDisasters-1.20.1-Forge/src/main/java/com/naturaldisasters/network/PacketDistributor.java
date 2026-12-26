package com.naturaldisasters.network;

import net.minecraft.server.level.ServerPlayer;

/** Sending helpers over the mod's network channel. */
public final class PacketDistributor {
    private PacketDistributor() {}

    public static void sendToPlayer(ServerPlayer player, Payload payload) {
        ModNetwork.CHANNEL.send(net.minecraftforge.network.PacketDistributor.PLAYER.with(() -> player), payload);
    }

    public static void sendToServer(Payload payload) {
        ModNetwork.CHANNEL.sendToServer(payload);
    }
}
