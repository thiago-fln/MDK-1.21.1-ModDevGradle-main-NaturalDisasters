package com.naturaldisasters.disaster;

import com.naturaldisasters.Config;
import com.naturaldisasters.weather.DisasterData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;

/**
 * Places volcanoes in newly generated terrain. The world is split into square regions; each region has one
 * candidate spot (from the world seed) that holds a volcano with some probability. When the chunk containing that
 * spot is generated for the first time the volcano is planned, and it is built once the area around it is loaded.
 * Only worlds created with volcanoes enabled get them, and never on already explored land.
 */
public final class VolcanoManager {
    private static final int SPAWN_EXCLUSION = 400;

    private VolcanoManager() {}

    public static void onNewChunk(ServerLevel level, DisasterData data, ChunkPos chunk) {
        if (!data.volcanoes) return;
        int size = Config.VOLCANO_REGION_SIZE.get();
        int rx = Math.floorDiv(chunk.getMiddleBlockX(), size), rz = Math.floorDiv(chunk.getMiddleBlockZ(), size);
        long region = ((long) rx << 32) ^ (rz & 0xFFFFFFFFL);
        for (Volcano v : data.volcanoesList) if (v.region == region) return;

        RandomSource r = RandomSource.create(level.getSeed() ^ (rx * 341873128712L) ^ (rz * 132897987541L) ^ 0x5EED_7011L);
        if (r.nextDouble() >= Config.VOLCANO_CHANCE.get()) return;
        int margin = Math.min(160, size / 4);
        int x = rx * size + margin + r.nextInt(Math.max(1, size - margin * 2));
        int z = rz * size + margin + r.nextInt(Math.max(1, size - margin * 2));
        if (!chunk.equals(ChunkPos.containing(new BlockPos(x, 0, z)))) return; // only when the centre chunk itself is new
        BlockPos spawn = level.getRespawnData().pos();
        if (spawn.distSqr(new BlockPos(x, spawn.getY(), z)) < (double) SPAWN_EXCLUSION * SPAWN_EXCLUSION) return;

        Volcano v = Volcano.plan(data.newId(), x, z, r);
        v.region = region;
        data.volcanoesList.add(v);
        data.setDirty();
    }

    public static Volcano nearest(DisasterData data, double px, double pz, double range) {
        Volcano best = null;
        double bestD = range * range;
        for (Volcano v : data.volcanoesList) {
            double d = (v.x - px) * (v.x - px) + (v.z - pz) * (v.z - pz);
            if (d < bestD) {
                bestD = d;
                best = v;
            }
        }
        return best;
    }
}
