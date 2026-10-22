package com.naturaldisasters.network;

import com.naturaldisasters.NaturalDisasters;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.Map;

/** Server → client: current realism settings and whether this player may change them. */
public record ServerSettingsPayload(boolean canEdit, Map<String, Double> values) implements CustomPacketPayload {
    public static final Type<ServerSettingsPayload> TYPE = new Type<>(NaturalDisasters.id("server_settings"));
    public static final StreamCodec<FriendlyByteBuf, ServerSettingsPayload> STREAM_CODEC = StreamCodec.ofMember(
            (p, buf) -> {
                buf.writeBoolean(p.canEdit);
                SettingChangePayload.writeMap(buf, p.values);
            },
            buf -> new ServerSettingsPayload(buf.readBoolean(), SettingChangePayload.readMap(buf)));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
