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
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import static com.naturaldisasters.NaturalDisasters.MODID;

public final class ModRegistry {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MODID);
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, MODID);
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, MODID);
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, MODID);
    public static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(Registries.PARTICLE_TYPE, MODID);
    public static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, MODID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);

    // ------------------------------------------------------------------ blocks
    public static final DeferredBlock<RadarBlock> WEATHER_RADAR = BLOCKS.registerBlock("weather_radar", RadarBlock::new,
            () -> BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.5f, 6f).sound(SoundType.METAL)
                    .requiresCorrectToolForDrops().lightLevel(s -> 6));
    public static final DeferredBlock<SirenBlock> TORNADO_SIREN = BLOCKS.registerBlock("tornado_siren", SirenBlock::new,
            () -> BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_YELLOW).strength(3.5f, 6f).sound(SoundType.METAL)
                    .requiresCorrectToolForDrops()
                    .lightLevel(s -> s.getValue(SirenBlock.ACTIVE) ? 10 : 0));
    public static final DeferredBlock<SandLayerBlock> SAND_LAYER = BLOCKS.registerBlock("sand_layer", SandLayerBlock::new,
            () -> BlockBehaviour.Properties.of().mapColor(MapColor.SAND).replaceable().forceSolidOff().strength(0.2f)
                    .sound(SoundType.SAND).pushReaction(PushReaction.POPPED)
                    .isViewBlocking((state, level, pos, aabb) -> state.getValue(SandLayerBlock.LAYERS) >= 8));

    public static final DeferredBlock<FloodBlock> FLOOD_BLOCK = BLOCKS.registerBlock("flood_block", FloodBlock::new, ModRegistry::floodProperties);
    public static final DeferredBlock<FloodFillerBlock> FLOOD_FILLER = BLOCKS.registerBlock("flood_filler", FloodFillerBlock::new, ModRegistry::floodProperties);

    private static BlockBehaviour.Properties floodProperties() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.WATER).strength(-1f, 3600000f).noLootTable().noOcclusion()
                .noCollision().forceSolidOff().pushReaction(PushReaction.IMMOVEABLE).sound(SoundType.WET_GRASS)
                .isValidSpawn((s, l, p, e) -> false).isRedstoneConductor((s, l, p) -> false)
                .isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p, a) -> false);
    }

    public static final DeferredBlock<DisasterMachineBlock> DISASTER_MACHINE = BLOCKS.registerBlock("disasters_machine", DisasterMachineBlock::new,
            () -> BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(5f, 1200f).sound(SoundType.METAL)
                    .requiresCorrectToolForDrops().noOcclusion().lightLevel(s -> 4)
                    .isRedstoneConductor((s, l, p) -> false).isViewBlocking((s, l, p, a) -> false));

    public static final DeferredItem<BlockItem> WEATHER_RADAR_ITEM = ITEMS.registerSimpleBlockItem(WEATHER_RADAR);
    public static final DeferredItem<BlockItem> DISASTER_MACHINE_ITEM = ITEMS.registerSimpleBlockItem(DISASTER_MACHINE);
    public static final DeferredItem<BlockItem> TORNADO_SIREN_ITEM = ITEMS.registerSimpleBlockItem(TORNADO_SIREN);
    public static final DeferredItem<BlockItem> SAND_LAYER_ITEM = ITEMS.registerSimpleBlockItem(SAND_LAYER);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SirenBlockEntity>> SIREN_BE = BLOCK_ENTITIES.register("tornado_siren",
            () -> new BlockEntityType<>(SirenBlockEntity::new, TORNADO_SIREN.get()));

    // ------------------------------------------------------------------ weather instruments
    public static final DeferredBlock<AnemometerBlock> ANEMOMETER = BLOCKS.registerBlock("anemometer", AnemometerBlock::new,
            () -> BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2f, 6f).sound(SoundType.METAL).noOcclusion());
    public static final DeferredBlock<BarometerBlock> BAROMETER = BLOCKS.registerBlock("barometer", BarometerBlock::new,
            () -> BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2f, 3f).sound(SoundType.WOOD));
    public static final DeferredItem<BlockItem> ANEMOMETER_ITEM = ITEMS.registerSimpleBlockItem(ANEMOMETER);
    public static final DeferredItem<BlockItem> BAROMETER_ITEM = ITEMS.registerSimpleBlockItem(BAROMETER);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AnemometerBlockEntity>> ANEMOMETER_BE = BLOCK_ENTITIES.register("anemometer",
            () -> new BlockEntityType<>(AnemometerBlockEntity::new, ANEMOMETER.get()));

    // ------------------------------------------------------------------ protection: sandbags and reinforced blocks
    public static final DeferredBlock<Block> SANDBAGS = BLOCKS.registerSimpleBlock("sandbags",
            () -> BlockBehaviour.Properties.of().mapColor(MapColor.SAND).strength(1.5f, 6f).sound(SoundType.WOOL));
    public static final DeferredBlock<Block> REINFORCED_CONCRETE = reinforced("reinforced_concrete", MapColor.COLOR_GRAY, SoundType.STONE);
    public static final DeferredBlock<Block> REINFORCED_STONE_BRICKS = reinforced("reinforced_stone_bricks", MapColor.STONE, SoundType.STONE);
    public static final DeferredBlock<Block> REINFORCED_BRICKS = reinforced("reinforced_bricks", MapColor.COLOR_RED, SoundType.STONE);
    public static final DeferredBlock<Block> REINFORCED_PLANKS = reinforced("reinforced_planks", MapColor.WOOD, SoundType.WOOD);
    public static final DeferredBlock<TransparentBlock> REINFORCED_GLASS = BLOCKS.registerBlock("reinforced_glass", TransparentBlock::new,
            () -> reinforcedProperties(MapColor.NONE, SoundType.GLASS).noOcclusion().isValidSpawn((s, l, p, e) -> false)
                    .isRedstoneConductor((s, l, p) -> false).isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p, a) -> false));

    /** Steel used by the storm shelter door and hatch: opens by hand, sounds like iron. */
    public static final BlockSetType STORM_STEEL = BlockSetType.register(new BlockSetType("naturaldisasters_storm_steel", true, false, false,
            BlockSetType.PressurePlateSensitivity.MOBS, SoundType.METAL, SoundEvents.IRON_DOOR_CLOSE, SoundEvents.IRON_DOOR_OPEN,
            SoundEvents.IRON_TRAPDOOR_CLOSE, SoundEvents.IRON_TRAPDOOR_OPEN, SoundEvents.METAL_PRESSURE_PLATE_CLICK_OFF,
            SoundEvents.METAL_PRESSURE_PLATE_CLICK_ON, SoundEvents.STONE_BUTTON_CLICK_OFF, SoundEvents.STONE_BUTTON_CLICK_ON));
    public static final DeferredBlock<DoorBlock> STORM_DOOR = BLOCKS.registerBlock("storm_door", p -> new DoorBlock(STORM_STEEL, p),
            () -> reinforcedProperties(MapColor.METAL, SoundType.METAL).noOcclusion().pushReaction(PushReaction.IMMOVEABLE));
    public static final DeferredBlock<TrapDoorBlock> STORM_HATCH = BLOCKS.registerBlock("storm_hatch", p -> new TrapDoorBlock(STORM_STEEL, p),
            () -> reinforcedProperties(MapColor.METAL, SoundType.METAL).noOcclusion().isValidSpawn((s, l, p, e) -> false));

    public static final DeferredItem<BlockItem> SANDBAGS_ITEM = ITEMS.registerSimpleBlockItem(SANDBAGS);
    public static final DeferredItem<BlockItem> REINFORCED_CONCRETE_ITEM = ITEMS.registerSimpleBlockItem(REINFORCED_CONCRETE);
    public static final DeferredItem<BlockItem> REINFORCED_STONE_BRICKS_ITEM = ITEMS.registerSimpleBlockItem(REINFORCED_STONE_BRICKS);
    public static final DeferredItem<BlockItem> REINFORCED_BRICKS_ITEM = ITEMS.registerSimpleBlockItem(REINFORCED_BRICKS);
    public static final DeferredItem<BlockItem> REINFORCED_PLANKS_ITEM = ITEMS.registerSimpleBlockItem(REINFORCED_PLANKS);
    public static final DeferredItem<BlockItem> REINFORCED_GLASS_ITEM = ITEMS.registerSimpleBlockItem(REINFORCED_GLASS);
    public static final DeferredItem<DoubleHighBlockItem> STORM_DOOR_ITEM = ITEMS.registerItem("storm_door", p -> new DoubleHighBlockItem(STORM_DOOR.get(), p.useBlockDescriptionPrefix()));
    public static final DeferredItem<BlockItem> STORM_HATCH_ITEM = ITEMS.registerSimpleBlockItem(STORM_HATCH);

    /** Reinforced blocks: as hard to mine as obsidian-ish and immune to every disaster (see {@link ModTags#DISASTER_PROOF}). */
    private static BlockBehaviour.Properties reinforcedProperties(MapColor color, SoundType sound) {
        return BlockBehaviour.Properties.of().mapColor(color).strength(12f, 1200f).sound(sound).requiresCorrectToolForDrops();
    }

    private static DeferredBlock<Block> reinforced(String name, MapColor color, SoundType sound) {
        return BLOCKS.registerSimpleBlock(name, () -> reinforcedProperties(color, sound));
    }

    // ------------------------------------------------------------------ entities
    public static final DeferredHolder<EntityType<?>, EntityType<TornadoEntity>> TORNADO = ENTITIES.register("tornado",
            () -> EntityType.Builder.<TornadoEntity>of(TornadoEntity::new, MobCategory.MISC)
                    .sized(4f, 10f).clientTrackingRange(32).updateInterval(2).fireImmune().build(entityKey("tornado")));
    public static final DeferredHolder<EntityType<?>, EntityType<MultivortexEntity>> MULTIVORTEX = ENTITIES.register("multivortex",
            () -> EntityType.Builder.<MultivortexEntity>of(MultivortexEntity::new, MobCategory.MISC)
                    .sized(4f, 10f).clientTrackingRange(32).updateInterval(2).fireImmune().build(entityKey("multivortex")));
    public static final DeferredHolder<EntityType<?>, EntityType<FirenadoEntity>> FIRENADO = ENTITIES.register("firenado",
            () -> EntityType.Builder.<FirenadoEntity>of(FirenadoEntity::new, MobCategory.MISC)
                    .sized(4f, 10f).clientTrackingRange(32).updateInterval(2).fireImmune().build(entityKey("firenado")));
    public static final DeferredHolder<EntityType<?>, EntityType<WaterspoutEntity>> WATERSPOUT = ENTITIES.register("waterspout",
            () -> EntityType.Builder.<WaterspoutEntity>of(WaterspoutEntity::new, MobCategory.MISC)
                    .sized(4f, 10f).clientTrackingRange(32).updateInterval(2).fireImmune().build(entityKey("waterspout")));

    public static final DeferredHolder<EntityType<?>, EntityType<RopeTornadoEntity>> ROPE = tornadoType("rope_tornado", RopeTornadoEntity::new);
    public static final DeferredHolder<EntityType<?>, EntityType<WedgeTornadoEntity>> WEDGE = tornadoType("wedge_tornado", WedgeTornadoEntity::new);
    public static final DeferredHolder<EntityType<?>, EntityType<LandspoutEntity>> LANDSPOUT = tornadoType("landspout", LandspoutEntity::new);
    public static final DeferredHolder<EntityType<?>, EntityType<ElRenoEntity>> EL_RENO = tornadoType("el_reno", ElRenoEntity::new);

    private static <T extends TornadoEntity> DeferredHolder<EntityType<?>, EntityType<T>> tornadoType(String name, EntityType.EntityFactory<T> factory) {
        return ENTITIES.register(name, () -> EntityType.Builder.of(factory, MobCategory.MISC)
                .sized(4f, 10f).clientTrackingRange(32).updateInterval(2).fireImmune().build(entityKey(name)));
    }

    private static net.minecraft.resources.ResourceKey<EntityType<?>> entityKey(String name) {
        return net.minecraft.resources.ResourceKey.create(Registries.ENTITY_TYPE, NaturalDisasters.id(name));
    }

    // ------------------------------------------------------------------ menus
    public static final DeferredHolder<MenuType<?>, MenuType<RadarMenu>> RADAR_MENU = MENUS.register("weather_radar",
            () -> IMenuTypeExtension.create((id, inv, buf) -> new RadarMenu(id, inv, buf.readBlockPos())));

    // ------------------------------------------------------------------ sounds
    public static final DeferredHolder<SoundEvent, SoundEvent> TORNADO_ROAR = sound("tornado_roar");
    public static final DeferredHolder<SoundEvent, SoundEvent> TORNADO_SIREN_SOUND = sound("tornado_siren");
    public static final DeferredHolder<SoundEvent, SoundEvent> EARTHQUAKE_RUMBLE = sound("earthquake_rumble");
    public static final DeferredHolder<SoundEvent, SoundEvent> SANDSTORM_WIND = sound("sandstorm_wind");
    public static final DeferredHolder<SoundEvent, SoundEvent> WEATHER_ALERT = sound("weather_alert");
    public static final DeferredHolder<SoundEvent, SoundEvent> TSUNAMI_ROAR = sound("tsunami_roar");
    public static final DeferredHolder<SoundEvent, SoundEvent> HURRICANE_WIND = sound("hurricane_wind");

    private static DeferredHolder<SoundEvent, SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(NaturalDisasters.id(name)));
    }

    // ------------------------------------------------------------------ particles (sprites only; spawned client side)
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> FUNNEL_DUST = PARTICLES.register("funnel_dust", () -> new SimpleParticleType(true));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> FUNNEL_DEBRIS = PARTICLES.register("funnel_debris", () -> new SimpleParticleType(true));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> FUNNEL_FLAME = PARTICLES.register("funnel_flame", () -> new SimpleParticleType(true));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> FUNNEL_SPRAY = PARTICLES.register("funnel_spray", () -> new SimpleParticleType(true));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> SAND_GUST = PARTICLES.register("sand_gust", () -> new SimpleParticleType(false));

    // ------------------------------------------------------------------ effects
    public static final DeferredHolder<MobEffect, MobEffect> SAND_BLINDNESS = EFFECTS.register("sand_blindness",
            () -> new SandBlindnessEffect().addAttributeModifier(Attributes.MOVEMENT_SPEED,
                    NaturalDisasters.id("sand_blindness_slowness"), -0.15, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));

    // ------------------------------------------------------------------ creative tab
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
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
