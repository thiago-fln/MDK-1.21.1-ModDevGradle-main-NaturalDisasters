package com.naturaldisasters.disaster;

import com.naturaldisasters.Config;
import com.naturaldisasters.entity.TornadoEntity;
import com.naturaldisasters.entity.TornadoVariant;
import com.naturaldisasters.network.ShakePayload;
import com.naturaldisasters.network.WindPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.function.IntSupplier;

/**
 * A hurricane: a huge, slow cyclone (hundreds of blocks across) that forms over the ocean, feeds on warm water
 * and dies over land. Winds spiral in towards a calm eye, strongest at the eyewall, and only hit what is exposed to
 * the sky. Near players it batters exposed blocks, pushes entities, floods the coast with a storm surge at landfall
 * and spins up tornadoes in its rain bands.
 */
public class Hurricane {
    public int id;
    public double x, z, vx, vz;
    /** 0..5.99: below 1 it is a tropical storm, otherwise the Saffir-Simpson category is the integer part. */
    public float intensity;
    /** Strongest intensity it can reach (set at birth). */
    public float potential;
    public float eyeRadius;
    public float radius;
    public int age, maxAge;
    public boolean southern;
    private int landTicks;
    private int tornadoes;
    /** Players already warned about this hurricane (transient). */
    public final transient Set<UUID> warned = new HashSet<>();

    public static Hurricane create(int id, double x, double z, float potential, boolean southern, float windAngle, RandomSource r) {
        Hurricane h = new Hurricane();
        h.id = id;
        h.x = x;
        h.z = z;
        h.potential = Mth.clamp(potential, 1f, 5.99f);
        h.intensity = 0.6f;
        h.southern = southern;
        h.eyeRadius = 22 + r.nextFloat() * 14;
        h.radius = 320 + r.nextFloat() * 160;
        h.maxAge = 20 * 60 * (25 + r.nextInt(20)); // 25-45 minutes
        double speed = 0.05 + r.nextDouble() * 0.04;
        h.vx = Math.cos(windAngle) * speed;
        h.vz = Math.sin(windAngle) * speed;
        return h;
    }

    public double distanceSqr(double px, double pz) {
        return (px - x) * (px - x) + (pz - z) * (pz - z);
    }

    public int category() {
        return intensity < 1 ? 0 : Mth.clamp((int) intensity, 1, 5);
    }

    // ------------------------------------------------------------------ wind field (shared with the client)

    /**
     * Wind at (px, pz): returns {vx, vz, strength} where strength is 0..1 relative to the strongest winds of the
     * storm (the eyewall). Calm inside the eye, peak at ~1.4 eye radii, decaying outwards to the edge. The flow
     * spirals in (about 20 degrees inflow), counter-clockwise in the north and clockwise in the south.
     */
    public static double[] windAt(double cx, double cz, float eye, float radius, boolean southern, double px, double pz) {
        double dx = px - cx, dz = pz - cz;
        double d = Math.sqrt(dx * dx + dz * dz);
        if (d >= radius || d < 0.01) return new double[]{0, 0, 0};
        double peak = eye * 1.4;
        double s;
        if (d < eye) s = 0.08 * (d / eye);                                   // calm eye
        else if (d < peak) s = 0.08 + 0.92 * (d - eye) / (peak - eye);       // eyewall ramp-up
        else s = Math.pow(peak / d, 0.55) * (1 - Math.pow(d / radius, 3)); // decays outwards
        double nx = dx / d, nz = dz / d;
        double dir = southern ? -1 : 1;
        double tx = -nz * dir, tz = nx * dir;
        double inflow = 0.35;
        double wx = tx - nx * inflow, wz = tz - nz * inflow;
        double len = Math.sqrt(wx * wx + wz * wz);
        return new double[]{wx / len * s, wz / len * s, s};
    }

    public double[] windAt(double px, double pz) {
        return windAt(x, z, eyeRadius, radius, southern, px, pz);
    }

    // ------------------------------------------------------------------ ticking

