package com.huntersandgates.country;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.country.CountryModel.*;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.society.NativeSocietyCountryBridge;
import com.huntersandgates.transport.service.TransportService;
import com.huntersandgates.worldgen.WorldCityServer;
import com.mojang.logging.LogUtils;
import java.nio.file.Files;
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
                              RoadPolicy road,
                              List<CityView> cities, int citizens, int residents, int guilds, int emergencies,
                              long aidSent, long aidReceived, List<RankView> rankings) {
        public CountryView { Objects.requireNonNull(road); cities = List.copyOf(cities); rankings = List.copyOf(rankings); }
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
    public record RoadEdit(int countryId, RoadPolicy road) {
        public RoadEdit { Objects.requireNonNull(road); }
    }
    public record Result(String status, String message, Snapshot snapshot) {}
    private static final Map<MinecraftServer, CountrySavedData> ACTIVE = new WeakHashMap<>();
    private static final Set<MinecraftServer> NEW_GEOGRAPHY = Collections.newSetFromMap(new WeakHashMap<>());
    private CountryServer() {}

    public static CountrySavedData data(MinecraftServer server) {
        requireThread(server);
        CountrySavedData existing = ACTIVE.get(server);
        if (existing != null) return existing;
        return load(server, false);
    }
    /** Null preserves a quarantined country checkpoint instead of supplying inferred policies. */
    public static CountryState state(MinecraftServer server) {
        var saved = data(server);
        return saved.healthy() ? saved.state() : null;
    }
    private static CountrySavedData load(MinecraftServer server, boolean fresh) {
        CountrySavedData existing = ACTIVE.get(server);
        if (existing != null) return existing;
        var root = server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
        CountryConfig initial = CountryConfig.defaults();
        var owner = server.getSingleplayerProfile();
        if (!server.isDedicatedServer() && owner != null && owner.getId() != null) {
            var draft = NewWorldCountryHandoff.consume(root, owner.getId());
            if (fresh && draft.isPresent()) initial = draft.get();
        }
        var storage = server.overworld().getDataStorage();
        var factory = new SavedData.Factory<CountrySavedData>(
                () -> new CountrySavedData(new CountryState(server.overworld().getSeed(), CountryConfig.defaults())), CountrySavedData::load, null);
        CountrySavedData data = storage.get(factory, CountrySavedData.NAME);
        if (data == null) {
            if (Files.exists(root.resolve("data").resolve(CountrySavedData.NAME + ".dat"))) {
                data = CountrySavedData.unreadableFile();
                LogUtils.getLogger().error("Hunters & Gates left its unreadable country file untouched; regional changes are paused.");
            } else {
                data = new CountrySavedData(new CountryState(server.overworld().getSeed(), initial));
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
                    b.minX(), b.minZ(), b.maxX(), b.maxZ(), p.border(), p.migrationAllowed(), p.internationalAid(), p.road(), cities,
                    citizens[country.id()], residents[country.id()], guilds[country.id()], emergencies.getOrDefault(country.id(), 0),
                    state.aidSent(country.id()), state.aidReceived(country.id()), rankings.getOrDefault(country.id(), List.of())));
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
                    new Policy(edit.border(), edit.migrationAllowed(), edit.internationalAid(),
                            saved.state().country(edit.countryId()).policy().road()));
            if (changed) saved.setDirty();
            return new Result("applied", changed ? "Country policy updated." : "Country policy is already current.", snapshot(actor));
        } catch (IllegalArgumentException | IllegalStateException invalid) { return new Result("invalid", invalid.getMessage(), snapshot(actor)); }
    }
    public static Result applyRoad(ServerPlayer actor, long expectedRevision, RoadEdit edit) {
        CountrySavedData saved = data(actor.getServer());
        Result failure = check(actor, expectedRevision, true, saved); if (failure != null) return failure;
        try {
            Country country = saved.state().country(edit.countryId());
            boolean active = !country.policy().road().equals(edit.road()) && activeRoadTrips(actor.server, country);
            boolean changed = saved.state().editRoad(edit.countryId(), edit.road(), active);
            if (changed) saved.setDirty();
            return new Result("applied", changed ? "Country road policy updated." : "Country road policy is already current.", snapshot(actor));
        } catch (IllegalArgumentException | IllegalStateException invalid) { return new Result("invalid", invalid.getMessage(), snapshot(actor)); }
    }
    /** Both native providers use this same trip ledger. Only surveyed route data
     * is read; an edit never loads a chunk or moves a current vehicle's lane. */
    private static boolean activeRoadTrips(MinecraftServer server, Country country) {
        if (!ModList.get().isLoaded("hunter_society")) return false;
        var transit = TransportService.state(server);
        if (transit == null) throw new IllegalStateException("Road-trip records are unavailable; the existing road policy is preserved.");
        var checked = new java.util.HashSet<String>();
        for (var trip : transit.trips()) {
            if (trip.terminal() || !checked.add(trip.currentRoute())) continue;
            var route = transit.route(trip.currentRoute());
            if (route == null) throw new IllegalStateException("An active trip has no route record; the existing road policy is preserved.");
            boolean road = switch (route.mode()) { case CAR, TAXI, BUS, FREIGHT_ROAD -> true; default -> false; };
            if (!road) continue;
            if (route.country() == country.id()) return true;
            var from = InfrastructureServer.facility(server.overworld(), route.origin()).orElse(null);
            var to = InfrastructureServer.facility(server.overworld(), route.destination()).orElse(null);
            if (from != null && from.countryId() == country.id() || to != null && to.countryId() == country.id()) return true;
            var path = TransportService.roadPath(server.overworld(), route);
            if (path == null) throw new IllegalStateException("An active road trip cannot be located safely; wait for it to finish before changing road policy.");
            var bounds = country.bounds(); var points = path.points();
            for (int i = 1; i < points.size(); i++) {
                var a = points.get(i - 1); var b = points.get(i);
                // RoadVehicleRoute admits axis-aligned segments only.
                if (Math.max(a.x(), b.x()) >= bounds.minX() && Math.min(a.x(), b.x()) < bounds.maxX()
                        && Math.max(a.z(), b.z()) >= bounds.minZ() && Math.min(a.z(), b.z()) < bounds.maxZ()) return true;
            }
        }
        return false;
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
        if (!saved.healthy()) return;
        if (server.getTickCount() % 20 == 0) for (ServerPlayer player : server.getPlayerList().getPlayers()) registerPlayer(player, saved);
        if (ModList.get().isLoaded("hunter_society")) NativeSocietyCountryBridge.tick(server);
        else {
            long before = saved.state().changes();
            saved.state().advance(server.overworld().getGameTime() / 24000, 16, System.nanoTime() + 1_000_000);
            if (saved.state().changes() != before) saved.setDirty();
        }
    }
    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) {
        ACTIVE.remove(event.getServer());
        NEW_GEOGRAPHY.remove(event.getServer());
        if (ModList.get().isLoaded("hunter_society")) NativeSocietyCountryBridge.reset();
    }
}
