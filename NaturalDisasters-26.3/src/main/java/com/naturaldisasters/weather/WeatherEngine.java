package com.naturaldisasters.weather;

import com.naturaldisasters.Config;
import com.naturaldisasters.disaster.Earthquake;
import com.naturaldisasters.disaster.Sandstorm;
import com.naturaldisasters.disaster.Hurricane;
import com.naturaldisasters.disaster.Tsunami;
import com.naturaldisasters.disaster.Volcano;
import com.naturaldisasters.entity.TornadoEntity;
import com.naturaldisasters.entity.TornadoVariant;
import com.naturaldisasters.network.WeatherSyncPayload;
import com.naturaldisasters.registry.ModRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

/**
 * Drives every weather system of a dimension: wind, storm formation from frontal boundaries, storm life cycle
 * (rain → thunderstorm → wall cloud → tornado warning → touchdown), lightning, vanilla rain, alerts, client
 * sync, and the earthquake / sandstorm / flood managers.
 */
public final class WeatherEngine {
    private static final double SYNC_RANGE = 1200;

    private WeatherEngine() {}

    public static boolean isSupported(ServerLevel level) {
        return level.dimensionType().hasSkyLight() && !level.dimensionType().hasCeiling();
    }

    public static void tick(ServerLevel level) {
        DisasterData data = DisasterData.get(level);
        long time = level.getGameTime();

        data.earthquakes.removeIf(q -> !q.tick(level));
        data.tsunamis.removeIf(t -> !t.tick(level, data.flood, data::newId));
        data.hurricanes.removeIf(h -> !h.tick(level, data.flood, data::newId));
        data.fronts.removeIf(f -> !f.tick());
        for (Volcano v : data.volcanoesList) v.tick(level);
        data.sandstorms.removeIf(s -> !s.tick(level, data.windAngle, data.windSpeed));
        data.flood.tick(level, data.storms, data::newId);

        if (time % 20 == 0) {
            updateWind(data, level.getRandom());
            // with the engine off only ordered storms (commands, the disaster machine) are in the list
            updateStorms(level, data);
            if (Config.WEATHER_ENGINE.get()) {
                updateFronts(level, data);
                controlVanillaWeather(level, data);
                if (Config.STORM_ALERTS.get()) sendAlerts(level, data);
            }
            data.tornadoes.values().removeIf(t -> t.lastSeen() < time - 100);
            syncClients(level, data);
            data.setDirty();
        }
        if (time % 200 == 0) {
            data.enso.tick(level, DisasterData.day(level), level.getRandom());
            naturalSpawns(level, data);
        }
    }

    // ------------------------------------------------------------------ wind

    private static void updateWind(DisasterData data, RandomSource r) {
        data.windAngle += (r.nextFloat() - 0.5f) * 0.03f;
        float target = 0.08f + (Mth.sin(data.windAngle * 3.1f) * 0.5f + 0.5f) * 0.12f;
        data.windSpeed += (target - data.windSpeed) * 0.02f;
    }

    // ------------------------------------------------------------------ cold fronts

    /**
     * Keeps a squall line of thunderstorms going along each front's leading edge near players, weakens the cells
     * left behind in the cold air, and veers the wind to blow from behind the front once it has passed.
     */
    private static void updateFronts(ServerLevel level, DisasterData data) {
        if (data.fronts.isEmpty()) return;
        RandomSource r = level.getRandom();
        for (ColdFront f : data.fronts) {
            if (f.life() < 0.3f) continue;
            boolean passed = false;
            for (ServerPlayer p : level.players()) {
                double px = p.getX(), pz = p.getZ();
                if (!f.covers(px, pz)) continue;
                double s = f.ahead(px, pz);
                if (s < -50 && s > -800) passed = true;
                if (s > 900 || s < -400) continue;
                // the part of the front nearest the player and the squall-line cells along it
                double fx = px - f.dirX * s, fz = pz - f.dirZ * s, mid = f.along(fx, fz);
                int cells = 0;
                for (StormSystem st : data.storms) {
                    if (Math.abs(f.ahead(st.x, st.z)) < 120 && Math.abs(f.along(st.x, st.z) - mid) < 450) cells++;
                }
                if (cells < 3 && data.storms.size() < Config.MAX_STORMS.get() * 3) {
                    double off = (r.nextDouble() - 0.5) * 800;
                    double sx = fx - f.dirZ * off + f.dirX * 20, sz = fz + f.dirX * off + f.dirZ * 20;
                    StormSystem st = spawnStorm(level, data, sx, sz, r.nextFloat() < 0.18f * f.strength, 0.55f + 0.4f * f.strength);
                    st.energy = 0.35f + 0.2f * f.strength; // squall-line cells start as mature showers
                    st.vx = f.dirX * f.speed;
                    st.vz = f.dirZ * f.speed;
                    st.updateDerived();
                }
            }
            // cells left behind in the cold, stable air die out
            for (StormSystem st : data.storms) {
                if (f.covers(st.x, st.z) && f.ahead(st.x, st.z) < -180) st.energy = Math.max(0f, st.energy - 0.01f);
            }
            if (passed) {
                // wind shift: behind the front the wind blows the way the front travels
                double target = Math.atan2(f.dirZ, f.dirX);
                float diff = (float) Math.atan2(Math.sin(target - data.windAngle), Math.cos(target - data.windAngle));
                data.windAngle += diff * 0.03f;
            }
        }
    }

