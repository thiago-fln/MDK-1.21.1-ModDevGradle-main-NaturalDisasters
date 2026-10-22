package com.naturaldisasters.disaster;

import com.naturaldisasters.Config;
import com.naturaldisasters.network.ShakePayload;
import com.naturaldisasters.registry.ModRegistry;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * A volcano: a cone with a crater and a vent, built in freshly generated terrain, that erupts in phases:
 * <ol>
 *   <li>TREMOR (1200 ticks): grey dust at the summit, light camera shake within 50 blocks, rumbling.</li>
 *   <li>GASES (600 ticks): stone near the summit turns into magma, thick black smoke rises.</li>
 *   <li>EXPLOSION (instant): a big explosion that breaks no blocks, clears the vent and hurls 5-10 rocks.</li>
 *   <li>LAVA (6000 ticks): the vent and crater fill with lava, which overflows into lava rivers down the flanks
 *       while lava bombs are thrown out to the sides.</li>
 *   <li>REST: every lava source it placed cools into obsidian (vent/crater) or basalt (flows), then it goes dormant.</li>
 * </ol>
 * Every lava source the volcano places is tracked, so cooling never leaves stray lava behind.
 */
public class Volcano {
    public enum Phase {
        PLANNED, BUILDING, DORMANT, TREMOR, GASES, LAVA, REST;

        public String key() {
            return "volcano.naturaldisasters.phase." + name().toLowerCase(Locale.ROOT);
        }

        public boolean active() {
            return this == TREMOR || this == GASES || this == LAVA;
        }
    }

    public static final int TREMOR_TICKS = 1200, GASES_TICKS = 600, LAVA_TICKS = 6000;
    private static final int MAX_LAVA = 4000;

    public int id;
    public int x, z;
    public int baseY;
    /** Bottom of the world, so the vent never reaches below it. */
    private int worldMinY = -64;
    public int height, radius, craterRadius, craterDepth;
    public Phase phase = Phase.PLANNED;
    public int timer;
    /** Region this volcano was generated for (-1 = placed by command). */
    public long region = -1;
    private int buildCursor;
    /** Lava in the vent / crater (cools to obsidian) and in flows and bomb splashes (cools to basalt). */
    private final LongArrayList ventLava = new LongArrayList();
    private final LongArrayList flowLava = new LongArrayList();
    private final LongArrayList riverHeads = new LongArrayList();
    private final transient List<FallingBlockEntity> bombs = new ArrayList<>();

    public static Volcano plan(int id, int x, int z, RandomSource r) {
        Volcano v = new Volcano();
        v.id = id;
        v.x = x;
        v.z = z;
        v.height = 30 + r.nextInt(26);
        v.radius = (int) (v.height * 1.35f);
        v.craterRadius = 6 + r.nextInt(4);
        v.craterDepth = 7 + r.nextInt(4);
        return v;
    }

    // ------------------------------------------------------------------ geometry

    public int rimY() {
        return baseY + rimHeight();
    }

    private int rimHeight() {
        return (int) (height * Math.pow(1 - craterRadius / (double) radius, 1.25));
    }

    public int craterFloorY() {
        return rimY() - craterDepth;
    }

    public int ventBottomY() {
        return Math.max(craterFloorY() - 14, worldMinY + 2);
    }

    /** Target surface height at an offset from the centre, or Integer.MIN_VALUE outside the cone. */
    private int surfaceAt(int dx, int dz) {
        double d = Math.sqrt(dx * dx + dz * dz);
        if (d >= radius) return Integer.MIN_VALUE;
        double wobble = Math.sin(dx * 0.31 + dz * 0.17) * 1.2 + Math.cos(dz * 0.27 - dx * 0.11) * 1.2;
        double h;
        if (d < craterRadius) {
            h = rimHeight() - craterDepth * (1 - (d / craterRadius) * (d / craterRadius));
        } else {
            h = height * Math.pow(1 - d / radius, 1.25) + wobble * (d / radius);
        }
        return baseY + (int) Math.round(h);
    }

