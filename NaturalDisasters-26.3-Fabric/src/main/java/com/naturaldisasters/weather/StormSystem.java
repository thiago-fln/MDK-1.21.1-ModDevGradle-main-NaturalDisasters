package com.naturaldisasters.weather;

import net.minecraft.nbt.CompoundTag;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** A storm cell moving across the world. Lives in {@link DisasterData}, not in chunks, so it keeps moving everywhere. */
public class StormSystem {
    public int id;
    public double x, z, vx, vz;
    /** 0..1, drives the stage. */
    public float energy;
    /** Maximum energy this storm can reach (from atmospheric instability). */
    public float potential;
    public boolean supercell;
    public int age, maxAge;
    public float radius = 40;
    public StormStage stage = StormStage.RAIN;
    public int warningTicks;
    public int tornadoesSpawned;
    public UUID tornado;

    /**
     * Tornado ordered by a command or the disaster machine (variant ordinal, -1 = none): the storm shows its wall
     * cloud, then a tornado warning, then this tornado lowers out of it. {@code scriptShape} is a firenado's shape.
     */
    public int scriptVariant = -1, scriptShape = -1, scriptTicks;
    public float scriptIntensity;
    /** Where the ordered tornado heads once it touches down. */
    public double targetX, targetZ;

    /** Transient: highest stage each player has been alerted about. */
    public final transient Map<UUID, StormStage> alerted = new HashMap<>();

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putInt("id", id);
        t.putDouble("x", x);
        t.putDouble("z", z);
        t.putDouble("vx", vx);
        t.putDouble("vz", vz);
        t.putFloat("energy", energy);
        t.putFloat("potential", potential);
        t.putBoolean("supercell", supercell);
        t.putInt("age", age);
        t.putInt("maxAge", maxAge);
        t.putInt("warning", warningTicks);
        t.putInt("spawned", tornadoesSpawned);
        if (tornado != null) t.store("tornado", net.minecraft.core.UUIDUtil.CODEC, tornado);
        if (scriptVariant >= 0) {
            t.putInt("scriptVariant", scriptVariant);
            t.putInt("scriptShape", scriptShape);
            t.putInt("scriptTicks", scriptTicks);
            t.putFloat("scriptIntensity", scriptIntensity);
            t.putDouble("targetX", targetX);
            t.putDouble("targetZ", targetZ);
        }
        return t;
    }

    public static StormSystem load(CompoundTag t) {
        StormSystem s = new StormSystem();
        s.id = t.getIntOr("id", 0);
        s.x = t.getDoubleOr("x", 0.0);
        s.z = t.getDoubleOr("z", 0.0);
        s.vx = t.getDoubleOr("vx", 0.0);
        s.vz = t.getDoubleOr("vz", 0.0);
        s.energy = t.getFloatOr("energy", 0f);
        s.potential = t.getFloatOr("potential", 0f);
        s.supercell = t.getBooleanOr("supercell", false);
        s.age = t.getIntOr("age", 0);
        s.maxAge = t.getIntOr("maxAge", 0);
        s.warningTicks = t.getIntOr("warning", 0);
        s.tornadoesSpawned = t.getIntOr("spawned", 0);
        s.tornado = t.read("tornado", net.minecraft.core.UUIDUtil.CODEC).orElse(null);
        s.scriptVariant = t.getIntOr("scriptVariant", -1);
        s.scriptShape = t.getIntOr("scriptShape", -1);
        s.scriptTicks = t.getIntOr("scriptTicks", 0);
        s.scriptIntensity = t.getFloatOr("scriptIntensity", 0f);
        s.targetX = t.getDoubleOr("targetX", 0.0);
        s.targetZ = t.getDoubleOr("targetZ", 0.0);
        s.updateDerived();
        return s;
    }

    public void updateDerived() {
        stage = StormStage.fromEnergy(energy, supercell);
        radius = 40f + energy * (supercell ? 110f : 70f);
    }

    public double distanceSqr(double px, double pz) {
        double dx = px - x, dz = pz - z;
        return dx * dx + dz * dz;
    }
}