    /** @return false once the hurricane has dissipated. */
    public boolean tick(ServerLevel level, FloodManager floods, IntSupplier newId) {
        age++;
        x += vx;
        z += vz;
        RandomSource r = level.getRandom();

        if (age % 20 == 0) {
            evolve(level, r);
            if (intensity < 0.3f || age > maxAge) return false;
        }

        int cat = category();
        for (ServerPlayer p : level.players()) {
            double dx = p.getX() - x, dz = p.getZ() - z;
            if (dx * dx + dz * dz > (radius + 64) * (radius + 64)) continue;
            pushEntities(level, p.getBoundingBox().inflate(48, 24, 48));
            if (age % 5 == 0) pushPlayer(p, cat);
            if (Config.BLOCK_DAMAGE.get()) damageBlocks(level, p, cat, r);
            if (age % 10 == 0) {
                double[] w = windAt(p.getX(), p.getZ());
                float shake = (float) (w[2] * (0.04 + cat * 0.025));
                if (shake > 0.02f && level.canSeeSky(p.blockPosition().above())) {
                    PacketDistributor.sendToPlayer(p, new ShakePayload(shake, 14));
                }
            }
        }
        if (age % 20 == 0 && cat >= 1) stormSurge(level, floods, newId, r);
        if (age % 200 == 0 && cat >= 2) bandTornado(level, r);
        return true;
    }

    /** Strengthens over warm water, weakens over cold water and quickly over land; slowly curves poleward. */
    private void evolve(ServerLevel level, RandomSource r) {
        BlockPos pos = BlockPos.containing(x, level.getSeaLevel(), z);
        Holder<Biome> biome = level.getBiome(pos);
        boolean ocean = biome.is(BiomeTags.IS_OCEAN);
        float delta;
        if (!ocean) {
            delta = -0.012f;             // over land: about one category lost every ~80 seconds (~120 blocks inland)
            landTicks += 20;
        } else if (biome.is(Biomes.WARM_OCEAN) || biome.is(Biomes.LUKEWARM_OCEAN) || biome.is(Biomes.DEEP_LUKEWARM_OCEAN)) {
            delta = 0.012f;              // warm water: rapid intensification
        } else if (biome.is(Biomes.COLD_OCEAN) || biome.is(Biomes.DEEP_COLD_OCEAN) || biome.is(Biomes.FROZEN_OCEAN)
                || biome.is(Biomes.DEEP_FROZEN_OCEAN)) {
            delta = -0.01f;
        } else {
            delta = 0.006f;
        }
        if (age > maxAge * 0.8) delta = Math.min(delta, -0.02f);
        if (delta > 0 && intensity >= potential) delta = 0;
        intensity = Mth.clamp(intensity + delta, 0f, potential);
        // the eye contracts as the storm strengthens; the wind field widens over time
        eyeRadius = Mth.clamp(eyeRadius + (intensity > 3 ? -0.02f : 0.01f), 15f, 45f);
        radius = Math.min(radius + 0.2f, 650f);
        // poleward recurvature: turn slowly towards the "pole" (north = -z, south = +z)
        double turn = 0.0015 * (southern ? -1 : 1);
        double c = Math.cos(turn), s = Math.sin(turn);
        double nvx = vx * c - vz * s, nvz = vx * s + vz * c;
        vx = nvx;
        vz = nvz;
    }

    /** Entities out in the open inside {@code box} are pushed by the wind; anyone indoors is sheltered. */
    public void pushEntities(ServerLevel level, AABB box) {
        for (Entity e : level.getEntities((Entity) null, box, e -> !(e instanceof HangingEntity) && !e.isSpectator()
                && !(e instanceof TornadoEntity) && !e.isPassenger())) {
            if (e instanceof Player) continue; // players are pushed client-side, see pushPlayer
            if (!exposedToWind(level, e)) continue;
            double[] w = windAt(e.getX(), e.getZ());
            if (w[2] < 0.05) continue;
            double force = (0.01 + category() * 0.011) * (e instanceof ItemEntity ? 2.0 : 1.0);
            Vec3 v = e.getDeltaMovement();
            double nvx = Mth.clamp(v.x + w[0] * force, -0.7, 0.7), nvz = Mth.clamp(v.z + w[1] * force, -0.7, 0.7);
            e.setDeltaMovement(nvx, v.y, nvz);
            e.needsSync = true;
        }
    }

