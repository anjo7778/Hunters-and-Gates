package com.huntersandgates.society;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.country.CountryState;
import com.huntersandgates.country.RegionalSimulationMetrics;
import com.nexshey.huntersociety.data.GuildOperationRecord;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterOperationalState;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.guild.NpcGuildBootstrap;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import net.solocraft.guild.GuildData;
import net.solocraft.guild.GuildSavedData;
import net.solocraft.entity.HunterEntity;

/** Native Society remains the sole owner of characters, daily activities, teams and emergency outcomes. */
public final class NativeSocietyCountryBridge {
    public static final int PROFILES_PER_TICK = 16;
    private static List<UUID> pending = List.of();
    private static int cursor;
    private static long nextSweep;
    private NativeSocietyCountryBridge() {}
    public static void reset() { pending = List.of(); cursor = 0; nextSweep = 0; }

    /** The native initialized clock is the only history date authority. */
    public static long committedCycle(MinecraftServer server) {
        CountryServer.requireThread(server);
        var data = HunterSocietySavedData.get(server.overworld());
        return NpcGuildBootstrap.isComplete(server) && data.isWorldAgeInitialized()
                ? data.getSimulationCycle() : -1;
    }

    public static void tick(MinecraftServer server) {
        CountryServer.requireThread(server);
        long started = System.nanoTime();
        var nativeData = HunterSocietySavedData.get(server.overworld());
        if (!NpcGuildBootstrap.isComplete(server) || !nativeData.isWorldAgeInitialized()) {
            CountryServer.recordRegionalTick(server, RegionalSimulationMetrics.TickSample.unavailable(
                    server.overworld().getGameTime(), RegionalSimulationMetrics.Mode.NATIVE_SOCIETY,
                    RegionalSimulationMetrics.Status.WAITING_FOR_NATIVE, Math.max(0, System.nanoTime() - started)));
            return;
        }
        var saved = CountryServer.data(server);
        if (!saved.healthy()) {
            CountryServer.recordRegionalTick(server, RegionalSimulationMetrics.TickSample.unavailable(
                    server.overworld().getGameTime(), RegionalSimulationMetrics.Mode.NATIVE_SOCIETY,
                    RegionalSimulationMetrics.Status.COUNTRY_DATA_UNAVAILABLE, Math.max(0, System.nanoTime() - started)));
            return;
        }
        CountryState state = saved.state(); long before = state.changes(); long now = server.overworld().getGameTime();
        boolean sweepStarted = cursor >= pending.size() && now >= nextSweep;
        long sweepSetupNanos = 0;
        if (sweepStarted) {
            long sweepStartedAt = System.nanoTime();
            // Reconcile removed native identities too. Their retained regional records
            // are tombstones, never a second population that keeps migrating on its own.
            var identities = new LinkedHashSet<UUID>();
            nativeData.allHunterProfiles().stream().map(profile -> profile.hunterId)
                    .filter(java.util.Objects::nonNull).forEach(identities::add);
            state.citizens().stream().filter(citizen -> !citizen.player())
                    .map(CountryState.Citizen::id).forEach(identities::add);
            pending = List.copyOf(identities);
            cursor = 0; nextSweep = now + 200;
            for (GuildData guild : GuildSavedData.get(server.overworld()).allGuilds()) registerGuild(server, state, guild.id);
            replayResponses(nativeData, state);
            sweepSetupNanos = Math.max(0, System.nanoTime() - sweepStartedAt);
        }
        long reconciliationStarted = System.nanoTime();
        long deadline = System.nanoTime() + RegionalSimulationMetrics.SOFT_BUDGET_NANOS;
        int processed = 0;
        while (cursor < pending.size() && processed < PROFILES_PER_TICK && (processed == 0 || System.nanoTime() < deadline)) {
            UUID id = pending.get(cursor++);
            SocietyHunterProfile profile = nativeData.getHunterProfile(id); processed++;
            if (profile != null) reconcile(server, state, profile, nativeData.getSimulationCycle());
            else {
                var citizen = state.citizen(id);
                if (citizen != null && !citizen.player()) {
                    state.observe(id, citizen.guild(), false, false, citizen.ambition(), -1);
                }
            }
        }
        long reconciliationNanos = Math.max(0, System.nanoTime() - reconciliationStarted);
        long advanceStarted = System.nanoTime();
        int citizensProcessed = state.advance(nativeData.getSimulationCycle(), PROFILES_PER_TICK,
                System.nanoTime() + RegionalSimulationMetrics.SOFT_BUDGET_NANOS);
        long advanceNanos = Math.max(0, System.nanoTime() - advanceStarted);
        if (state.changes() != before) saved.setDirty();
        CountryServer.recordRegionalTick(server, new RegionalSimulationMetrics.TickSample(now,
                RegionalSimulationMetrics.Mode.NATIVE_SOCIETY, RegionalSimulationMetrics.Status.RUNNING, sweepStarted,
                processed, pending.size() - cursor, citizensProcessed, state.pendingCount(), state.citizenCount(),
                nativeData.getSimulationCycle(), state.completedCycle(), state.workCycle(),
                sweepSetupNanos, reconciliationNanos, advanceNanos, Math.max(0, System.nanoTime() - started)));
    }
    public static void reconcile(MinecraftServer server, CountryState state, SocietyHunterProfile profile, long cycle) {
        // Native country is a legacy identity/population-balance field. Never rewrite it to a fictional name.
        var nativeData = HunterSocietySavedData.get(server.overworld());
        boolean positioned = false;
        double x = 0, z = 0;
        int location = -1;
        // Anchors have no serialized dimension. First registration trusts a matching
        // loaded overworld identity, then an explicitly overworld headquarters; a
        // stale/foreign presence UUID never assigns another entity's nationality.
        if (profile.presenceEntityId != null) {
            var entity = server.overworld().getEntity(profile.presenceEntityId);
            if (entity instanceof HunterEntity hunter && HunterPresenceManager.isSocietyCombatant(hunter)
                    && HunterPresenceManager.profileFor(nativeData, hunter) == profile) {
                x = hunter.getX(); z = hunter.getZ(); location = state.countryAt(x, z);
                positioned = location >= 0;
            }
        }
        if (!positioned && profile.slrGuildId != null) {
            var headquarters = nativeData.getHeadquarters(profile.slrGuildId);
            if (headquarters != null && Level.OVERWORLD.location().toString().equals(headquarters.dimension)) {
                x = headquarters.pos().getX(); z = headquarters.pos().getZ();
                positioned = state.countryAt(x, z) >= 0;
            }
        }
        com.huntersandgates.society.life.LifeFamilyService.ensureCountryRegistration(server, state, profile, cycle);
        state.enroll(profile.hunterId, false, bounded(profile.country, 128), x, z, positioned, profile.slrGuildId, cycle);
        boolean active = profile.status != HunterLifeStatus.DEAD && profile.status != HunterLifeStatus.RETIRED
                && !profile.retirementRequested;
        boolean available = active && profile.status == HunterLifeStatus.ACTIVE && profile.injuryDaysRemaining <= 0
                && (profile.operationalState == null || profile.operationalState == HunterOperationalState.IDLE
                    || profile.operationalState == HunterOperationalState.SEEKING_CONTRACT);
        state.observe(profile.hunterId, profile.slrGuildId, active, available, profile.ambition, location);
        if (profile.slrGuildId != null) registerGuild(server, state, profile.slrGuildId);
    }
    public static int registerGuild(MinecraftServer server, CountryState state, UUID id) {
        Integer known = state.guildCountry(id); if (known != null) return known;
        var data = HunterSocietySavedData.get(server.overworld()); var hq = data.getHeadquarters(id);
        int suggested = hq != null && Level.OVERWORLD.location().toString().equals(hq.dimension)
                ? state.countryAt(hq.pos().getX(), hq.pos().getZ()) : -1;
        GuildData guild = GuildSavedData.get(server.overworld()).getGuild(id);
        if (suggested < 0 && guild != null) {
            var owner = state.citizen(guild.ownerUUID);
            if (owner != null) suggested = owner.residence();
            if (suggested < 0) for (var member : guild.hunters) {
                var citizen = state.citizen(member.id);
                if (citizen != null) { suggested = citizen.residence(); break; }
            }
        }
        return state.registerGuild(id, suggested);
    }
    /** Retained country mappings survive guild removal, but public counts describe live native guilds. */
    public static Map<Integer, Integer> guildCounts(MinecraftServer server, CountryState state) {
        Map<Integer, Integer> counts = new HashMap<>();
        for (var guild : GuildSavedData.get(server.overworld()).allGuilds()) {
            if (guild == null) continue;
            Integer country = state.guildCountry(guild.id);
            if (country != null) counts.merge(country, 1, Integer::sum);
        }
        return counts;
    }
    /** Unknown country policy defers the native incident; it must not authorize a new crossing. */
    public static boolean emergencyResolutionAvailable(MinecraftServer server) {
        return server != null && server.isSameThread() && CountryServer.data(server).healthy();
    }
    /** The native chooser still picks the strongest available team from these lawful candidates. */
    public static Collection<GuildData> emergencyCandidates(Collection<GuildData> candidates, UUID originGuild) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (!emergencyResolutionAvailable(server) || originGuild == null) return List.of();
        var saved = CountryServer.data(server);
        CountryState state = saved.state(); long before = state.changes();
        int origin = registerGuild(server, state, originGuild);
        List<GuildData> allowed = candidates.stream().filter(guild -> guild != null
                && state.allowsCrossing(registerGuild(server, state, guild.id), origin, true)).toList();
        if (state.changes() != before) saved.setDirty();
        return allowed;
    }
    /** Attribution is written before the native operation is recorded and saved. */
    public static void attributeResponse(MinecraftServer server, GuildOperationRecord incident, GuildOperationRecord response) {
        var saved = CountryServer.data(server);
        if (!saved.healthy() || incident.guildId == null || response.guildId == null) return;
        CountryState state = saved.state(); long before = state.changes();
        int origin = registerGuild(server, state, incident.guildId), responder = registerGuild(server, state, response.guildId);
        ((NativeCountryOperationCarrier) (Object) response).hg$setCountries(origin, responder);
        if (state.changes() != before) saved.setDirty();
    }
    public static void responseRecorded(MinecraftServer server, GuildOperationRecord response) {
        var saved = CountryServer.data(server); if (!saved.healthy()) return;
        long before = saved.state().changes(); observeResponse(saved.state(), response);
        if (saved.state().changes() != before) saved.setDirty();
    }
    private static void observeResponse(CountryState state, GuildOperationRecord response) {
        if (response == null || response.id == null || !"EMERGENCY".equals(response.type) || response.cycle < 0) return;
        var attribution = (NativeCountryOperationCarrier) (Object) response;
        if (attribution.hg$originCountry() < 0 || attribution.hg$responderCountry() < 0
                || attribution.hg$originCountry() >= state.config().countryCount()
                || attribution.hg$responderCountry() >= state.config().countryCount()) return;
        state.recordResponse(response.id, attribution.hg$responderCountry(), attribution.hg$originCountry(), response.cycle,
                "SUCCESS".equals(response.outcome));
    }
    private static void replayResponses(HunterSocietySavedData data, CountryState state) {
        data.operationHistory().stream().filter(java.util.Objects::nonNull).sorted(Comparator.comparingLong(record -> record.cycle))
                .forEach(record -> observeResponse(state, record));
    }
    public static Map<Integer, Integer> emergencies(MinecraftServer server, CountryState state) {
        Map<Integer, Integer> result = new HashMap<>();
        for (var operation : HunterSocietySavedData.get(server.overworld()).operationHistory()) {
            if (operation != null && "EMERGENCY_OPEN".equals(operation.note)) {
                Integer country = state.guildCountry(operation.guildId);
                if (country != null) result.merge(country, 1, Integer::sum);
            }
        }
        return result;
    }
    public static Map<Integer, List<CountryServer.RankView>> rankings(MinecraftServer server, CountryState state) {
        Map<Integer, List<CountryServer.RankView>> result = new HashMap<>();
        var data = HunterSocietySavedData.get(server.overworld()); var guilds = GuildSavedData.get(server.overworld());
        Comparator<CountryServer.RankView> order = Comparator.comparingInt((CountryServer.RankView row) ->
                NpcGrowthProfile.HumanRank.valueOf(row.rank()).ordinal()).reversed()
                .thenComparing(Comparator.comparingInt(CountryServer.RankView::level).reversed()).thenComparing(CountryServer.RankView::name);
        for (CountryState.Citizen citizen : state.citizens()) {
            if (citizen.player() || !citizen.active()) continue;
            var profile = data.getHunterProfile(citizen.id()); if (profile == null) continue;
            var registered = NativeSocietyPresentationBridge.publicStatus(server, citizen.id());
            if (registered.isEmpty()) continue;
            GuildData guild = profile.slrGuildId == null ? null : guilds.getGuild(profile.slrGuildId);
            var row = new CountryServer.RankView(bounded(profile.name, 256), registered.get().registeredRank().name(),
                    Math.clamp(profile.level, 1, 100), guild == null ? "Independent" : bounded(guild.name, 128),
                    bounded(NativeSocietyPresentationBridge.publicProgressionLabel(server, profile.hunterId), 128));
            var rows = result.computeIfAbsent(citizen.nationality(), ignored -> new ArrayList<>());
            rows.add(row); rows.sort(order); if (rows.size() > 10) rows.removeLast();
        }
        return result;
    }
    private static String bounded(String value, int limit) {
        return value == null ? "" : value.substring(0, Math.min(value.length(), limit));
    }
}
