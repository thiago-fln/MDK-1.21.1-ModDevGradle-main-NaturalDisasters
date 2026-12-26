package com.naturaldisasters.registry;

import com.naturaldisasters.NaturalDisasters;
import com.naturaldisasters.block.AnemometerBlock;
import com.naturaldisasters.block.AnemometerBlockEntity;
import com.naturaldisasters.block.BarometerBlock;
import com.naturaldisasters.block.DisasterMachineBlock;
import com.naturaldisasters.block.FloodBlock;
import com.naturaldisasters.block.FloodFillerBlock;
import com.naturaldisasters.block.RadarBlock;
import com.naturaldisasters.block.SandLayerBlock;
import com.naturaldisasters.block.SirenBlock;
import com.naturaldisasters.block.SirenBlockEntity;
import com.naturaldisasters.effect.SandBlindnessEffect;
import com.naturaldisasters.entity.ElRenoEntity;
import com.naturaldisasters.entity.FirenadoEntity;
import com.naturaldisasters.entity.LandspoutEntity;
import com.naturaldisasters.entity.MultivortexEntity;
import com.naturaldisasters.entity.RopeTornadoEntity;
import com.naturaldisasters.entity.TornadoEntity;
import com.naturaldisasters.entity.WaterspoutEntity;
import com.naturaldisasters.entity.WedgeTornadoEntity;
import com.naturaldisasters.menu.RadarMenu;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.DoubleHighBlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.GlassBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

import java.util.function.Function;

import static com.naturaldisasters.NaturalDisasters.MODID;

