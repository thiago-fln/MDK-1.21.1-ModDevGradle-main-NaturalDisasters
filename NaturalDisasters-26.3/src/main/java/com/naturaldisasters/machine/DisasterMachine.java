package com.naturaldisasters.machine;

import com.naturaldisasters.Config;
import com.naturaldisasters.command.DisasterCommand;
import com.naturaldisasters.disaster.FloodManager;
import com.naturaldisasters.disaster.Hurricane;
import com.naturaldisasters.disaster.Sandstorm;
import com.naturaldisasters.disaster.Tsunami;
import com.naturaldisasters.disaster.Volcano;
import com.naturaldisasters.disaster.VolcanoManager;
import com.naturaldisasters.entity.TornadoVariant;
import com.naturaldisasters.weather.ColdFront;
import com.naturaldisasters.weather.DisasterData;
import com.naturaldisasters.weather.StormSystem;
import com.naturaldisasters.weather.WeatherEngine;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The disaster machine: which disasters it summons, the options each one takes (shared by the screen and the
 * server), and carrying out an order on the server. Every disaster arrives the way it would naturally: tornadoes
 * drop out of a supercell after its wall cloud and the warning, hurricanes come in from the nearest ocean, storms
 * roll in from far away, tsunamis are announced before the wave hits.
 */
public final class DisasterMachine {
    /** How close a volcano must be to erupt on command, and how far the hurricane search reaches. */
    public static final int VOLCANO_RANGE = 500, HURRICANE_RANGE = 1500;
    /** Players further than this from the machine can't use it. */
    public static final double USE_RANGE = 8;

    private static final List<String> TORNADO_TYPES = Arrays.stream(TornadoVariant.values()).map(TornadoVariant::id).toList();
    private static final List<String> STORM_TYPES = List.of("supercell", "thunderstorm", "rain");
    private static final List<String> NONE = List.of();

    /** Last use per player (game time), for the cooldown. */
    private static final Map<UUID, Long> LAST_USE = new HashMap<>();

    /**
     * What the machine can summon. Intensity and distance are integer sliders (min, max, default, step); a min equal
     * to the max means the option isn't shown.
     */
    public enum Kind {
        TORNADO("tornado", TORNADO_TYPES, 1, 5, 3, 1, 48, 400, 120, 8),
        TSUNAMI("tsunami", NONE, 3, 40, 12, 1, 100, 1000, 300, 20),
        HURRICANE("hurricane", NONE, 1, 5, 3, 1, 0, 0, 0, 1),
        VOLCANO("volcano", NONE, 0, 0, 0, 1, 0, 0, 0, 1),
        STORM("storm", STORM_TYPES, 0, 0, 0, 1, 200, 1000, 500, 20),
        COLD_FRONT("cold_front", NONE, 10, 100, 70, 5, 100, 3000, 600, 50),
        FLOOD("flood", NONE, 3, 60, 6, 3, 9, 300, 30, 3),
        EARTHQUAKE("earthquake", NONE, 10, 95, 60, 5, 0, 300, 0, 10),
        SANDSTORM("sandstorm", NONE, 1, 5, 3, 1, 0, 400, 100, 10);

        public final String id;
        public final List<String> variants;
        public final int minIntensity, maxIntensity, defIntensity, intensityStep;
        public final int minDistance, maxDistance, defDistance, distanceStep;

        Kind(String id, List<String> variants, int minI, int maxI, int defI, int stepI, int minD, int maxD, int defD, int stepD) {
            this.id = id;
            this.variants = variants;
            this.minIntensity = minI;
            this.maxIntensity = maxI;
            this.defIntensity = defI;
            this.intensityStep = stepI;
            this.minDistance = minD;
            this.maxDistance = maxD;
            this.defDistance = defD;
            this.distanceStep = stepD;
        }

        public boolean hasIntensity() {
            return maxIntensity > minIntensity;
        }

        public boolean hasDistance() {
            return maxDistance > minDistance;
        }

        public String key() {
            return "machine.naturaldisasters.kind." + id;
        }

        /** Translated name of a variant (tornado types use their entity names). */
        public Component variantName(int index) {
            if (variants.isEmpty()) return Component.empty();
            int i = Mth.clamp(index, 0, variants.size() - 1);
            if (this == TORNADO) return Component.translatable(TornadoVariant.values()[i].entityType().getDescriptionId());
            return Component.translatable("machine.naturaldisasters.storm." + variants.get(i));
        }

