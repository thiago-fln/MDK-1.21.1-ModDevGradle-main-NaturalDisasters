package com.naturaldisasters.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.naturaldisasters.disaster.FloodManager;
import com.naturaldisasters.entity.FirenadoEntity;
import com.naturaldisasters.entity.TornadoEntity;
import com.naturaldisasters.entity.TornadoVariant;
import com.naturaldisasters.Config;
import com.naturaldisasters.weather.Atmosphere;
import com.naturaldisasters.weather.Enso;
import com.naturaldisasters.weather.ForcedWeather;
import com.naturaldisasters.weather.DisasterData;
import com.naturaldisasters.weather.StormSystem;
import com.naturaldisasters.weather.WeatherEngine;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.Vec3;

import java.util.Arrays;
import java.util.List;

/** /disaster tornado|storm|earthquake|sandstorm|flood|clear|info */
public final class DisasterCommand {
    private static final List<String> VARIANTS = Arrays.stream(TornadoVariant.values()).map(TornadoVariant::id).toList();
    private static final List<String> STARTS = List.of("touchdown", "formed");
    private static final List<String> CATEGORIES = List.of("1", "2", "3", "4", "5");
    private static final List<String> FIRE_SHAPES = FirenadoEntity.SHAPES.stream().map(TornadoVariant::id).toList();

