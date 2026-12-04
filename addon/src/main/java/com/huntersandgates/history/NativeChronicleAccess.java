package com.huntersandgates.history;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import java.util.UUID;
import java.util.Optional;
import net.minecraft.server.MinecraftServer;

/**
 * Server-only bridge for reviewed native publishers. Not an initialization
 * route, tick hook, client endpoint, or replacement progression authority.
 */
public final class NativeChronicleAccess {
    public enum ImportStatus {
        ADDED, DUPLICATE, QUEUED, ALREADY_QUEUED, CONFLICT, FULL, MISSING_CAUSE, UNCONFIGURED,
        UNHEALTHY, NOT_FOUND, UNSUPPORTED_TOPIC, BEFORE_START, UNKNOWN_REGION, FUTURE_CYCLE
    }
    private NativeChronicleAccess() {}

    /** Explicit one-record import from the existing bounded native civic ledger. */
    public static ImportStatus importPublicReport(MinecraftServer server, UUID reportId) {
        return transferPublicReport(server, reportId, false);
    }

    /** Queue an existing committed civic publication before its rolling news window evicts it. */
    public static ImportStatus queuePublicReport(MinecraftServer server, UUID reportId) {
        return transferPublicReport(server, reportId, true);
    }

    private static ImportStatus transferPublicReport(MinecraftServer server, UUID reportId, boolean queued) {
        CountryServer.requireThread(server);
        HunterSocietySavedData data = SocietyServices.nativeData(server);
        var archive = ((ChronicleCarrier) (Object) data).hg$getChronicleSnapshot();
        if (archive.status() == ChronicleStorage.Status.ABSENT) return ImportStatus.UNCONFIGURED;
        if (archive.status() == ChronicleStorage.Status.QUARANTINED) return ImportStatus.UNHEALTHY;
        var services = (SocietyServicesCarrier) (Object) data;
        if (services.hg$getQuarantinedServices() != null || services.hg$getServices() == null)
            return ImportStatus.UNHEALTHY;
        var countries = CountryServer.data(server);
        if (!countries.healthy()) return ImportStatus.UNHEALTHY;

        // News is capped at 512 records by CivicState. No full NPC roster census.
        var report = services.hg$getServices().civic().news().stream()
                .filter(item -> item.id().equals(reportId)).findFirst().orElse(null);
        if (report == null) return ImportStatus.NOT_FOUND;
        if (report.country() < 0 || report.country() >= countries.state().config().countryCount())
            return ImportStatus.UNKNOWN_REGION;
        var event = CivicChronicleSource.project(report, countries.state().seed()).orElse(null);
        if (event == null) return ImportStatus.UNSUPPORTED_TOPIC;
        var history = archive.chronicle();
        if (event.cycle() < history.startCycle()) return ImportStatus.BEFORE_START;
        if (event.cycle() > data.getSimulationCycle()) return ImportStatus.FUTURE_CYCLE;
        if (!history.containsRegion(event.region())) return ImportStatus.UNKNOWN_REGION;
        if (queued) {
            var offer = history.enqueue(event);
            if (offer == WorldChronicle.Offer.QUEUED) data.setDirty();
            return switch (offer) {
                case QUEUED -> ImportStatus.QUEUED;
                case ALREADY_QUEUED -> ImportStatus.ALREADY_QUEUED;
                case ALREADY_RECORDED -> ImportStatus.DUPLICATE;
                case CONFLICT -> ImportStatus.CONFLICT;
                case FULL -> ImportStatus.FULL;
            };
        }
        var result = history.observe(event);
        if (result == WorldChronicle.Result.ADDED) data.setDirty();
        return switch (result) {
            case ADDED -> ImportStatus.ADDED;
            case DUPLICATE -> ImportStatus.DUPLICATE;
            case CONFLICT -> ImportStatus.CONFLICT;
            case FULL -> ImportStatus.FULL;
            case MISSING_CAUSE -> ImportStatus.MISSING_CAUSE;
        };
    }
    /** Read a retained completed competition and its matching public report from native Society. */
    public static ImportStatus queueCompletedCompetition(MinecraftServer server, UUID challengeId) {
        CountryServer.requireThread(server);
        var data = SocietyServices.nativeData(server);
        var archive = ((ChronicleCarrier) (Object) data).hg$getChronicleSnapshot();
        if (archive.status() == ChronicleStorage.Status.ABSENT) return ImportStatus.UNCONFIGURED;
        if (archive.status() == ChronicleStorage.Status.QUARANTINED) return ImportStatus.UNHEALTHY;
        var services = (SocietyServicesCarrier) (Object) data;
        if (services.hg$getQuarantinedServices() != null || services.hg$getServices() == null)
            return ImportStatus.UNHEALTHY;
        var countries = CountryServer.data(server);
        if (!countries.healthy()) return ImportStatus.UNHEALTHY;
        var event = CompetitionChronicleSource.project(services.hg$getServices().civic(), challengeId,
                countries.state().seed()).orElse(null);
        if (event == null) return ImportStatus.NOT_FOUND;
        var history = archive.chronicle();
        if (event.cycle() < history.startCycle()) return ImportStatus.BEFORE_START;
        if (event.cycle() > data.getSimulationCycle()) return ImportStatus.FUTURE_CYCLE;
        if (!history.containsRegion(event.region())) return ImportStatus.UNKNOWN_REGION;
        var offer = history.enqueue(event);
        if (offer == WorldChronicle.Offer.QUEUED) data.setDirty();
        return switch (offer) {
            case QUEUED -> ImportStatus.QUEUED;
            case ALREADY_QUEUED -> ImportStatus.ALREADY_QUEUED;
            case ALREADY_RECORDED -> ImportStatus.DUPLICATE;
            case CONFLICT -> ImportStatus.CONFLICT;
            case FULL -> ImportStatus.FULL;
        };
    }

    /** Explicit budgeted server-thread drain; no implicit world initialization or tick registration. */
    public static Optional<WorldChronicle.Drain> drainPending(MinecraftServer server, int budget) {
        CountryServer.requireThread(server);
        var data = SocietyServices.nativeData(server);
        var archive = ((ChronicleCarrier) (Object) data).hg$getChronicleSnapshot();
        if (archive.status() != ChronicleStorage.Status.CONFIGURED) return Optional.empty();
        var result = archive.chronicle().drain(budget);
        if (result.examined() != 0) data.setDirty();
        return Optional.of(result);
    }
}
