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
    private static float windAx, windAz, windMaxDrift;
    private static int windTicks;

    public static void setWind(float ax, float az, float maxDrift) {
        windAx = ax;
        windAz = az;
        windMaxDrift = maxDrift;
        windTicks = 8;
    }

    /** Pushes the local player along the wind until its drift along the wind reaches the allowed speed. */
    public static void applyWind(net.minecraft.client.player.LocalPlayer player) {
        if (windTicks <= 0) return;
        windTicks--;
        if (player.isSpectator() || player.isCreative() || player.getAbilities().flying || player.isPassenger()) return;
        double a = Math.sqrt(windAx * windAx + windAz * windAz);
        if (a < 1e-5) return;
        double dx = windAx / a, dz = windAz / a;
        net.minecraft.world.phys.Vec3 v = player.getDeltaMovement();
        double along = v.x * dx + v.z * dz;
        if (along >= windMaxDrift) return;
        double add = Math.min(a, windMaxDrift - along);
        if (player.isInWater()) add *= 0.4;
        player.setDeltaMovement(v.x + dx * add, v.y, v.z + dz * add);
    }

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

    /**
     * How deep the camera is under thunderstorms, 0..1, and how much of that comes from supercells (whose hail
     * cores give the sky its greenish cast). Used by the cinematic preset to darken and tint the horizon.
     */
    public static float[] stormDarkness(double camX, double camZ, float time) {
        float dark = 0f, green = 0f;
        if (latest == null) return new float[]{0f, 0f};
        float since = Math.max(0f, Math.min(60f, time - lastSyncTime));
        for (WeatherSyncPayload.Storm s : latest.storms()) {
            if (s.stage() < com.naturaldisasters.weather.StormStage.THUNDERSTORM.ordinal()) continue;
            double dx = s.x() + s.vx() * since - camX, dz = s.z() + s.vz() * since - camZ;
            double reach = Math.max(30f, s.radius()) * 1.4;
            float k = (float) Math.max(0, 1 - Math.sqrt(dx * dx + dz * dz) / reach);
            k = k * k * (3 - 2 * k) * Math.min(1f, 0.35f + s.energy());
            if (k > dark) dark = k;
            if (s.supercell() && k > green) green = k;
        }
        for (WeatherSyncPayload.Front f : latest.fronts()) {
            // under the squall line and the rain behind it
            double fx = f.x() + f.dirX() * f.speed() * since, fz = f.z() + f.dirZ() * f.speed() * since;
            double s = (camX - fx) * f.dirX() + (camZ - fz) * f.dirZ();
            if (s > 60 || s < -350) continue;
            float k = (float) (s > 0 ? 1 - s / 60 : Math.min(1, 1 + (s + 120) / 230)) * f.strength();
            dark = Math.max(dark, Math.min(1f, k * 0.9f));
        }
        return new float[]{dark, green};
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
        windTicks = 0;
        sandFog = sandFogPrev = 0;
        hurricaneWind = hurricaneWindPrev = 0;
    }
}