    private boolean inVent(int dx, int dz) {
        return dx * dx + dz * dz <= 2;
    }

    private static int hash(int a, int b, int c) {
        int h = a * 73856093 ^ b * 19349663 ^ c * 83492791;
        h ^= h >>> 13;
        return Math.abs(h * 0x5bd1e995);
    }

    /** Rock of the cone: stone/andesite/tuff at the base, basalt higher up, blackstone near the summit. */
    private BlockState material(int bx, int by, int bz, boolean surface) {
        double f = (by - baseY) / (double) height;
        int roll = hash(bx, by, bz) % 100;
        if (f > 0.75) return roll < 50 ? Blocks.BLACKSTONE.defaultBlockState() : Blocks.BASALT.defaultBlockState();
        if (f > 0.4) {
            if (roll < 40) return Blocks.BASALT.defaultBlockState();
            return roll < 70 ? Blocks.TUFF.defaultBlockState() : Blocks.ANDESITE.defaultBlockState();
        }
        if (surface && roll < 30) return roll < 15 ? Blocks.COARSE_DIRT.defaultBlockState() : Blocks.GRAVEL.defaultBlockState();
        if (roll < 40) return Blocks.STONE.defaultBlockState();
        return roll < 65 ? Blocks.ANDESITE.defaultBlockState() : Blocks.TUFF.defaultBlockState();
    }

