package com.huntersandgates.country;

import com.huntersandgates.integration.SaveCheckpointGuard;
import com.huntersandgates.HuntersGates;
import com.huntersandgates.integration.WorldClockDomains;
import com.huntersandgates.country.CountryModel.*;
import com.huntersandgates.society.NativeSocietyCountryBridge;
import com.huntersandgates.worldgen.WorldCityServer;
import com.mojang.logging.LogUtils;
import com.huntersandgates.worldgen.provider.CityProviderServer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.WeakHashMap;
import java.util.Collections;
import java.util.Set;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.ServerLevelData;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Public country operations. Every mutation is on the owning server thread and policy edits require its actual owner. */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class CountryServer {
    public record CityView(int id, String name, int x, int z, int radius, boolean capital) {}
    public record RankView(String name, String rank, int level, String guild) {}
    public record CountryView(int id, String name, String government, String association, int minX, int minZ,
                              int maxX, int maxZ, BorderPolicy border, boolean migrationAllowed, boolean internationalAid,
                              List<CityView> cities, int citizens, int residents, int guilds, int emergencies,
                              long aidSent, long aidReceived, List<RankView> rankings,CountryGeography.Reference geography) {
        public CountryView(int id,String name,String government,String association,int minX,int minZ,int maxX,int maxZ,BorderPolicy border,boolean migrationAllowed,boolean internationalAid,List<CityView> cities,int citizens,int residents,int guilds,int emergencies,long aidSent,long aidReceived,List<RankView> rankings){this(id,name,government,association,minX,minZ,maxX,maxZ,border,migrationAllowed,internationalAid,cities,citizens,residents,guilds,emergencies,aidSent,aidReceived,rankings,null);}
        public CountryView { cities = List.copyOf(cities); rankings = List.copyOf(rankings); }
    }
    public record RelationView(int first, int second, Relation relation) {}
    public record CitizenView(int nationality, int residence, int city, long lastMigrationCycle) {}
    public record Snapshot(long revision, boolean healthy, boolean canEdit, CountryConfig config,
                           List<CountryView> countries, List<RelationView> relations, CitizenView player,
                           long completedCycle, int pending, String notice) {
        public Snapshot { countries = List.copyOf(countries); relations = List.copyOf(relations); }
    }
    public record Edit(int countryId, String name, String capitalName, BorderPolicy border,
                       boolean migrationAllowed, boolean internationalAid) {}
    public record Result(String status, String message, Snapshot snapshot) {}
    private static final Map<MinecraftServer, CountrySavedData> ACTIVE = new WeakHashMap<>();
    private static final Set<MinecraftServer> NEW_GEOGRAPHY = Collections.newSetFromMap(new WeakHashMap<>());
    private static final Map<MinecraftServer, RegionalSimulationMetrics> REGIONAL_METRICS =
            Collections.synchronizedMap(new WeakHashMap<>());
    private CountryServer() {}

    /** Query only the existing published owner; never load or initialize a save. */
    public static java.util.Optional<List<Country>> publishedCountries(MinecraftServer server) {
        requireThread(server);
        var saved = ACTIVE.get(server);
        return saved == null || !saved.healthy() ? java.util.Optional.empty()
                : java.util.Optional.of(saved.state().countries());
    }

    /** Bounded diagnostics only; this does not load SavedData or enumerate any characters. */
    public static RegionalSimulationMetrics.Snapshot regionalMetrics(MinecraftServer server) {
        requireThread(server);
        return REGIONAL_METRICS.computeIfAbsent(server, ignored -> new RegionalSimulationMetrics()).snapshot();
    }
    public static void recordRegionalTick(MinecraftServer server, RegionalSimulationMetrics.TickSample sample) {
        requireThread(server);
        REGIONAL_METRICS.computeIfAbsent(server, ignored -> new RegionalSimulationMetrics()).record(sample);
    }

    public static CountrySavedData data(MinecraftServer server) {
        requireThread(server);
        CountrySavedData existing = ACTIVE.get(server);
        if (existing != null) return existing;
        return load(server, false);
    }
    private static CountrySavedData load(MinecraftServer server, boolean fresh) {
        CountrySavedData existing = ACTIVE.get(server);
        if (existing != null) return existing;
        // Resolve the single native generation owner before any geography write or origin query.
        var provider=CityProviderServer.admittedProvider(server.overworld());
        var root = server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
        CountryConfig initial = CountryConfig.defaults();
        CountryConfig explicitDraft = null;
        var owner = server.getSingleplayerProfile();
        if (!server.isDedicatedServer() && owner != null && owner.getId() != null) {
            var draft = NewWorldCountryHandoff.consume(root, owner.getId());
            if (fresh && draft.isPresent()) explicitDraft = draft.get();
        }
        if(fresh){
            boolean nativeConstruction=com.huntersandgates.worldgen.provider.CityGenerationProviders.forCreation(server.overworld().getChunkSource().getGenerator())
                    .map(com.huntersandgates.worldgen.provider.CityGenerationProvider.CreationSelection::infrastructure).orElse(false);
            initial=CountryConfig.forCreation(explicitDraft,nativeConstruction);
            var origin=provider.flatMap(selected->selected.countryOrigin(server.overworld()));
            if(origin.isPresent())initial=initial.atOrigin(origin.orElseThrow().x(),origin.orElseThrow().z());
        }
        var storage = server.overworld().getDataStorage();
        var factory = new SavedData.Factory<CountrySavedData>(
                () -> new CountrySavedData(new CountryState(server.overworld().getSeed(), CountryConfig.defaults())),
                (tag, registries) -> CountrySavedData.loadForWorld(tag, registries, server.overworld().getSeed(),
                        () -> provider.flatMap(selected -> selected.countryOrigin(server.overworld()))), null);
        CountrySavedData data = storage.get(factory, CountrySavedData.NAME);
        if (data == null) {
            if (SaveCheckpointGuard.mayHaveCheckpoint(root.resolve("data"),CountrySavedData.NAME)
                    || SaveCheckpointGuard.hasCountryDependents(root.resolve("data"))) {
                data = CountrySavedData.unreadableFile();
                LogUtils.getLogger().error("Hunters & Gates preserved unreadable or missing country data and its dependent checkpoints; regional changes are paused.");
            } else {
                var requested=initial;long seed=server.overworld().getSeed();
                var geography=fresh?com.huntersandgates.worldgen.provider.CityGenerationProviders.forWorld(server.overworld())
                        .flatMap(selected->selected.planning(server.overworld()))
                        .flatMap(adapter->adapter.initialCountries(server.overworld(),seed,requested)):java.util.Optional.<List<Country>>empty();
                data = new CountrySavedData(geography.isPresent()?new CountryState(seed,initial,geography.orElseThrow()):new CountryState(seed,initial));
                storage.set(CountrySavedData.NAME, data);
                if (fresh) NEW_GEOGRAPHY.add(server);
            }
        }
        ACTIVE.put(server, data); return data;
    }
    /**
     * Read the genuine new-world geography for the already authorized society founding
     * transaction. Run the normal fresh load if this subscriber is invoked first.
     * Do not consume the independent city's one-shot geography provenance.
     */
    public static java.util.Optional<CountrySavedData> freshFoundingGeography(ServerLevel level) {
        var server = level.getServer();
        requireThread(server);
        if (!Level.OVERWORLD.equals(level.dimension()) || server.isDedicatedServer() ||
                server.getSingleplayerProfile() == null || server.getSingleplayerProfile().getId() == null ||
                ((ServerLevelData) level.getLevelData()).isInitialized()) return java.util.Optional.empty();
        var saved = load(server, true);
        return saved.healthy() && NEW_GEOGRAPHY.contains(server)
                ? java.util.Optional.of(saved) : java.util.Optional.empty();
    }

    /** One-shot provenance for the generation startup window; saved revision zero is not proof of freshness. */
    public static boolean consumeNewGeography(MinecraftServer server) {
        requireThread(server);
        return NEW_GEOGRAPHY.remove(server);
    }
    public static boolean canEdit(ServerPlayer player) {
        if (player == null || player.getServer() == null) return false;
        MinecraftServer server = player.getServer(); var owner = server.getSingleplayerProfile();
        return !server.isDedicatedServer() && owner != null && owner.getId() != null && owner.getId().equals(player.getUUID());
    }
    private static void registerPlayer(ServerPlayer player, CountrySavedData saved) {
        if (!saved.healthy()) return;
        CountryState state = saved.state(); long before = state.changes();
        state.enroll(player.getUUID(), true, "", player.getX(), player.getZ(), player.level().dimension().equals(Level.OVERWORLD), null,
                Math.max(0, state.completedCycle()));
        state.observe(player.getUUID(), null, true, true, 50,
                player.level().dimension().equals(Level.OVERWORLD) ? state.countryAt(player.getX(), player.getZ()) : -1);
        if (state.changes() != before) saved.setDirty();
    }
    public static Snapshot snapshot(ServerPlayer player) {
        Objects.requireNonNull(player); var server = player.getServer(); CountrySavedData saved = data(server);
        if (!saved.healthy()) return new Snapshot(0, false, false, CountryConfig.defaults(), List.of(), List.of(), null,
                -1, 0, "Saved country data could not be read. The original data is preserved. Regional changes and new native emergency responses are deferred until it is repaired.");
        registerPlayer(player, saved);
        CountryState state = saved.state(); int count = state.config().countryCount();
        int[] citizens = new int[count], residents = new int[count], guilds = new int[count];
        for (CountryState.Citizen citizen : state.citizens()) if (citizen.active()) {
            citizens[citizen.nationality()]++; residents[citizen.residence()]++;
        }
        Map<Integer, List<RankView>> rankings = Map.of(); Map<Integer, Integer> emergencies = Map.of();
        if (ModList.get().isLoaded("hunter_society")) {
            NativeSocietyCountryBridge.guildCounts(server, state).forEach((id, amount) -> guilds[id] = amount);
            rankings = NativeSocietyCountryBridge.rankings(server, state);
            emergencies = NativeSocietyCountryBridge.emergencies(server, state);
        }
        List<CountryView> countries = new ArrayList<>();
        for (Country country : state.countries()) {
            var cities = country.cities().stream().map(city -> new CityView(city.id(), city.name(), city.x(), city.z(), city.radius(), city.capital())).toList();
            Bounds b = country.bounds(); Policy p = country.policy();
            countries.add(new CountryView(country.id(), country.name(), country.government(), country.association(),
                    b.minX(), b.minZ(), b.maxX(), b.maxZ(), p.border(), p.migrationAllowed(), p.internationalAid(), cities,
                    citizens[country.id()], residents[country.id()], guilds[country.id()], emergencies.getOrDefault(country.id(), 0),
                    state.aidSent(country.id()), state.aidReceived(country.id()), rankings.getOrDefault(country.id(), List.of()),country.geography()));
        }
        List<RelationView> relations = new ArrayList<>();
        for (int a = 0; a < count; a++) for (int b = a + 1; b < count; b++) relations.add(new RelationView(a, b, state.relation(a, b)));
        var own = state.citizen(player.getUUID());
        return new Snapshot(state.revision(), true, canEdit(player) && state.revision() < Long.MAX_VALUE, state.config(), countries, relations,
                new CitizenView(own.nationality(), own.residence(), own.city(), own.lastMigrationCycle()), state.completedCycle(), state.pendingCount(),
                WorldCityServer.statusNotice(server.overworld()));
    }
    public static Result apply(ServerPlayer actor, long expectedRevision, Edit edit) {
        CountrySavedData saved = data(actor.getServer());
        Result failure = check(actor, expectedRevision, true, saved); if (failure != null) return failure;
        try {
            boolean changed = saved.state().edit(edit.countryId(), edit.name(), edit.capitalName(),
                    new Policy(edit.border(), edit.migrationAllowed(), edit.internationalAid()));
            if (changed) saved.setDirty();
            return new Result("applied", changed ? "Country policy updated." : "Country policy is already current.", snapshot(actor));
        } catch (IllegalArgumentException | IllegalStateException invalid) { return new Result("invalid", invalid.getMessage(), snapshot(actor)); }
    }
    public static Result diplomacy(ServerPlayer actor, long expectedRevision, int first, int second, Relation relation) {
        CountrySavedData saved = data(actor.getServer());
        Result failure = check(actor, expectedRevision, true, saved); if (failure != null) return failure;
        try {
            long cycle = ModList.get().isLoaded("hunter_society")
                    ? NativeSocietyCountryBridge.committedCycle(actor.getServer()) : -1;
            if (saved.state().diplomacy(first, second, relation, cycle)) saved.setDirty();
            return new Result("applied", "Diplomatic policy updated.", snapshot(actor));
        } catch (IllegalArgumentException | IllegalStateException invalid) { return new Result("invalid", invalid.getMessage(), snapshot(actor)); }
    }
    public static Result migrate(ServerPlayer actor, long expectedRevision, int countryId, int cityId) {
        CountrySavedData saved = data(actor.getServer());
        Result failure = check(actor, expectedRevision, false, saved); if (failure != null) return failure;
        registerPlayer(actor, saved);
        try {
            long before = saved.state().changes();
            String message = saved.state().migrate(actor.getUUID(), countryId, cityId, Math.max(0, saved.state().completedCycle()));
            boolean changed = saved.state().changes() != before; if (changed) saved.setDirty();
            return new Result(changed ? "applied" : "unchanged", message, snapshot(actor));
        } catch (IllegalArgumentException | IllegalStateException invalid) { return new Result("invalid", invalid.getMessage(), snapshot(actor)); }
    }
    private static Result check(ServerPlayer actor, long revision, boolean edit, CountrySavedData data) {
        if (edit && !canEdit(actor)) return new Result("denied", "Only this world's owner can change country policies.", snapshot(actor));
        if (!data.healthy()) return new Result("invalid", "Country data is preserved read-only.", snapshot(actor));
        if (revision < 0 || revision != data.state().revision()) return new Result("conflict", "Country policies changed. Reload before applying.", snapshot(actor));
        return null;
    }
    public static void requireThread(MinecraftServer server) {
        if (server == null || !server.isSameThread()) throw new IllegalStateException("Country state requires the owning server thread");
    }
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void levelLoaded(LevelEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension().equals(Level.OVERWORLD))
            load(level.getServer(), !((ServerLevelData) level.getLevelData()).isInitialized());
    }
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer(); CountrySavedData saved = data(server);
        long admissionStarted = System.nanoTime();
        if (!saved.healthy()) {
            recordRegionalTick(server, RegionalSimulationMetrics.TickSample.unavailable(
                    server.overworld().getGameTime(), ModList.get().isLoaded("hunter_society")
                            ? RegionalSimulationMetrics.Mode.NATIVE_SOCIETY : RegionalSimulationMetrics.Mode.WORLD_TIME,
                    RegionalSimulationMetrics.Status.COUNTRY_DATA_UNAVAILABLE,
                    Math.max(0, System.nanoTime() - admissionStarted)));
            return;
        }
        if (server.getTickCount() % 20 == 0) for (ServerPlayer player : server.getPlayerList().getPlayers()) registerPlayer(player, saved);
        if (ModList.get().isLoaded("hunter_society")) NativeSocietyCountryBridge.tick(server);
        else {
            long started = System.nanoTime();
            long before = saved.state().changes();
            long observedCycle = new WorldClockDomains.Elapsed(server.overworld().getGameTime()).legacyCountryCycle();
            long advanceStarted = System.nanoTime();
            int processed = saved.state().advance(observedCycle, 16,
                    System.nanoTime() + RegionalSimulationMetrics.SOFT_BUDGET_NANOS);
            long advanceNanos = Math.max(0, System.nanoTime() - advanceStarted);
            if (saved.state().changes() != before) saved.setDirty();
            recordRegionalTick(server, new RegionalSimulationMetrics.TickSample(server.overworld().getGameTime(),
                    RegionalSimulationMetrics.Mode.WORLD_TIME, RegionalSimulationMetrics.Status.RUNNING, false,
                    0, 0, processed, saved.state().pendingCount(), saved.state().citizenCount(),
                    observedCycle, saved.state().completedCycle(), saved.state().workCycle(),
                    0, 0, advanceNanos, Math.max(0, System.nanoTime() - started)));
        }
    }
    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) {
        ACTIVE.remove(event.getServer());
        NEW_GEOGRAPHY.remove(event.getServer());
        REGIONAL_METRICS.remove(event.getServer());
        if (ModList.get().isLoaded("hunter_society")) NativeSocietyCountryBridge.reset();
    }
}
