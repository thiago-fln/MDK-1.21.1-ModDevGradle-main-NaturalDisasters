package com.naturaldisasters.network;

import com.naturaldisasters.NaturalDisasters;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.LinkedHashMap;
import java.util.Map;

/** Client → server: change one or more realism settings (an empty map just asks for the current values). */
public record SettingChangePayload(Map<String, Double> changes) implements CustomPacketPayload {
    public static final Type<SettingChangePayload> TYPE = new Type<>(NaturalDisasters.id("setting_change"));
    public static final StreamCodec<FriendlyByteBuf, SettingChangePayload> STREAM_CODEC = StreamCodec.ofMember(
            (p, buf) -> writeMap(buf, p.changes),
            buf -> new SettingChangePayload(readMap(buf)));

    static void writeMap(FriendlyByteBuf buf, Map<String, Double> map) {
        buf.writeVarInt(map.size());
        map.forEach((k, v) -> {
            buf.writeUtf(k, 64);
            buf.writeDouble(v);
        });
    }

    static Map<String, Double> readMap(FriendlyByteBuf buf) {
        int n = buf.readVarInt();
        if (n < 0 || n > 64) throw new IllegalArgumentException("Too many settings: " + n);
        Map<String, Double> map = new LinkedHashMap<>();
        for (int i = 0; i < n; i++) map.put(buf.readUtf(64), buf.readDouble());
        return map;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
