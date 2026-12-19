package com.naturaldisasters.weather;

import net.minecraft.nbt.CompoundTag;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * A cold front: the leading edge of a cold air mass pushing under warm, moist air. It sweeps across the world as a
 * long straight line. Along that edge it lifts a squall line of thunderstorms with a shelf cloud, then comes a band
 * of rain, a sharp wind shift and a temperature drop, and finally cooler, drier air and clearing skies.
 */
public class ColdFront {
    public int id;
    /** A point on the front line. */
    public double x, z;
    /** Unit direction the front travels in; the cold air is behind it. */
    public double dirX, dirZ;
    /** Length of the front in blocks. */
    public float length = 3000;
    /** Blocks per tick. */
    public float speed = 0.1f;
    /** 0..1: temperature contrast, squall line strength. */
    public float strength;
    public int age, maxAge;

    /** Transient: players already warned about this front. */
    public final transient Set<UUID> warned = new HashSet<>();

    public static ColdFront create(int id, double x, double z, double angle, float strength, int maxAge) {
        ColdFront f = new ColdFront();
        f.id = id;
        f.x = x;
        f.z = z;
        f.dirX = Math.cos(angle);
        f.dirZ = Math.sin(angle);
        f.strength = Math.max(0.2f, Math.min(1f, strength));
        f.maxAge = maxAge;
        return f;
    }

    /** Signed distance from the front: positive ahead of it (warm side), negative behind it (cold side). */
    public double ahead(double px, double pz) {
        return (px - x) * dirX + (pz - z) * dirZ;
    }

    /** Distance along the front from its middle. */
    public double along(double px, double pz) {
        return (px - x) * -dirZ + (pz - z) * dirX;
    }

    public boolean covers(double px, double pz) {
        return Math.abs(along(px, pz)) < length / 2;
    }

    /** Fades in when the front forms and out before it dissipates. */
    public float life() {
        return Math.max(0f, Math.min(1f, Math.min(age / 600f, (maxAge - age) / 1200f)));
    }

    /** Temperature change (degrees C) at a point: cold air behind the front, recovering slowly far behind it. */
    public float temperatureOffset(double px, double pz) {
        if (!covers(px, pz)) return 0f;
        double s = ahead(px, pz);
        if (s > 40) return 0f;
        float edge = (float) Math.min(1, (40 - s) / 160.0);
        return -11f * strength * life() * edge * (float) Math.exp(Math.min(0, s) / 3000.0);
    }

    /** Humidity change: dry air behind the front, a moist band just ahead of it. */
    public float humidityOffset(double px, double pz) {
        if (!covers(px, pz)) return 0f;
        double s = ahead(px, pz);
        if (s > 0 && s < 400) return 0.12f * strength * life();
        if (s < -250) return -0.25f * strength * life();
        return 0f;
    }

    /** True where it rains: the narrow band of the squall line and the rain behind it. */
    public boolean raining(double px, double pz) {
        double s = ahead(px, pz);
        return covers(px, pz) && life() > 0.3f && s < 80 && s > -320;
    }

    public boolean thundering(double px, double pz) {
        double s = ahead(px, pz);
        return covers(px, pz) && life() > 0.3f && s < 50 && s > -140;
    }

    /** @return false once the front has dissipated. */
    public boolean tick() {
        age++;
        x += dirX * speed;
        z += dirZ * speed;
        return age < maxAge;
    }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putInt("id", id);
        t.putDouble("x", x);
        t.putDouble("z", z);
        t.putDouble("dx", dirX);
        t.putDouble("dz", dirZ);
        t.putFloat("length", length);
        t.putFloat("speed", speed);
        t.putFloat("strength", strength);
        t.putInt("age", age);
        t.putInt("maxAge", maxAge);
        return t;
    }

    public static ColdFront load(CompoundTag t) {
        ColdFront f = new ColdFront();
        f.id = t.getInt("id");
        f.x = t.getDouble("x");
        f.z = t.getDouble("z");
        f.dirX = t.contains("dx") ? t.getDouble("dx") : 1.0;
        f.dirZ = t.getDouble("dz");
        f.length = t.contains("length") ? t.getFloat("length") : 3000f;
        f.speed = t.contains("speed") ? t.getFloat("speed") : 0.1f;
        f.strength = t.contains("strength") ? t.getFloat("strength") : 0.6f;
        f.age = t.getInt("age");
        f.maxAge = t.contains("maxAge") ? t.getInt("maxAge") : 24000;
        return f;
    }
}
