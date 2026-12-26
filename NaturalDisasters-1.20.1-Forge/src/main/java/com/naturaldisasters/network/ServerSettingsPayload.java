package com.naturaldisasters.network;

import com.naturaldisasters.NaturalDisasters;
import net.minecraft.network.FriendlyByteBuf;

import java.util.Map;

/** Server → client: current realism settings and whether this player may change them. */
public record ServerSettingsPayload(boolean canEdit, Map<String, Double> values) implements Payload {
    public static final PacketCodec<ServerSettingsPayload> STREAM_CODEC = PacketCodec.ofMember(
            (p, buf) -> {
                buf.writeBoolean(p.canEdit);
                SettingChangePayload.writeMap(buf, p.values);
            },
            buf -> new ServerSettingsPayload(buf.readBoolean(), SettingChangePayload.readMap(buf)));

}
