package com.naturaldisasters.network;

import com.naturaldisasters.NaturalDisasters;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Wind gusting against the local player (player movement is client-side, so the client applies it): horizontal
 * acceleration per tick and the drift speed the wind can push the player up to, in blocks per tick.
 */
public record WindPayload(float ax, float az, float maxDrift) implements CustomPacketPayload {
    public static final Type<WindPayload> TYPE = new Type<>(NaturalDisasters.id("wind"));
    public static final StreamCodec<FriendlyByteBuf, WindPayload> STREAM_CODEC = StreamCodec.ofMember(
            (p, buf) -> {
                buf.writeFloat(p.ax);
                buf.writeFloat(p.az);
                buf.writeFloat(p.maxDrift);
            },
            buf -> new WindPayload(buf.readFloat(), buf.readFloat(), buf.readFloat()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