        /** Intensity as shown on the slider: EF3, category 3, 12 blocks, 70 %, M 6.0... */
        public Component intensityText(int v) {
            return switch (this) {
                case TORNADO -> Component.literal("EF" + v);
                case HURRICANE -> Component.translatable("machine.naturaldisasters.value.category", v);
                case EARTHQUAKE -> Component.literal(String.format(java.util.Locale.ROOT, "M %.1f", v / 10f));
                case COLD_FRONT -> Component.literal(v + "%");
                case SANDSTORM -> Component.translatable("machine.naturaldisasters.value.level", v);
                default -> Component.translatable("machine.naturaldisasters.value.blocks", v);
            };
        }

        public static Kind byId(int ordinal) {
            Kind[] all = values();
            return all[Mth.clamp(ordinal, 0, all.length - 1)];
        }
    }

    private DisasterMachine() {}

    /** Carries out an order from the machine at {@code pos}. Tells the player what happened. */
    public static void invoke(ServerPlayer player, BlockPos pos, Kind kind, int variant, int intensity, int distance) {
        if (Config.MACHINE_OPS_ONLY.get() && !player.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER)) {
            fail(player, Component.translatable("machine.naturaldisasters.ops_only"));
            return;
        }
        ServerLevel level = player.level();
        long now = level.getGameTime();
        Long last = LAST_USE.get(player.getUUID());
        long cooldown = Config.MACHINE_COOLDOWN.get() * 20L;
        if (last != null && now - last < cooldown && now >= last) {
            fail(player, Component.translatable("machine.naturaldisasters.cooldown", (cooldown - (now - last) + 19) / 20));
            return;
        }
        intensity = Mth.clamp(intensity, kind.minIntensity, kind.maxIntensity);
        distance = Mth.clamp(distance, kind.minDistance, kind.maxDistance);
        variant = kind.variants.isEmpty() ? 0 : Mth.clamp(variant, 0, kind.variants.size() - 1);
        Component result = run(level, pos, kind, variant, intensity, distance);
        if (result == null) return;
        if (result.getStyle().getColor() == null) {
            // success: start the cooldown
            LAST_USE.put(player.getUUID(), now);
            player.sendSystemMessage(result.copy().withStyle(ChatFormatting.GREEN));
        } else {
            player.sendSystemMessage(result);
        }
    }

    private static void fail(ServerPlayer player, Component message) {
        player.sendSystemMessage(message.copy().withStyle(ChatFormatting.RED));
    }

    /**
     * Starts the disaster around the machine.
     * @return the message for the player: plain on success, red when nothing could be started
     */
    public static Component run(ServerLevel level, BlockPos pos, Kind kind, int variant, int intensity, int distance) {
        DisasterData data = DisasterData.get(level);
        RandomSource r = level.getRandom();
        double ox = pos.getX() + 0.5, oz = pos.getZ() + 0.5;
        switch (kind) {
            case TORNADO -> {
                TornadoVariant type = TornadoVariant.values()[variant];
                double a = r.nextDouble() * Math.PI * 2;
                double x = ox + Math.cos(a) * distance, z = oz + Math.sin(a) * distance;
                if (type == TornadoVariant.WATERSPOUT) {
                    BlockPos water = DisasterCommand.findWater(level, BlockPos.containing(x, pos.getY(), z), 160);
                    if (water == null) return red(Component.translatable("command.naturaldisasters.no_water"));
                    x = water.getX() + 0.5;
                    z = water.getZ() + 0.5;
                }
                WeatherEngine.startTornadoStorm(level, data, x, z, type, null, intensity + 0.5f, ox, oz);
                int seconds = (WeatherEngine.SCRIPT_WALL_CLOUD + WeatherEngine.SCRIPT_WARNING) / 20;
                return Component.translatable("command.naturaldisasters.tornado_storm", (int) Math.hypot(x - ox, z - oz),
                        direction(ox, oz, x, z), "EF" + intensity, kind.variantName(variant), seconds);
            }
            case TSUNAMI -> {
                Tsunami t = WeatherEngine.startTsunami(level, data, ox, oz, intensity, distance, 260);
                if (t == null) return red(Component.translatable("command.naturaldisasters.no_ocean", distance));
                return Component.translatable("command.naturaldisasters.tsunami", intensity, distance);
            }
            case HURRICANE -> {
                Hurricane h = WeatherEngine.startHurricaneFromNearestOcean(level, data, ox, oz, intensity + 0.5f, HURRICANE_RANGE);
                if (h == null) return red(Component.translatable("machine.naturaldisasters.no_ocean", HURRICANE_RANGE));
                for (ServerPlayer p : level.players()) {
                    if (h.distanceSqr(p.getX(), p.getZ()) < Math.pow(HURRICANE_RANGE + h.radius + 300, 2)) WeatherEngine.alertHurricane(p, h);
                }
                return Component.translatable("command.naturaldisasters.hurricane", intensity, (int) Math.sqrt(h.distanceSqr(ox, oz)),
                        direction(ox, oz, h.x, h.z));
            }
            case VOLCANO -> {
                Volcano v = VolcanoManager.nearest(data, ox, oz, VOLCANO_RANGE);
                if (v == null || v.phase == Volcano.Phase.PLANNED || v.phase == Volcano.Phase.BUILDING) {
                    return red(Component.translatable("machine.naturaldisasters.no_volcano", VOLCANO_RANGE));
                }
                if (v.phase.active()) return red(Component.translatable("machine.naturaldisasters.volcano_active"));
                for (ServerPlayer p : level.players()) {
                    double d = Math.hypot(p.getX() - v.x, p.getZ() - v.z);
                    if (d > 800) continue;
                    Component dir = direction(p.getX(), p.getZ(), v.x, v.z);
                    WeatherEngine.alertTitle(p, Component.translatable("alert.naturaldisasters.volcano.title"),
                            Component.translatable("alert.naturaldisasters.volcano.subtitle", (int) d, dir),
                            Component.translatable("alert.naturaldisasters.volcano", (int) d, dir), ChatFormatting.GOLD, 0.6f);
                }
                v.startEruption(level);
                data.setDirty();
                return Component.translatable("command.naturaldisasters.volcano_erupt");
            }
            case STORM -> {
                boolean supercell = variant == 0, rain = variant == 2;
                // far upwind, rolling in towards the machine
                double side = (r.nextDouble() - 0.5) * 0.6;
                double a = data.windAngle + Math.PI + side;
                double x = ox + Math.cos(a) * distance, z = oz + Math.sin(a) * distance;
                StormSystem s = WeatherEngine.spawnStorm(level, data, x, z, supercell, supercell ? 0.97f : rain ? 0.28f : 0.5f);
                s.energy = supercell ? 0.3f : rain ? 0.2f : 0.35f;
                double speed = 0.3, len = Math.max(1, Math.hypot(ox - x, oz - z));
                s.vx = (ox - x) / len * speed;
                s.vz = (oz - z) / len * speed;
                s.maxAge = (int) (len / speed) + 6000 + r.nextInt(3000);
                s.updateDerived();
                data.setDirty();
                return Component.translatable(supercell ? "command.naturaldisasters.supercell" : "command.naturaldisasters.storm",
                        (int) len, direction(ox, oz, x, z));
            }
            case COLD_FRONT -> {
                ColdFront f = WeatherEngine.startColdFront(level, data, ox, oz, distance, intensity / 100f);
                f.age = 600; // fully formed straight away
                double s = f.ahead(ox, oz);
                return Component.translatable("command.naturaldisasters.cold_front", distance,
                        direction(ox, oz, ox - f.dirX * s, oz - f.dirZ * s));
            }
            case FLOOD -> {
                int h = FloodManager.roundToTiles(intensity), l = FloodManager.roundToTiles(distance);
                data.flood.startFlood(level, data.newId(), pos, h, l, 6000);
                data.setDirty();
                return Component.translatable("command.naturaldisasters.flood", h, l);
            }
            case EARTHQUAKE -> {
                double a = r.nextDouble() * Math.PI * 2;
                BlockPos center = BlockPos.containing(ox + Math.cos(a) * distance, pos.getY(), oz + Math.sin(a) * distance);
                float magnitude = intensity / 10f;
                WeatherEngine.startEarthquake(level, data, center, magnitude);
                data.setDirty();
                return Component.translatable("command.naturaldisasters.earthquake", String.format("%.1f", magnitude));
            }
            case SANDSTORM -> {
                double x = ox - Math.cos(data.windAngle) * distance, z = oz - Math.sin(data.windAngle) * distance;
                Sandstorm s = WeatherEngine.startSandstorm(level, data, x, z);
                s.anywhere = true;
                s.radius = 60 + intensity * 40;
                s.duration = 2400 + intensity * 1200;
                data.setDirty();
                return Component.translatable("command.naturaldisasters.sandstorm");
            }
        }
        return null;
    }

    private static Component direction(double fromX, double fromZ, double toX, double toZ) {
        return Component.translatable(WeatherEngine.compassKey(fromX, fromZ, toX, toZ));
    }

    private static Component red(Component c) {
        return c.copy().withStyle(ChatFormatting.RED);
    }
}