public final class ModRegistry {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, MODID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MODID);
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, MODID);
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, MODID);
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, MODID);
    public static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(Registries.PARTICLE_TYPE, MODID);
    public static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, MODID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);

    // ------------------------------------------------------------------ blocks
    public static final RegistryObject<RadarBlock> WEATHER_RADAR = block("weather_radar", RadarBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.5f, 6f).sound(SoundType.METAL)
                    .requiresCorrectToolForDrops().lightLevel(s -> 6));
    public static final RegistryObject<SirenBlock> TORNADO_SIREN = block("tornado_siren", SirenBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_YELLOW).strength(3.5f, 6f).sound(SoundType.METAL)
                    .requiresCorrectToolForDrops()
                    .lightLevel(s -> s.getValue(SirenBlock.ACTIVE) ? 10 : 0));
    public static final RegistryObject<SandLayerBlock> SAND_LAYER = block("sand_layer", SandLayerBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.SAND).replaceable().forceSolidOff().strength(0.2f)
                    .sound(SoundType.SAND).pushReaction(PushReaction.DESTROY)
                    .isViewBlocking((state, level, pos) -> state.getValue(SandLayerBlock.LAYERS) >= 8));

    public static final RegistryObject<FloodBlock> FLOOD_BLOCK = block("flood_block", FloodBlock::new, floodProperties());
    public static final RegistryObject<FloodFillerBlock> FLOOD_FILLER = block("flood_filler", FloodFillerBlock::new, floodProperties());

    private static BlockBehaviour.Properties floodProperties() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.WATER).strength(-1f, 3600000f).noLootTable().noOcclusion()
                .noCollission().forceSolidOff().pushReaction(PushReaction.BLOCK).sound(SoundType.WET_GRASS)
                .isValidSpawn((s, l, p, e) -> false).isRedstoneConductor((s, l, p) -> false)
                .isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false);
    }

    public static final RegistryObject<DisasterMachineBlock> DISASTER_MACHINE = block("disasters_machine", DisasterMachineBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(5f, 1200f).sound(SoundType.METAL)
                    .requiresCorrectToolForDrops().noOcclusion().lightLevel(s -> 4)
                    .isRedstoneConductor((s, l, p) -> false).isViewBlocking((s, l, p) -> false));

    public static final RegistryObject<BlockItem> WEATHER_RADAR_ITEM = blockItem(WEATHER_RADAR);
    public static final RegistryObject<BlockItem> DISASTER_MACHINE_ITEM = blockItem(DISASTER_MACHINE);
    public static final RegistryObject<BlockItem> TORNADO_SIREN_ITEM = blockItem(TORNADO_SIREN);
    public static final RegistryObject<BlockItem> SAND_LAYER_ITEM = blockItem(SAND_LAYER);

    public static final RegistryObject<BlockEntityType<SirenBlockEntity>> SIREN_BE = BLOCK_ENTITIES.register("tornado_siren",
            () -> BlockEntityType.Builder.of(SirenBlockEntity::new, TORNADO_SIREN.get()).build(null));

    // ------------------------------------------------------------------ weather instruments
    public static final RegistryObject<AnemometerBlock> ANEMOMETER = block("anemometer", AnemometerBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2f, 6f).sound(SoundType.METAL).noOcclusion());
    public static final RegistryObject<BarometerBlock> BAROMETER = block("barometer", BarometerBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2f, 3f).sound(SoundType.WOOD));
    public static final RegistryObject<BlockItem> ANEMOMETER_ITEM = blockItem(ANEMOMETER);
    public static final RegistryObject<BlockItem> BAROMETER_ITEM = blockItem(BAROMETER);
    public static final RegistryObject<BlockEntityType<AnemometerBlockEntity>> ANEMOMETER_BE = BLOCK_ENTITIES.register("anemometer",
            () -> BlockEntityType.Builder.of(AnemometerBlockEntity::new, ANEMOMETER.get()).build(null));

    // ------------------------------------------------------------------ protection: sandbags and reinforced blocks
    public static final RegistryObject<Block> SANDBAGS = simpleBlock("sandbags",
            BlockBehaviour.Properties.of().mapColor(MapColor.SAND).strength(1.5f, 6f).sound(SoundType.WOOL));
    public static final RegistryObject<Block> REINFORCED_CONCRETE = reinforced("reinforced_concrete", MapColor.COLOR_GRAY, SoundType.STONE);
    public static final RegistryObject<Block> REINFORCED_STONE_BRICKS = reinforced("reinforced_stone_bricks", MapColor.STONE, SoundType.STONE);
    public static final RegistryObject<Block> REINFORCED_BRICKS = reinforced("reinforced_bricks", MapColor.COLOR_RED, SoundType.STONE);
    public static final RegistryObject<Block> REINFORCED_PLANKS = reinforced("reinforced_planks", MapColor.WOOD, SoundType.WOOD);
    public static final RegistryObject<GlassBlock> REINFORCED_GLASS = block("reinforced_glass", GlassBlock::new,
            reinforcedProperties(MapColor.NONE, SoundType.GLASS).noOcclusion().isValidSpawn((s, l, p, e) -> false)
                    .isRedstoneConductor((s, l, p) -> false).isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false));

    /** Steel used by the storm shelter door and hatch: opens by hand, sounds like iron. */
    public static final BlockSetType STORM_STEEL = BlockSetType.register(new BlockSetType("naturaldisasters_storm_steel", true, SoundType.METAL, SoundEvents.IRON_DOOR_CLOSE, SoundEvents.IRON_DOOR_OPEN,
            SoundEvents.IRON_TRAPDOOR_CLOSE, SoundEvents.IRON_TRAPDOOR_OPEN, SoundEvents.METAL_PRESSURE_PLATE_CLICK_OFF,
            SoundEvents.METAL_PRESSURE_PLATE_CLICK_ON, SoundEvents.STONE_BUTTON_CLICK_OFF, SoundEvents.STONE_BUTTON_CLICK_ON));
    public static final RegistryObject<DoorBlock> STORM_DOOR = block("storm_door", p -> new DoorBlock(p, STORM_STEEL),
            reinforcedProperties(MapColor.METAL, SoundType.METAL).noOcclusion().pushReaction(PushReaction.BLOCK));
    public static final RegistryObject<TrapDoorBlock> STORM_HATCH = block("storm_hatch", p -> new TrapDoorBlock(p, STORM_STEEL),
            reinforcedProperties(MapColor.METAL, SoundType.METAL).noOcclusion().isValidSpawn((s, l, p, e) -> false));

    public static final RegistryObject<BlockItem> SANDBAGS_ITEM = blockItem(SANDBAGS);
    public static final RegistryObject<BlockItem> REINFORCED_CONCRETE_ITEM = blockItem(REINFORCED_CONCRETE);
    public static final RegistryObject<BlockItem> REINFORCED_STONE_BRICKS_ITEM = blockItem(REINFORCED_STONE_BRICKS);
    public static final RegistryObject<BlockItem> REINFORCED_BRICKS_ITEM = blockItem(REINFORCED_BRICKS);
    public static final RegistryObject<BlockItem> REINFORCED_PLANKS_ITEM = blockItem(REINFORCED_PLANKS);
    public static final RegistryObject<BlockItem> REINFORCED_GLASS_ITEM = blockItem(REINFORCED_GLASS);
    public static final RegistryObject<DoubleHighBlockItem> STORM_DOOR_ITEM = ITEMS.register("storm_door",
            () -> new DoubleHighBlockItem(STORM_DOOR.get(), new Item.Properties()));
    public static final RegistryObject<BlockItem> STORM_HATCH_ITEM = blockItem(STORM_HATCH);

    /** Reinforced blocks: as hard to mine as obsidian-ish and immune to every disaster (see {@link ModTags#DISASTER_PROOF}). */
    private static BlockBehaviour.Properties reinforcedProperties(MapColor color, SoundType sound) {
        return BlockBehaviour.Properties.of().mapColor(color).strength(12f, 1200f).sound(sound).requiresCorrectToolForDrops();
    }

    private static RegistryObject<Block> reinforced(String name, MapColor color, SoundType sound) {
        return simpleBlock(name, reinforcedProperties(color, sound));
    }

    // ------------------------------------------------------------------ entities
    public static final RegistryObject<EntityType<TornadoEntity>> TORNADO = ENTITIES.register("tornado",
            () -> EntityType.Builder.<TornadoEntity>of(TornadoEntity::new, MobCategory.MISC)
                    .sized(4f, 10f).clientTrackingRange(32).updateInterval(2).fireImmune().build(MODID + ":tornado"));
    public static final RegistryObject<EntityType<MultivortexEntity>> MULTIVORTEX = ENTITIES.register("multivortex",
            () -> EntityType.Builder.<MultivortexEntity>of(MultivortexEntity::new, MobCategory.MISC)
                    .sized(4f, 10f).clientTrackingRange(32).updateInterval(2).fireImmune().build(MODID + ":multivortex"));
    public static final RegistryObject<EntityType<FirenadoEntity>> FIRENADO = ENTITIES.register("firenado",
            () -> EntityType.Builder.<FirenadoEntity>of(FirenadoEntity::new, MobCategory.MISC)
                    .sized(4f, 10f).clientTrackingRange(32).updateInterval(2).fireImmune().build(MODID + ":firenado"));
    public static final RegistryObject<EntityType<WaterspoutEntity>> WATERSPOUT = ENTITIES.register("waterspout",
            () -> EntityType.Builder.<WaterspoutEntity>of(WaterspoutEntity::new, MobCategory.MISC)
                    .sized(4f, 10f).clientTrackingRange(32).updateInterval(2).fireImmune().build(MODID + ":waterspout"));

    public static final RegistryObject<EntityType<RopeTornadoEntity>> ROPE = tornadoType("rope_tornado", RopeTornadoEntity::new);
    public static final RegistryObject<EntityType<WedgeTornadoEntity>> WEDGE = tornadoType("wedge_tornado", WedgeTornadoEntity::new);
    public static final RegistryObject<EntityType<LandspoutEntity>> LANDSPOUT = tornadoType("landspout", LandspoutEntity::new);
    public static final RegistryObject<EntityType<ElRenoEntity>> EL_RENO = tornadoType("el_reno", ElRenoEntity::new);

    private static <T extends TornadoEntity> RegistryObject<EntityType<T>> tornadoType(String name, EntityType.EntityFactory<T> factory) {
        return ENTITIES.register(name, () -> EntityType.Builder.of(factory, MobCategory.MISC)
                .sized(4f, 10f).clientTrackingRange(32).updateInterval(2).fireImmune().build(MODID + ":" + name));
    }

    // ------------------------------------------------------------------ menus
    public static final RegistryObject<MenuType<RadarMenu>> RADAR_MENU = MENUS.register("weather_radar",
            () -> IForgeMenuType.create((id, inv, buf) -> new RadarMenu(id, inv, buf.readBlockPos())));

    // ------------------------------------------------------------------ sounds
    public static final RegistryObject<SoundEvent> TORNADO_ROAR = sound("tornado_roar");
    public static final RegistryObject<SoundEvent> TORNADO_SIREN_SOUND = sound("tornado_siren");
    public static final RegistryObject<SoundEvent> EARTHQUAKE_RUMBLE = sound("earthquake_rumble");
    public static final RegistryObject<SoundEvent> SANDSTORM_WIND = sound("sandstorm_wind");
    public static final RegistryObject<SoundEvent> WEATHER_ALERT = sound("weather_alert");
    public static final RegistryObject<SoundEvent> TSUNAMI_ROAR = sound("tsunami_roar");
    public static final RegistryObject<SoundEvent> HURRICANE_WIND = sound("hurricane_wind");

    private static RegistryObject<SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(NaturalDisasters.id(name)));
    }

    // ------------------------------------------------------------------ particles (sprites only; spawned client side)
    public static final RegistryObject<SimpleParticleType> FUNNEL_DUST = PARTICLES.register("funnel_dust", () -> new SimpleParticleType(true));
    public static final RegistryObject<SimpleParticleType> FUNNEL_DEBRIS = PARTICLES.register("funnel_debris", () -> new SimpleParticleType(true));
    public static final RegistryObject<SimpleParticleType> FUNNEL_FLAME = PARTICLES.register("funnel_flame", () -> new SimpleParticleType(true));
    public static final RegistryObject<SimpleParticleType> FUNNEL_SPRAY = PARTICLES.register("funnel_spray", () -> new SimpleParticleType(true));
    public static final RegistryObject<SimpleParticleType> SAND_GUST = PARTICLES.register("sand_gust", () -> new SimpleParticleType(false));

    // ------------------------------------------------------------------ effects
    public static final RegistryObject<MobEffect> SAND_BLINDNESS = EFFECTS.register("sand_blindness",
            () -> new SandBlindnessEffect().addAttributeModifier(Attributes.MOVEMENT_SPEED,
                    "5f8a0b1e-7c3d-4e21-9a6f-2b4c8d1e0f37", -0.15, AttributeModifier.Operation.MULTIPLY_TOTAL));

    // ------------------------------------------------------------------ creative tab
    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.naturaldisasters"))
            .withTabsBefore(CreativeModeTabs.SPAWN_EGGS)
            .icon(() -> WEATHER_RADAR_ITEM.get().getDefaultInstance())
            .displayItems((params, output) -> {
                output.accept(WEATHER_RADAR_ITEM.get());
                output.accept(DISASTER_MACHINE_ITEM.get());
                output.accept(TORNADO_SIREN_ITEM.get());
                output.accept(SAND_LAYER_ITEM.get());
                output.accept(ANEMOMETER_ITEM.get());
                output.accept(BAROMETER_ITEM.get());
                output.accept(SANDBAGS_ITEM.get());
                output.accept(REINFORCED_CONCRETE_ITEM.get());
                output.accept(REINFORCED_STONE_BRICKS_ITEM.get());
                output.accept(REINFORCED_BRICKS_ITEM.get());
                output.accept(REINFORCED_PLANKS_ITEM.get());
                output.accept(REINFORCED_GLASS_ITEM.get());
                output.accept(STORM_DOOR_ITEM.get());
                output.accept(STORM_HATCH_ITEM.get());
            }).build());

    private static <B extends Block> RegistryObject<B> block(String name, Function<BlockBehaviour.Properties, B> factory, BlockBehaviour.Properties props) {
        return BLOCKS.register(name, () -> factory.apply(props));
    }

    private static RegistryObject<Block> simpleBlock(String name, BlockBehaviour.Properties props) {
        return BLOCKS.register(name, () -> new Block(props));
    }

    private static RegistryObject<BlockItem> blockItem(RegistryObject<? extends Block> block) {
        return ITEMS.register(block.getId().getPath(), () -> new BlockItem(block.get(), new Item.Properties()));
    }

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        BLOCK_ENTITIES.register(bus);
        ENTITIES.register(bus);
        MENUS.register(bus);
        SOUNDS.register(bus);
        PARTICLES.register(bus);
        EFFECTS.register(bus);
        TABS.register(bus);
    }

    private ModRegistry() {}
}
