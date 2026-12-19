package com.naturaldisasters.network;

import com.naturaldisasters.NaturalDisasters;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client → server: the disaster machine at {@code pos} should summon a disaster ({@code kind} is a DisasterMachine.Kind ordinal). */
public record MachineInvokePayload(BlockPos pos, int kind, int variant, int intensity, int distance) implements CustomPacketPayload {
    public static final Type<MachineInvokePayload> TYPE = new Type<>(NaturalDisasters.id("machine_invoke"));
    public static final StreamCodec<FriendlyByteBuf, MachineInvokePayload> STREAM_CODEC = StreamCodec.ofMember(
            (p, buf) -> {
                buf.writeBlockPos(p.pos);
                buf.writeVarInt(p.kind);
                buf.writeVarInt(p.variant);
                buf.writeVarInt(p.intensity);
                buf.writeVarInt(p.distance);
            },
            buf -> new MachineInvokePayload(buf.readBlockPos(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