    /** First solid terrain block of a column, ignoring trees, plants and water. */
    private static int groundY(ServerLevel level, int bx, int bz) {
        int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, bx, bz) - 1;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(bx, y, bz);
        while (y > level.getMinY()) {
            pos.setY(y);
            BlockState s = level.getBlockState(pos);
            if (!s.isAir() && s.getFluidState().isEmpty() && !s.is(BlockTags.LEAVES) && !s.is(BlockTags.LOGS) && !s.canBeReplaced()) return y;
            y--;
        }
        return y;
    }

    // ------------------------------------------------------------------ ticking

    /** @return false if the volcano should be forgotten (never happens for built ones). */
    public void tick(ServerLevel level) {
        RandomSource r = level.getRandom();
        switch (phase) {
            case PLANNED -> {
                if (level.hasChunksAt(x - radius - 4, z - radius - 4, x + radius + 4, z + radius + 4)) {
                    int min = Integer.MAX_VALUE;
                    for (int i = 0; i < 12; i++) {
                        double a = i / 12.0 * Math.PI * 2;
                        min = Math.min(min, groundY(level, x + (int) (Math.cos(a) * radius * 0.6), z + (int) (Math.sin(a) * radius * 0.6)));
                    }
                    baseY = Math.min(min, groundY(level, x, z));
                    worldMinY = level.getMinY();
                    phase = Phase.BUILDING;
                }
            }
            case BUILDING -> {
                if (!level.hasChunksAt(x - radius, z - radius, x + radius, z + radius)) return;
                build(level);
            }
            case DORMANT -> {
                if (!Config.VOLCANO_ERUPTIONS.get()) return;
                if (timer > 0) timer--;
                if (timer <= 0 && level.isLoaded(new BlockPos(x, baseY, z)) && playerWithin(level, 300)) startEruption(level);
            }
            case TREMOR, GASES, LAVA, REST -> {
                if (!level.isLoaded(new BlockPos(x, baseY, z))) return; // pause while nobody is around
                timer++;
                switch (phase) {
                    case TREMOR -> tremor(level, r);
                    case GASES -> gases(level, r);
                    case LAVA -> lava(level, r);
                    default -> rest(level);
                }
            }
        }
    }

    private boolean playerWithin(ServerLevel level, double range) {
        for (ServerPlayer p : level.players()) {
            double dx = p.getX() - x, dz = p.getZ() - z;
            if (dx * dx + dz * dz < range * range) return true;
        }
        return false;
    }

    /** Builds the cone a few thousand blocks per tick (columns in order), clearing trees it buries. */
    private void build(ServerLevel level) {
        int side = radius * 2 + 1;
        int budget = 9000;
        while (budget > 0 && buildCursor < side * side) {
            int dx = buildCursor % side - radius, dz = buildCursor / side - radius;
            buildCursor++;
            int top = surfaceAt(dx, dz);
            if (top == Integer.MIN_VALUE) continue;
            int bx = x + dx, bz = z + dz;
            int ground = groundY(level, bx, bz);
            boolean vent = inVent(dx, dz);
            for (int y = ground + 1; y <= top; y++) {
                BlockState state = vent && y > ventBottomY() ? Blocks.AIR.defaultBlockState()
                        : vent && y == ventBottomY() ? Blocks.MAGMA_BLOCK.defaultBlockState()
                        : material(bx, y, bz, y == top);
                if (dx * dx + dz * dz < craterRadius * craterRadius && y == top && !vent) state = Blocks.BLACKSTONE.defaultBlockState();
                level.setBlock(new BlockPos(bx, y, bz), state, Block.UPDATE_CLIENTS);
                budget--;
            }
            if (vent) {
                for (int y = ventBottomY(); y <= craterFloorY(); y++) {
                    level.setBlock(new BlockPos(bx, y, bz), y == ventBottomY() ? Blocks.MAGMA_BLOCK.defaultBlockState()
                            : Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
            // trees and plants sticking out of the new slope
            for (int y = top + 1; y <= top + 30; y++) {
                BlockPos pos = new BlockPos(bx, y, bz);
                BlockState s = level.getBlockState(pos);
                if (s.isAir()) continue;
                if (s.is(BlockTags.LEAVES) || s.is(BlockTags.LOGS) || s.canBeReplaced() || !s.getFluidState().isEmpty()) {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    budget--;
                }
            }
        }
        if (buildCursor >= side * side) {
            phase = Phase.DORMANT;
            timer = 24000 + level.getRandom().nextInt(24000 * 3); // first eruption within 1-4 days
        }
    }

    // ------------------------------------------------------------------ eruption phases

    public void startEruption(ServerLevel level) {
        if (phase == Phase.PLANNED || phase == Phase.BUILDING) return;
        phase = Phase.TREMOR;
        timer = 0;
        announce(level, 500, Component.translatable("alert.naturaldisasters.volcano_waking"), ChatFormatting.GOLD, false);
    }

    /** Phase 1: grey dust at the summit, light shake within 50 blocks, rumbling. */
    private void tremor(ServerLevel level, RandomSource r) {
        int top = rimY();
        if (timer % 4 == 0) particles(level, ParticleTypes.CAMPFIRE_COSY_SMOKE, top + 1, 6, craterRadius * 0.6, 0.6, 0.02);
        if (timer % 10 == 0) particles(level, ParticleTypes.WHITE_ASH, top + 2, 30, craterRadius, 2, 0.02);
        if (timer % 10 == 0) shake(level, 50, 0.18f);
        if (timer % 40 == 0) rumble(level, 80, 0.6f);
        if (timer >= TREMOR_TICKS) {
            phase = Phase.GASES;
            timer = 0;
        }
    }

    /** Phase 2: stone near the summit turns into magma, thick black smoke. */
    private void gases(ServerLevel level, RandomSource r) {
        int top = rimY();
        if (timer % 2 == 0) {
            particles(level, ParticleTypes.LARGE_SMOKE, top + 1, 20, craterRadius * 0.7, 1.5, 0.08);
            particles(level, ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, top + 1, 4, craterRadius * 0.5, 0.5, 0.01);
        }
        if (timer % 5 == 0) {
            for (int i = 0; i < 3; i++) {
                double a = r.nextDouble() * Math.PI * 2, d = craterRadius * (0.8 + r.nextDouble() * 1.6);
                int bx = x + (int) (Math.cos(a) * d), bz = z + (int) (Math.sin(a) * d);
                BlockPos pos = new BlockPos(bx, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx, bz) - 1, bz);
                if (pos.getY() < top - 12) continue;
                BlockState s = level.getBlockState(pos);
                if (s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(Blocks.BASALT) || s.is(Blocks.BLACKSTONE) || s.is(Blocks.TUFF)) {
                    level.setBlock(pos, Blocks.MAGMA_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
                }
            }
        }
        if (timer % 10 == 0) shake(level, 50, 0.22f);
        if (timer % 40 == 0) rumble(level, 100, 0.8f);
        if (timer >= GASES_TICKS) {
            explode(level, r);
            phase = Phase.LAVA;
            timer = 0;
        }
    }

    /** Phase 3 (instant): a big explosion that breaks nothing, clears the vent and hurls rocks. */
    private void explode(ServerLevel level, RandomSource r) {
        int top = rimY();
        level.explode(null, x + 0.5, top + 2, z + 0.5, 7f, false, Level.ExplosionInteraction.NONE);
        particles(level, ParticleTypes.EXPLOSION_EMITTER, top + 3, 3, 3, 3, 0);
        particles(level, ParticleTypes.LAVA, top + 1, 80, craterRadius, 2, 0.5);
        shake(level, 160, 0.6f);
        announce(level, 500, Component.translatable("alert.naturaldisasters.volcano_erupting"), ChatFormatting.RED, true);
        // blow out the plug left by the previous eruption
        for (int dx = -craterRadius; dx <= craterRadius; dx++) {
            for (int dz = -craterRadius; dz <= craterRadius; dz++) {
                boolean vent = inVent(dx, dz);
                if (!vent && dx * dx + dz * dz >= (craterRadius - 1) * (craterRadius - 1)) continue;
                int from = vent ? ventBottomY() + 1 : surfaceAt(dx, dz) + 1;
                for (int y = from; y < top + 2; y++) {
                    BlockPos pos = new BlockPos(x + dx, y, z + dz);
                    BlockState s = level.getBlockState(pos);
                    if (s.is(Blocks.OBSIDIAN) || s.is(Blocks.BASALT) || s.is(Blocks.MAGMA_BLOCK) || s.is(Blocks.BLACKSTONE)) {
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    }
                }
            }
        }
        int rocks = 5 + r.nextInt(6);
        for (int i = 0; i < rocks; i++) {
            BlockState rock = r.nextBoolean() ? Blocks.MAGMA_BLOCK.defaultBlockState() : Blocks.STONE.defaultBlockState();
            throwBlock(level, rock, 0.9 + r.nextDouble() * 0.6, 0.3 + r.nextDouble() * 0.6, r);
        }
    }

    /** Phase 4: vent and crater fill with lava, overflow into rivers down the flanks, lava bombs fly out. */
    private void lava(ServerLevel level, RandomSource r) {
        int top = rimY();
        if (timer % 3 == 0) {
            particles(level, ParticleTypes.LAVA, top + 1, 6, craterRadius * 0.6, 0.5, 0.3);
            particles(level, ParticleTypes.LARGE_SMOKE, top + 2, 10, craterRadius * 0.6, 2, 0.1);
        }
        if (timer % 20 == 0) shake(level, 60, 0.12f);
        if (timer % 60 == 0) rumble(level, 100, 0.5f);

        // the magma column rises: one layer every 8 ticks, vent first, then the crater bowl
        if (timer % 8 == 0) {
            int layer = ventBottomY() + timer / 8; // timer is already 8 on the first layer
            if (layer <= top) fillLayer(level, layer);
            else if (riverHeads.size() < 3 && timer % 80 == 0) startRiver(level, r);
        }
        if (timer % 10 == 0) advanceRivers(level, r);
        if (timer % 30 == 0) {
            for (int i = 0, n = 1 + r.nextInt(3); i < n; i++) {
                throwBlock(level, Blocks.MAGMA_BLOCK.defaultBlockState(), 0.6 + r.nextDouble() * 0.6, 0.4 + r.nextDouble() * 0.7, r);
            }
        }
        landBombs(level);
        if (timer >= LAVA_TICKS) {
            phase = Phase.REST;
            timer = 0;
            riverHeads.clear();
        }
    }

    private void fillLayer(ServerLevel level, int y) {
        int cr = craterRadius;
        for (int dx = -cr; dx <= cr; dx++) {
            for (int dz = -cr; dz <= cr; dz++) {
                boolean vent = inVent(dx, dz);
                if (!vent && y <= craterFloorY()) continue;
                if (dx * dx + dz * dz > cr * cr) continue;
                placeLava(level, new BlockPos(x + dx, y, z + dz), ventLava);
            }
        }
    }

    private boolean placeLava(ServerLevel level, BlockPos pos, LongArrayList list) {
        if (ventLava.size() + flowLava.size() >= MAX_LAVA || !level.isLoaded(pos)) return false;
        BlockState s = level.getBlockState(pos);
        if (!s.isAir() && !(s.canBeReplaced() && !s.getFluidState().is(Fluids.LAVA))) return false;
        level.setBlock(pos, Blocks.LAVA.defaultBlockState(), Block.UPDATE_ALL);
        list.add(pos.asLong());
        return true;
    }

    /** A lava river starts where the crater rim is lowest (plus some randomness). */
    private void startRiver(ServerLevel level, RandomSource r) {
        double best = Double.NaN;
        int bestH = Integer.MAX_VALUE;
        for (int i = 0; i < 16; i++) {
            double a = i / 16.0 * Math.PI * 2 + r.nextDouble() * 0.2;
            int bx = x + (int) Math.round(Math.cos(a) * (craterRadius + 1)), bz = z + (int) Math.round(Math.sin(a) * (craterRadius + 1));
            int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx, bz) + r.nextInt(3);
            if (h < bestH) {
                bestH = h;
                best = a;
            }
        }
        if (Double.isNaN(best)) return;
        int bx = x + (int) Math.round(Math.cos(best) * (craterRadius + 1)), bz = z + (int) Math.round(Math.sin(best) * (craterRadius + 1));
        riverHeads.add(new BlockPos(bx, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx, bz), bz).asLong());
    }

    /** Each river head moves one block downhill (preferring away from the vent) and leaves lava behind. */
    private void advanceRivers(ServerLevel level, RandomSource r) {
        for (int i = 0; i < riverHeads.size(); i++) {
            BlockPos head = BlockPos.of(riverHeads.getLong(i));
            placeLava(level, head, flowLava);
            BlockPos next = null;
            int bestY = Integer.MAX_VALUE;
            double fromCentre = Math.hypot(head.getX() - x, head.getZ() - z);
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dz == 0) continue;
                    int nx = head.getX() + dx, nz = head.getZ() + dz;
                    if (!level.isLoaded(new BlockPos(nx, 0, nz))) continue;
                    if (Math.hypot(nx - x, nz - z) < fromCentre - 0.2) continue; // never flow back towards the vent
                    int ny = surfaceIgnoringLava(level, nx, nz) + 1;
                    int score = ny * 4 + r.nextInt(3);
                    if (score < bestY) {
                        bestY = score;
                        next = new BlockPos(nx, ny, nz);
                    }
                }
            }
            boolean tooFar = fromCentre > radius + 40;
            if (next == null || tooFar || next.getY() > head.getY() + 1) {
                riverHeads.removeLong(i--); // pooled up or ran out
                continue;
            }
            riverHeads.set(i, next.asLong());
            if (r.nextFloat() < 0.35f) { // widen the flow
                placeLava(level, next.relative(net.minecraft.core.Direction.Plane.HORIZONTAL.getRandomDirection(r)), flowLava);
            }
        }
    }

    private static int surfaceIgnoringLava(ServerLevel level, int bx, int bz) {
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx, bz) - 1;
        while (y > level.getMinY() && !level.getFluidState(new BlockPos(bx, y, bz)).isEmpty()) y--;
        return y;
    }

    /** Hurls a falling block out of the crater (it can't be created directly, so it's "dropped" from mid-air). */
    private void throwBlock(ServerLevel level, BlockState state, double up, double out, RandomSource r) {
        BlockPos pos = new BlockPos(x, rimY() + 3, z);
        if (!level.getBlockState(pos).isAir()) return;
        level.setBlock(pos, state, Block.UPDATE_CLIENTS);
        FallingBlockEntity fbe = FallingBlockEntity.fall(level, pos, state);
        double a = r.nextDouble() * Math.PI * 2;
        fbe.setDeltaMovement(Math.cos(a) * out, up, Math.sin(a) * out);
        fbe.setHurtsEntities(3f, 30);
        fbe.dropItem = false;
        if (state.is(Blocks.MAGMA_BLOCK)) bombs.add(fbe);
    }

    /** Lava bombs splash into lava where they land. */
    private void landBombs(ServerLevel level) {
        for (int i = bombs.size() - 1; i >= 0; i--) {
            FallingBlockEntity b = bombs.get(i);
            if (!b.isRemoved()) continue;
            bombs.remove(i);
            BlockPos pos = b.blockPosition();
            for (BlockPos p : new BlockPos[]{pos, pos.below()}) {
                if (level.getBlockState(p).is(Blocks.MAGMA_BLOCK)) {
                    level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    placeLava(level, p, flowLava);
                    level.sendParticles(ParticleTypes.LAVA, p.getX() + 0.5, p.getY() + 1, p.getZ() + 0.5, 12, 0.5, 0.3, 0.5, 0.2);
                    break;
                }
            }
        }
    }

    /** Phase 5: cool every lava source placed: vent/crater to obsidian, flows to basalt. Then go dormant. */
    private void rest(ServerLevel level) {
        if (timer % 4 == 0) particles(level, ParticleTypes.CLOUD, rimY() + 1, 4, craterRadius, 1, 0.02);
        int budget = 160;
        budget = cool(level, ventLava, Blocks.OBSIDIAN.defaultBlockState(), budget);
        budget = cool(level, flowLava, Blocks.BASALT.defaultBlockState().setValue(RotatedPillarBlock.AXIS, net.minecraft.core.Direction.Axis.Y), budget);
        if (budget > 0 && ventLava.isEmpty() && flowLava.isEmpty()) {
            phase = Phase.DORMANT;
            int days = Math.max(1, Config.VOLCANO_INTERVAL_DAYS.get());
            timer = 24000 * days / 2 + level.getRandom().nextInt(24000 * days);
            announce(level, 400, Component.translatable("alert.naturaldisasters.volcano_calm"), ChatFormatting.GRAY, false);
        }
    }

    private int cool(ServerLevel level, LongArrayList list, BlockState into, int budget) {
        while (budget > 0 && !list.isEmpty()) {
            BlockPos pos = BlockPos.of(list.getLong(list.size() - 1));
            if (!level.isLoaded(pos)) return budget; // wait for the chunk
            list.removeLong(list.size() - 1);
            if (level.getFluidState(pos).is(Fluids.LAVA) && level.getFluidState(pos).isSource()) {
                level.setBlock(pos, into, Block.UPDATE_ALL);
                level.sendParticles(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, 1, 0.2, 0.1, 0.2, 0.01);
            }
            budget--;
        }
        return budget;
    }

    // ------------------------------------------------------------------ effects

    private void particles(ServerLevel level, ParticleOptions type, double y, int count, double spread, double dy, double speed) {
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(x, y, z) < 300 * 300) {
                level.sendParticles(p, type, true, false, x + 0.5, y, z + 0.5, count, spread, dy, spread, speed);
            }
        }
    }

    private void shake(ServerLevel level, double range, float intensity) {
        for (ServerPlayer p : level.players()) {
            double d = Math.sqrt(p.distanceToSqr(x, p.getY(), z));
            if (d < range) PacketDistributor.sendToPlayer(p, new ShakePayload(intensity * (float) (1 - d / range * 0.6), 14));
        }
    }

    private void rumble(ServerLevel level, double range, float volume) {
        for (ServerPlayer p : level.players()) {
            double d = Math.sqrt(p.distanceToSqr(x, p.getY(), z));
            if (d < range) com.naturaldisasters.util.Sounds.toPlayer(p, ModRegistry.EARTHQUAKE_RUMBLE.get(), SoundSource.AMBIENT, volume * (float) (1 - d / range), 0.5f);
        }
    }

    private void announce(ServerLevel level, double range, Component message, ChatFormatting color, boolean title) {
        for (ServerPlayer p : level.players()) {
            double dx = p.getX() - x, dz = p.getZ() - z;
            if (dx * dx + dz * dz > range * range) continue;
            p.sendSystemMessage(message.copy().withStyle(color, ChatFormatting.BOLD));
            if (title) {
                p.connection.send(new ClientboundSetTitlesAnimationPacket(5, 60, 20));
                p.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("alert.naturaldisasters.volcano.title").withStyle(ChatFormatting.RED, ChatFormatting.BOLD)));
                p.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("alert.naturaldisasters.volcano.subtitle").withStyle(ChatFormatting.GOLD)));
            }
        }
    }

    public int lavaBlocks() {
        return ventLava.size() + flowLava.size();
    }

    // ------------------------------------------------------------------ save / load

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putInt("id", id);
        t.putInt("x", x);
        t.putInt("z", z);
        t.putInt("baseY", baseY);
        t.putInt("worldMinY", worldMinY);
        t.putInt("height", height);
        t.putInt("radius", radius);
        t.putInt("crater", craterRadius);
        t.putInt("craterDepth", craterDepth);
        t.putString("phase", phase.name());
        t.putInt("timer", timer);
        t.putLong("region", region);
        t.putInt("cursor", buildCursor);
        t.putLongArray("ventLava", ventLava.toLongArray());
        t.putLongArray("flowLava", flowLava.toLongArray());
        t.putLongArray("rivers", riverHeads.toLongArray());
        return t;
    }

    public static Volcano load(CompoundTag t) {
        Volcano v = new Volcano();
        v.id = t.getIntOr("id", 0);
        v.x = t.getIntOr("x", 0);
        v.z = t.getIntOr("z", 0);
        v.baseY = t.getIntOr("baseY", 0);
        if (t.contains("worldMinY")) v.worldMinY = t.getIntOr("worldMinY", 0);
        v.height = t.getIntOr("height", 0);
        v.radius = t.getIntOr("radius", 0);
        v.craterRadius = t.getIntOr("crater", 0);
        v.craterDepth = t.getIntOr("craterDepth", 0);
        try {
            v.phase = Phase.valueOf(t.getStringOr("phase", ""));
        } catch (IllegalArgumentException e) {
            v.phase = Phase.DORMANT;
        }
        v.timer = t.getIntOr("timer", 0);
        v.region = t.getLongOr("region", 0L);
        v.buildCursor = t.getIntOr("cursor", 0);
        v.ventLava.addElements(0, t.getLongArray("ventLava").orElse(new long[0]));
        v.flowLava.addElements(0, t.getLongArray("flowLava").orElse(new long[0]));
        v.riverHeads.addElements(0, t.getLongArray("rivers").orElse(new long[0]));
        return v;
    }
}
