package com.naturaldisasters.settings;

import com.naturaldisasters.Config;
import net.minecraftforge.common.ForgeConfigSpec;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Server-side ("realism") options that operators can change from the in-game settings screen. Each entry maps a
 * key sent over the network to a value of the common config; values travel as doubles.
 */
public final class ServerSettings {
    public enum Kind { BOOL, INT, DOUBLE }

    public record Entry(String key, Kind kind, double min, double max, ForgeConfigSpec.ConfigValue<?> value) {
        public double get() {
            Object v = value.get();
            if (v instanceof Boolean b) return b ? 1 : 0;
            return ((Number) v).doubleValue();
        }

        @SuppressWarnings("unchecked")
        public void set(double v) {
            v = Math.max(min, Math.min(max, v));
            switch (kind) {
                case BOOL -> ((ForgeConfigSpec.ConfigValue<Boolean>) value).set(v >= 0.5);
                case INT -> ((ForgeConfigSpec.ConfigValue<Integer>) value).set((int) Math.round(v));
                case DOUBLE -> ((ForgeConfigSpec.ConfigValue<Double>) value).set(Math.round(v * 100) / 100.0);
            }
        }
    }

    public static final List<Entry> ENTRIES = List.of(
            new Entry("blockDamage", Kind.BOOL, 0, 1, Config.BLOCK_DAMAGE),
            new Entry("destructionRate", Kind.DOUBLE, 0, 3, Config.DESTRUCTION_RATE),
            new Entry("liftBlocks", Kind.BOOL, 0, 1, Config.LIFT_BLOCKS),
            new Entry("maxSuspendedBlocks", Kind.INT, 0, 300, Config.MAX_SUSPENDED_BLOCKS),
            new Entry("maxLiftPerTick", Kind.INT, 0, 16, Config.MAX_LIFT_PER_TICK),
            new Entry("affectPlayers", Kind.BOOL, 0, 1, Config.AFFECT_PLAYERS),
            new Entry("maxIntensity", Kind.INT, 1, 5, Config.MAX_INTENSITY),
            new Entry("stormFrequency", Kind.DOUBLE, 0, 5, Config.STORM_FREQUENCY),
            new Entry("disasterFrequency", Kind.DOUBLE, 0, 5, Config.DISASTER_FREQUENCY),
            new Entry("flooding", Kind.BOOL, 0, 1, Config.FLOODING),
            new Entry("earthquakes", Kind.BOOL, 0, 1, Config.EARTHQUAKES),
            new Entry("tsunamis", Kind.BOOL, 0, 1, Config.TSUNAMIS),
            new Entry("sandstorms", Kind.BOOL, 0, 1, Config.SANDSTORMS),
            new Entry("hurricanes", Kind.BOOL, 0, 1, Config.HURRICANES),
            new Entry("coldFronts", Kind.BOOL, 0, 1, Config.COLD_FRONTS),
            new Entry("volcanoEruptions", Kind.BOOL, 0, 1, Config.VOLCANO_ERUPTIONS));

    private static final Map<String, Entry> BY_KEY = new LinkedHashMap<>();

    static {
        for (Entry e : ENTRIES) BY_KEY.put(e.key(), e);
    }

    public static Entry get(String key) {
        return BY_KEY.get(key);
    }

    /** Realism presets: values applied together. */
    public enum Preset {
        LIGHT(Map.of("blockDamage", 1.0, "destructionRate", 0.4, "liftBlocks", 0.0, "maxSuspendedBlocks", 24.0, "maxLiftPerTick", 1.0)),
        BALANCED(Map.of("blockDamage", 1.0, "destructionRate", 0.8, "liftBlocks", 1.0, "maxSuspendedBlocks", 64.0, "maxLiftPerTick", 2.0)),
        REALISTIC(Map.of("blockDamage", 1.0, "destructionRate", 1.0, "liftBlocks", 1.0, "maxSuspendedBlocks", 150.0, "maxLiftPerTick", 3.0)),
        EXTREME(Map.of("blockDamage", 1.0, "destructionRate", 2.0, "liftBlocks", 1.0, "maxSuspendedBlocks", 300.0, "maxLiftPerTick", 8.0));

        public final Map<String, Double> values;

        Preset(Map<String, Double> values) {
            this.values = values;
        }
    }

    private ServerSettings() {}
}