    /** A cold front {@code distance} blocks from the player, moving towards them (from the NW; from the SW in the south). */
    public static ColdFront startColdFront(ServerLevel level, DisasterData data, double px, double pz, int distance, float strength) {
        RandomSource r = level.getRandom();
        double angle = (data.southern ? -Math.PI / 4 : Math.PI / 4) + (r.nextDouble() - 0.5) * 0.6;
        ColdFront f = ColdFront.create(data.newId(), px - Math.cos(angle) * distance,
                pz - Math.sin(angle) * distance, angle, strength, 30000 + r.nextInt(12000));
        data.fronts.add(f);
        data.setDirty();
        return f;
    }

    // ------------------------------------------------------------------ storms

    public static StormSystem spawnStorm(ServerLevel level, DisasterData data, double x, double z, boolean supercell, float potential) {
        RandomSource r = level.getRandom();
        StormSystem s = new StormSystem();
        s.id = data.newId();
        s.x = x;
        s.z = z;
        s.supercell = supercell;
        s.potential = Mth.clamp(potential, 0.2f, 1f);
        s.energy = 0.05f;
        s.maxAge = (supercell ? 14000 : 8000) + r.nextInt(6000);
        // supercells are "right movers": they deviate from the mean wind
        float angle = data.windAngle + (supercell ? 0.35f : 0f) + (r.nextFloat() - 0.5f) * 0.3f;
        double speed = data.windSpeed * (supercell ? 0.9 : 1.1);
        s.vx = Math.cos(angle) * speed;
        s.vz = Math.sin(angle) * speed;
        s.updateDerived();
        data.storms.add(s);
        return s;
    }

    private static void updateStorms(ServerLevel level, DisasterData data) {
        RandomSource r = level.getRandom();
        double growthMul = Config.STORM_GROWTH.get();
        Iterator<StormSystem> it = data.storms.iterator();
        while (it.hasNext()) {
            StormSystem s = it.next();
            s.age += 20;

            TornadoEntity tornado = s.tornado != null && level.getEntity(s.tornado) instanceof TornadoEntity t && t.isAlive() ? t : null;
            if (tornado != null) {
                // the parent storm follows its tornado
                s.x = tornado.getX();
                s.z = tornado.getZ();
            } else {
                s.x += s.vx * 20;
                s.z += s.vz * 20;
                if (s.tornado != null && !data.tornadoes.containsKey(s.tornado)) {
                    // tornado roped out: the storm cycles back down
                    s.tornado = null;
                    s.energy = Math.min(s.energy, 0.6f);
                    s.warningTicks = 0;
                }
            }

            if (s.scriptVariant >= 0) {
                tickScript(level, s, tornado);
            } else {
                Atmosphere.Reading air = Atmosphere.sample(level, s.x, s.z);
                float cap = s.supercell ? s.potential : Math.min(s.potential, 0.5f);
                float growth = (float) (0.0035f * growthMul * (0.4f + air.humidity()));
                if (air.humidity() < 0.2f || air.temperature() < 4f) growth = -0.004f;
                if (s.energy > cap) growth = -0.002f;
                if (s.age > s.maxAge * 0.7f) growth = -0.006f;
                if (tornado != null) growth = Math.max(growth, 0f);
                s.energy = Mth.clamp(s.energy + growth, 0f, 1f);
            }
            s.updateDerived();

            if ((s.energy <= 0.01f && s.age > 600) || s.age > s.maxAge) {
                it.remove();
                continue;
            }

            if (Config.STORM_LIGHTNING.get() && s.stage.ordinal() >= StormStage.THUNDERSTORM.ordinal()
                    && r.nextFloat() < 0.25f + s.energy * 0.6f) {
                strikeLightning(level, s, r);
            }

            if (s.scriptVariant >= 0) continue;

            // ordinary (non-supercell) thunderstorms occasionally drop a weak landspout
            if (!s.supercell && s.stage == StormStage.THUNDERSTORM && s.tornado == null && s.tornadoesSpawned == 0
                    && r.nextFloat() < 0.004f * growthMul) {
                spawnLandspout(level, data, s, r);
            }

            if (s.stage == StormStage.TORNADO_WARNING && s.tornado == null && s.tornadoesSpawned < 2) {
                s.warningTicks += 20;
                if (s.warningTicks >= 400) tryTouchdown(level, data, s, r);
            } else if (s.stage.ordinal() < StormStage.TORNADO_WARNING.ordinal()) {
                s.warningTicks = 0;
            }
        }
    }

    private static void tryTouchdown(ServerLevel level, DisasterData data, StormSystem s, RandomSource r) {
        BlockPos pos = BlockPos.containing(s.x, level.getSeaLevel(), s.z);
        if (!level.isPositionEntityTicking(pos)) return; // stays a radar-indicated threat until a player is near
        if (data.tornadoes.size() >= Config.MAX_TORNADOES.get()) return;
        float p = Mth.clamp((s.potential - 0.6f) / 0.4f, 0f, 1f);
        int category = Mth.clamp((int) Math.round(1 + p * 2.5 + r.nextGaussian() * 0.9), 1, Config.MAX_INTENSITY.get());
        Holder<Biome> biome = level.getBiome(pos);
        TornadoVariant variant;
        float roll = r.nextFloat();
        if (Atmosphere.isWater(biome)) variant = TornadoVariant.WATERSPOUT;
        else if (category >= 5 && s.potential > 0.92f && roll < 0.3f) variant = TornadoVariant.EL_RENO;
        else if (category >= 4 && roll < 0.35f) variant = TornadoVariant.WEDGE;
        else if (category >= 3 && roll < 0.3f) variant = TornadoVariant.MULTIVORTEX;
        else if (category <= 2 && roll < 0.25f) variant = TornadoVariant.ROPE;
        else variant = TornadoVariant.CLASSIC;
        if (variant == TornadoVariant.WATERSPOUT) category = Math.min(category, 3);
        double heading = Math.atan2(s.vz, s.vx);
        int life = (int) ((2400 + r.nextInt(4800)) * Config.TORNADO_LIFETIME.get());
        TornadoEntity t = TornadoEntity.spawn(level, variant, s.x, s.z, category + r.nextFloat() * 0.9f, heading, life, s.id);
        if (t != null) {
            s.tornado = t.getUUID();
            s.tornadoesSpawned++;
            reportTornado(level, t);
        }
    }

