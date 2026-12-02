package com.huntersandgates.history;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;

/**
 * Server-only bridge for reviewed native publishers. Not an initialization
 * route, tick hook, client endpoint, or replacement progression authority.
 */
public final class NativeChronicleAccess {
    public enum ImportStatus {
        ADDED, DUPLICATE, CONFLICT, FULL, MISSING_CAUSE, UNCONFIGURED,
        UNHEALTHY, NOT_FOUND, UNSUPPORTED_TOPIC, BEFORE_START, UNKNOWN_REGION, FUTURE_CYCLE
    }
    private NativeChronicleAccess() {}

    /** Explicit one-record import from the existing bounded native civic ledger. */
    public static ImportStatus importPublicReport(MinecraftServer server, UUID reportId) {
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
}
