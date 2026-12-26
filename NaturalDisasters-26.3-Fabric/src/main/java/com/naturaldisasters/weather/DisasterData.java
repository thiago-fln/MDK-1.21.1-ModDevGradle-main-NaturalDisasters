package com.naturaldisasters.weather;

import com.naturaldisasters.disaster.Earthquake;
import com.naturaldisasters.disaster.FloodManager;
import com.naturaldisasters.disaster.Hurricane;
import com.naturaldisasters.disaster.Sandstorm;
import com.naturaldisasters.disaster.Tsunami;
import com.naturaldisasters.disaster.Volcano;
import com.naturaldisasters.entity.TornadoVariant;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Per-dimension persistent state of every active weather system and disaster. */
public class DisasterData extends SavedData {
    public static final String NAME = "naturaldisasters";

    public final List<StormSystem> storms = new ArrayList<>();
    public final List<Earthquake> earthquakes = new ArrayList<>();
    public final List<Sandstorm> sandstorms = new ArrayList<>();
    public final List<Tsunami> tsunamis = new ArrayList<>();
    public final List<Hurricane> hurricanes = new ArrayList<>();
    public final List<Volcano> volcanoesList = new ArrayList<>();
    public final List<ColdFront> fronts = new ArrayList<>();
    /** Whether this world has volcanoes (chosen on the Create World screen, fixed afterwards). */
    public boolean volcanoes = HemisphereSetting.volcanoesForNewWorld();
    public final FloodManager flood = new FloodManager();
    public float windAngle = (float) (Math.random() * Math.PI * 2);
    public float windSpeed = 0.12f;
    public int nextId = 1;
    /** true = southern hemisphere (clockwise rotation, opposite ENSO effects). Fixed when the world is created. */
    public boolean southern = HemisphereSetting.forNewWorld();
    public final Enso enso = new Enso();
    /** Weather forced by /disaster weather (see {@link ForcedWeather}) and the game time it expires at. */
    public ForcedWeather forcedWeather = ForcedWeather.AUTO;
    public long forcedUntil;

    /** Live tornado positions reported by the entities themselves (transient). */
    public final Map<UUID, TornadoInfo> tornadoes = new HashMap<>();

    public record TornadoInfo(UUID id, double x, double z, int category, TornadoVariant variant, float radius, long lastSeen) {}

    public static final SavedDataType<DisasterData> TYPE = new SavedDataType<>(com.naturaldisasters.NaturalDisasters.id(NAME),
            DisasterData::new, CompoundTag.CODEC.xmap(DisasterData::load, d -> d.save(new CompoundTag())), null);

    public static DisasterData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TYPE);
    }

    public static long day(ServerLevel level) {
        return level.getOverworldClockTime() / 24000L;
    }

    /** Current ENSO strength (0 when neutral). */
    public float ensoStrength(ServerLevel level) {
        return enso.strength(day(level));
    }

    /** The weather currently forced by command, or AUTO once it has expired. */
    public ForcedWeather forced(ServerLevel level) {
        if (forcedWeather != ForcedWeather.AUTO && level.getGameTime() >= forcedUntil) {
            forcedWeather = ForcedWeather.AUTO;
            setDirty();
        }
        return forcedWeather;
    }

    public int newId() {
        setDirty();
        return nextId++;
    }

    public CompoundTag save(CompoundTag tag) {
        ListTag s = new ListTag();
        for (StormSystem storm : storms) s.add(storm.save());
        tag.put("storms", s);
        ListTag q = new ListTag();
        for (Earthquake e : earthquakes) q.add(e.save());
        tag.put("earthquakes", q);
        ListTag ss = new ListTag();
        for (Sandstorm e : sandstorms) ss.add(e.save());
        tag.put("sandstorms", ss);
        ListTag ts = new ListTag();
        for (Tsunami t : tsunamis) ts.add(t.save());
        tag.put("tsunamis", ts);
        ListTag hs = new ListTag();
        for (Hurricane h : hurricanes) hs.add(h.save());
        tag.put("hurricanes", hs);
        ListTag vs = new ListTag();
        for (Volcano v : volcanoesList) vs.add(v.save());
        tag.put("volcanoList", vs);
        ListTag fr = new ListTag();
        for (ColdFront f : fronts) fr.add(f.save());
        tag.put("fronts", fr);
        tag.putBoolean("volcanoes", volcanoes);
        tag.put("flood", flood.save());
        tag.putFloat("windAngle", windAngle);
        tag.putFloat("windSpeed", windSpeed);
        tag.putInt("nextId", nextId);
        tag.putBoolean("southern", southern);
        tag.put("enso", enso.save());
        tag.putInt("forcedWeather", forcedWeather.ordinal());
        tag.putLong("forcedUntil", forcedUntil);
        return tag;
    }

    public static DisasterData load(CompoundTag tag) {
        DisasterData d = new DisasterData();
        ListTag s = tag.getListOrEmpty("storms");
        for (int i = 0; i < s.size(); i++) d.storms.add(StormSystem.load(s.getCompoundOrEmpty(i)));
        ListTag q = tag.getListOrEmpty("earthquakes");
        for (int i = 0; i < q.size(); i++) d.earthquakes.add(Earthquake.load(q.getCompoundOrEmpty(i)));
        ListTag ss = tag.getListOrEmpty("sandstorms");
        for (int i = 0; i < ss.size(); i++) d.sandstorms.add(Sandstorm.load(ss.getCompoundOrEmpty(i)));
        ListTag ts = tag.getListOrEmpty("tsunamis");
        for (int i = 0; i < ts.size(); i++) d.tsunamis.add(Tsunami.load(ts.getCompoundOrEmpty(i)));
        ListTag hs = tag.getListOrEmpty("hurricanes");
        for (int i = 0; i < hs.size(); i++) d.hurricanes.add(Hurricane.load(hs.getCompoundOrEmpty(i)));
        ListTag vs = tag.getListOrEmpty("volcanoList");
        for (int i = 0; i < vs.size(); i++) d.volcanoesList.add(Volcano.load(vs.getCompoundOrEmpty(i)));
        ListTag fr = tag.getListOrEmpty("fronts");
        for (int i = 0; i < fr.size(); i++) d.fronts.add(ColdFront.load(fr.getCompoundOrEmpty(i)));
        d.volcanoes = tag.getBooleanOr("volcanoes", false); // worlds from before this option have none
        d.flood.load(tag.getCompoundOrEmpty("flood"));
        d.windAngle = tag.getFloatOr("windAngle", 0f);
        d.windSpeed = tag.contains("windSpeed") ? tag.getFloatOr("windSpeed", 0f) : 0.12f;
        d.nextId = Math.max(1, tag.getIntOr("nextId", 0));
        d.southern = tag.getBooleanOr("southern", false);
        d.enso.load(tag.getCompoundOrEmpty("enso"));
        d.forcedWeather = ForcedWeather.byId(tag.getIntOr("forcedWeather", 0));
        d.forcedUntil = tag.getLongOr("forcedUntil", 0L);
        return d;
    }
}