    /** How long an ordered tornado's storm shows its wall cloud, and then the tornado warning, before touchdown. */
    public static final int SCRIPT_WALL_CLOUD = 400, SCRIPT_WARNING = 400;

    /**
     * A supercell parked over (x, z) that goes through the whole tornado sequence: wall cloud, tornado warning, and
     * then the ordered tornado lowering out of the cloud and heading for (targetX, targetZ).
     */
    public static StormSystem startTornadoStorm(ServerLevel level, DisasterData data, double x, double z, TornadoVariant variant,
                                                TornadoVariant fireShape, float intensity, double targetX, double targetZ) {
        StormSystem s = spawnStorm(level, data, x, z, true, 1f);
        s.vx = s.vz = 0; // stays put until the tornado drags it along
        s.energy = StormStage.WALL_CLOUD.threshold + 0.02f;
        s.maxAge = 40000;
        s.scriptVariant = variant.ordinal();
        s.scriptShape = fireShape == null ? -1 : fireShape.ordinal();
        s.scriptIntensity = intensity;
        s.targetX = targetX;
        s.targetZ = targetZ;
        s.updateDerived();
        alertScripted(level, s);
        data.setDirty();
        return s;
    }

    /** Ordered tornado: holds the storm in its current stage until the next one is due, then touches down. */
    private static void tickScript(ServerLevel level, StormSystem s, TornadoEntity tornado) {
        if (s.tornadoesSpawned > 0) {
            if (tornado == null) s.scriptVariant = -1; // it has roped out: from now on an ordinary storm
            return;
        }
        s.scriptTicks += 20;
        boolean warning = s.scriptTicks >= SCRIPT_WALL_CLOUD;
        s.energy = warning ? StormStage.TORNADO_WARNING.threshold + 0.05f : StormStage.WALL_CLOUD.threshold + 0.02f;
        s.updateDerived();
        alertScripted(level, s);
        if (s.scriptTicks < SCRIPT_WALL_CLOUD + SCRIPT_WARNING) return;
        if (!level.isPositionEntityTicking(BlockPos.containing(s.x, level.getSeaLevel(), s.z))) return;
        TornadoVariant[] all = TornadoVariant.values();
        TornadoVariant variant = all[Mth.clamp(s.scriptVariant, 0, all.length - 1)];
        double dx = s.targetX - s.x, dz = s.targetZ - s.z;
        double heading = dx * dx + dz * dz < 4 ? level.getRandom().nextDouble() * Math.PI * 2 : Math.atan2(dz, dx);
        TornadoEntity t = TornadoEntity.spawn(level, variant, s.x, s.z, s.scriptIntensity, heading,
                (int) (3000 * Config.TORNADO_LIFETIME.get()), s.id);
        if (t == null) return;
        if (t instanceof com.naturaldisasters.entity.FirenadoEntity fire && s.scriptShape >= 0) {
            fire.setBaseShape(all[Mth.clamp(s.scriptShape, 0, all.length - 1)], level.getRandom());
        }
        s.tornado = t.getUUID();
        s.tornadoesSpawned++;
        reportTornado(level, t);
    }

    /** Wall cloud and tornado warning alerts of an ordered storm, sent to everyone within 1000 blocks. */
    private static void alertScripted(ServerLevel level, StormSystem s) {
        for (ServerPlayer p : level.players()) {
            double d = Math.sqrt(s.distanceSqr(p.getX(), p.getZ()));
            if (d > 1000) continue;
            StormStage already = s.alerted.get(p.getUUID());
            if (already != null && already.ordinal() >= s.stage.ordinal()) continue;
            if (s.stage == StormStage.TORNADO_WARNING) alertTornadoWarning(p, s, d);
            else if (s.stage == StormStage.WALL_CLOUD) alertWallCloud(p, s, d);
        }
    }

