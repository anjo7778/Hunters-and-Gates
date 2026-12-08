package com.huntersandgates.worldgen;

import com.huntersandgates.country.CountryModel.Country;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.saveddata.SavedData;

/** Frozen activation and terrain decisions. Legacy worlds retain their original all-site behavior. */
public final class WorldCitySavedData extends SavedData {
    public static final String NAME = "huntersgates_physical_cities";
    private final int schema;
    private final boolean enabled;
    private final String fingerprint;
    private final long terrainSeed;
    private final List<CityTerrainSurvey.Decision> decisions;
    private final String terrainFingerprint;
    private final String generationFingerprint;
    private String providerPolicy = "";
    private CompoundTag quarantined;
    private boolean unreadableFile;

    private WorldCitySavedData(int schema, boolean enabled, String fingerprint, long seed,
                               List<CityTerrainSurvey.Decision> decisions, String terrainFingerprint, String generationFingerprint) {
        this.schema = schema; this.enabled = enabled; this.fingerprint = fingerprint;
        this.terrainSeed = seed; this.decisions = List.copyOf(decisions); this.terrainFingerprint = terrainFingerprint;
        this.generationFingerprint = generationFingerprint;
    }
    /** Legacy/disabled checkpoint factory; new opt-in worlds use createCoordinatedSurvey. */
    public static WorldCitySavedData create(boolean enabled, CitySitePlan plan) {
        var value = new WorldCitySavedData(1, enabled, enabled ? plan.fingerprint() : "", 0, List.of(), "", "");
        value.setDirty(); return value;
    }
    public static WorldCitySavedData createSurvey(CitySitePlan plan, CityTerrainSurvey.Result result) {
        if (!plan.fingerprint().equals(CitySitePlan.of(result.seed(), result.countries()).fingerprint()))
            throw new IllegalArgumentException("Survey and saved country geometry disagree");
        var value = new WorldCitySavedData(2, true, plan.fingerprint(), result.seed(), result.decisions(), result.fingerprint(), "");
        value.setDirty(); return value;
    }
    /** Only newly opted-in worlds select this policy; schema-2 loading never upgrades it. */
    public static WorldCitySavedData createCoordinatedSurvey(CitySitePlan plan, CityTerrainSurvey.Result result) {
        var domains = CityGenerationDomains.create(plan, result);
        var value = new WorldCitySavedData(3, true, plan.fingerprint(), result.seed(), result.decisions(), result.fingerprint(),
                CityGenerationDomains.fingerprint(domains));
        value.setDirty(); return value;
    }
    /** Explicit native provider policy; legacy coordinated worlds are never upgraded or rebound. */
    public static WorldCitySavedData createProviderSurvey(CitySitePlan plan,CityTerrainSurvey.Result result,String policy){
        if(policy==null || !policy.matches("[a-zA-Z0-9_:/+.-]{1,240}"))throw new IllegalArgumentException("Invalid native provider policy");
        var validated=createSurvey(plan,result);
        var value=new WorldCitySavedData(4,true,validated.fingerprint,result.seed(),result.decisions(),result.fingerprint(),"");
        value.providerPolicy=policy;value.setDirty();return value;
    }
    public boolean usesNativeProvider(){return enabled() && schema==4;}
    public String providerPolicy(){return providerPolicy;}
    public boolean healthy() { return quarantined == null && !unreadableFile; }
    public boolean enabled() { return healthy() && enabled; }
    public boolean matches(CitySitePlan plan) { return enabled() && fingerprint.equals(plan.fingerprint()); }
    public String fingerprint() { return fingerprint; }
    public int schema() { return schema; }
    public String terrainFingerprint() { return terrainFingerprint; }
    public boolean hasTerrainSurvey() { return healthy() && (schema == 2 || schema == 3 || schema == 4); }
    public boolean usesCoordinatedGeneration() { return enabled() && schema == 3; }
    public String generationFingerprint() { return generationFingerprint; }
    public List<CityGenerationDomains.Domain> restoreGenerationDomains(CitySitePlan plan, CityTerrainSurvey.Result terrain) {
        if (!usesCoordinatedGeneration() || !matches(plan) || !terrainFingerprint.equals(terrain.fingerprint()))
            throw new IllegalArgumentException("Saved generation policy does not match this world");
        var domains = CityGenerationDomains.create(plan, terrain);
        if (!generationFingerprint.equals(CityGenerationDomains.fingerprint(domains)))
            throw new IllegalArgumentException("Saved generation dependency geometry changed");
        return domains;
    }
    public CityTerrainSurvey.Result restoreSurvey(long seed, List<Country> countries) {
        if (!hasTerrainSurvey() || seed != terrainSeed) throw new IllegalArgumentException("Saved terrain policy or seed does not match");
        if (!fingerprint.equals(CitySitePlan.of(seed, countries).fingerprint()))
            throw new IllegalArgumentException("Saved terrain geometry identity does not match");
        var restored = CityTerrainSurvey.restore(seed, countries, decisions);
        if (!restored.fingerprint().equals(terrainFingerprint)) throw new IllegalArgumentException("Saved terrain decisions changed");
        return restored;
    }

