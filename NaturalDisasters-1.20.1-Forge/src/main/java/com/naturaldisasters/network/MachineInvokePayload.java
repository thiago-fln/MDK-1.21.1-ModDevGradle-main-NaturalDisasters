package com.naturaldisasters.network;

import com.naturaldisasters.NaturalDisasters;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;

/** Client → server: the disaster machine at {@code pos} should summon a disaster ({@code kind} is a DisasterMachine.Kind ordinal). */
public record MachineInvokePayload(BlockPos pos, int kind, int variant, int intensity, int distance) implements Payload {
    public static final PacketCodec<MachineInvokePayload> STREAM_CODEC = PacketCodec.ofMember(
            (p, buf) -> {
                buf.writeBlockPos(p.pos);
                buf.writeVarInt(p.kind);
                buf.writeVarInt(p.variant);
                buf.writeVarInt(p.intensity);
                buf.writeVarInt(p.distance);
            },
            buf -> new MachineInvokePayload(buf.readBlockPos(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt()));

}
