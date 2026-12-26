package com.naturaldisasters.gametest;

import com.naturaldisasters.NaturalDisasters;
import com.naturaldisasters.entity.FirenadoEntity;
import com.naturaldisasters.entity.TornadoEntity;
import com.naturaldisasters.entity.TornadoVariant;
import com.naturaldisasters.weather.DisasterData;
import com.naturaldisasters.weather.StormSystem;
import com.naturaldisasters.weather.WeatherEngine;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import java.util.List;

/** Run with the gameTestServer run configuration (./gradlew runGameTestServer). */
public class DisasterGameTests implements FabricGameTest {
    private static final BlockPos CENTER = new BlockPos(8, 1, 8);

    private static void floor(GameTestHelper helper, Block block, int radius) {
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                helper.setBlock(CENTER.offset(x, 0, z), block);
            }
        }
    }

    private static TornadoEntity spawn(GameTestHelper helper, TornadoVariant variant, float intensity) {
        BlockPos abs = helper.absolutePos(CENTER);
        TornadoEntity t = TornadoEntity.spawn(helper.getLevel(), variant, abs.getX() + 0.5, abs.getZ() + 0.5, intensity, 0, 2000, -1);
        helper.assertTrue(t != null, "tornado did not spawn");
        return t;
    }

    private static List<? extends TornadoEntity> tornadoesNear(GameTestHelper helper, int range) {
        BlockPos abs = helper.absolutePos(CENTER);
        AABB box = new AABB(abs).inflate(range);
        return helper.getLevel().getEntities(EntityTypeTest.forClass(TornadoEntity.class), e -> e.getBoundingBox().intersects(box));
    }

    private static void cleanup(GameTestHelper helper) {
        for (TornadoEntity t : tornadoesNear(helper, 200)) t.discard();
        DisasterData data = DisasterData.get(helper.getLevel());
        // natural volcanoes would be built on top of other tests' areas
        data.volcanoes = false;
        data.volcanoesList.removeIf(v -> v.region != -1);
        data.storms.clear();
        data.earthquakes.clear();
        data.tornadoes.clear();
    }

    @GameTest(template = "naturaldisasters:empty", skyAccess = true, batch = "tornado_damage", timeoutTicks = 260)
    public static void tornadoLiftsBlocksAndMobs(GameTestHelper helper) {
        cleanup(helper);
        floor(helper, Blocks.DIRT, 6);
        floor(helper, Blocks.OAK_PLANKS, 0);
        Pig pig = helper.spawn(EntityType.PIG, CENTER.offset(3, 1, 0));
        double startY = pig.getY();
        TornadoEntity t = spawn(helper, TornadoVariant.CLASSIC, 5.5f);
        t.skipFormation();
        final boolean[] pigLifted = {false};
        helper.onEachTick(() -> {
            if (pig.isAlive() && pig.getY() > startY + 2) pigLifted[0] = true;
        });
        helper.runAfterDelay(200, () -> {
            int dirtLeft = 0;
            for (int x = -6; x <= 6; x++) {
                for (int z = -6; z <= 6; z++) {
                    if (helper.getBlockState(CENTER.offset(x, 0, z)).is(Blocks.DIRT)) dirtLeft++;
                }
            }
            boolean alive = t.isAlive() || !tornadoesNear(helper, 80).isEmpty(); // it may have turned into a firenado over leftover lava
            cleanup(helper);
            helper.assertTrue(alive, "tornado died early");
            helper.assertTrue(dirtLeft < 169, "F5 tornado destroyed no dirt");
            helper.assertTrue(pigLifted[0] || !pig.isAlive(), "pig was never lifted");
            helper.succeed();
        });
    }

    @GameTest(template = "naturaldisasters:empty", skyAccess = true, batch = "tornado_stone", timeoutTicks = 200)
    public static void weakTornadoOnlyScratchesStone(GameTestHelper helper) {
        cleanup(helper);
        floor(helper, Blocks.STONE_BRICKS, 6);
        TornadoEntity t = spawn(helper, TornadoVariant.CLASSIC, 2.5f);
        helper.runAfterDelay(160, () -> {
            int gone = 0;
            for (int x = -6; x <= 6; x++) {
                for (int z = -6; z <= 6; z++) {
                    var s = helper.getBlockState(CENTER.offset(x, 0, z));
                    if (!s.is(Blocks.STONE_BRICKS) && !s.is(Blocks.CRACKED_STONE_BRICKS)) gone++;
                }
            }
            cleanup(helper);
            helper.assertTrue(gone == 0, "F2 tornado removed " + gone + " stone brick blocks");
            helper.succeed();
        });
    }

    @GameTest(template = "naturaldisasters:empty", skyAccess = true, batch = "firenado", timeoutTicks = 200)
    public static void tornadoOverLavaBecomesFirenado(GameTestHelper helper) {
        cleanup(helper);
        floor(helper, Blocks.LAVA, 7);
        spawn(helper, TornadoVariant.CLASSIC, 2f);
        helper.succeedWhen(() -> {
            boolean fire = tornadoesNear(helper, 40).stream().anyMatch(e -> e instanceof FirenadoEntity);
            helper.assertTrue(fire, "no firenado yet");
            cleanup(helper);
        });
    }

    @GameTest(template = "naturaldisasters:empty", skyAccess = true, batch = "variants", timeoutTicks = 200)
    public static void multivortexAndWaterspoutTick(GameTestHelper helper) {
        cleanup(helper);
        floor(helper, Blocks.GRASS_BLOCK, 6);
        TornadoEntity mv = spawn(helper, TornadoVariant.MULTIVORTEX, 4f);
        TornadoEntity ws = spawn(helper, TornadoVariant.WATERSPOUT, 2f);
        helper.runAfterDelay(120, () -> {
            boolean mvAlive = mv.isAlive();
            boolean wsGone = !ws.isAlive() || ws.getScale() < 1f; // waterspout over land falls apart
            cleanup(helper);
            helper.assertTrue(mvAlive, "multivortex died early");
            helper.assertTrue(wsGone, "waterspout survived on dry land");
            helper.succeed();
        });
    }

    @GameTest(template = "naturaldisasters:empty", skyAccess = true, batch = "earthquake", timeoutTicks = 500)
    public static void earthquakeRunsToCompletion(GameTestHelper helper) {
        cleanup(helper);
        ServerLevel level = helper.getLevel();
        DisasterData data = DisasterData.get(level);
        WeatherEngine.startEarthquake(level, data, helper.absolutePos(CENTER), 2f);
        helper.succeedWhen(() -> helper.assertTrue(data.earthquakes.isEmpty(), "earthquake still running"));
    }

    @GameTest(template = "naturaldisasters:empty", skyAccess = true, batch = "storm", timeoutTicks = 400)
    public static void supercellTouchesDown(GameTestHelper helper) {
        cleanup(helper);
        floor(helper, Blocks.GRASS_BLOCK, 6);
        ServerLevel level = helper.getLevel();
        DisasterData data = DisasterData.get(level);
        BlockPos abs = helper.absolutePos(CENTER);
        StormSystem s = WeatherEngine.spawnStorm(level, data, abs.getX(), abs.getZ(), true, 1f);
        s.vx = s.vz = 0;
        s.energy = 0.95f;
        s.warningTicks = 360;
        s.updateDerived();
        helper.succeedWhen(() -> {
            helper.assertTrue(s.tornado != null, "no touchdown yet");
            cleanup(helper);
        });
    }

    @GameTest(template = "naturaldisasters:empty", skyAccess = true, batch = "new_variants", timeoutTicks = 200)
    public static void newVariantsSpawnAndTick(GameTestHelper helper) {
        cleanup(helper);
        floor(helper, Blocks.GRASS_BLOCK, 6);
        TornadoEntity rope = spawn(helper, TornadoVariant.ROPE, 2f);
        TornadoEntity wedge = spawn(helper, TornadoVariant.WEDGE, 4f);
        TornadoEntity land = spawn(helper, TornadoVariant.LANDSPOUT, 4f);
        TornadoEntity elReno = spawn(helper, TornadoVariant.EL_RENO, 1f);
        elReno.skipFormation();
        helper.runAfterDelay(100, () -> {
            // a variant may turn into a firenado over leftover lava from another test: count tornadoes, not entities
            boolean alive = tornadoesNear(helper, 120).size() >= 4;
            int landCat = land.getCategory(), renoCat = elReno.getCategory();
            int subs = ((com.naturaldisasters.entity.MultivortexEntity) elReno).getSubVortexCount();
            boolean wider = wedge.getCoreRadius() > rope.getCoreRadius() * 2;
            cleanup(helper);
            helper.assertTrue(alive, "a new variant died early");
            helper.assertTrue(landCat == 1, "landspout stronger than EF1: " + landCat);
            helper.assertTrue(renoCat >= 3, "El Reno weaker than EF3: " + renoCat);
            helper.assertTrue(subs >= 4 && subs <= 6, "El Reno sub-vortices: " + subs);
            helper.assertTrue(wider, "wedge is not wider than rope");
            helper.succeed();
        });
    }

    @GameTest(template = "naturaldisasters:empty", skyAccess = true, batch = "flood", timeoutTicks = 400)
    public static void floodFillsBasinAndDrainsCleanly(GameTestHelper helper) {
        cleanup(helper);
        floor(helper, Blocks.STONE, 7);
        // a stone basin around the 9x9 flood area: the water is contained and can rise the full 3 blocks
        for (int i = -5; i <= 5; i++) {
            for (int y = 1; y <= 4; y++) {
                helper.setBlock(CENTER.offset(i, y, -5), Blocks.STONE);
                helper.setBlock(CENTER.offset(i, y, 5), Blocks.STONE);
                helper.setBlock(CENTER.offset(-5, y, i), Blocks.STONE);
                helper.setBlock(CENTER.offset(5, y, i), Blocks.STONE);
            }
        }
        ServerLevel level = helper.getLevel();
        DisasterData data = DisasterData.get(level);
        data.flood.floods.clear();
        data.flood.startFlood(level, data.newId(), helper.absolutePos(CENTER.above()), 3, 3, 60);
        var lvl = com.naturaldisasters.block.AbstractFloodBlock.LEVEL;
        var centre = com.naturaldisasters.registry.ModRegistry.FLOOD_BLOCK.get();
        var filler = com.naturaldisasters.registry.ModRegistry.FLOOD_FILLER.get();
        helper.runAfterDelay(60, () -> {
            for (int y = 1; y <= 3; y++) {
                var state = helper.getBlockState(CENTER.above(y));
                helper.assertTrue(state.is(centre) && state.getValue(lvl) == 2, "unit not full at +" + y + ": " + state);
                var side = helper.getBlockState(CENTER.offset(1, y, 1));
                helper.assertTrue(side.is(filler) && side.getValue(lvl) == 2, "filler missing at +" + y + ": " + side);
                var edge = helper.getBlockState(CENTER.offset(3, y, 0));
                helper.assertTrue(edge.is(centre) && edge.getValue(lvl) == 2, "contained edge not full at +" + y + ": " + edge);
            }
            helper.assertTrue(helper.getBlockState(CENTER.above(3)).getValue(com.naturaldisasters.block.FloodBlock.TOP), "top unit has no surface");
            helper.assertTrue(!helper.getBlockState(CENTER.above(1)).getValue(com.naturaldisasters.block.FloodBlock.TOP), "buried unit draws a surface");
            helper.assertTrue(helper.getBlockState(CENTER.above(4)).isAir(), "flood rose above its height");
            helper.assertTrue(helper.getBlockState(CENTER.above()).getDestroySpeed(level, helper.absolutePos(CENTER.above())) < 0,
                    "flood block is breakable");
        });
        helper.runAfterDelay(300, () -> {
            assertNoFloodLeft(helper);
            helper.assertTrue(data.flood.floods.isEmpty(), "flood never finished draining");
            helper.succeed();
        });
    }

    @GameTest(template = "naturaldisasters:empty", skyAccess = true, batch = "flood_flat", timeoutTicks = 400)
    public static void floodOnFlatGroundStaysShallow(GameTestHelper helper) {
        cleanup(helper);
        floor(helper, Blocks.STONE, 7);
        ServerLevel level = helper.getLevel();
        DisasterData data = DisasterData.get(level);
        data.flood.floods.clear();
        data.flood.startFlood(level, data.newId(), helper.absolutePos(CENTER.above()), 9, 3, 60);
        var lvl = com.naturaldisasters.block.AbstractFloodBlock.LEVEL;
        var centre = com.naturaldisasters.registry.ModRegistry.FLOOD_BLOCK.get();
        helper.runAfterDelay(80, () -> {
            // nothing holds the water in: it spreads one block deep instead of standing up as a tower
            var state = helper.getBlockState(CENTER.above(1));
            helper.assertTrue(state.is(centre) && state.getValue(lvl) == 2, "flat flood should be one block deep: " + state);
            helper.assertTrue(helper.getBlockState(CENTER.above(2)).isAir(), "flood formed a tower on flat ground");
            var edge = helper.getBlockState(CENTER.offset(3, 1, 0));
            helper.assertTrue(edge.is(centre) && edge.getValue(lvl) == 1, "edge should thin out to half a block: " + edge);
        });
        helper.runAfterDelay(300, () -> {
            assertNoFloodLeft(helper);
            helper.assertTrue(data.flood.floods.isEmpty(), "flood never finished draining");
            helper.succeed();
        });
    }

    @GameTest(template = "naturaldisasters:empty", skyAccess = true, batch = "flood_height", timeoutTicks = 700)
    public static void floodRisesFromPlayerHeight(GameTestHelper helper) {
        cleanup(helper);
        floor(helper, Blocks.STONE, 7);
        for (int i = -5; i <= 5; i++) {
            for (int y = 1; y <= 8; y++) {
                helper.setBlock(CENTER.offset(i, y, -5), Blocks.STONE);
                helper.setBlock(CENTER.offset(i, y, 5), Blocks.STONE);
                helper.setBlock(CENTER.offset(-5, y, i), Blocks.STONE);
                helper.setBlock(CENTER.offset(5, y, i), Blocks.STONE);
            }
        }
        ServerLevel level = helper.getLevel();
        DisasterData data = DisasterData.get(level);
        data.flood.floods.clear();
        // "player" standing 3 blocks above the basin floor asks for a 3 block flood
        data.flood.startFlood(level, data.newId(), helper.absolutePos(CENTER.above(4)), 3, 3, 200);
        var block = com.naturaldisasters.registry.ModRegistry.FLOOD_BLOCK.get();
        helper.runAfterDelay(90, () -> {
            for (int y = 1; y <= 6; y++) {
                helper.assertTrue(helper.getBlockState(CENTER.above(y)).is(block), "basin not filled at +" + y);
            }
            helper.assertTrue(helper.getBlockState(CENTER.above(7)).isAir(), "water should stop 3 blocks above the player's feet");
        });
        helper.runAfterDelay(550, () -> {
            for (int x = -4; x <= 4; x++) {
                for (int z = -4; z <= 4; z++) {
                    for (int y = 1; y <= 8; y++) {
                        helper.assertTrue(!(helper.getBlockState(CENTER.offset(x, y, z)).getBlock()
                                instanceof com.naturaldisasters.block.AbstractFloodBlock), "flood block left behind");
                    }
                }
            }
            helper.succeed();
        });
    }

    @GameTest(template = "naturaldisasters:empty", skyAccess = true, batch = "scour", timeoutTicks = 300)
    public static void tornadoScoursGrassIntoDirt(GameTestHelper helper) {
        cleanup(helper);
        floor(helper, Blocks.GRASS_BLOCK, 7);
        TornadoEntity t = spawn(helper, TornadoVariant.CLASSIC, 3.5f);
        t.skipFormation();
        helper.runAfterDelay(120, () -> {
            int bare = 0;
            for (int x = -7; x <= 7; x++) {
                for (int z = -7; z <= 7; z++) {
                    var st = helper.getBlockState(CENTER.offset(x, 0, z));
                    if (st.is(Blocks.DIRT) || st.is(Blocks.COARSE_DIRT)) bare++;
                }
            }
            cleanup(helper);
            helper.assertTrue(bare > 0, "the tornado left no scoured track");
            helper.succeed();
        });
    }

    @GameTest(template = "naturaldisasters:empty", skyAccess = true, batch = "weather", timeoutTicks = 200)
    public static void forcedWeatherControlsRainAndThunder(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        DisasterData data = DisasterData.get(level);
        data.forcedWeather = com.naturaldisasters.weather.ForcedWeather.THUNDER;
        data.forcedUntil = level.getGameTime() + 1000;
        helper.runAfterDelay(45, () -> {
            helper.assertTrue(level.getLevelData().isRaining() && level.getLevelData().isThundering(), "thunder weather not applied");
            data.forcedWeather = com.naturaldisasters.weather.ForcedWeather.SUN;
        });
        helper.runAfterDelay(90, () -> {
            boolean clear = !level.getLevelData().isRaining() && !level.getLevelData().isThundering();
            data.forcedWeather = com.naturaldisasters.weather.ForcedWeather.AUTO;
            helper.assertTrue(clear, "sun weather did not clear the rain");
            helper.succeed();
        });
    }

    @GameTest(template = "naturaldisasters:empty", skyAccess = true, batch = "no_lift", timeoutTicks = 200)
    public static void lightRealismBreaksBlocksWithoutFlyingDebris(GameTestHelper helper) {
        cleanup(helper);
        floor(helper, Blocks.DIRT, 6);
        var lift = com.naturaldisasters.settings.ServerSettings.get("liftBlocks");
        double before = lift.get();
        lift.set(0); // the "Light" realism preset
        TornadoEntity t = spawn(helper, TornadoVariant.CLASSIC, 5.5f);
        t.skipFormation();
        helper.runAfterDelay(80, () -> {
            int flying = t.getSuspendedBlockCount(); // blocks this tornado lifted into the air
            int dirtLeft = 0;
            for (int x = -6; x <= 6; x++) {
                for (int z = -6; z <= 6; z++) if (helper.getBlockState(CENTER.offset(x, 0, z)).is(Blocks.DIRT)) dirtLeft++;
            }
            lift.set(before);
            cleanup(helper);
            helper.assertTrue(flying == 0, flying + " blocks were lifted with flying blocks disabled");
            helper.assertTrue(dirtLeft < 169, "no blocks were broken");
            helper.succeed();
        });
    }

    @GameTest(template = "naturaldisasters:empty", skyAccess = true, batch = "fire_shapes", timeoutTicks = 200)
    public static void firenadoKeepsItsShape(GameTestHelper helper) {
        cleanup(helper);
        ServerLevel level = helper.getLevel();
        var fireClassic = (com.naturaldisasters.entity.FirenadoEntity) spawn(helper, TornadoVariant.FIRENADO, 3f);
        fireClassic.setBaseShape(TornadoVariant.CLASSIC, level.random);
        var fireWedge = (com.naturaldisasters.entity.FirenadoEntity) spawn(helper, TornadoVariant.FIRENADO, 3f);
        fireWedge.setBaseShape(TornadoVariant.WEDGE, level.random);
        var fireMulti = (com.naturaldisasters.entity.FirenadoEntity) spawn(helper, TornadoVariant.FIRENADO, 4f);
        fireMulti.setBaseShape(TornadoVariant.MULTIVORTEX, level.random);
        fireClassic.skipFormation();
        fireWedge.skipFormation();
        fireMulti.skipFormation();
        // a wedge crossing lava turns into a wedge-shaped firenado
        floor(helper, Blocks.LAVA, 7);
        TornadoEntity wedge = spawn(helper, TornadoVariant.WEDGE, 3f);
        helper.succeedWhen(() -> {
            boolean converted = tornadoesNear(helper, 40).stream().anyMatch(e -> e != fireWedge
                    && e instanceof com.naturaldisasters.entity.FirenadoEntity f && f.getBaseShape() == TornadoVariant.WEDGE);
            helper.assertTrue(converted, "wedge over lava did not become a wedge firenado");
            helper.assertTrue(fireWedge.getCoreRadius() > fireClassic.getCoreRadius() * 1.5f, "wedge firenado is not wider");
            helper.assertTrue(fireClassic.getSubVortexCount() == 0, "classic firenado has sub-vortices");
            helper.assertTrue(fireMulti.getSubVortexCount() >= 2, "multivortex firenado has no sub-vortices");
            cleanup(helper);
        });
    }

    @GameTest(template = "naturaldisasters:empty", skyAccess = true, batch = "flood_plants", timeoutTicks = 200)
    public static void floodCoversPlants(GameTestHelper helper) {
        cleanup(helper);
        floor(helper, Blocks.GRASS_BLOCK, 7);
        for (int x = -4; x <= 4; x++) {
            for (int z = -4; z <= 4; z++) helper.setBlock(CENTER.offset(x, 1, z), Blocks.SHORT_GRASS);
        }
        ServerLevel level = helper.getLevel();
        DisasterData data = DisasterData.get(level);
        data.flood.floods.clear();
        data.flood.startFlood(level, data.newId(), helper.absolutePos(CENTER.above()), 3, 3, 200);
        helper.runAfterDelay(60, () -> {
            int dry = 0;
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    if (!(helper.getBlockState(CENTER.offset(x, 1, z)).getBlock() instanceof com.naturaldisasters.block.AbstractFloodBlock)) dry++;
                }
            }
            data.flood.drainAll();
            helper.assertTrue(dry == 0, dry + " grass cells in the centre unit stayed dry");
            helper.succeed();
        });
    }

    @GameTest(template = "naturaldisasters:empty", skyAccess = true, batch = "hurricane", timeoutTicks = 200)
    public static void hurricaneWindPushesAndWeakensOverLand(GameTestHelper helper) {
        cleanup(helper);
        ServerLevel level = helper.getLevel();
        DisasterData data = DisasterData.get(level);
        data.hurricanes.clear();
        // wind field: calm eye, strongest at the eyewall, nothing outside, counter-clockwise in the north
        double[] eye = com.naturaldisasters.disaster.Hurricane.windAt(0, 0, 25, 300, false, 5, 0);
        double[] wall = com.naturaldisasters.disaster.Hurricane.windAt(0, 0, 25, 300, false, 35, 0);
        double[] outside = com.naturaldisasters.disaster.Hurricane.windAt(0, 0, 25, 300, false, 400, 0);
        double[] south = com.naturaldisasters.disaster.Hurricane.windAt(0, 0, 25, 300, true, 35, 0);
        helper.assertTrue(eye[2] < 0.1 && wall[2] > 0.9 && outside[2] == 0, "bad wind profile");
        helper.assertTrue(wall[1] > 0 && south[1] < 0, "rotation should depend on the hemisphere");

        floor(helper, Blocks.STONE, 7);
        BlockPos abs = helper.absolutePos(CENTER);
        // eyewall right over the test area, on land
        var h = com.naturaldisasters.disaster.Hurricane.create(data.newId(), abs.getX() - 35, abs.getZ(), 4.5f, false, 0, level.random);
        h.intensity = 4.5f;
        h.eyeRadius = 25;
        h.vx = h.vz = 0;
        data.hurricanes.add(h);
        var item = helper.spawnItem(net.minecraft.world.item.Items.DIRT, CENTER.above());
        double startZ = item.getZ(), startX = item.getX();
        // the wind is only simulated around players; there are none here, so apply it around the test area
        helper.onEachTick(() -> h.pushEntities(level, new net.minecraft.world.phys.AABB(abs).inflate(16)));
        helper.runAfterDelay(60, () -> {
            double moved = Math.hypot(item.getX() - startX, item.getZ() - startZ);
            float intensity = h.intensity;
            data.hurricanes.clear();
            helper.assertTrue(moved > 2, "hurricane wind did not move the item (" + moved + ")");
            helper.assertTrue(intensity < 4.5f, "hurricane did not weaken over land");
            helper.succeed();
        });
    }

    @GameTest(template = "naturaldisasters:empty", skyAccess = true, batch = "volcano", timeoutTicks = 3000)
    public static void volcanoFormsEruptsAndCools(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        DisasterData data = DisasterData.get(level);
        BlockPos abs = helper.absolutePos(CENTER);
        // keep the whole cone loaded (the test server only loads the test structure itself)
        java.util.List<net.minecraft.world.level.ChunkPos> forced = new java.util.ArrayList<>();
        for (int cx = -2; cx <= 2; cx++) {
            for (int cz = -2; cz <= 2; cz++) {
                var cp = new net.minecraft.world.level.ChunkPos((abs.getX() >> 4) + cx, (abs.getZ() >> 4) + cz);
                level.setChunkForced(cp.x, cp.z, true);
                forced.add(cp);
            }
        }
        var v = com.naturaldisasters.disaster.Volcano.plan(data.newId(), abs.getX(), abs.getZ(), level.random);
        v.height = 20;
        v.radius = 27;
        v.craterRadius = 4;
        v.craterDepth = 4;
        data.volcanoesList.add(v);
        int[] stage = {0};
        helper.onEachTick(() -> {
            switch (stage[0]) {
                case 0 -> {
                    if (v.phase == com.naturaldisasters.disaster.Volcano.Phase.DORMANT) {
                        helper.assertTrue(!level.getBlockState(new BlockPos(v.x + v.craterRadius + 2, v.rimY() - 2, v.z)).isAir(),
                                "the cone was not built");
                        v.startEruption(level);
                        v.timer = com.naturaldisasters.disaster.Volcano.TREMOR_TICKS - 1; // skip ahead
                        stage[0] = 1;
                    }
                }
                case 1 -> {
                    if (v.phase == com.naturaldisasters.disaster.Volcano.Phase.GASES) {
                        v.timer = com.naturaldisasters.disaster.Volcano.GASES_TICKS - 1;
                        stage[0] = 2;
                    }
                }
                case 2 -> {
                    if (v.phase == com.naturaldisasters.disaster.Volcano.Phase.LAVA) stage[0] = 3;
                }
                case 3 -> {
                    if (v.lavaBlocks() > 20) { // the vent and crater are filling with lava
                        v.timer = com.naturaldisasters.disaster.Volcano.LAVA_TICKS - 1;
                        stage[0] = 4;
                    }
                }
                case 4 -> {
                    if (v.phase == com.naturaldisasters.disaster.Volcano.Phase.DORMANT) {
                        stage[0] = 5;
                        int lavaLeft = v.lavaBlocks();
                        var vent = level.getBlockState(new BlockPos(v.x, v.ventBottomY() + 1, v.z));
                        data.volcanoesList.remove(v);
                        for (var cp : forced) level.setChunkForced(cp.x, cp.z, false);
                        helper.assertTrue(lavaLeft == 0, lavaLeft + " lava sources were not cooled");
                        helper.assertTrue(vent.is(Blocks.OBSIDIAN), "vent lava should cool into obsidian, found " + vent);
                        helper.succeed();
                    }
                }
                default -> {}
            }
        });
    }

    @GameTest(template = "naturaldisasters:empty", skyAccess = true, batch = "flood_houses", timeoutTicks = 420)
    public static void floodGetsIntoHousesButNotPastSandbags(GameTestHelper helper) {
        cleanup(helper);
        floor(helper, Blocks.STONE, 7);
        // contained basin so the water can rise the full 3 blocks
        for (int i = -5; i <= 5; i++) {
            for (int y = 1; y <= 4; y++) {
                helper.setBlock(CENTER.offset(i, y, -5), Blocks.STONE);
                helper.setBlock(CENTER.offset(i, y, 5), Blocks.STONE);
                helper.setBlock(CENTER.offset(-5, y, i), Blocks.STONE);
                helper.setBlock(CENTER.offset(5, y, i), Blocks.STONE);
            }
        }
        // two roofed rooms against the basin wall: one with a door, one with sandbags in its doorway
        Block sandbags = com.naturaldisasters.registry.ModRegistry.SANDBAGS.get();
        for (int side : new int[]{1, -1}) {
            for (int i = 1; i <= 4; i++) {
                for (int y = 1; y <= 3; y++) {
                    helper.setBlock(CENTER.offset(1, y, i * side), Blocks.OAK_PLANKS); // wall facing the open water
                    helper.setBlock(CENTER.offset(i, y, side), Blocks.OAK_PLANKS);     // wall towards the middle
                }
                for (int j = 1; j <= 4; j++) helper.setBlock(CENTER.offset(i, 4, j * side), Blocks.OAK_PLANKS); // roof
            }
        }
        helper.setBlock(CENTER.offset(1, 1, 3), Blocks.OAK_DOOR.defaultBlockState()
                .setValue(net.minecraft.world.level.block.DoorBlock.FACING, net.minecraft.core.Direction.EAST));
        helper.setBlock(CENTER.offset(1, 2, 3), Blocks.OAK_DOOR.defaultBlockState()
                .setValue(net.minecraft.world.level.block.DoorBlock.FACING, net.minecraft.core.Direction.EAST)
                .setValue(net.minecraft.world.level.block.DoorBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER));
        helper.setBlock(CENTER.offset(1, 1, -3), sandbags);
        helper.setBlock(CENTER.offset(1, 2, -3), sandbags);

        ServerLevel level = helper.getLevel();
        DisasterData data = DisasterData.get(level);
        data.flood.floods.clear();
        data.flood.startFlood(level, data.newId(), helper.absolutePos(CENTER.above()), 3, 3, 80);
        helper.runAfterDelay(60, () -> {
            boolean doorRoom = helper.getBlockState(CENTER.offset(3, 1, 3)).getBlock() instanceof com.naturaldisasters.block.AbstractFloodBlock;
            boolean sandRoom = helper.getBlockState(CENTER.offset(3, 1, -3)).getBlock() instanceof com.naturaldisasters.block.AbstractFloodBlock;
            helper.assertTrue(doorRoom, "water did not get into the house through the door");
            helper.assertTrue(!sandRoom, "water got past the sandbags");
        });
        helper.runAfterDelay(380, () -> {
            assertNoFloodLeft(helper);
            helper.assertTrue(data.flood.floods.isEmpty(), "flood never finished draining");
            helper.succeed();
        });
    }

    @GameTest(template = "naturaldisasters:empty", skyAccess = true, batch = "cold_front", timeoutTicks = 200)
    public static void coldFrontMovesCoolsAndRains(GameTestHelper helper) {
        cleanup(helper);
        ServerLevel level = helper.getLevel();
        DisasterData data = DisasterData.get(level);
        data.fronts.clear();
        BlockPos abs = helper.absolutePos(CENTER);
        // a strong front 100 blocks west of the test, moving east
        com.naturaldisasters.weather.ColdFront f = com.naturaldisasters.weather.ColdFront.create(data.newId(),
                abs.getX() - 100, abs.getZ(), 0.0, 1f, 20000);
        f.age = 600;
        // the front's own effect: same points with and without it (the background temperature varies with the seed)
        float aheadBase = com.naturaldisasters.weather.Atmosphere.sample(level, abs.getX() + 400, abs.getZ()).temperature();
        float behindBase = com.naturaldisasters.weather.Atmosphere.sample(level, abs.getX() - 500, abs.getZ()).temperature();
        data.fronts.add(f);
        double startX = f.x;
        float ahead = com.naturaldisasters.weather.Atmosphere.sample(level, abs.getX() + 400, abs.getZ()).temperature() - aheadBase;
        float behind = com.naturaldisasters.weather.Atmosphere.sample(level, abs.getX() - 500, abs.getZ()).temperature() - behindBase;
        boolean rainsAtLine = f.raining(abs.getX() - 120, abs.getZ()), rainsFarAhead = f.raining(abs.getX() + 400, abs.getZ());
        helper.runAfterDelay(100, () -> {
            double moved = f.x - startX;
            data.fronts.clear();
            helper.assertTrue(behind < ahead - 5, "no cold air behind the front: " + behind + " vs " + ahead);
            helper.assertTrue(rainsAtLine && !rainsFarAhead, "rain band in the wrong place");
            helper.assertTrue(moved > 5, "front did not move: " + moved);
            helper.succeed();
        });
    }

    private static void assertNoFloodLeft(GameTestHelper helper) {
        for (int x = -6; x <= 6; x++) {
            for (int z = -6; z <= 6; z++) {
                for (int y = 1; y <= 4; y++) {
                    helper.assertTrue(!(helper.getBlockState(CENTER.offset(x, y, z)).getBlock()
                            instanceof com.naturaldisasters.block.AbstractFloodBlock), "flood block left behind");
                }
            }
        }
    }

    @GameTest(template = "naturaldisasters:empty", skyAccess = true, batch = "climate", timeoutTicks = 100)
    public static void hemisphereAndEnso(GameTestHelper helper) {
        cleanup(helper);
        ServerLevel level = helper.getLevel();
        DisasterData data = DisasterData.get(level);
        boolean wasSouth = data.southern;
        data.southern = true;
        TornadoEntity south = spawn(helper, TornadoVariant.CLASSIC, 2f);
        data.southern = false;
        TornadoEntity north = spawn(helper, TornadoVariant.CLASSIC, 2f);
        float southDir = south.spinDirection(), northDir = north.spinDirection();

        long day = DisasterData.day(level);
        data.enso.start(level, com.naturaldisasters.weather.Enso.Phase.LA_NINA, day - 40, 6, level.random);
        float strength = data.enso.strength(day);
        float northTornadoes = data.enso.supercellFactor(strength, false), southTornadoes = data.enso.supercellFactor(strength, true);
        data.enso.start(level, com.naturaldisasters.weather.Enso.Phase.NEUTRAL, day, 1, level.random);
        data.southern = wasSouth;
        cleanup(helper);

        helper.assertTrue(southDir < 0 && northDir > 0, "rotation should be clockwise in the south: " + southDir + " / " + northDir);
        helper.assertTrue(strength > 0, "La Niña has no strength");
        helper.assertTrue(northTornadoes > 1 && southTornadoes < 1, "La Niña should favour tornadoes in the north only");
        helper.succeed();
    }

    @GameTest(template = "naturaldisasters:empty", skyAccess = true, batch = "tsunami", timeoutTicks = 900)
    public static void tsunamiFloodsLandAndRecedes(GameTestHelper helper) {
        cleanup(helper);
        ServerLevel level = helper.getLevel();
        DisasterData data = DisasterData.get(level);
        data.flood.floods.clear();
        data.tsunamis.clear();
        // its own flat "beach" so leftovers from other tests can't stop the wave
        for (int x = -18; x <= 8; x++) {
            for (int z = -6; z <= 6; z++) helper.setBlock(CENTER.offset(x, 0, z), Blocks.SANDSTONE); // sand would fall
        }
        BlockPos abs = helper.absolutePos(CENTER);
        int ground = abs.getY();
        // an item can't wander out of the wave's path the way a mob can (and a no-AI mob ignores velocity)
        var item = helper.spawnItem(net.minecraft.world.item.Items.DIRT, CENTER.above());
        double itemStart = item.getX();
        // wave starts 15 blocks west of the item heading east, "sea level" at the beach
        data.tsunamis.add(com.naturaldisasters.disaster.Tsunami.create(data.newId(), abs.getX() - 15, abs.getZ(), 1, 0, 40, 8, ground));
        final boolean[] flooded = {false};
        helper.onEachTick(() -> {
            if (flooded[0]) return;
            for (int x = -20; x <= 20 && !flooded[0]; x++) {
                for (int z = -20; z <= 20 && !flooded[0]; z++) {
                    var st = level.getBlockState(abs.offset(x, ground + 1 - abs.getY(), z));
                    if (st.getBlock() instanceof com.naturaldisasters.block.AbstractFloodBlock) flooded[0] = true;
                }
            }
        });
        helper.runAfterDelay(120, () -> {
            boolean pushed = !item.isAlive() || item.getX() > itemStart + 3;
            helper.assertTrue(flooded[0], "tsunami did not flood the land");
            helper.assertTrue(pushed, "wave did not carry the item inland");
            data.tsunamis.clear();
            data.flood.drainAll();
            helper.succeedWhen(() -> helper.assertTrue(data.flood.floods.isEmpty(), "tsunami flood still draining"));
        });
    }

    @GameTest(template = "naturaldisasters:empty", skyAccess = true, batch = "reinforced", timeoutTicks = 260)
    public static void reinforcedBlocksSurviveViolentTornado(GameTestHelper helper) {
        cleanup(helper);
        Block reinforced = com.naturaldisasters.registry.ModRegistry.REINFORCED_PLANKS.get();
        floor(helper, reinforced, 6);
        spawn(helper, TornadoVariant.CLASSIC, 5.5f);
        helper.runAfterDelay(200, () -> {
            int gone = 0;
            for (int x = -6; x <= 6; x++) {
                for (int z = -6; z <= 6; z++) {
                    if (!helper.getBlockState(CENTER.offset(x, 0, z)).is(reinforced)) gone++;
                }
            }
            cleanup(helper);
            helper.assertTrue(gone == 0, "EF5 tornado removed " + gone + " reinforced blocks");
            helper.succeed();
        });
    }

    @GameTest(template = "naturaldisasters:empty", skyAccess = true, batch = "shelter", timeoutTicks = 260)
    public static void mobsInsideClosedShelterAreNotLifted(GameTestHelper helper) {
        cleanup(helper);
        Block wall = com.naturaldisasters.registry.ModRegistry.REINFORCED_CONCRETE.get();
        floor(helper, Blocks.STONE, 7);
        // closed reinforced room: shell from (2,0,-2) to (6,4,2), air inside
        for (int x = 2; x <= 6; x++) {
            for (int y = 0; y <= 4; y++) {
                for (int z = -2; z <= 2; z++) {
                    boolean shell = x == 2 || x == 6 || y == 0 || y == 4 || z == -2 || z == 2;
                    helper.setBlock(CENTER.offset(x, y, z), shell ? wall : Blocks.AIR);
                }
            }
        }
        Pig inside = helper.spawn(EntityType.PIG, CENTER.offset(4, 1, 0));
        Pig outside = helper.spawn(EntityType.PIG, CENTER.offset(-4, 1, 0));
        double insideY = inside.getY(), outsideY = outside.getY();
        float insideHealth = inside.getHealth();
        TornadoEntity t = spawn(helper, TornadoVariant.CLASSIC, 5.5f);
        t.skipFormation();
        BlockPos abs = helper.absolutePos(CENTER);
        final boolean[] state = {false, false}; // inside lifted, outside lifted
        helper.onEachTick(() -> {
            if (t.isAlive()) t.setPos(abs.getX() + 0.5, t.getY(), abs.getZ() + 0.5);
            if (inside.isAlive() && inside.getY() > insideY + 0.6) state[0] = true;
            if (outside.isAlive() && outside.getY() > outsideY + 2) state[1] = true;
        });
        helper.runAfterDelay(200, () -> {
            boolean insideOk = inside.isAlive() && inside.getHealth() >= insideHealth;
            boolean outsideHit = state[1] || !outside.isAlive();
            cleanup(helper);
            helper.assertFalse(state[0], "pig inside the closed shelter was lifted");
            helper.assertTrue(insideOk, "pig inside the closed shelter was hurt");
            helper.assertTrue(outsideHit, "pig out in the open was never lifted");
            helper.succeed();
        });
    }

    @GameTest(template = "naturaldisasters:empty", skyAccess = true, batch = "instruments", timeoutTicks = 200)
    public static void anemometerMeasuresTornadoWind(GameTestHelper helper) {
        cleanup(helper);
        BlockPos at = CENTER.above().east(6);
        helper.setBlock(at, com.naturaldisasters.registry.ModRegistry.ANEMOMETER.get());
        float calm = com.naturaldisasters.weather.LocalWeather.wind(helper.getLevel(), helper.absolutePos(at)).kmh();
        TornadoEntity t = spawn(helper, TornadoVariant.CLASSIC, 3.5f);
        t.skipFormation();
        BlockPos abs = helper.absolutePos(CENTER);
        helper.onEachTick(() -> { if (t.isAlive()) t.setPos(abs.getX() + 0.5, t.getY(), abs.getZ() + 0.5); }); // keep it next to the anemometer
        helper.runAfterDelay(60, () -> {
            int power = helper.getBlockState(at).getValue(com.naturaldisasters.block.AnemometerBlock.WIND);
            cleanup(helper);
            helper.assertTrue(calm < 60, "calm wind read " + calm + " km/h");
            helper.assertTrue(power >= 5, "anemometer next to an EF3 only read power " + power);
            helper.succeed();
        });
    }

    @GameTest(template = "naturaldisasters:empty", skyAccess = true, batch = "touchdown", timeoutTicks = 460)
    public static void funnelLowersAndMeetsTheDebrisWhirl(GameTestHelper helper) {
        cleanup(helper);
        floor(helper, Blocks.GRASS_BLOCK, 6);
        TornadoEntity t = spawn(helper, TornadoVariant.CLASSIC, 3.5f);
        final float[] early = new float[2];
        // keep it inside the test area: entities stop ticking once they drift out of the loaded test chunks
        BlockPos abs = helper.absolutePos(CENTER);
        helper.onEachTick(() -> t.setPos(abs.getX() + 0.5, t.getY(), abs.getZ() + 0.5));
        helper.runAfterDelay(40, () -> {
            early[0] = t.funnelBottom();
            early[1] = t.whirlTop();
        });
        helper.runAfterDelay(TornadoEntity.FORM_TICKS + 20, () -> {
            // it may have turned into a firenado over leftover lava from another test: look at whatever is there now
            TornadoEntity now = t.isAlive() || tornadoesNear(helper, 80).isEmpty() ? t : tornadoesNear(helper, 80).get(0);
            float formation = now.getFormation(), bottom = now.funnelBottom(), whirl = now.whirlTop();
            cleanup(helper);
            helper.assertTrue(early[0] > 0.8f, "funnel was already low after 2 s: " + early[0]);
            helper.assertTrue(early[1] < 0.1f, "debris whirl was already high after 2 s: " + early[1]);
            helper.assertTrue(formation >= 1f, "tornado still forming: " + formation);
            helper.assertTrue(bottom == 0f && whirl > 0.2f, "funnel did not reach the ground: bottom " + bottom + ", whirl " + whirl);
            helper.succeed();
        });
    }

    @GameTest(template = "naturaldisasters:empty", skyAccess = true, batch = "ordered_tornado", timeoutTicks = 300)
    public static void orderedTornadoComesOutOfTheWallCloud(GameTestHelper helper) {
        cleanup(helper);
        floor(helper, Blocks.GRASS_BLOCK, 6);
        ServerLevel level = helper.getLevel();
        DisasterData data = DisasterData.get(level);
        BlockPos abs = helper.absolutePos(CENTER);
        StormSystem s = WeatherEngine.startTornadoStorm(level, data, abs.getX(), abs.getZ(), TornadoVariant.WEDGE, null, 4.5f,
                abs.getX() + 50, abs.getZ());
        helper.assertTrue(s.stage == com.naturaldisasters.weather.StormStage.WALL_CLOUD, "ordered storm starts at " + s.stage);
        s.scriptTicks = WeatherEngine.SCRIPT_WALL_CLOUD - 20; // skip most of the wait
        final boolean[] warned = {false};
        helper.onEachTick(() -> {
            if (s.stage == com.naturaldisasters.weather.StormStage.TORNADO_WARNING) warned[0] = true;
            if (warned[0] && s.tornado == null && s.scriptTicks < WeatherEngine.SCRIPT_WALL_CLOUD + WeatherEngine.SCRIPT_WARNING - 40) {
                s.scriptTicks = WeatherEngine.SCRIPT_WALL_CLOUD + WeatherEngine.SCRIPT_WARNING - 40;
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(warned[0], "no tornado warning yet");
            helper.assertTrue(s.tornado != null, "no touchdown yet");
            var t = level.getEntity(s.tornado);
            boolean ok = t instanceof TornadoEntity te && te.getVariant() == TornadoVariant.WEDGE && te.getCategory() == 4;
            cleanup(helper);
            helper.assertTrue(ok, "wrong tornado: " + t);
        });
    }

    @GameTest(template = "naturaldisasters:empty", skyAccess = true, batch = "machine", timeoutTicks = 100)
    public static void machineSummonsDisasters(GameTestHelper helper) {
        cleanup(helper);
        ServerLevel level = helper.getLevel();
        DisasterData data = DisasterData.get(level);
        data.volcanoesList.clear();
        BlockPos abs = helper.absolutePos(CENTER);
        var quakeKind = com.naturaldisasters.machine.DisasterMachine.Kind.EARTHQUAKE;
        var ok = com.naturaldisasters.machine.DisasterMachine.run(level, abs, quakeKind, 0, 45, 20);
        boolean quake = !data.earthquakes.isEmpty() && Math.abs(data.earthquakes.get(0).magnitude - 4.5f) < 0.01f;
        var noVolcano = com.naturaldisasters.machine.DisasterMachine.run(level, abs,
                com.naturaldisasters.machine.DisasterMachine.Kind.VOLCANO, 0, 0, 0);
        int storms = data.storms.size();
        com.naturaldisasters.machine.DisasterMachine.run(level, abs, com.naturaldisasters.machine.DisasterMachine.Kind.STORM, 2, 0, 500);
        StormSystem rain = data.storms.size() > storms ? data.storms.get(data.storms.size() - 1) : null;
        boolean incoming = rain != null && Math.sqrt(rain.distanceSqr(abs.getX(), abs.getZ())) > 450
                && (rain.vx * (abs.getX() - rain.x) + rain.vz * (abs.getZ() - rain.z)) > 0;
        cleanup(helper);
        helper.assertTrue(ok != null && ok.getStyle().getColor() == null, "earthquake failed: " + ok);
        helper.assertTrue(quake, "no M4.5 earthquake");
        helper.assertTrue(noVolcano != null && noVolcano.getStyle().getColor() != null, "volcano erupted without a volcano");
        helper.assertTrue(incoming, "storm does not come from far away towards the machine");
        helper.succeed();
    }
}
