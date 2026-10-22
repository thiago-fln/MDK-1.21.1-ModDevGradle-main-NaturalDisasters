package com.naturaldisasters.client;

import com.naturaldisasters.network.RadarGridPayload;
import com.naturaldisasters.network.WeatherSyncPayload;
import org.jetbrains.annotations.Nullable;

/** Client-side copy of the server weather snapshot plus local visual state (shake, sand fog). */
public final class ClientWeatherState {
    @Nullable
    public static WeatherSyncPayload latest;
    public static long lastSyncTime;
    @Nullable
    public static RadarGridPayload grid;
    /** Realism settings last received from the server (empty until the settings screen asks for them). */
    public static java.util.Map<String, Double> serverSettings = java.util.Map.of();
    public static boolean canEditServerSettings;

    private static float shakeIntensity;
    private static int shakeTicks;
    private static int shakeDuration = 1;

    /** 0..1 smoothed sand fog factor (and the previous tick's value for interpolation). */
    public static float sandFog, sandFogPrev;
    public static int sandAmplifier;

    /** 0..1 smoothed hurricane wind felt by the player (only when out in the open), its direction and category. */
    public static float hurricaneWind, hurricaneWindPrev;
    public static float hurricaneDirX, hurricaneDirZ;
    public static int hurricaneCategory;

    public static float hurricaneWind(float partialTick) {
        return hurricaneWindPrev + (hurricaneWind - hurricaneWindPrev) * partialTick;
    }

    /** Updates the hurricane wind at the player position from the synced cyclones. */
    public static void tickHurricane(double px, double pz, boolean exposed, float sinceSync) {
        hurricaneWindPrev = hurricaneWind;
        float target = 0;
        int category = 0;
        if (latest != null) {
            for (WeatherSyncPayload.Cyclone c : latest.hurricanes()) {
                double cx = c.x() + c.vx() * sinceSync, cz = c.z() + c.vz() * sinceSync;
                double[] w = com.naturaldisasters.disaster.Hurricane.windAt(cx, cz, c.eye(), c.radius(), c.southern(), px, pz);
                float strength = (float) w[2] * Math.min(1f, 0.25f + c.intensity() / 5f);
                if (strength > target) {
                    target = strength;
                    category = c.category();
                    double len = Math.max(1e-6, Math.sqrt(w[0] * w[0] + w[1] * w[1]));
                    hurricaneDirX = (float) (w[0] / len);
                    hurricaneDirZ = (float) (w[1] / len);
                }
            }
        }
        if (!exposed) target *= 0.25f; // indoors you only hear it
        hurricaneWind += (target - hurricaneWind) * 0.05f;
        hurricaneCategory = category;
    }

    private ClientWeatherState() {}

    public static void addShake(float intensity, int duration) {
        float current = shake(0f);
        if (intensity >= current) {
            shakeIntensity = intensity;
            shakeTicks = duration;
            shakeDuration = Math.max(1, duration);
        } else {
            shakeTicks = Math.max(shakeTicks, duration / 2);
        }
    }

    public static float shake(float partialTick) {
        if (shakeTicks <= 0) return 0f;
        float remaining = Math.max(0f, shakeTicks - partialTick);
        return shakeIntensity * Math.min(1f, remaining / Math.min(10f, shakeDuration));
    }

    public static void tick(boolean inSandstorm, int amplifier) {
        if (shakeTicks > 0) shakeTicks--;
        sandFogPrev = sandFog;
        float target = inSandstorm ? (amplifier >= 1 ? 1f : 0.75f) : 0f;
        sandFog += (target - sandFog) * 0.06f;
        if (Math.abs(sandFog - target) < 0.002f) sandFog = target;
        sandAmplifier = amplifier;
    }

    public static float sandFog(float partialTick) {
        return sandFogPrev + (sandFog - sandFogPrev) * partialTick;
    }

    public static float windAngle() {
        return latest == null ? 0f : latest.windAngle();
    }

    public static void reset() {
        latest = null;
        grid = null;
        serverSettings = java.util.Map.of();
        canEditServerSettings = false;
        shakeTicks = 0;
        sandFog = sandFogPrev = 0;
        hurricaneWind = hurricaneWindPrev = 0;
    }
}
