package com.huntersandgates.history;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.civic.CivicState;
import com.mojang.logging.LogUtils;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.guild.NpcGuildBootstrap;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** Configured native-save history only. No second clock, world generator or reward owner. */
public final class NativeChronicleRuntime {
    public static final int TICK_BUDGET = 8;
    private static final java.util.Map<WorldChronicle, Integer> DIPLOMATIC_CURSORS = new java.util.WeakHashMap<>();
    private static final java.util.Map<WorldChronicle, Integer> MONSTER_CURSORS = new java.util.WeakHashMap<>();
    private static final java.util.Set<WorldChronicle> MONSTER_BLOCKED = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());
    private record ArtifactCursor(com.huntersandgates.equipment.UniqueAegisLedger ledger,
                                  com.huntersandgates.equipment.UniqueAegisHistory.State source, int next) {}
    private static final java.util.Map<WorldChronicle, ArtifactCursor> ARTIFACT_CURSORS = new java.util.WeakHashMap<>();

    private NativeChronicleRuntime() {}

    private static ChronicleCarrier carrier(HunterSocietySavedData data) {
        return (ChronicleCarrier) (Object) data;
    }

    public static ChronicleStorage.Snapshot snapshot(MinecraftServer server) {
        CountryServer.requireThread(server);
        return carrier(SocietyServices.nativeData(server)).hg$getChronicleSnapshot();
    }

    /**
     * Existing-world opt-in. This is NOT the new-world founding contract of
     * Phase 3.16. No past events, native identities or organizations are generated.
     */
    public static String enableExisting(ServerPlayer actor, WorldChronicle.Era confirmedEra) {
        if (actor == null || !CountryServer.canEdit(actor)) return "Only the local world owner may enable existing-world history.";
        var server = actor.getServer();
        CountryServer.requireThread(server);
        var data = SocietyServices.nativeData(server);
        if (!NpcGuildBootstrap.isComplete(server) || !data.isWorldAgeInitialized())
            return "Wait until the existing native Hunter Society is initialized.";
        var owner = carrier(data);
        if (owner.hg$getChronicleSnapshot().status() != ChronicleStorage.Status.ABSENT)
            return "History is already configured or quarantined; it cannot be replaced.";
        var countries = CountryServer.data(server);
        if (!countries.healthy()) return "Country records are read-only; history was not enabled.";
        var services = (SocietyServicesCarrier) (Object) data;
        if (services.hg$getQuarantinedServices() != null)
            return "Native civic records are read-only; history was not enabled.";
        long cycle = data.getSimulationCycle();
        if (cycle < 0) return "The native simulation cycle is not ready.";
        var countryState = countries.state();
        long seed = countryState.seed();
        var regions = IntStream.range(0, countryState.config().countryCount())
                .mapToObj(id -> CivicChronicleSource.countryRegion(seed, id)).toList();
        var history = WorldChronicle.existingWorld(seed, cycle, Objects.requireNonNull(confirmedEra), regions, countryState.revision());
        owner.hg$setChronicleSnapshot(ChronicleStorage.Snapshot.configured(history));
        data.setDirty();
        // Bind immediately if services already exist; the normal accessor also binds after load.
        if (services.hg$getServices() != null) bind(server, data, services.hg$getServices().civic());
        return "History enabled from native cycle " + cycle + " with the confirmed " +
                confirmedEra.name() + " baseline. Earlier events, native records and world settings are unchanged.";
    }

    /** Bind to the authoritative native ledger, not fixture or deserialized copies. */
    public static void bind(MinecraftServer server, HunterSocietySavedData data, CivicState civic) {
        CountryServer.requireThread(server);
        var state = carrier(data).hg$getChronicleSnapshot();
        if (state.status() != ChronicleStorage.Status.CONFIGURED) {
            civic.bindHistoryPublisher(null);
            civic.bindHistoryFactPublisher(null);
            return;
        }
        civic.bindHistoryPublisher(report -> captureReport(server, data, report));
        civic.bindHistoryFactPublisher(fact -> captureFact(server, data, fact));
    }

    private static void captureReport(MinecraftServer server, HunterSocietySavedData data, CivicState.News report) {
        var archive = carrier(data).hg$getChronicleSnapshot();
        if (archive.status() != ChronicleStorage.Status.CONFIGURED) return;
        var history = archive.chronicle();
        if (report.cycle() < history.startCycle()) return;
        UUID source = CivicChronicleSource.reportId(report.id());
        try {
            CountryServer.requireThread(server);
            // Establish whether the topic is supported before diagnosing unhealthy geography.
            if (CivicChronicleSource.project(report, 0L).isEmpty()) return;
            var countries = CountryServer.data(server);
            if (!countries.healthy() || report.country() >= countries.state().config().countryCount()
                    || report.cycle() > data.getSimulationCycle()) {
                gap(data, history, source, report.cycle());
                return;
            }
            var event = CivicChronicleSource.project(report, countries.state().seed()).orElseThrow();
            capture(data, history, event);
        } catch (RuntimeException failure) {
            gap(data, history, source, report.cycle());
            LogUtils.getLogger().error("World history could not capture a native civic publication", failure);
        }
    }

    private static void captureFact(MinecraftServer server, HunterSocietySavedData data, CivicState.HistoryFact fact) {
        var archive = carrier(data).hg$getChronicleSnapshot();
        if (archive.status() != ChronicleStorage.Status.CONFIGURED) return;
        var history = archive.chronicle();
        if (fact.cycle() < history.startCycle()) return;
        UUID source = CivicHistoryFacts.sourceId(fact);
        try {
            CountryServer.requireThread(server);
            var countries = CountryServer.data(server);
            if (!countries.healthy() || fact.country() >= countries.state().config().countryCount()
                    || fact.cycle() > data.getSimulationCycle()) {
                gap(data, history, source, fact.cycle());
                return;
            }
            captureCommittedFact(data, history, fact, countries.state().seed());
        } catch (RuntimeException failure) {
            gap(data, history, source, fact.cycle());
            LogUtils.getLogger().error("World history could not capture an individual civic achievement", failure);
        }
    }

    /** Called only with a committed, public fact from CivicState. */
    public static WorldChronicle.Offer captureCommittedFact(HunterSocietySavedData data,
            WorldChronicle history, CivicState.HistoryFact fact, long countrySeed) {
        var event = CivicHistoryFacts.event(fact, countrySeed);
        var result = capture(data, history, event);
        if (result == WorldChronicle.Offer.QUEUED || result == WorldChronicle.Offer.ALREADY_QUEUED ||
                result == WorldChronicle.Offer.ALREADY_RECORDED) {
            CivicHistoryFacts.recognition(fact, countrySeed).ifPresent(recognition -> capture(data, history, recognition));
        }
        return result;
    }

    /**
     * Called after the authoritative civic competition owner publishes a result.
     * Absence of public evidence (including concealment) is an intentional exclusion.
     */
    public static void completedCompetition(MinecraftServer server, HunterSocietySavedData data,
                                            CivicState civic, UUID challengeId, long cycle) {
        var archive = carrier(data).hg$getChronicleSnapshot();
        if (archive.status() != ChronicleStorage.Status.CONFIGURED) return;
        var history = archive.chronicle();
        if (cycle < history.startCycle()) return;
        UUID source = CompetitionChronicleSource.eventId(challengeId);
        try {
            CountryServer.requireThread(server);
            var countries = CountryServer.data(server);
            if (!countries.healthy() || cycle > data.getSimulationCycle()) {
                gap(data, history, source, cycle);
                return;
            }
            var event = CompetitionChronicleSource.project(civic, challengeId, countries.state().seed());
            if (event.isPresent()) capture(data, history, event.get());
        } catch (RuntimeException failure) {
            gap(data, history, source, cycle);
            LogUtils.getLogger().error("World history could not capture a completed competition", failure);
        }
    }

    /** Called only after LifeState commits a professional succession, not a guild leadership transfer. */
    public static void professionalSuccession(MinecraftServer server, HunterSocietySavedData data,
                                             UUID predecessor, UUID successor, int country, long cycle) {
        var archive = carrier(data).hg$getChronicleSnapshot();
        if (archive.status() != ChronicleStorage.Status.CONFIGURED) return;
        var history = archive.chronicle();
        if (cycle < history.startCycle()) return;
        UUID source = UUID.nameUUIDFromBytes(("huntersgates:history:professional-succession:v1:" +
                predecessor + ":" + successor).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        try {
            CountryServer.requireThread(server);
            var services = (SocietyServicesCarrier) (Object) data;
            if (services.hg$getQuarantinedServices() != null || services.hg$getServices() == null) return;
            var civic = services.hg$getServices().civic();
            var former = civic.registration(predecessor);
            var next = civic.registration(successor);
            if (former == null || next == null || former.concealed() || next.concealed() ||
                    former.status() == CivicState.LicenseStatus.UNREGISTERED ||
                    next.status() == CivicState.LicenseStatus.UNREGISTERED) return;
            var countries = CountryServer.data(server);
            if (!countries.healthy() || country < 0 || country >= countries.state().config().countryCount() ||
                    cycle > data.getSimulationCycle()) {
                gap(data, history, source, cycle);
                return;
            }
            var region = CivicChronicleSource.countryRegion(countries.state().seed(), country);
            capture(data, history, new WorldChronicle.Event(source, cycle, region,
                    WorldChronicle.Kind.PROFESSIONAL_SUCCESSION, WorldChronicle.Origin.COMMITTED,
                    WorldChronicle.Visibility.PUBLIC, java.util.List.of(predecessor, successor), java.util.List.of()));
        } catch (RuntimeException failure) {
            gap(data, history, source, cycle);
            LogUtils.getLogger().error("World history could not capture a committed professional succession", failure);
        }
    }

    /** Private evidence from the continuous native observer; not the addon family's assignment. */
    public static void witnessAwakening(ServerPlayer player) {
        var server = player.getServer();
        try {
            CountryServer.requireThread(server);
            var data = SocietyServices.nativeData(server);
            var archive = carrier(data).hg$getChronicleSnapshot();
            if (archive.status() != ChronicleStorage.Status.CONFIGURED || !data.isWorldAgeInitialized()) return;
            var history = archive.chronicle();
            long cycle = data.getSimulationCycle();
            if (cycle < history.startCycle()) return;
            var countries = CountryServer.data(server);
            if (!countries.healthy() || !player.level().dimension().equals(net.minecraft.world.level.Level.OVERWORLD)) return;
            int country = countries.state().countryAt(player.getX(), player.getZ());
            if (country < 0) return;
            var event = AwakeningHistorySource.witnessed(player.getUUID(),
                    CivicChronicleSource.countryRegion(countries.state().seed(), country), cycle);
            if (history.retainedEvent(event.id()).isEmpty()) capture(data, history, event);
        } catch (RuntimeException failure) {
            LogUtils.getLogger().warn("Could not capture native awakening observation", failure);
        }
    }

    /** A successful native license registration may disclose an already witnessed awakening. */
    public static void registeredAwakening(ServerPlayer player, CivicState civic) {
        try {
            var server = player.getServer();
            CountryServer.requireThread(server);
            var data = SocietyServices.nativeData(server);
            var archive = carrier(data).hg$getChronicleSnapshot();
            if (archive.status() != ChronicleStorage.Status.CONFIGURED) return;
            var person = civic.registration(player.getUUID());
            if (person == null || person.concealed() || person.status() != CivicState.LicenseStatus.ACTIVE) return;
            var history = archive.chronicle();
            AwakeningHistorySource.disclose(history, player.getUUID(), data.getSimulationCycle(), true)
                    .ifPresent(event -> capture(data, history, event));
        } catch (RuntimeException failure) {
            LogUtils.getLogger().warn("Could not disclose witnessed awakening; native license retained", failure);
        }
    }

    /** First observed operation of a real institution, not an invented founding date. */
    public static void observeInstitution(MinecraftServer server, HunterSocietySavedData data,
                                          int country, long cycle, WorldChronicle.Kind kind) {
        var archive = carrier(data).hg$getChronicleSnapshot();
        if (archive.status() != ChronicleStorage.Status.CONFIGURED) return;
        var history = archive.chronicle();
        if (cycle < history.startCycle() || cycle > data.getSimulationCycle()) return;
        try {
            CountryServer.requireThread(server);
            if (kind != WorldChronicle.Kind.GUILD_FUNCTIONAL_OBSERVED &&
                    kind != WorldChronicle.Kind.ASSOCIATION_STAFFED_OBSERVED &&
                    kind != WorldChronicle.Kind.ACADEMY_STAFFED_OBSERVED &&
                    kind != WorldChronicle.Kind.MARKET_TRADE_OBSERVED) return;
            var countries = CountryServer.data(server);
            if (!countries.healthy() || countries.state().seed() != history.seed() ||
                    country < 0 || country >= countries.state().config().countryCount()) return;
            UUID region = CivicChronicleSource.countryRegion(history.seed(), country);
            if (!history.containsRegion(region)) return;
            UUID id = UUID.nameUUIDFromBytes(("huntersgates:history:institution:v1:" + region + ":" + kind)
                    .getBytes(java.nio.charset.StandardCharsets.UTF_8));
            if (history.retainedEvent(id).isPresent()) return;
            capture(data, history, new WorldChronicle.Event(id, cycle, region, kind,
                    WorldChronicle.Origin.COMMITTED, WorldChronicle.Visibility.PUBLIC, java.util.List.of(), java.util.List.of()));
        } catch (RuntimeException failure) {
            LogUtils.getLogger().warn("Historical institution observation failed; native operation retained", failure);
        }
    }

    public static void observeGuild(MinecraftServer server, HunterSocietySavedData data, UUID guild, long cycle) {
        if (carrier(data).hg$getChronicleSnapshot().status() != ChronicleStorage.Status.CONFIGURED) return;
        var countries = CountryServer.data(server);
        if (!countries.healthy()) return;
        Integer country = countries.state().guildCountry(guild);
        if (country != null) observeInstitution(server, data, country, cycle, WorldChronicle.Kind.GUILD_FUNCTIONAL_OBSERVED);
    }

    public static void observeMarketSale(MinecraftServer server, HunterSocietySavedData data, UUID seller, long cycle) {
        if (carrier(data).hg$getChronicleSnapshot().status() != ChronicleStorage.Status.CONFIGURED) return;
        var countries = CountryServer.data(server);
        if (!countries.healthy()) return;
        var citizen = countries.state().citizen(seller);
        if (citizen != null) observeInstitution(server, data, citizen.residence(), cycle, WorldChronicle.Kind.MARKET_TRADE_OBSERVED);
    }

    /** Actual succession in the committed guild organization transaction, never bootstrap adoption. */
    public static void guildSuccession(MinecraftServer server, HunterSocietySavedData data,
                                       UUID guild, UUID former, UUID successor, long cycle) {
        var archive = carrier(data).hg$getChronicleSnapshot();
        if (archive.status() != ChronicleStorage.Status.CONFIGURED) return;
        var history = archive.chronicle();
        if (cycle < history.startCycle()) return;
        try {
            CountryServer.requireThread(server);
            var countries = CountryServer.data(server);
            var services = (SocietyServicesCarrier) (Object) data;
            if (!countries.healthy() || services.hg$getQuarantinedServices() != null ||
                    services.hg$getServices() == null || cycle > data.getSimulationCycle()) return;
            Integer home = countries.state().guildCountry(guild);
            if (home == null || home < 0 || home >= countries.state().config().countryCount()) return;
            var civic = services.hg$getServices().civic();
            var old = civic.registration(former);
            var next = civic.registration(successor);
            boolean disclosed = old != null && next != null && !old.concealed() && !next.concealed() &&
                    old.status() != CivicState.LicenseStatus.UNREGISTERED &&
                    next.status() != CivicState.LicenseStatus.UNREGISTERED;
            var region = CivicChronicleSource.countryRegion(countries.state().seed(), home);
            GuildHistorySource.succession(guild, former, successor, region, cycle, true, disclosed)
                    .ifPresent(event -> capture(data, history, event));
        } catch (RuntimeException failure) {
            LogUtils.getLogger().error("Could not capture committed guild succession; native change retained", failure);
        }
    }

    /** Shared capture contract, exercised with the native civic save in GameTests. */
    public static WorldChronicle.Offer capture(HunterSocietySavedData data, WorldChronicle history,
                                               WorldChronicle.Event event) {
        if (!history.containsRegion(event.region())) {
            gap(data, history, event.id(), event.cycle());
            return WorldChronicle.Offer.CONFLICT;
        }
        var offer = history.capture(event);
        if (offer == WorldChronicle.Offer.FULL || offer == WorldChronicle.Offer.CONFLICT)
            gap(data, history, event.id(), event.cycle());
        else data.setDirty();
        return offer;
    }

    private static void gap(HunterSocietySavedData data, WorldChronicle history, UUID source, long cycle) {
        boolean first = history.captureGap().count() == 0;
        history.noteCaptureFailure(source, cycle);
        data.setDirty();
        if (first) LogUtils.getLogger().warn(
                "World history could not retain a supported publication. Native simulation continues; inspect /hunterhistory status.");
    }

    /** Called by the existing SocietyServices scheduler after its native civic pass. */
    public static void tick(MinecraftServer server, HunterSocietySavedData data) {
        if (server.getTickCount() % 20 != 0) return;
        var archive = carrier(data).hg$getChronicleSnapshot();
        if (archive.status() != ChronicleStorage.Status.CONFIGURED) {
            importArtifactReceipts(server, data, null);
            return;
        }
        var history = archive.chronicle();
        importDiplomacy(server, data, history);
        importMonsterReports(server, data, history);
        importArtifactReceipts(server, data, history);
        if (history.pendingCount() == 0) return;
        var result = history.drain(TICK_BUDGET);
        if (result.examined() > 1 || result.recorded() > 0 ||
                (result.examined() == 1 && !result.archiveFull())) data.setDirty();
    }

    /** Replay source records without acknowledging them across distinct save files. */
    private static void importDiplomacy(MinecraftServer server, HunterSocietySavedData data, WorldChronicle history) {
        var countries = CountryServer.data(server);
        if (!countries.healthy()) return;
        var state = countries.state();
        int cursor = Math.min(DIPLOMATIC_CURSORS.getOrDefault(history, 0), state.diplomaticHistorySize());
        var result = DiplomaticChronicleSource.advance(history, state, data.getSimulationCycle(), cursor, TICK_BUDGET);
        DIPLOMATIC_CURSORS.put(history, result.next());
        if (result.changed()) data.setDirty();
    }

    /** Only an already existing, healthy monster save can supply public observations. */
    private static void importMonsterReports(MinecraftServer server, HunterSocietySavedData data,
                                             WorldChronicle history) {
        var countries = CountryServer.data(server);
        if (!countries.healthy()) return;
        var saved = com.huntersandgates.monster.MonsterSocietyServer.existingData(server);
        if (saved == null) return;
        try {
            var result = MonsterChronicleSource.advance(history, countries.state(), saved.state(),
                    data.getSimulationCycle(), MONSTER_CURSORS.getOrDefault(history, 0), 4);
            MONSTER_CURSORS.put(history, result.next());
            if (result.changed()) data.setDirty();
            if (result.blocked() > 0 && MONSTER_BLOCKED.add(history)) {
                LogUtils.getLogger().warn("World history could not retain some public monster observations; " +
                        "native crisis simulation continues independently.");
            }
        } catch (RuntimeException failure) {
            // An observation failure must never interrupt the native crisis owner.
            if (MONSTER_BLOCKED.add(history))
                LogUtils.getLogger().error("World history monster report import failed", failure);
        }
    }

    /** Session diagnostic: the historical snapshot importer has encountered a blocked observation. */
    public static boolean monsterImportBlocked(WorldChronicle history) {
        return MONSTER_BLOCKED.contains(history);
    }

    private static void importArtifactReceipts(MinecraftServer server, HunterSocietySavedData data, WorldChronicle history) {
        var ledger = com.huntersandgates.equipment.UniqueAegisLedger.existing(server).orElse(null);
        if (ledger == null || !ledger.healthy() || ledger.history().state() == null) return;
        var source = ledger.history().state();
        if (source.receipts().isEmpty()) return;
        long cycle = Math.max(0, data.getSimulationCycle()), tick = Math.max(0, server.overworld().getGameTime());
        try {
            if (history == null) {
                if (source.noteGap(com.huntersandgates.equipment.UniqueAegisHistory.GapKind.ARCHIVE_UNAVAILABLE, cycle, tick)) ledger.setDirty();
                return;
            }
            var cursor = ARTIFACT_CURSORS.get(history);
            int next = cursor != null && cursor.ledger() == ledger && cursor.source() == source ? cursor.next() : 0;
            var result = ArtifactChronicleSource.advance(history, source, cycle, tick, next, ArtifactChronicleSource.MAX_BUDGET);
            ARTIFACT_CURSORS.put(history, new ArtifactCursor(ledger, source, result.next()));
            if (result.changed()) data.setDirty();
            if (result.blocked() > 0 && source.noteGap(result.reason(), cycle, tick)) {
                ledger.setDirty();
                if (history.seed() == source.seed() && history.startCycle() == source.historyStart()) {
                    history.noteCaptureFailure(result.firstSource(), Math.max(history.startCycle(), result.firstCycle()));
                    data.setDirty();
                }
            }
        } catch (RuntimeException unavailable) {
            if (source.noteGap(com.huntersandgates.equipment.UniqueAegisHistory.GapKind.ARCHIVE_UNAVAILABLE, cycle, tick)) {
                ledger.setDirty();
                LogUtils.getLogger().error("Private artifact history could not import retained original observations; native custody continues", unavailable);
            }
        }
    }

    /** Actor names and internal IDs are not exposed by the initial public command. */
    public static Optional<WorldChronicle> configured(MinecraftServer server) {
        var snapshot = snapshot(server);
        return snapshot.status() == ChronicleStorage.Status.CONFIGURED ?
                Optional.of(snapshot.chronicle()) : Optional.empty();
    }
}
