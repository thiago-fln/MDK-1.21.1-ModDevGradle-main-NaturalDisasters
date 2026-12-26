package com.naturaldisasters.network;

import net.minecraft.network.FriendlyByteBuf;

import java.util.function.BiConsumer;
import java.util.function.Function;

/** Encoder/decoder pair for a {@link Payload}. */
public record PacketCodec<T>(BiConsumer<T, FriendlyByteBuf> encoder, Function<FriendlyByteBuf, T> decoder) {
    public static <T> PacketCodec<T> ofMember(BiConsumer<T, FriendlyByteBuf> encoder, Function<FriendlyByteBuf, T> decoder) {
        return new PacketCodec<>(encoder, decoder);
    }
}
