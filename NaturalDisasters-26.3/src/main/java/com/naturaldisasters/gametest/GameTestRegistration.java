package com.naturaldisasters.gametest;

import com.naturaldisasters.NaturalDisasters;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;
import java.util.function.Consumer;

/**
 * Registers {@link DisasterGameTests}. Every test gets its own environment, so each one runs in a batch of its own:
 * the tests share the dimension's weather data and must not run at the same time.
 */
public final class GameTestRegistration {
    private static final DeferredRegister<Consumer<GameTestHelper>> FUNCTIONS = DeferredRegister.create(Registries.TEST_FUNCTION, NaturalDisasters.MODID);
    private static final Identifier STRUCTURE = NaturalDisasters.id("empty");

    private record Test(String name, Consumer<GameTestHelper> function, int maxTicks) {}

    private static final List<Test> TESTS = List.of(
            new Test("tornado_lifts_blocks_and_mobs", DisasterGameTests::tornadoLiftsBlocksAndMobs, 260),
            new Test("weak_tornado_only_scratches_stone", DisasterGameTests::weakTornadoOnlyScratchesStone, 200),
            new Test("tornado_over_lava_becomes_firenado", DisasterGameTests::tornadoOverLavaBecomesFirenado, 200),
            new Test("multivortex_and_waterspout_tick", DisasterGameTests::multivortexAndWaterspoutTick, 200),
            new Test("earthquake_runs_to_completion", DisasterGameTests::earthquakeRunsToCompletion, 500),
            new Test("supercell_touches_down", DisasterGameTests::supercellTouchesDown, 400),
            new Test("new_variants_spawn_and_tick", DisasterGameTests::newVariantsSpawnAndTick, 200),
            new Test("flood_fills_basin_and_drains_cleanly", DisasterGameTests::floodFillsBasinAndDrainsCleanly, 400),
            new Test("flood_on_flat_ground_stays_shallow", DisasterGameTests::floodOnFlatGroundStaysShallow, 400),
            new Test("flood_rises_from_player_height", DisasterGameTests::floodRisesFromPlayerHeight, 700),
            new Test("tornado_scours_grass_into_dirt", DisasterGameTests::tornadoScoursGrassIntoDirt, 300),
            new Test("forced_weather_controls_rain_and_thunder", DisasterGameTests::forcedWeatherControlsRainAndThunder, 200),
            new Test("light_realism_breaks_blocks_without_flying_debris", DisasterGameTests::lightRealismBreaksBlocksWithoutFlyingDebris, 200),
            new Test("firenado_keeps_its_shape", DisasterGameTests::firenadoKeepsItsShape, 200),
            new Test("flood_covers_plants", DisasterGameTests::floodCoversPlants, 200),
            new Test("hurricane_wind_pushes_and_weakens_over_land", DisasterGameTests::hurricaneWindPushesAndWeakensOverLand, 200),
            new Test("volcano_forms_erupts_and_cools", DisasterGameTests::volcanoFormsEruptsAndCools, 3000),
            new Test("hemisphere_and_enso", DisasterGameTests::hemisphereAndEnso, 100),
            new Test("tsunami_floods_land_and_recedes", DisasterGameTests::tsunamiFloodsLandAndRecedes, 900),
            new Test("reinforced_blocks_survive_violent_tornado", DisasterGameTests::reinforcedBlocksSurviveViolentTornado, 260),
            new Test("anemometer_measures_tornado_wind", DisasterGameTests::anemometerMeasuresTornadoWind, 200),
            new Test("flood_gets_into_houses_but_not_past_sandbags", DisasterGameTests::floodGetsIntoHousesButNotPastSandbags, 420),
            new Test("cold_front_moves_cools_and_rains", DisasterGameTests::coldFrontMovesCoolsAndRains, 200),
            new Test("funnel_lowers_and_meets_the_debris_whirl", DisasterGameTests::funnelLowersAndMeetsTheDebrisWhirl, 460),
            new Test("ordered_tornado_comes_out_of_the_wall_cloud", DisasterGameTests::orderedTornadoComesOutOfTheWallCloud, 300),
            new Test("machine_summons_disasters", DisasterGameTests::machineSummonsDisasters, 100),
            new Test("mobs_inside_closed_shelter_are_not_lifted", DisasterGameTests::mobsInsideClosedShelterAreNotLifted, 260)
    );

    static {
        for (Test t : TESTS) FUNCTIONS.register(t.name(), () -> t.function());
    }

    private GameTestRegistration() {}

    public static void register(IEventBus modBus) {
        FUNCTIONS.register(modBus);
        modBus.addListener(GameTestRegistration::onRegisterTests);
    }

    private static void onRegisterTests(RegisterGameTestsEvent event) {
        for (Test t : TESTS) {
            Identifier id = NaturalDisasters.id(t.name());
            Holder<TestEnvironmentDefinition<?>> environment = event.registerEnvironment(id,
                    new TestEnvironmentDefinition.AllOf(List.of()));
            TestData<Holder<TestEnvironmentDefinition<?>>> data = new TestData<>(environment, Level.OVERWORLD, STRUCTURE,
                    t.maxTicks(), 0, true, Rotation.NONE, false, 1, 1, true, 8);
            event.registerTest(id, new FunctionGameTestInstance(ResourceKey.create(Registries.TEST_FUNCTION, id), data));
        }
    }
}
