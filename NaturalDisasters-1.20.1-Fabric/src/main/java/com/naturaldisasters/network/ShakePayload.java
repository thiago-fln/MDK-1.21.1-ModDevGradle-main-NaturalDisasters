package com.naturaldisasters.network;

import com.naturaldisasters.NaturalDisasters;
import net.minecraft.network.FriendlyByteBuf;

/** Camera shake request: intensity 0..1, lasting {@code duration} ticks. */
public record ShakePayload(float intensity, int duration) implements Payload {
    public static final PacketCodec<ShakePayload> STREAM_CODEC = PacketCodec.ofMember(
            (p, buf) -> {
                buf.writeFloat(p.intensity);
                buf.writeVarInt(p.duration);
            },
            buf -> new ShakePayload(buf.readFloat(), buf.readVarInt()));

}