    public static WorldCitySavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        try {
            int schema = requiredInt(tag, "schema");
            if (!tag.contains("enabled", Tag.TAG_BYTE) || tag.getByte("enabled") < 0 || tag.getByte("enabled") > 1)
                throw new IllegalArgumentException("Invalid activation flag");
            boolean enabled = tag.getBoolean("enabled");
            String geometry = requiredString(tag, "geometry");
            if (!(enabled ? digest(geometry) : geometry.isEmpty())) throw new IllegalArgumentException("Invalid geometry identity");
            if (schema == 1) {
                exactKeys(tag, "schema", "enabled", "geometry");
                return new WorldCitySavedData(1, enabled, geometry, 0, List.of(), "", "");
            }
            if ((schema != 2 && schema != 3 && schema != 4) || !enabled || requiredInt(tag, "terrain_policy") != CityTerrainSurvey.POLICY_VERSION
                    || !tag.contains("terrain_seed", Tag.TAG_LONG)) throw new IllegalArgumentException("Unknown terrain checkpoint");
            String generationHash = "";
            if (schema == 3) {
                exactKeys(tag, "schema", "enabled", "geometry", "terrain_policy", "terrain_seed", "terrain_fingerprint", "terrain_decisions",
                        "generation_policy", "generation_fingerprint");
                if (!CityGenerationDomains.POLICY.equals(requiredString(tag, "generation_policy")))
                    throw new IllegalArgumentException("Unknown city generation policy");
                generationHash = requiredString(tag, "generation_fingerprint");
                if (!digest(generationHash)) throw new IllegalArgumentException("Invalid city generation identity");
            } else if(schema==4){
                exactKeys(tag,"schema","enabled","geometry","terrain_policy","terrain_seed","terrain_fingerprint","terrain_decisions","provider_policy");
                if(!requiredString(tag,"provider_policy").matches("[a-zA-Z0-9_:/+.-]{1,240}"))
                    throw new IllegalArgumentException("Invalid native provider policy");
            } else {
                exactKeys(tag, "schema", "enabled", "geometry", "terrain_policy", "terrain_seed", "terrain_fingerprint", "terrain_decisions");
            }
            long seed = tag.getLong("terrain_seed");
            String surveyHash = requiredString(tag, "terrain_fingerprint");
            if (!digest(surveyHash)) throw new IllegalArgumentException("Invalid survey identity");
            ListTag entries = compounds(tag, "terrain_decisions", 288);
            if (entries.isEmpty()) throw new IllegalArgumentException("Missing terrain decisions");
            var decisions = new ArrayList<CityTerrainSurvey.Decision>();
            for (int i = 0; i < entries.size(); i++) {
                CompoundTag entry = entries.getCompound(i);
                exactKeys(entry, "country", "city", "origin_x", "origin_z", "selected_x", "selected_z", "radius", "candidate",
                        "sampled_coordinates", "outcome", "reason", "samples");
                ListTag samples = compounds(entry, "samples", 9);
                var points = new ArrayList<CityTerrainSurvey.Sample>();
                for (int p = 0; p < samples.size(); p++) {
                    var point = samples.getCompound(p);
                    exactKeys(point, "x", "z", "floor", "surface");
                    points.add(new CityTerrainSurvey.Sample(requiredInt(point, "x"), requiredInt(point, "z"),
                            requiredInt(point, "floor"), requiredInt(point, "surface")));
                }
                decisions.add(new CityTerrainSurvey.Decision(requiredInt(entry, "country"), requiredInt(entry, "city"),
                        requiredInt(entry, "origin_x"), requiredInt(entry, "origin_z"), requiredInt(entry, "selected_x"),
                        requiredInt(entry, "selected_z"), requiredInt(entry, "radius"), requiredInt(entry, "candidate"),
                        requiredInt(entry, "sampled_coordinates"),
                        CityTerrainSurvey.Outcome.valueOf(requiredString(entry, "outcome")),
                        CityTerrainSurvey.Reason.valueOf(requiredString(entry, "reason")), points));
            }
            List<CityTerrainSurvey.Decision> checked = CityTerrainSurvey.validateDecisions(decisions);
            if (!surveyHash.equals(CityTerrainSurvey.fingerprint(seed, checked)))
                throw new IllegalArgumentException("Terrain decision fingerprint mismatch");
            var value=new WorldCitySavedData(schema, true, geometry, seed, checked, surveyHash, generationHash);
            if(schema==4)value.providerPolicy=requiredString(tag,"provider_policy");
            return value;
        } catch (IllegalArgumentException | IllegalStateException invalid) {
            var value = new WorldCitySavedData(1, false, "", 0, List.of(), "", "");
            value.quarantined = tag.copy(); return value;
        }
    }
    public static WorldCitySavedData unreadableFile() {
        var value = new WorldCitySavedData(1, false, "", 0, List.of(), "", ""); value.unreadableFile = true; return value;
    }
    private static int requiredInt(CompoundTag tag, String name) {
        if (!tag.contains(name, Tag.TAG_INT)) throw new IllegalArgumentException("Missing integer " + name);
        return tag.getInt(name);
    }
    private static String requiredString(CompoundTag tag, String name) {
        if (!tag.contains(name, Tag.TAG_STRING)) throw new IllegalArgumentException("Missing string " + name);
        String value = tag.getString(name);
        if (value.length() > (name.equals("provider_policy") ? 240 : 64)) throw new IllegalArgumentException("Oversized string " + name);
        return value;
    }
    private static boolean digest(String value) { return value.matches("[0-9a-f]{64}"); }
    private static void exactKeys(CompoundTag tag, String... names) {
        if (!tag.getAllKeys().equals(Set.of(names))) throw new IllegalArgumentException("Unknown or missing checkpoint fields");
    }
    private static ListTag compounds(CompoundTag tag, String name, int maximum) {
        if (!(tag.get(name) instanceof ListTag list) || list.size() > maximum
                || !list.isEmpty() && list.getElementType() != Tag.TAG_COMPOUND)
            throw new IllegalArgumentException("Invalid bounded compound list " + name);
        return list;
    }
    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        if (quarantined != null) return quarantined.copy();
        if (unreadableFile) throw new IllegalStateException("Cannot overwrite an unreadable physical-city checkpoint");
        tag.putInt("schema", schema); tag.putBoolean("enabled", enabled); tag.putString("geometry", fingerprint);
        if (schema == 2 || schema == 3 || schema == 4) {
            tag.putInt("terrain_policy", CityTerrainSurvey.POLICY_VERSION); tag.putLong("terrain_seed", terrainSeed);
            tag.putString("terrain_fingerprint", terrainFingerprint);
            ListTag entries = new ListTag();
            for (var decision : decisions) {
                CompoundTag entry = new CompoundTag();
                entry.putInt("country", decision.countryId()); entry.putInt("city", decision.cityId());
                entry.putInt("origin_x", decision.originX()); entry.putInt("origin_z", decision.originZ());
                entry.putInt("selected_x", decision.selectedX()); entry.putInt("selected_z", decision.selectedZ());
                entry.putInt("radius", decision.radius()); entry.putInt("candidate", decision.candidateIndex());
                entry.putInt("sampled_coordinates", decision.sampledCoordinates());
                entry.putString("outcome", decision.outcome().name()); entry.putString("reason", decision.reason().name());
                ListTag samples = new ListTag();
                for (var sample : decision.samples()) {
                    CompoundTag point = new CompoundTag(); point.putInt("x", sample.x()); point.putInt("z", sample.z());
                    point.putInt("floor", sample.oceanFloorHeight()); point.putInt("surface", sample.surfaceHeight()); samples.add(point);
                }
                entry.put("samples", samples); entries.add(entry);
            }
            tag.put("terrain_decisions", entries);
            if(schema==4)tag.putString("provider_policy",providerPolicy);
            if (schema == 3) {
                tag.putString("generation_policy", CityGenerationDomains.POLICY);
                tag.putString("generation_fingerprint", generationFingerprint);
            }
        }
        return tag;
    }
}