    private static void alertTornadoWarning(ServerPlayer p, StormSystem s, double d) {
        s.alerted.put(p.getUUID(), StormStage.TORNADO_WARNING);
        Component dir = Component.translatable(compassKey(p.getX(), p.getZ(), s.x, s.z));
        int dist = (int) d;
        p.sendSystemMessage(Component.translatable("alert.naturaldisasters.tornado_warning", dist, dir)
                .withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
        p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 70, 20));
        p.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("alert.naturaldisasters.tornado_warning.title")
                .withStyle(ChatFormatting.RED, ChatFormatting.BOLD)));
        p.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("alert.naturaldisasters.tornado_warning.subtitle", dist, dir)
                .withStyle(ChatFormatting.GOLD)));
        com.naturaldisasters.util.Sounds.toPlayer(p, ModRegistry.WEATHER_ALERT.get(), SoundSource.MASTER, 1f, 1f);
    }

    private static void alertWallCloud(ServerPlayer p, StormSystem s, double d) {
        s.alerted.put(p.getUUID(), StormStage.WALL_CLOUD);
        Component dir = Component.translatable(compassKey(p.getX(), p.getZ(), s.x, s.z));
        p.sendSystemMessage(Component.translatable("alert.naturaldisasters.wall_cloud", (int) d, dir)
                .withStyle(ChatFormatting.YELLOW));
        com.naturaldisasters.util.Sounds.toPlayer(p, ModRegistry.WEATHER_ALERT.get(), SoundSource.MASTER, 0.6f, 1.2f);
    }

    private static void spawnLandspout(ServerLevel level, DisasterData data, StormSystem s, RandomSource r) {
        BlockPos pos = BlockPos.containing(s.x, level.getSeaLevel(), s.z);
        if (!level.isPositionEntityTicking(pos) || data.tornadoes.size() >= Config.MAX_TORNADOES.get()) return;
        if (Atmosphere.isWater(level.getBiome(pos))) return;
        TornadoEntity t = TornadoEntity.spawn(level, TornadoVariant.LANDSPOUT, s.x, s.z, 1f + r.nextFloat() * 0.9f,
                Math.atan2(s.vz, s.vx), (int) ((900 + r.nextInt(1200)) * Config.TORNADO_LIFETIME.get()), s.id);
        if (t != null) {
            s.tornado = t.getUUID();
            s.tornadoesSpawned++;
            reportTornado(level, t);
        }
    }

    private static void strikeLightning(ServerLevel level, StormSystem s, RandomSource r) {
        double a = r.nextDouble() * Math.PI * 2, d = Math.sqrt(r.nextDouble()) * s.radius * 0.7;
        int x = Mth.floor(s.x + Math.cos(a) * d), z = Mth.floor(s.z + Math.sin(a) * d);
        BlockPos col = new BlockPos(x, level.getSeaLevel(), z);
        if (!level.isPositionEntityTicking(col)) return;
        if (level.getNearestPlayer(x, col.getY(), z, 220, false) == null) return;
        BlockPos pos = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, col);
        LightningBolt bolt = net.minecraft.world.entity.EntityTypes.LIGHTNING_BOLT.create(level, net.minecraft.world.entity.EntitySpawnReason.TRIGGERED);
        if (bolt == null) return;
        bolt.snapTo(Vec3.atBottomCenterOf(pos));
        level.addFreshEntity(bolt);
    }

    private static void controlVanillaWeather(ServerLevel level, DisasterData data) {
        // vanilla weather is shared by the whole server: only the overworld's weather systems drive it
        if (level.dimension() != net.minecraft.world.level.Level.OVERWORLD) return;
        ForcedWeather forced = data.forced(level);
        if (forced != ForcedWeather.AUTO) {
            boolean rain = forced == ForcedWeather.RAIN || forced == ForcedWeather.THUNDER;
            boolean thunder = forced == ForcedWeather.THUNDER;
            if (level.getWeatherData().isRaining() != rain || level.getWeatherData().isThundering() != thunder) {
                level.getServer().setWeatherParameters(rain ? 0 : 6000, rain ? 6000 : 0, rain, thunder);
            }
            return;
        }
        if (!Config.CONTROL_VANILLA_WEATHER.get()) return;
        boolean rain = false, thunder = false;
        for (ServerPlayer p : level.players()) {
            for (Hurricane h : data.hurricanes) {
                double dx = p.getX() - h.x, dz = p.getZ() - h.z, r = h.radius + 150;
                if (dx * dx + dz * dz < r * r) {
                    rain = true;
                    thunder |= h.category() >= 1;
                }
            }
            for (ColdFront f : data.fronts) {
                rain |= f.raining(p.getX(), p.getZ());
                thunder |= f.thundering(p.getX(), p.getZ());
            }
            for (StormSystem s : data.storms) {
                double r = s.radius + 150;
                double d2 = s.distanceSqr(p.getX(), p.getZ());
                if (d2 < r * r) rain = true;
                double rt = s.radius + 100;
                if (s.stage.ordinal() >= StormStage.THUNDERSTORM.ordinal() && d2 < rt * rt) thunder = true;
            }
        }
        if (level.getWeatherData().isRaining() != rain || level.getWeatherData().isThundering() != thunder) {
            level.getServer().setWeatherParameters(rain ? 0 : 6000, rain ? 6000 : 0, rain, thunder);
        }
    }

    private static void sendAlerts(ServerLevel level, DisasterData data) {
        for (ColdFront f : data.fronts) {
            if (f.life() < 0.3f) continue;
            for (ServerPlayer p : level.players()) {
                double s = f.ahead(p.getX(), p.getZ());
                if (!f.covers(p.getX(), p.getZ()) || s < 0 || s > 900 || !f.warned.add(p.getUUID())) continue;
                double fx = p.getX() - f.dirX * s, fz = p.getZ() - f.dirZ * s;
                Component dir = Component.translatable(compassKey(p.getX(), p.getZ(), fx, fz));
                p.sendSystemMessage(Component.translatable("alert.naturaldisasters.cold_front", dir, (int) s, Math.round(11 * f.strength))
                        .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
                com.naturaldisasters.util.Sounds.toPlayer(p, ModRegistry.WEATHER_ALERT.get(), SoundSource.MASTER, 1f, 0.9f);
            }
        }
        for (Hurricane h : data.hurricanes) {
            if (h.category() < 1) continue;
            for (ServerPlayer p : level.players()) {
                double dx = p.getX() - h.x, dz = p.getZ() - h.z;
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d > h.radius + 500) continue;
                alertHurricane(p, h);
            }
        }
        for (StormSystem s : data.storms) {
            if (s.stage.ordinal() < StormStage.WALL_CLOUD.ordinal()) continue;
            for (ServerPlayer p : level.players()) {
                double d = Math.sqrt(s.distanceSqr(p.getX(), p.getZ()));
                StormStage already = s.alerted.get(p.getUUID());
                int alreadyOrd = already == null ? -1 : already.ordinal();
                if (s.stage == StormStage.TORNADO_WARNING && alreadyOrd < StormStage.TORNADO_WARNING.ordinal() && d < 600) {
                    alertTornadoWarning(p, s, d);
                } else if (s.stage == StormStage.WALL_CLOUD && alreadyOrd < StormStage.WALL_CLOUD.ordinal() && d < 450) {
                    alertWallCloud(p, s, d);
                }
            }
        }
    }

    /** Hurricane warning (chat, title and alert sound), sent once per player and hurricane. */
    public static void alertHurricane(ServerPlayer p, Hurricane h) {
        if (!h.warned.add(p.getUUID())) return;
        int d = (int) Math.sqrt(h.distanceSqr(p.getX(), p.getZ()));
        Component dir = Component.translatable(compassKey(p.getX(), p.getZ(), h.x, h.z));
        p.sendSystemMessage(Component.translatable("alert.naturaldisasters.hurricane", h.category(), d, dir)
                .withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD));
        p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 80, 20));
        p.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("alert.naturaldisasters.hurricane.title", h.category())
                .withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD)));
        p.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("alert.naturaldisasters.hurricane.subtitle", d, dir)
                .withStyle(ChatFormatting.WHITE)));
        com.naturaldisasters.util.Sounds.toPlayer(p, ModRegistry.WEATHER_ALERT.get(), SoundSource.MASTER, 1f, 0.8f);
    }

    /** Big on-screen warning with a chat line and the alert sound (volcano and other machine warnings). */
    public static void alertTitle(ServerPlayer p, Component title, Component subtitle, Component chat, ChatFormatting colour, float pitch) {
        p.sendSystemMessage(chat.copy().withStyle(colour, ChatFormatting.BOLD));
        p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 80, 20));
        p.connection.send(new ClientboundSetTitleTextPacket(title.copy().withStyle(colour, ChatFormatting.BOLD)));
        p.connection.send(new ClientboundSetSubtitleTextPacket(subtitle.copy().withStyle(ChatFormatting.WHITE)));
        com.naturaldisasters.util.Sounds.toPlayer(p, ModRegistry.WEATHER_ALERT.get(), SoundSource.MASTER, 1f, pitch);
    }

    public static String compassKey(double fromX, double fromZ, double toX, double toZ) {
        double bearing = Math.toDegrees(Math.atan2(toX - fromX, -(toZ - fromZ)));
        int idx = Math.floorMod((int) Math.round(bearing / 45.0), 8);
        return "direction.naturaldisasters." + new String[]{"n", "ne", "e", "se", "s", "sw", "w", "nw"}[idx];
    }

    // ------------------------------------------------------------------ natural formation

    private static void naturalSpawns(ServerLevel level, DisasterData data) {
        RandomSource r = level.getRandom();
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator()) continue;
            double px = p.getX(), pz = p.getZ();

            if (Config.WEATHER_ENGINE.get() && data.forced(level) == ForcedWeather.AUTO) {
                int nearby = 0;
                for (StormSystem s : data.storms) if (s.distanceSqr(px, pz) < 900 * 900) nearby++;
                if (nearby < Config.MAX_STORMS.get()) {
                    Atmosphere.FrontAnalysis fa = Atmosphere.analyzeFronts(level, px, pz);
                    double freq = Config.STORM_FREQUENCY.get();
                    float enso = data.ensoStrength(level);
                    // unstable air mostly builds ordinary thunderstorms; only about one convective storm in three
                    // organises into a supercell (fewer in calm air, more in very unstable air)
                    float instability = fa.instability();
                    double superChance = freq * instability * instability * 0.03 * data.enso.supercellFactor(enso, data.southern);
                    double stormChance = freq * instability * 0.04;
                    double rainChance = freq * fa.avgHumidity() * 0.025 * data.enso.rainFactor(enso, data.southern);
                    double roll = r.nextDouble();
                    if (roll < superChance) {
                        Vec3 pos = upwindSpawn(data, px, pz, r);
                        float potential = 0.7f + instability * 0.3f + r.nextFloat() * 0.1f;
                        spawnStorm(level, data, pos.x, pos.z, true, potential);
                    } else if (roll < superChance + stormChance) {
                        Vec3 pos = upwindSpawn(data, px, pz, r);
                        spawnStorm(level, data, pos.x, pos.z, false, 0.5f + instability * 0.15f);
                    } else if (roll < superChance + stormChance + rainChance) {
                        Vec3 pos = upwindSpawn(data, px, pz, r);
                        spawnStorm(level, data, pos.x, pos.z, false, 0.3f + fa.avgHumidity() * 0.25f);
                    }
                }
            }

            double disasters = Config.DISASTER_FREQUENCY.get();
            if (Config.EARTHQUAKES.get() && data.earthquakes.isEmpty() && r.nextDouble() < Config.EARTHQUAKE_CHANCE.get() * disasters) {
                BlockPos c = p.blockPosition().offset(r.nextInt(129) - 64, 0, r.nextInt(129) - 64);
                // Gutenberg-Richter-like: many small quakes, few big ones (~7% above M6, ~3% above M7)
                float magnitude = (float) Math.min(9.5, 2.5 + -Math.log(1 - r.nextDouble()) * 1.3);
                Earthquake quake = startEarthquake(level, data, c, magnitude);
                // strong quakes near the sea can set off a tsunami
                if (Config.TSUNAMIS.get() && quake.magnitude >= 6.5f && r.nextFloat() < (quake.magnitude - 6f) / 3f) {
                    startTsunami(level, data, px, pz, (quake.magnitude - 6f) * 5f + 4f, 320, 260);
                }
            }

            // hurricanes form over the open ocean; La Nina favours them in the north, El Nino suppresses them
            if (Config.HURRICANES.get() && data.hurricanes.isEmpty() && nearOcean(level, px, pz)) {
                float enso = data.ensoStrength(level);
                double ensoFactor = switch (data.enso.phase) {
                    case LA_NINA -> 1 + (data.southern ? -0.3 : 0.6) * enso;
                    case EL_NINO -> 1 + (data.southern ? 0.3 : -0.5) * enso;
                    default -> 1;
                };
                if (r.nextDouble() < Config.HURRICANE_CHANCE.get() * disasters * ensoFactor) {
                    float potential = 1f + (float) Math.min(4.9, -Math.log(1 - r.nextDouble()) * 1.6);
                    startHurricane(level, data, px, pz, potential, 900 + r.nextInt(500), false);
                }
            }

            // cold fronts sweep in from upwind every so often
            if (Config.COLD_FRONTS.get() && data.fronts.isEmpty() && data.forced(level) == ForcedWeather.AUTO
                    && r.nextDouble() < Config.COLD_FRONT_CHANCE.get() * disasters) {
                startColdFront(level, data, px, pz, 1100 + r.nextInt(600), 0.4f + r.nextFloat() * 0.6f);
            }

            // undersea earthquake: felt weakly on the coast, then the wave arrives
            if (Config.TSUNAMIS.get() && data.tsunamis.isEmpty() && r.nextDouble() < Config.TSUNAMI_CHANCE.get() * disasters
                    && nearOcean(level, px, pz)) {
                float magnitude = 7f + r.nextFloat() * 2f;
                int distance = 260 + r.nextInt(160);
                Tsunami wave = startTsunami(level, data, px, pz, (magnitude - 6f) * 5f + 4f, distance, 260);
                if (wave != null) {
                    startEarthquake(level, data, BlockPos.containing(wave.originX, level.getSeaLevel() - 20, wave.originZ), magnitude);
                }
            }

            if (Config.SANDSTORMS.get() && Atmosphere.isDesertLike(level.getBiome(p.blockPosition()))
                    && r.nextDouble() < Config.SANDSTORM_CHANCE.get() * disasters * data.enso.sandstormFactor(data.ensoStrength(level), data.southern)) {
                boolean near = false;
                for (Sandstorm s : data.sandstorms) {
                    double dx = s.x - px, dz = s.z - pz;
                    if (dx * dx + dz * dz < 400 * 400) near = true;
                }
                if (!near) startSandstorm(level, data, px - Math.cos(data.windAngle) * 80, pz - Math.sin(data.windAngle) * 80);
            }
        }
    }

    /** True when there is ocean within ~350 blocks of a point. */
    private static boolean nearOcean(ServerLevel level, double x, double z) {
        for (int ring = 150; ring <= 350; ring += 100) {
            for (int i = 0; i < 12; i++) {
                double a = i / 12.0 * Math.PI * 2;
                BlockPos pos = BlockPos.containing(x + Math.cos(a) * ring, level.getSeaLevel(), z + Math.sin(a) * ring);
                if (level.getBiome(pos).is(net.minecraft.tags.BiomeTags.IS_OCEAN)) return true;
            }
        }
        return false;
    }

    /** A point 250-450 blocks upwind of the player so the storm drifts towards them. */
    public static Vec3 upwindSpawn(DisasterData data, double px, double pz, RandomSource r) {
        double dist = 250 + r.nextDouble() * 200;
        double side = (r.nextDouble() - 0.5) * 300;
        double ux = -Math.cos(data.windAngle), uz = -Math.sin(data.windAngle);
        return new Vec3(px + ux * dist - uz * side, 0, pz + uz * dist + ux * side);
    }

    public static Earthquake startEarthquake(ServerLevel level, DisasterData data, BlockPos center, float magnitude) {
        Earthquake q = Earthquake.create(data.newId(), center, magnitude, level.getRandom());
        data.earthquakes.add(q);
        return q;
    }

    /**
     * Starts a tsunami in the nearest ocean around a player, {@code distance} blocks away, heading for the player.
     * @return the tsunami, or null if there is no ocean nearby
     */
    public static Tsunami startTsunami(ServerLevel level, DisasterData data, double px, double pz, float height,
                                       int distance, float width) {
        // try the requested distance, then closer, then further away (small seas, wide oceans)
        double bestAngle = Double.NaN;
        int requested = distance;
        for (double scale : new double[]{1.0, 0.7, 1.4}) {
            distance = (int) (requested * scale);
            for (int i = 0; i < 48 && Double.isNaN(bestAngle); i++) {
                double a = i / 48.0 * Math.PI * 2;
                boolean open = true;
                for (double f : new double[]{1.0, 0.85, 1.15}) {
                    BlockPos pos = BlockPos.containing(px + Math.cos(a) * distance * f, level.getSeaLevel(),
                            pz + Math.sin(a) * distance * f);
                    if (!level.getBiome(pos).is(net.minecraft.tags.BiomeTags.IS_OCEAN)) open = false;
                }
                if (open) bestAngle = a;
            }
            if (!Double.isNaN(bestAngle)) break;
        }
        if (Double.isNaN(bestAngle)) return null;
        double ox = px + Math.cos(bestAngle) * distance, oz = pz + Math.sin(bestAngle) * distance;
        Tsunami t = Tsunami.create(data.newId(), ox, oz, -Math.cos(bestAngle), -Math.sin(bestAngle), width, height,
                level.getSeaLevel() - 1);
        data.tsunamis.add(t);
        for (ServerPlayer p : level.players()) {
            double d = Math.sqrt(p.distanceToSqr(ox, p.getY(), oz));
            if (d > distance + 400) continue;
            Component dir = Component.translatable(compassKey(p.getX(), p.getZ(), ox, oz));
            int h = Math.round(height);
            p.sendSystemMessage(Component.translatable("alert.naturaldisasters.tsunami", h, dir).withStyle(ChatFormatting.DARK_AQUA, ChatFormatting.BOLD));
            p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 80, 20));
            p.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("alert.naturaldisasters.tsunami.title")
                    .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD)));
            p.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("alert.naturaldisasters.tsunami.subtitle", h, dir)
                    .withStyle(ChatFormatting.WHITE)));
            com.naturaldisasters.util.Sounds.toPlayer(p, ModRegistry.WEATHER_ALERT.get(), SoundSource.MASTER, 1f, 0.7f);
        }
        return t;
    }

    /**
     * Forms a hurricane over the nearest open ocean {@code distance} blocks from the player, heading towards them.
     * {@code mature} hurricanes start at their full strength (command), natural ones grow from a tropical storm.
     */
    public static Hurricane startHurricane(ServerLevel level, DisasterData data, double px, double pz, float potential,
                                           int distance, boolean mature) {
        for (double scale : new double[]{1.0, 0.6, 0.35}) {
            int dist = (int) (distance * scale);
            for (int i = 0; i < 32; i++) {
                double a = i / 32.0 * Math.PI * 2;
                double ox = px + Math.cos(a) * dist, oz = pz + Math.sin(a) * dist;
                if (!level.getBiome(BlockPos.containing(ox, level.getSeaLevel(), oz)).is(net.minecraft.tags.BiomeTags.IS_OCEAN)) continue;
                float heading = (float) Math.atan2(pz - oz, px - ox);
                Hurricane h = Hurricane.create(data.newId(), ox, oz, potential, data.southern, heading, level.getRandom());
                if (mature) h.intensity = h.potential;
                data.hurricanes.add(h);
                return h;
            }
        }
        return null;
    }

    /** Nearest ocean point within {@code maxDistance} blocks of (x, z), searched in rings moving outwards, or null. */
    public static Vec3 nearestOcean(ServerLevel level, double x, double z, int maxDistance) {
        for (int ring = 64; ring <= maxDistance; ring += 48) {
            int n = Math.max(16, ring / 12);
            for (int i = 0; i < n; i++) {
                double a = i / (double) n * Math.PI * 2;
                double ox = x + Math.cos(a) * ring, oz = z + Math.sin(a) * ring;
                if (level.getBiome(BlockPos.containing(ox, level.getSeaLevel(), oz)).is(net.minecraft.tags.BiomeTags.IS_OCEAN)) {
                    return new Vec3(ox, 0, oz);
                }
            }
        }
        return null;
    }

    /**
     * A mature hurricane over the nearest ocean within {@code maxDistance} blocks of (x, z), heading for that point.
     * It forms a little further out at sea than the coast so it comes ashore. Null when there is no ocean in range.
     */
    public static Hurricane startHurricaneFromNearestOcean(ServerLevel level, DisasterData data, double x, double z,
                                                           float potential, int maxDistance) {
        Vec3 sea = nearestOcean(level, x, z, maxDistance);
        if (sea == null) return null;
        double dx = sea.x - x, dz = sea.z - z, len = Math.max(1, Math.sqrt(dx * dx + dz * dz));
        double ox = sea.x, oz = sea.z;
        for (int extra = 50; extra <= 300; extra += 50) {
            double tx = sea.x + dx / len * extra, tz = sea.z + dz / len * extra;
            if (!level.getBiome(BlockPos.containing(tx, level.getSeaLevel(), tz)).is(net.minecraft.tags.BiomeTags.IS_OCEAN)) break;
            ox = tx;
            oz = tz;
        }
        Hurricane h = Hurricane.create(data.newId(), ox, oz, potential, data.southern, (float) Math.atan2(z - oz, x - ox), level.getRandom());
        h.intensity = h.potential;
        data.hurricanes.add(h);
        data.setDirty();
        return h;
    }

    public static Sandstorm startSandstorm(ServerLevel level, DisasterData data, double x, double z) {
        Sandstorm s = Sandstorm.create(data.newId(), x, z, level.getRandom());
        data.sandstorms.add(s);
        return s;
    }

    // ------------------------------------------------------------------ tornado registry

    public static void reportTornado(ServerLevel level, TornadoEntity t) {
        DisasterData data = DisasterData.get(level);
        data.tornadoes.put(t.getUUID(), new DisasterData.TornadoInfo(t.getUUID(), t.getX(), t.getZ(),
                t.getCategory(), t.getVariant(), t.getCoreRadius(), level.getGameTime()));
    }

    public static void removeTornado(ServerLevel level, UUID id) {
        DisasterData.get(level).tornadoes.remove(id);
    }

    public static void onTornadoReplaced(ServerLevel level, TornadoEntity old, TornadoEntity replacement) {
        DisasterData data = DisasterData.get(level);
        data.tornadoes.remove(old.getUUID());
        for (StormSystem s : data.storms) {
            if (old.getUUID().equals(s.tornado)) s.tornado = replacement.getUUID();
        }
        reportTornado(level, replacement);
    }

    public static boolean isTornadoThreat(ServerLevel level, BlockPos pos, int radius, int minCategory) {
        DisasterData data = DisasterData.get(level);
        double r2 = (double) radius * radius;
        for (DisasterData.TornadoInfo t : data.tornadoes.values()) {
            if (t.category() < minCategory) continue;
            double dx = t.x() - (pos.getX() + 0.5), dz = t.z() - (pos.getZ() + 0.5);
            if (dx * dx + dz * dz <= r2) return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ client sync

    private static void syncClients(ServerLevel level, DisasterData data) {
        double r2 = SYNC_RANGE * SYNC_RANGE;
        for (ServerPlayer p : level.players()) {
            double px = p.getX(), pz = p.getZ();
            List<WeatherSyncPayload.Storm> storms = new ArrayList<>();
            for (StormSystem s : data.storms) {
                if (s.distanceSqr(px, pz) > r2) continue;
                storms.add(new WeatherSyncPayload.Storm(s.id, (float) s.x, (float) s.z, s.radius, s.energy,
                        s.stage.ordinal(), s.supercell, (float) s.vx, (float) s.vz));
            }
            List<WeatherSyncPayload.Tornado> tornadoes = new ArrayList<>();
            for (DisasterData.TornadoInfo t : data.tornadoes.values()) {
                double dx = t.x() - px, dz = t.z() - pz;
                if (dx * dx + dz * dz > r2) continue;
                tornadoes.add(new WeatherSyncPayload.Tornado((float) t.x(), (float) t.z(), t.radius(), t.category(), t.variant().ordinal()));
            }
            List<WeatherSyncPayload.Zone> sand = new ArrayList<>();
            for (Sandstorm s : data.sandstorms) {
                sand.add(new WeatherSyncPayload.Zone((float) s.x, (float) s.z, s.radius, s.intensity()));
            }
            List<WeatherSyncPayload.Vent> vents = new ArrayList<>();
            for (Volcano v : data.volcanoesList) {
                if (v.phase == Volcano.Phase.PLANNED || v.phase == Volcano.Phase.BUILDING) continue;
                double dx = v.x - px, dz = v.z - pz;
                if (dx * dx + dz * dz > SYNC_RANGE * SYNC_RANGE) continue;
                vents.add(new WeatherSyncPayload.Vent(v.x, v.z, v.rimY(), v.craterRadius, v.phase.ordinal(), v.timer));
            }
            List<WeatherSyncPayload.Cyclone> cyclones = new ArrayList<>();
            for (Hurricane h : data.hurricanes) {
                double dx = h.x - px, dz = h.z - pz;
                if (dx * dx + dz * dz > (SYNC_RANGE + h.radius) * (SYNC_RANGE + h.radius)) continue;
                cyclones.add(new WeatherSyncPayload.Cyclone(h.id, (float) h.x, (float) h.z, (float) h.vx, (float) h.vz,
                        h.eyeRadius, h.radius, h.intensity, h.southern));
            }
            List<WeatherSyncPayload.Wave> waves = new ArrayList<>();
            for (Tsunami t : data.tsunamis) {
                waves.add(new WeatherSyncPayload.Wave((float) t.frontX(), (float) t.frontZ(), (float) t.dirX, (float) t.dirZ,
                        t.width, t.height, (float) t.speed, t.seaY));
            }
            List<WeatherSyncPayload.Zone> quakes = new ArrayList<>();
            for (Earthquake q : data.earthquakes) {
                quakes.add(new WeatherSyncPayload.Zone(q.center.getX(), q.center.getZ(), q.feltRadius(), q.magnitude));
            }
            List<WeatherSyncPayload.Front> fronts = new ArrayList<>();
            for (ColdFront f : data.fronts) {
                double s = f.ahead(px, pz);
                if (!f.covers(px, pz) || Math.abs(s) > 2000) continue;
                fronts.add(new WeatherSyncPayload.Front(f.id, (float) (px - f.dirX * s), (float) (pz - f.dirZ * s), (float) f.dirX,
                        (float) f.dirZ, f.length, f.strength * f.life(), f.speed));
            }
            Atmosphere.Reading air = Atmosphere.sample(level, px, pz);
            float pressure = air.pressure();
            for (StormSystem s : data.storms) {
                double d = Math.sqrt(s.distanceSqr(px, pz));
                if (d < s.radius * 2) pressure -= (float) (s.energy * 25 * (1 - d / (s.radius * 2)));
            }
            PacketDistributor.sendToPlayer(p, new WeatherSyncPayload(air.temperature(), air.humidity(), pressure,
                    data.windAngle, data.windSpeed, data.flood.levelAt(px, pz), storms, tornadoes, sand, quakes,
                    data.southern, data.enso.phase.ordinal(), data.ensoStrength(level), waves,
                    data.forced(level).ordinal(), cyclones, vents, fronts));
        }
    }
}
