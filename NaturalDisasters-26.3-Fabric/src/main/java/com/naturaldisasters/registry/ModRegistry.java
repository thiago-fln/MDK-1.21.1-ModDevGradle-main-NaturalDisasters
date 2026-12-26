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
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;

import java.util.function.Function;
import java.util.function.Supplier;

import static com.naturaldisasters.NaturalDisasters.MODID;

public final class ModRegistry {

    // ------------------------------------------------------------------ blocks
    public static final Entry<RadarBlock> WEATHER_RADAR = block("weather_radar", RadarBlock::new,
            () -> BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.5f, 6f).sound(SoundType.METAL)
                    .requiresCorrectToolForDrops().lightLevel(s -> 6));
    public static final Entry<SirenBlock> TORNADO_SIREN = block("tornado_siren", SirenBlock::new,
            () -> BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_YELLOW).strength(3.5f, 6f).sound(SoundType.METAL)
                    .requiresCorrectToolForDrops()
                    .lightLevel(s -> s.getValue(SirenBlock.ACTIVE) ? 10 : 0));
    public static final Entry<SandLayerBlock> SAND_LAYER = block("sand_layer", SandLayerBlock::new,
            () -> BlockBehaviour.Properties.of().mapColor(MapColor.SAND).replaceable().forceSolidOff().strength(0.2f)
                    .sound(SoundType.SAND).pushReaction(PushReaction.POPPED)
                    .isViewBlocking((state, level, pos, aabb) -> state.getValue(SandLayerBlock.LAYERS) >= 8));

    public static final Entry<FloodBlock> FLOOD_BLOCK = block("flood_block", FloodBlock::new, ModRegistry::floodProperties);
    public static final Entry<FloodFillerBlock> FLOOD_FILLER = block("flood_filler", FloodFillerBlock::new, ModRegistry::floodProperties);

    private static BlockBehaviour.Properties floodProperties() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.WATER).strength(-1f, 3600000f).noLootTable().noOcclusion()
                .noCollision().forceSolidOff().pushReaction(PushReaction.IMMOVEABLE).sound(SoundType.WET_GRASS)
                .isValidSpawn((s, l, p, e) -> false).isRedstoneConductor((s, l, p) -> false)
                .isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p, a) -> false);
    }

    public static final Entry<DisasterMachineBlock> DISASTER_MACHINE = block("disasters_machine", DisasterMachineBlock::new,
            () -> BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(5f, 1200f).sound(SoundType.METAL)
                    .requiresCorrectToolForDrops().noOcclusion().lightLevel(s -> 4)
                    .isRedstoneConductor((s, l, p) -> false).isViewBlocking((s, l, p, a) -> false));

    public static final Entry<BlockItem> WEATHER_RADAR_ITEM = blockItem(WEATHER_RADAR);
    public static final Entry<BlockItem> DISASTER_MACHINE_ITEM = blockItem(DISASTER_MACHINE);
    public static final Entry<BlockItem> TORNADO_SIREN_ITEM = blockItem(TORNADO_SIREN);
    public static final Entry<BlockItem> SAND_LAYER_ITEM = blockItem(SAND_LAYER);

    public static final Entry<BlockEntityType<SirenBlockEntity>> SIREN_BE = reg(BuiltInRegistries.BLOCK_ENTITY_TYPE, "tornado_siren",
            () -> new BlockEntityType<>(SirenBlockEntity::new, java.util.Set.of(TORNADO_SIREN.get())));

    // ------------------------------------------------------------------ weather instruments
    public static final Entry<AnemometerBlock> ANEMOMETER = block("anemometer", AnemometerBlock::new,
            () -> BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2f, 6f).sound(SoundType.METAL).noOcclusion());
    public static final Entry<BarometerBlock> BAROMETER = block("barometer", BarometerBlock::new,
            () -> BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2f, 3f).sound(SoundType.WOOD));
    public static final Entry<BlockItem> ANEMOMETER_ITEM = blockItem(ANEMOMETER);
    public static final Entry<BlockItem> BAROMETER_ITEM = blockItem(BAROMETER);
    public static final Entry<BlockEntityType<AnemometerBlockEntity>> ANEMOMETER_BE = reg(BuiltInRegistries.BLOCK_ENTITY_TYPE, "anemometer",
            () -> new BlockEntityType<>(AnemometerBlockEntity::new, java.util.Set.of(ANEMOMETER.get())));

    // ------------------------------------------------------------------ protection: sandbags and reinforced blocks
    public static final Entry<Block> SANDBAGS = simpleBlock("sandbags",
            () -> BlockBehaviour.Properties.of().mapColor(MapColor.SAND).strength(1.5f, 6f).sound(SoundType.WOOL));
    public static final Entry<Block> REINFORCED_CONCRETE = reinforced("reinforced_concrete", MapColor.COLOR_GRAY, SoundType.STONE);
    public static final Entry<Block> REINFORCED_STONE_BRICKS = reinforced("reinforced_stone_bricks", MapColor.STONE, SoundType.STONE);
    public static final Entry<Block> REINFORCED_BRICKS = reinforced("reinforced_bricks", MapColor.COLOR_RED, SoundType.STONE);
    public static final Entry<Block> REINFORCED_PLANKS = reinforced("reinforced_planks", MapColor.WOOD, SoundType.WOOD);
    public static final Entry<TransparentBlock> REINFORCED_GLASS = block("reinforced_glass", TransparentBlock::new,
            () -> reinforcedProperties(MapColor.NONE, SoundType.GLASS).noOcclusion().isValidSpawn((s, l, p, e) -> false)
                    .isRedstoneConductor((s, l, p) -> false).isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p, a) -> false));

    /** Steel used by the storm shelter door and hatch: opens by hand, sounds like iron. */
    public static final BlockSetType STORM_STEEL = (new BlockSetType("naturaldisasters_storm_steel", true, false, false,
            BlockSetType.PressurePlateSensitivity.MOBS, SoundType.METAL, SoundEvents.IRON_DOOR_CLOSE, SoundEvents.IRON_DOOR_OPEN,
            SoundEvents.IRON_TRAPDOOR_CLOSE, SoundEvents.IRON_TRAPDOOR_OPEN, SoundEvents.METAL_PRESSURE_PLATE_CLICK_OFF,
            SoundEvents.METAL_PRESSURE_PLATE_CLICK_ON, SoundEvents.STONE_BUTTON_CLICK_OFF, SoundEvents.STONE_BUTTON_CLICK_ON));
    public static final Entry<DoorBlock> STORM_DOOR = block("storm_door", p -> new DoorBlock(STORM_STEEL, p),
            () -> reinforcedProperties(MapColor.METAL, SoundType.METAL).noOcclusion().pushReaction(PushReaction.IMMOVEABLE));
    public static final Entry<TrapDoorBlock> STORM_HATCH = block("storm_hatch", p -> new TrapDoorBlock(STORM_STEEL, p),
            () -> reinforcedProperties(MapColor.METAL, SoundType.METAL).noOcclusion().isValidSpawn((s, l, p, e) -> false));

    public static final Entry<BlockItem> SANDBAGS_ITEM = blockItem(SANDBAGS);
    public static final Entry<BlockItem> REINFORCED_CONCRETE_ITEM = blockItem(REINFORCED_CONCRETE);
    public static final Entry<BlockItem> REINFORCED_STONE_BRICKS_ITEM = blockItem(REINFORCED_STONE_BRICKS);
    public static final Entry<BlockItem> REINFORCED_BRICKS_ITEM = blockItem(REINFORCED_BRICKS);
    public static final Entry<BlockItem> REINFORCED_PLANKS_ITEM = blockItem(REINFORCED_PLANKS);
    public static final Entry<BlockItem> REINFORCED_GLASS_ITEM = blockItem(REINFORCED_GLASS);
    public static final Entry<DoubleHighBlockItem> STORM_DOOR_ITEM = item("storm_door", p -> new DoubleHighBlockItem(STORM_DOOR.get(), p.useBlockDescriptionPrefix()));
    public static final Entry<BlockItem> STORM_HATCH_ITEM = blockItem(STORM_HATCH);

    /** Reinforced blocks: as hard to mine as obsidian-ish and immune to every disaster (see {@link ModTags#DISASTER_PROOF}). */
    private static BlockBehaviour.Properties reinforcedProperties(MapColor color, SoundType sound) {
        return BlockBehaviour.Properties.of().mapColor(color).strength(12f, 1200f).sound(sound).requiresCorrectToolForDrops();
    }

    private static Entry<Block> reinforced(String name, MapColor color, SoundType sound) {
        return simpleBlock(name, () -> reinforcedProperties(color, sound));
    }

    // ------------------------------------------------------------------ entities
    public static final Entry<EntityType<TornadoEntity>> TORNADO = reg(BuiltInRegistries.ENTITY_TYPE, "tornado",
            () -> EntityType.Builder.<TornadoEntity>of(TornadoEntity::new, MobCategory.MISC)
                    .sized(4f, 10f).clientTrackingRange(32).updateInterval(2).fireImmune().build(entityKey("tornado")));
    public static final Entry<EntityType<MultivortexEntity>> MULTIVORTEX = reg(BuiltInRegistries.ENTITY_TYPE, "multivortex",
            () -> EntityType.Builder.<MultivortexEntity>of(MultivortexEntity::new, MobCategory.MISC)
                    .sized(4f, 10f).clientTrackingRange(32).updateInterval(2).fireImmune().build(entityKey("multivortex")));
    public static final Entry<EntityType<FirenadoEntity>> FIRENADO = reg(BuiltInRegistries.ENTITY_TYPE, "firenado",
            () -> EntityType.Builder.<FirenadoEntity>of(FirenadoEntity::new, MobCategory.MISC)
                    .sized(4f, 10f).clientTrackingRange(32).updateInterval(2).fireImmune().build(entityKey("firenado")));
    public static final Entry<EntityType<WaterspoutEntity>> WATERSPOUT = reg(BuiltInRegistries.ENTITY_TYPE, "waterspout",
            () -> EntityType.Builder.<WaterspoutEntity>of(WaterspoutEntity::new, MobCategory.MISC)
                    .sized(4f, 10f).clientTrackingRange(32).updateInterval(2).fireImmune().build(entityKey("waterspout")));

    public static final Entry<EntityType<RopeTornadoEntity>> ROPE = tornadoType("rope_tornado", RopeTornadoEntity::new);
    public static final Entry<EntityType<WedgeTornadoEntity>> WEDGE = tornadoType("wedge_tornado", WedgeTornadoEntity::new);
    public static final Entry<EntityType<LandspoutEntity>> LANDSPOUT = tornadoType("landspout", LandspoutEntity::new);
    public static final Entry<EntityType<ElRenoEntity>> EL_RENO = tornadoType("el_reno", ElRenoEntity::new);

    private static <T extends TornadoEntity> Entry<EntityType<T>> tornadoType(String name, EntityType.EntityFactory<T> factory) {
        return reg(BuiltInRegistries.ENTITY_TYPE, name, () -> EntityType.Builder.of(factory, MobCategory.MISC)
                .sized(4f, 10f).clientTrackingRange(32).updateInterval(2).fireImmune().build(entityKey(name)));
    }

    private static net.minecraft.resources.ResourceKey<EntityType<?>> entityKey(String name) {
        return net.minecraft.resources.ResourceKey.create(Registries.ENTITY_TYPE, NaturalDisasters.id(name));
    }

    // ------------------------------------------------------------------ menus
    public static final Entry<MenuType<RadarMenu>> RADAR_MENU = reg(BuiltInRegistries.MENU, "weather_radar",
            () -> new ExtendedMenuType<>((id, inv, pos) -> new RadarMenu(id, inv, pos), BlockPos.STREAM_CODEC));

    // ------------------------------------------------------------------ sounds
    public static final Entry<SoundEvent> TORNADO_ROAR = sound("tornado_roar");
    public static final Entry<SoundEvent> TORNADO_SIREN_SOUND = sound("tornado_siren");
    public static final Entry<SoundEvent> EARTHQUAKE_RUMBLE = sound("earthquake_rumble");
    public static final Entry<SoundEvent> SANDSTORM_WIND = sound("sandstorm_wind");
    public static final Entry<SoundEvent> WEATHER_ALERT = sound("weather_alert");
    public static final Entry<SoundEvent> TSUNAMI_ROAR = sound("tsunami_roar");
    public static final Entry<SoundEvent> HURRICANE_WIND = sound("hurricane_wind");

    private static Entry<SoundEvent> sound(String name) {
        return reg(BuiltInRegistries.SOUND_EVENT, name, () -> SoundEvent.createVariableRangeEvent(NaturalDisasters.id(name)));
    }

    // ------------------------------------------------------------------ particles (sprites only; spawned client side)
    public static final Entry<SimpleParticleType> FUNNEL_DUST = reg(BuiltInRegistries.PARTICLE_TYPE, "funnel_dust", () -> FabricParticleTypes.simple(true));
    public static final Entry<SimpleParticleType> FUNNEL_DEBRIS = reg(BuiltInRegistries.PARTICLE_TYPE, "funnel_debris", () -> FabricParticleTypes.simple(true));
    public static final Entry<SimpleParticleType> FUNNEL_FLAME = reg(BuiltInRegistries.PARTICLE_TYPE, "funnel_flame", () -> FabricParticleTypes.simple(true));
    public static final Entry<SimpleParticleType> FUNNEL_SPRAY = reg(BuiltInRegistries.PARTICLE_TYPE, "funnel_spray", () -> FabricParticleTypes.simple(true));
    public static final Entry<SimpleParticleType> SAND_GUST = reg(BuiltInRegistries.PARTICLE_TYPE, "sand_gust", () -> FabricParticleTypes.simple(false));

    // ------------------------------------------------------------------ effects
    public static final Holder<MobEffect> SAND_BLINDNESS = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT, NaturalDisasters.id("sand_blindness"),
            new SandBlindnessEffect().addAttributeModifier(Attributes.MOVEMENT_SPEED,
                    NaturalDisasters.id("sand_blindness_slowness"), -0.15, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));

    // ------------------------------------------------------------------ creative tab
    public static final Entry<CreativeModeTab> TAB = reg(BuiltInRegistries.CREATIVE_MODE_TAB, "main", () -> FabricCreativeModeTab.builder()
            .title(Component.translatable("itemGroup.naturaldisasters"))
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

    /** A registered object (registration happens eagerly while this class initialises). */
    public static final class Entry<T> implements Supplier<T> {
        private final T value;

        Entry(T value) {
            this.value = value;
        }

        @Override
        public T get() {
            return value;
        }
    }

    private static <R, T extends R> Entry<T> reg(Registry<R> registry, String name, Supplier<T> factory) {
        return new Entry<>(Registry.register(registry, NaturalDisasters.id(name), factory.get()));
    }

    private static <B extends Block> Entry<B> block(String name, Function<BlockBehaviour.Properties, B> factory,
                                                    Supplier<BlockBehaviour.Properties> props) {
        ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, NaturalDisasters.id(name));
        return reg(BuiltInRegistries.BLOCK, name, () -> factory.apply(props.get().setId(key)));
    }

    private static Entry<Block> simpleBlock(String name, Supplier<BlockBehaviour.Properties> props) {
        return block(name, Block::new, props);
    }

    private static <I extends Item> Entry<I> item(String name, Function<Item.Properties, I> factory) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, NaturalDisasters.id(name));
        return reg(BuiltInRegistries.ITEM, name, () -> factory.apply(new Item.Properties().setId(key)));
    }

    private static <B extends Block> Entry<BlockItem> blockItem(Entry<B> block) {
        return item(BuiltInRegistries.BLOCK.getKey(block.get()).getPath(), p -> new BlockItem(block.get(), p.useBlockDescriptionPrefix()));
    }

    /** Loads this class, which registers everything. */
    public static void init() {}

    private ModRegistry() {}
}
