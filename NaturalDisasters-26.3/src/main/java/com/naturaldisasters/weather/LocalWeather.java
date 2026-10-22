package com.naturaldisasters.weather;

import com.naturaldisasters.disaster.Hurricane;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** Weather measured at one spot, for the anemometer and the barometer. */
public final class LocalWeather {
    /** Peak wind (km/h) of each Fujita category, index = category. */
    private static final float[] TORNADO_KMH = {105, 140, 180, 220, 270, 320};
    /** Peak wind (km/h) of each Saffir-Simpson category, index = category (0 = tropical storm). */
    private static final float[] HURRICANE_KMH = {90, 135, 165, 195, 235, 280};

    private LocalWeather() {}

    /** Measured wind at the position, km/h, and the angle (radians, x = cos, z = sin) it blows towards. */
    public record Wind(float kmh, float angle) {}

    public static Wind wind(ServerLevel level, BlockPos pos) {
        DisasterData data = DisasterData.get(level);
        double px = pos.getX() + 0.5, pz = pos.getZ() + 0.5;
        float kmh = data.windSpeed * 20f * 3.6f; // prevailing wind (blocks/tick -> km/h)
        float angle = data.windAngle;

        if (level.isThundering()) kmh += 25f;
        else if (level.isRaining()) kmh += 10f;

        for (StormSystem s : data.storms) {
            double d = Math.sqrt(s.distanceSqr(px, pz));
            if (d < s.radius * 1.5) {
                float gust = (s.stage.ordinal() >= StormStage.THUNDERSTORM.ordinal() ? 45f : 15f) * (0.4f + s.energy);
                kmh = Math.max(kmh, gust * (float) (1 - d / (s.radius * 1.5)) + kmh * 0.5f);
            }
        }
        for (Hurricane h : data.hurricanes) {
            double[] w = h.windAt(px, pz);
            float v = (float) w[2] * HURRICANE_KMH[Math.max(0, Math.min(5, h.category()))];
            if (v > kmh) {
                kmh = v;
                angle = (float) Math.atan2(w[1], w[0]);
            }
        }
        for (DisasterData.TornadoInfo t : data.tornadoes.values()) {
            double dx = px - t.x(), dz = pz - t.z();
            double d = Math.sqrt(dx * dx + dz * dz);
            float r = Math.max(4f, t.radius());
            float peak = TORNADO_KMH[Math.max(0, Math.min(5, t.category()))];
            float v = d <= r ? peak * (float) (0.6 + 0.4 * d / r) : peak * (float) Math.pow(r / d, 0.8);
            if (v > kmh) {
                kmh = v;
                angle = (float) Math.atan2(dx, -dz); // tangential, counter-clockwise
            }
        }
        // sheltered instruments read much less
        if (!level.canSeeSky(pos.above())) kmh *= 0.25f;
        return new Wind(kmh, angle);
    }

    /** Redstone strength 0-15 for a wind speed (15 = 300 km/h and above). */
    public static int windPower(float kmh) {
        return Math.max(0, Math.min(15, Math.round(kmh / 20f)));
    }

    /**
     * Barometer reading: 0 = storm, 1 = rain, 2 = change, 3 = fair, 4 = very dry. Pressure falls as storms,
     * hurricanes and tornadoes approach.
     */
    public static int barometer(ServerLevel level, BlockPos pos) {
        DisasterData data = DisasterData.get(level);
        double px = pos.getX() + 0.5, pz = pos.getZ() + 0.5;
        int reading = level.isRaining() ? 1 : 3;
        if (level.isThundering()) reading = 0;
        for (Hurricane h : data.hurricanes) {
            double d = Math.sqrt(h.distanceSqr(px, pz));
            if (d < h.radius * 1.3) return 0;
            if (d < h.radius * 3) reading = Math.min(reading, 1);
        }
        for (DisasterData.TornadoInfo t : data.tornadoes.values()) {
            double dx = px - t.x(), dz = pz - t.z();
            if (dx * dx + dz * dz < 400 * 400) return 0;
        }
        for (StormSystem s : data.storms) {
            double d = Math.sqrt(s.distanceSqr(px, pz));
            boolean severe = s.stage.ordinal() >= StormStage.THUNDERSTORM.ordinal();
            if (d < s.radius) reading = Math.min(reading, severe ? 0 : 1);
            else if (d < s.radius * 3) reading = Math.min(reading, severe ? 1 : 2);
            else if (d < 700) reading = Math.min(reading, 2);
        }
        if (reading == 3 && data.storms.isEmpty() && !level.isRaining()
                && !level.getBiome(pos).value().hasPrecipitation()) reading = 4;
        return reading;
    }
}