    private DisasterCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        var root = dispatcher.register(Commands.literal("disaster").requires(s -> s.hasPermission(2))
                .then(Commands.literal("tornado")
                        .executes(c -> tornado(c, 3, TornadoVariant.CLASSIC, 48, false))
                        .then(Commands.literal("firenado")
                                .executes(c -> firenado(c, TornadoVariant.CLASSIC, 3, 48, false))
                                .then(Commands.argument("shape", StringArgumentType.word())
                                        .suggests((c, b) -> SharedSuggestionProvider.suggest(FIRE_SHAPES, b))
                                        .executes(c -> firenado(c, shape(c), 3, 48, false))
                                        .then(Commands.argument("category", IntegerArgumentType.integer(1, 5))
                                                .suggests((c, b) -> SharedSuggestionProvider.suggest(CATEGORIES, b))
                                                .executes(c -> firenado(c, shape(c), cat(c), 48, false))
                                                .then(Commands.argument("distance", IntegerArgumentType.integer(0, 512))
                                                        .executes(c -> firenado(c, shape(c), cat(c), IntegerArgumentType.getInteger(c, "distance"), false))
                                                        .then(Commands.argument("start", StringArgumentType.word())
                                                                .suggests((c, b) -> SharedSuggestionProvider.suggest(STARTS, b))
                                                                .executes(c -> firenado(c, shape(c), cat(c), IntegerArgumentType.getInteger(c, "distance"),
                                                                        isFormedStart(StringArgumentType.getString(c, "start")))))))))
                        .then(Commands.argument("category", IntegerArgumentType.integer(1, 5))
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(CATEGORIES, b))
                                .executes(c -> tornado(c, cat(c), TornadoVariant.CLASSIC, 48, false))
                                .then(Commands.argument("variant", StringArgumentType.word())
                                        .suggests((c, b) -> SharedSuggestionProvider.suggest(VARIANTS, b))
                                        .executes(c -> tornado(c, cat(c), variant(c), 48, false))
                                        .then(Commands.argument("distance", IntegerArgumentType.integer(0, 512))
                                                .executes(c -> tornado(c, cat(c), variant(c), IntegerArgumentType.getInteger(c, "distance"), false))
                                                .then(Commands.argument("start", StringArgumentType.word())
                                                        .suggests((c, b) -> SharedSuggestionProvider.suggest(STARTS, b))
                                                        .executes(c -> tornado(c, cat(c), variant(c), IntegerArgumentType.getInteger(c, "distance"),
                                                                isFormedStart(StringArgumentType.getString(c, "start")))))))))
                .then(Commands.literal("storm")
                        .executes(c -> storm(c, true))
                        .then(Commands.literal("supercell").executes(c -> storm(c, true)))
                        .then(Commands.literal("rain").executes(c -> storm(c, false))))
                .then(Commands.literal("earthquake")
                        .executes(c -> earthquake(c, 6f))
                        .then(Commands.argument("magnitude", FloatArgumentType.floatArg(1f, 10f))
                                .executes(c -> earthquake(c, FloatArgumentType.getFloat(c, "magnitude")))))
                .then(Commands.literal("sandstorm").executes(DisasterCommand::sandstorm))
                .then(Commands.literal("volcano")
                        .executes(DisasterCommand::volcanoInfo)
                        .then(Commands.literal("erupt").executes(DisasterCommand::volcanoErupt))
                        .then(Commands.literal("create")
                                .executes(c -> volcanoCreate(c, 0))
                                .then(Commands.argument("height", IntegerArgumentType.integer(20, 80))
                                        .executes(c -> volcanoCreate(c, IntegerArgumentType.getInteger(c, "height"))))))
                .then(Commands.literal("hurricane")
                        .executes(c -> hurricane(c, 3, 700))
                        .then(Commands.argument("category", IntegerArgumentType.integer(1, 5))
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(CATEGORIES, b))
                                .executes(c -> hurricane(c, IntegerArgumentType.getInteger(c, "category"), 700))
                                .then(Commands.argument("distance", IntegerArgumentType.integer(100, 3000))
                                        .executes(c -> hurricane(c, IntegerArgumentType.getInteger(c, "category"),
                                                IntegerArgumentType.getInteger(c, "distance"))))))
                .then(Commands.literal("coldfront")
                        .executes(c -> coldFront(c, 500, 70))
                        .then(Commands.argument("distance", IntegerArgumentType.integer(50, 3000))
                                .executes(c -> coldFront(c, IntegerArgumentType.getInteger(c, "distance"), 70))
                                .then(Commands.argument("strength", IntegerArgumentType.integer(10, 100))
                                        .executes(c -> coldFront(c, IntegerArgumentType.getInteger(c, "distance"),
                                                IntegerArgumentType.getInteger(c, "strength"))))))
                .then(Commands.literal("tsunami")
                        .executes(c -> tsunami(c, 12, 260))
                        .then(Commands.argument("height", IntegerArgumentType.integer(3, 40))
                                .executes(c -> tsunami(c, IntegerArgumentType.getInteger(c, "height"), 260))
                                .then(Commands.argument("distance", IntegerArgumentType.integer(64, 1000))
                                        .executes(c -> tsunami(c, IntegerArgumentType.getInteger(c, "height"),
                                                IntegerArgumentType.getInteger(c, "distance"))))))
                .then(Commands.literal("flood")
                        .executes(c -> flood(c, 6, 30))
                        .then(Commands.literal("stop").executes(DisasterCommand::floodStop))
                        .then(Commands.argument("height", IntegerArgumentType.integer(1, 60))
                                .executes(c -> flood(c, IntegerArgumentType.getInteger(c, "height"), 30))
                                .then(Commands.argument("limit", IntegerArgumentType.integer(1, 300))
                                        .executes(c -> flood(c, IntegerArgumentType.getInteger(c, "height"),
                                                IntegerArgumentType.getInteger(c, "limit"))))))
                .then(Commands.literal("enso")
                        .executes(DisasterCommand::ensoInfo)
                        .then(Commands.argument("phase", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(List.of("el_nino", "la_nina", "neutral"), b))
                                .executes(c -> enso(c, StringArgumentType.getString(c, "phase"), -1))
                                .then(Commands.argument("months", IntegerArgumentType.integer(1, 60))
                                        .executes(c -> enso(c, StringArgumentType.getString(c, "phase"),
                                                IntegerArgumentType.getInteger(c, "months"))))))
                .then(Commands.literal("hemisphere")
                        .executes(DisasterCommand::hemisphereInfo)
                        .then(Commands.literal("north").executes(c -> hemisphere(c, false)))
                        .then(Commands.literal("south").executes(c -> hemisphere(c, true))))
                .then(Commands.literal("weather")
                        .then(Commands.argument("type", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(
                                        Arrays.stream(ForcedWeather.values()).map(ForcedWeather::id).toList(), b))
                                .executes(c -> weather(c, StringArgumentType.getString(c, "type"), 10))
                                .then(Commands.argument("minutes", IntegerArgumentType.integer(1, 1440))
                                        .executes(c -> weather(c, StringArgumentType.getString(c, "type"),
                                                IntegerArgumentType.getInteger(c, "minutes"))))))
                .then(Commands.literal("clear").executes(DisasterCommand::clear))
                .then(Commands.literal("info").executes(DisasterCommand::info)));
        // "/disasters ..." works too
        dispatcher.register(Commands.literal("disasters").requires(src -> src.hasPermission(2)).redirect(root));
    }

    private static TornadoVariant shape(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        String name = StringArgumentType.getString(c, "shape");
        for (TornadoVariant v : FirenadoEntity.SHAPES) if (v.id().equalsIgnoreCase(name)) return v;
        throw new SimpleCommandExceptionType(Component.translatable("command.naturaldisasters.unknown_fire_shape", name)).create();
    }

    /** A firenado with the shape of another tornado type. */
    private static int firenado(CommandContext<CommandSourceStack> c, TornadoVariant shape, int category, int distance,
                                boolean formed) throws CommandSyntaxException {
        if (!formed) return orderTornado(c, TornadoVariant.FIRENADO, shape, category, distance);
        TornadoEntity t = spawnFromCommand(c, TornadoVariant.FIRENADO, category, distance);
        if (!(t instanceof FirenadoEntity fire)) return 0;
        fire.setBaseShape(shape, c.getSource().getLevel().random);
        int shown = fire.getCategory();
        c.getSource().sendSuccess(() -> Component.translatable("command.naturaldisasters.firenado", "EF" + shown,
                Component.translatable(shape.entityType().getDescriptionId())), true);
        return 1;
    }

    private static int cat(CommandContext<CommandSourceStack> c) {
        return IntegerArgumentType.getInteger(c, "category");
    }

    private static TornadoVariant variant(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        String name = StringArgumentType.getString(c, "variant");
        for (TornadoVariant v : TornadoVariant.values()) if (v.id().equalsIgnoreCase(name)) return v;
        throw new SimpleCommandExceptionType(Component.translatable("command.naturaldisasters.unknown_variant", name)).create();
    }

    private static boolean isFormedStart(String start) {
        return start.equalsIgnoreCase("formed") || start.equalsIgnoreCase("formado");
    }

    /**
     * @param distance blocks in front of the player where it spawns (it then drifts towards the player)
     * @param formed   true: appears at full size; false: touches down as a thin funnel and grows
     */
    /**
     * Forces the weather for a while: sun / cloudy clear away storm cells, rain / thunder put a storm cell over
     * every player (visible on the radar). AUTO hands control back to the weather engine.
     */
    private static int weather(CommandContext<CommandSourceStack> c, String name, int minutes) throws CommandSyntaxException {
        ForcedWeather type = null;
        for (ForcedWeather w : ForcedWeather.values()) if (w.id().equalsIgnoreCase(name)) type = w;
        if (type == null) {
            throw new SimpleCommandExceptionType(Component.translatable("command.naturaldisasters.unknown_weather", name)).create();
        }
        ServerLevel level = c.getSource().getLevel();
        DisasterData data = DisasterData.get(level);
        int ticks = minutes * 1200;
        data.forcedWeather = type;
        data.forcedUntil = level.getGameTime() + ticks;
        switch (type) {
            case SUN, CLOUDY -> data.storms.clear();
            case RAIN, THUNDER -> {
                boolean thunder = type == ForcedWeather.THUNDER;
                data.storms.removeIf(s -> !s.supercell);
                for (ServerPlayer p : level.players()) {
                    StormSystem s = WeatherEngine.spawnStorm(level, data, p.getX(), p.getZ(), false, thunder ? 0.5f : 0.28f);
                    s.energy = thunder ? 0.48f : 0.22f;
                    s.vx *= 0.3;
                    s.vz *= 0.3;
                    s.maxAge = ticks + 2400;
                    s.updateDerived();
                }
            }
            default -> {}
        }
        data.setDirty();
        ForcedWeather shown = type;
        c.getSource().sendSuccess(() -> shown == ForcedWeather.AUTO
                ? Component.translatable("command.naturaldisasters.weather_auto")
                : Component.translatable("command.naturaldisasters.weather", Component.translatable("weather.naturaldisasters." + shown.id()), minutes), true);
        return 1;
    }

    private static int tornado(CommandContext<CommandSourceStack> c, int category, TornadoVariant variant, int distance,
                               boolean formed) throws CommandSyntaxException {
        if (!formed) return orderTornado(c, variant, null, category, distance);
        TornadoEntity t = spawnFromCommand(c, variant, category, distance);
        if (t == null) return 0;
        int shown = t.getCategory();
        c.getSource().sendSuccess(() -> Component.translatable("command.naturaldisasters.tornado", "EF" + shown,
                Component.translatable(variant.entityType().getDescriptionId())), true);
        return 1;
    }

    /**
     * Touchdown start: a supercell forms {@code distance} blocks in front of the player, shows its wall cloud, goes
     * through the tornado warning and then the tornado lowers out of it and heads for the player.
     */
    private static int orderTornado(CommandContext<CommandSourceStack> c, TornadoVariant variant, TornadoVariant shape,
                                    int category, int distance) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        Vec3 at = spawnPoint(c, p, variant, distance);
        if (at == null) return 0;
        WeatherEngine.startTornadoStorm(p.serverLevel(), DisasterData.get(p.serverLevel()), at.x, at.z, variant, shape,
                category + 0.5f, p.getX(), p.getZ());
        Component name = Component.translatable((shape != null ? shape : variant).entityType().getDescriptionId());
        int d = (int) Math.hypot(at.x - p.getX(), at.z - p.getZ());
        int seconds = (WeatherEngine.SCRIPT_WALL_CLOUD + WeatherEngine.SCRIPT_WARNING) / 20;
        c.getSource().sendSuccess(() -> Component.translatable(variant == TornadoVariant.FIRENADO
                        ? "command.naturaldisasters.firenado_storm" : "command.naturaldisasters.tornado_storm",
                d, Component.translatable(WeatherEngine.compassKey(p.getX(), p.getZ(), at.x, at.z)), "EF" + category, name, seconds), true);
        return 1;
    }

    /** Spawns a fully formed tornado {@code distance} blocks in front of the player, heading towards them. */
    private static TornadoEntity spawnFromCommand(CommandContext<CommandSourceStack> c, TornadoVariant variant, int category,
                                                  int distance) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        Vec3 at = spawnPoint(c, p, variant, distance);
        if (at == null) return null;
        double dx = p.getX() - at.x, dz = p.getZ() - at.z;
        Vec3 look = p.getLookAngle();
        double heading = dx * dx + dz * dz < 1 ? Math.atan2(look.z, look.x) : Math.atan2(dz, dx); // drifts towards the player
        TornadoEntity t = TornadoEntity.spawn(p.serverLevel(), variant, at.x, at.z, category + 0.5f, heading, 3000, -1);
        if (t != null) t.skipFormation();
        return t;
    }

    /** {@code distance} blocks in front of the player; waterspouts move to the nearest water. Null (and a message) if none. */
    private static Vec3 spawnPoint(CommandContext<CommandSourceStack> c, ServerPlayer p, TornadoVariant variant, int distance) {
        Vec3 look = p.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0, look.z);
        flat = flat.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : flat.normalize();
        double x = p.getX() + flat.x * distance, z = p.getZ() + flat.z * distance;
        if (variant == TornadoVariant.WATERSPOUT) {
            BlockPos water = findWater(p.serverLevel(), BlockPos.containing(x, p.getY(), z), 96);
            if (water == null) {
                c.getSource().sendFailure(Component.translatable("command.naturaldisasters.no_water"));
                return null;
            }
            return new Vec3(water.getX() + 0.5, 0, water.getZ() + 0.5);
        }
        return new Vec3(x, 0, z);
    }

    /** Nearest water surface column (spiral search) for waterspouts. */
    public static BlockPos findWater(ServerLevel level, BlockPos origin, int radius) {
        for (int r = 0; r <= radius; r += 4) {
            for (int i = -r; i <= r; i += 4) {
                for (int[] d : new int[][]{{i, -r}, {i, r}, {-r, i}, {r, i}}) {
                    int x = origin.getX() + d[0], z = origin.getZ() + d[1];
                    if (!level.isLoaded(new BlockPos(x, 0, z))) continue;
                    BlockPos top = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) - 1, z);
                    if (level.getFluidState(top).is(FluidTags.WATER)) return top;
                }
            }
        }
        return null;
    }

    private static int storm(CommandContext<CommandSourceStack> c, boolean supercell) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        ServerLevel level = p.serverLevel();
        DisasterData data = DisasterData.get(level);
        Vec3 pos = WeatherEngine.upwindSpawn(data, p.getX(), p.getZ(), level.random);
        double x = p.getX() + (pos.x - p.getX()) * 0.6, z = p.getZ() + (pos.z - p.getZ()) * 0.6;
        StormSystem s = WeatherEngine.spawnStorm(level, data, x, z, supercell, supercell ? 0.97f : 0.5f);
        s.energy = supercell ? 0.3f : 0.15f;
        s.updateDerived();
        c.getSource().sendSuccess(() -> Component.translatable(supercell ? "command.naturaldisasters.supercell" : "command.naturaldisasters.storm",
                (int) Math.sqrt(s.distanceSqr(p.getX(), p.getZ())),
                Component.translatable(WeatherEngine.compassKey(p.getX(), p.getZ(), s.x, s.z))), true);
        return 1;
    }

    private static int earthquake(CommandContext<CommandSourceStack> c, float magnitude) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        WeatherEngine.startEarthquake(p.serverLevel(), DisasterData.get(p.serverLevel()), p.blockPosition(), magnitude);
        c.getSource().sendSuccess(() -> Component.translatable("command.naturaldisasters.earthquake", String.format("%.1f", magnitude)), true);
        return 1;
    }

    private static int tsunami(CommandContext<CommandSourceStack> c, int height, int distance) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        var t = WeatherEngine.startTsunami(p.serverLevel(), DisasterData.get(p.serverLevel()), p.getX(), p.getZ(), height, distance, 260);
        if (t == null) {
            c.getSource().sendFailure(Component.translatable("command.naturaldisasters.no_ocean", distance));
            return 0;
        }
        c.getSource().sendSuccess(() -> Component.translatable("command.naturaldisasters.tsunami", height, distance), true);
        return 1;
    }

    /** A mature hurricane of the given category over the nearest ocean, heading for the player. */
    /** A cold front {@code distance} blocks away, coming towards the player; strength in percent. */
    private static int coldFront(CommandContext<CommandSourceStack> c, int distance, int strength) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        DisasterData data = DisasterData.get(p.serverLevel());
        var f = WeatherEngine.startColdFront(p.serverLevel(), data, p.getX(), p.getZ(), distance, strength / 100f);
        f.age = 600; // fully formed straight away
        double s = f.ahead(p.getX(), p.getZ());
        double fx = p.getX() - f.dirX * s, fz = p.getZ() - f.dirZ * s;
        c.getSource().sendSuccess(() -> Component.translatable("command.naturaldisasters.cold_front", distance,
                Component.translatable(WeatherEngine.compassKey(p.getX(), p.getZ(), fx, fz))), true);
        return 1;
    }

    private static int hurricane(CommandContext<CommandSourceStack> c, int category, int distance) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        var h = WeatherEngine.startHurricane(p.serverLevel(), DisasterData.get(p.serverLevel()), p.getX(), p.getZ(), category + 0.5f, distance, true);
        if (h == null) {
            c.getSource().sendFailure(Component.translatable("command.naturaldisasters.no_ocean", distance));
            return 0;
        }
        int d = (int) Math.sqrt(h.distanceSqr(p.getX(), p.getZ()));
        c.getSource().sendSuccess(() -> Component.translatable("command.naturaldisasters.hurricane", category, d,
                Component.translatable(WeatherEngine.compassKey(p.getX(), p.getZ(), h.x, h.z))), true);
        return 1;
    }

    private static int volcanoInfo(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        DisasterData data = DisasterData.get(p.serverLevel());
        var v = com.naturaldisasters.disaster.VolcanoManager.nearest(data, p.getX(), p.getZ(), 5000);
        if (v == null) {
            c.getSource().sendFailure(Component.translatable(data.volcanoes ? "command.naturaldisasters.no_volcano"
                    : "command.naturaldisasters.volcanoes_disabled"));
            return 0;
        }
        int d = (int) Math.hypot(v.x - p.getX(), v.z - p.getZ());
        c.getSource().sendSuccess(() -> Component.translatable("command.naturaldisasters.volcano_info", d,
                Component.translatable(WeatherEngine.compassKey(p.getX(), p.getZ(), v.x, v.z)), v.x, v.z,
                Component.translatable(v.phase.key())), false);
        return 1;
    }

    private static int volcanoErupt(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        var v = com.naturaldisasters.disaster.VolcanoManager.nearest(DisasterData.get(p.serverLevel()), p.getX(), p.getZ(), 1000);
        if (v == null || v.phase == com.naturaldisasters.disaster.Volcano.Phase.PLANNED || v.phase == com.naturaldisasters.disaster.Volcano.Phase.BUILDING) {
            c.getSource().sendFailure(Component.translatable("command.naturaldisasters.no_volcano"));
            return 0;
        }
        v.startEruption(p.serverLevel());
        c.getSource().sendSuccess(() -> Component.translatable("command.naturaldisasters.volcano_erupt"), true);
        return 1;
    }

    /** Builds a volcano 80 blocks in front of the player (works even in worlds created without volcanoes). */
    private static int volcanoCreate(CommandContext<CommandSourceStack> c, int height) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        ServerLevel level = p.serverLevel();
        DisasterData data = DisasterData.get(level);
        Vec3 look = p.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0, look.z);
        flat = flat.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : flat.normalize();
        var v = com.naturaldisasters.disaster.Volcano.plan(data.newId(), (int) (p.getX() + flat.x * 80), (int) (p.getZ() + flat.z * 80), level.random);
        if (height > 0) {
            v.height = height;
            v.radius = (int) (height * 1.35f);
        }
        data.volcanoesList.add(v);
        data.setDirty();
        c.getSource().sendSuccess(() -> Component.translatable("command.naturaldisasters.volcano_create", v.x, v.z), true);
        return 1;
    }

    private static int sandstorm(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        WeatherEngine.startSandstorm(p.serverLevel(), DisasterData.get(p.serverLevel()), p.getX(), p.getZ());
        c.getSource().sendSuccess(() -> Component.translatable("command.naturaldisasters.sandstorm"), true);
        return 1;
    }

    /**
     * Starts a flood around the player that rises from the lowest ground of the area.
     *
     * @param height how many blocks the water rises (rounded down to a multiple of 3)
     * @param limit  how far it spreads from the player in blocks (rounded down to a multiple of 3)
     */
    private static int flood(CommandContext<CommandSourceStack> c, int height, int limit) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        ServerLevel level = p.serverLevel();
        DisasterData data = DisasterData.get(level);
        int h = FloodManager.roundToTiles(height), l = FloodManager.roundToTiles(limit);
        data.flood.startFlood(level, data.newId(), p.blockPosition(), h, l, 6000);
        c.getSource().sendSuccess(() -> Component.translatable("command.naturaldisasters.flood", h, l), true);
        return 1;
    }

    private static int floodStop(CommandContext<CommandSourceStack> c) {
        DisasterData data = DisasterData.get(c.getSource().getLevel());
        int n = data.flood.floods.size();
        data.flood.drainAll();
        c.getSource().sendSuccess(() -> Component.translatable("command.naturaldisasters.flood_stop", n), true);
        return 1;
    }

    private static int enso(CommandContext<CommandSourceStack> c, String name, int months) throws CommandSyntaxException {
        ServerLevel level = c.getSource().getLevel();
        DisasterData data = DisasterData.get(level);
        Enso.Phase phase = switch (name.toLowerCase(java.util.Locale.ROOT)) {
            case "el_nino", "elnino" -> Enso.Phase.EL_NINO;
            case "la_nina", "lanina" -> Enso.Phase.LA_NINA;
            case "neutral" -> Enso.Phase.NEUTRAL;
            default -> throw new SimpleCommandExceptionType(Component.translatable("command.naturaldisasters.unknown_enso", name)).create();
        };
        data.enso.start(level, phase, DisasterData.day(level), months, level.random);
        // a forced episode starts at full strength (skips the build-up month) so its effects show right away
        data.enso.startDay -= Config.MONTH_DAYS.get();
        data.enso.durationDays += Config.MONTH_DAYS.get();
        data.setDirty();
        return ensoInfo(c);
    }

    private static int ensoInfo(CommandContext<CommandSourceStack> c) {
        ServerLevel level = c.getSource().getLevel();
        DisasterData data = DisasterData.get(level);
        long day = DisasterData.day(level);
        int monthsLeft = (int) Math.ceil((data.enso.startDay + data.enso.durationDays - day) / (double) Config.MONTH_DAYS.get());
        c.getSource().sendSuccess(() -> Component.translatable("command.naturaldisasters.enso_info",
                Component.translatable(data.enso.phase.key()), Math.round(data.enso.strength(day) * 100), Math.max(0, monthsLeft),
                Component.translatable(data.southern ? "hemisphere.naturaldisasters.south_short" : "hemisphere.naturaldisasters.north_short")), false);
        return 1;
    }

    private static int hemisphere(CommandContext<CommandSourceStack> c, boolean south) {
        DisasterData data = DisasterData.get(c.getSource().getLevel());
        data.southern = south;
        data.setDirty();
        return hemisphereInfo(c);
    }

    private static int hemisphereInfo(CommandContext<CommandSourceStack> c) {
        DisasterData data = DisasterData.get(c.getSource().getLevel());
        c.getSource().sendSuccess(() -> Component.translatable("command.naturaldisasters.hemisphere",
                Component.translatable(data.southern ? "hemisphere.naturaldisasters.south_short" : "hemisphere.naturaldisasters.north_short")), true);
        return 1;
    }

    private static int clear(CommandContext<CommandSourceStack> c) {
        ServerLevel level = c.getSource().getLevel();
        DisasterData data = DisasterData.get(level);
        data.storms.clear();
        data.earthquakes.clear();
        data.sandstorms.clear();
        data.tsunamis.clear();
        data.hurricanes.clear();
        data.fronts.clear();
        data.flood.drainAll();
        int removed = 0;
        for (TornadoEntity t : level.getEntities(EntityTypeTest.forClass(TornadoEntity.class), e -> true)) {
            t.discard();
            removed++;
        }
        data.tornadoes.clear();
        data.setDirty();
        int count = removed;
        c.getSource().sendSuccess(() -> Component.translatable("command.naturaldisasters.clear", count), true);
        return 1;
    }

    private static int info(CommandContext<CommandSourceStack> c) {
        ServerLevel level = c.getSource().getLevel();
        Vec3 pos = c.getSource().getPosition();
        Atmosphere.Reading r = Atmosphere.sample(level, pos.x, pos.z);
        Atmosphere.FrontAnalysis fa = Atmosphere.analyzeFronts(level, pos.x, pos.z);
        DisasterData data = DisasterData.get(level);
        c.getSource().sendSuccess(() -> Component.translatable("command.naturaldisasters.info",
                String.format("%.1f", r.temperature()), Math.round(r.humidity() * 100), Math.round(r.pressure()),
                String.format("%.2f", fa.instability()), data.storms.size(), data.tornadoes.size(),
                String.format("%.1f", data.flood.levelAt(pos.x, pos.z)), data.flood.floods.size()), false);
        return 1;
    }
}