    /** Out in the wind: under open sky, or only trees overhead (leaves don't stop a hurricane). */
    public static boolean exposedToWind(ServerLevel level, Entity e) {
        BlockPos eye = BlockPos.containing(e.getX(), e.getEyeY(), e.getZ());
        return level.canSeeSky(eye)
                || eye.getY() >= level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, eye.getX(), eye.getZ());
    }

    /**
     * Player movement is simulated by the client, so the wind is sent to it: tropical-storm winds only nudge,
     * category 4-5 eyewall winds make walking against them nearly impossible and drag players along.
     */
    private void pushPlayer(ServerPlayer p, int cat) {
        if (!Config.AFFECT_PLAYERS.get() || p.isCreative() || p.isSpectator() || p.getAbilities().flying) return;
        if (!exposedToWind(p.level(), p)) return;
        double[] w = windAt(p.getX(), p.getZ());
        if (w[2] < 0.08) return;
        double accel = 0.008 + cat * 0.014;      // per tick; ground friction leaves ~2x this as steady drift
        double drift = w[2] * (0.06 + cat * 0.07); // up to 0.41 b/t (8 m/s) in a category 5 eyewall
        float ax = (float) (w[0] * accel), az = (float) (w[1] * accel);
        PacketDistributor.sendToPlayer(p, new WindPayload(ax, az, (float) drift));
    }

    /** Strips leaves and plants, breaks glass and, in stronger hurricanes, wool and wood exposed to the wind. */
    private void damageBlocks(ServerLevel level, ServerPlayer around, int cat, RandomSource r) {
        if (cat < 1) return;
        float threshold = switch (cat) {
            case 1 -> 0.25f;
            case 2 -> 0.35f;
            case 3 -> 0.9f;
            case 4 -> 2.1f;
            default -> 3.1f;
        };
        for (int i = 0; i < cat * 2; i++) {
            int bx = around.getBlockX() + r.nextInt(97) - 48, bz = around.getBlockZ() + r.nextInt(97) - 48;
            if (!level.isLoaded(new BlockPos(bx, 0, bz))) continue;
            double[] w = windAt(bx + 0.5, bz + 0.5);
            if (r.nextFloat() > w[2]) continue;
            BlockPos pos = new BlockPos(bx, level.getHeight(Heightmap.Types.WORLD_SURFACE, bx, bz) - 1, bz);
            BlockState s = level.getBlockState(pos);
            if (s.isAir() || !s.getFluidState().isEmpty() || s.hasBlockEntity() || s.getDestroySpeed(level, pos) < 0) continue;
            if (s.is(com.naturaldisasters.registry.ModTags.DISASTER_PROOF) || s.is(com.naturaldisasters.registry.ModTags.WAVE_PROOF)) continue;
            // never strip the terrain itself
            if (s.is(BlockTags.DIRT) || s.is(BlockTags.SAND) || s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(BlockTags.SNOW)) continue;
            boolean flimsy = s.is(BlockTags.LEAVES) || (s.canBeReplaced() && s.getCollisionShape(level, pos).isEmpty());
            if (flimsy) level.destroyBlock(pos, false);
            else if (s.getBlock().getExplosionResistance() <= threshold && r.nextFloat() < 0.3f) level.destroyBlock(pos, true);
        }
    }

    /** Storm surge: low coast near the eye floods while the eyewall is close. */
    private void stormSurge(ServerLevel level, FloodManager floods, IntSupplier newId, RandomSource r) {
        int seaY = level.getSeaLevel() - 1;
        int rise = 2 + category();
        for (ServerPlayer p : level.players()) {
            double dx = p.getX() - x, dz = p.getZ() - z;
            if (dx * dx + dz * dz > (eyeRadius * 5) * (eyeRadius * 5)) continue;
            for (int i = 0; i < 4; i++) {
                int bx = p.getBlockX() + r.nextInt(129) - 64, bz = p.getBlockZ() + r.nextInt(129) - 64;
                double ex = bx - x, ez = bz - z;
                if (ex * ex + ez * ez > (eyeRadius * 4) * (eyeRadius * 4)) continue;
                if (!level.isLoaded(new BlockPos(bx, 0, bz))) continue;
                BlockPos top = new BlockPos(bx, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx, bz) - 1, bz);
                if (level.getFluidState(top).is(FluidTags.WATER)) continue;
                if (top.getY() > seaY + rise) continue;
                if (!nearSea(level, bx, bz, seaY)) continue;
                floods.coverWithTsunami(level, newId, bx, bz, seaY, rise);
            }
        }
    }

    private static boolean nearSea(ServerLevel level, int bx, int bz, int seaY) {
        for (int i = 0; i < 8; i++) {
            double a = i / 8.0 * Math.PI * 2;
            int sx = bx + (int) (Math.cos(a) * 40), sz = bz + (int) (Math.sin(a) * 40);
            if (level.getBiome(new BlockPos(sx, seaY, sz)).is(BiomeTags.IS_OCEAN)) return true;
        }
        return false;
    }

    /** Landfalling hurricanes spawn short-lived tornadoes in their outer rain bands. */
    private void bandTornado(ServerLevel level, RandomSource r) {
        if (tornadoes >= 3 || landTicks == 0 || r.nextFloat() > 0.35f) return;
        for (ServerPlayer p : level.players()) {
            double a = r.nextDouble() * Math.PI * 2, d = radius * (0.35 + r.nextDouble() * 0.3);
            double tx = x + Math.cos(a) * d, tz = z + Math.sin(a) * d;
            double px = p.getX() - tx, pz = p.getZ() - tz;
            if (px * px + pz * pz > 160 * 160) continue;
            BlockPos pos = BlockPos.containing(tx, level.getSeaLevel(), tz);
            if (!level.isPositionEntityTicking(pos) || level.getBiome(pos).is(BiomeTags.IS_OCEAN)) continue;
            double[] w = windAt(tx, tz);
            TornadoEntity t = TornadoEntity.spawn(level, r.nextBoolean() ? TornadoVariant.CLASSIC : TornadoVariant.ROPE,
                    tx, tz, 1f + r.nextFloat() * 1.5f, Math.atan2(w[1], w[0]), 900 + r.nextInt(900), -1);
            if (t != null) tornadoes++;
            return;
        }
    }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putInt("id", id);
        t.putDouble("x", x);
        t.putDouble("z", z);
        t.putDouble("vx", vx);
        t.putDouble("vz", vz);
        t.putFloat("intensity", intensity);
        t.putFloat("potential", potential);
        t.putFloat("eye", eyeRadius);
        t.putFloat("radius", radius);
        t.putInt("age", age);
        t.putInt("maxAge", maxAge);
        t.putBoolean("southern", southern);
        t.putInt("landTicks", landTicks);
        t.putInt("tornadoes", tornadoes);
        return t;
    }

    public static Hurricane load(CompoundTag t) {
        Hurricane h = new Hurricane();
        h.id = t.getIntOr("id", 0);
        h.x = t.getDoubleOr("x", 0.0);
        h.z = t.getDoubleOr("z", 0.0);
        h.vx = t.getDoubleOr("vx", 0.0);
        h.vz = t.getDoubleOr("vz", 0.0);
        h.intensity = t.getFloatOr("intensity", 0f);
        h.potential = t.getFloatOr("potential", 0f);
        h.eyeRadius = t.getFloatOr("eye", 0f);
        h.radius = t.getFloatOr("radius", 0f);
        h.age = t.getIntOr("age", 0);
        h.maxAge = t.getIntOr("maxAge", 0);
        h.southern = t.getBooleanOr("southern", false);
        h.landTicks = t.getIntOr("landTicks", 0);
        h.tornadoes = t.getIntOr("tornadoes", 0);
        return h;
    }
}
