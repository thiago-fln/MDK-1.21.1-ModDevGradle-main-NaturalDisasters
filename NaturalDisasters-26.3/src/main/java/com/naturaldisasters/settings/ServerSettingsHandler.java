package com.naturaldisasters.settings;

import com.naturaldisasters.NaturalDisasters;
import com.naturaldisasters.network.ServerSettingsPayload;
import com.naturaldisasters.network.SettingChangePayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.LinkedHashMap;
import java.util.Map;

/** Applies realism changes from the settings screen (operators / world owner only) and shares the result. */
public final class ServerSettingsHandler {
    private ServerSettingsHandler() {}

    public static boolean canEdit(ServerPlayer player) {
        return player.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER)
                || player.level().getServer().isSingleplayerOwner(player.nameAndId());
    }

    public static void handle(ServerPlayer player, SettingChangePayload payload) {
        if (!payload.changes().isEmpty()) {
            if (!canEdit(player)) {
                send(player);
                return;
            }
            for (Map.Entry<String, Double> change : payload.changes().entrySet()) {
                ServerSettings.Entry entry = ServerSettings.get(change.getKey());
                if (entry == null || change.getValue() == null || change.getValue().isNaN()) continue;
                entry.set(change.getValue());
                entry.value().save();
            }
            NaturalDisasters.LOGGER.info("{} changed Natural Disasters settings: {}", player.getPlainTextName(), payload.changes());
            for (ServerPlayer p : player.level().getServer().getPlayerList().getPlayers()) send(p);
            return;
        }
        send(player);
    }

    public static void send(ServerPlayer player) {
        Map<String, Double> values = new LinkedHashMap<>();
        for (ServerSettings.Entry e : ServerSettings.ENTRIES) values.put(e.key(), e.get());
        PacketDistributor.sendToPlayer(player, new ServerSettingsPayload(canEdit(player), values));
    }
}
