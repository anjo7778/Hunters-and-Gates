package com.huntersandgates.integration;

import com.huntersandgates.city.infrastructure.ModernGenerationQuarantine;
import com.huntersandgates.city.infrastructure.ModernWorldSavedData;
import com.huntersandgates.city.infrastructure.ModernWorldServer;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.transport.service.TransportReadiness;
import com.huntersandgates.worldgen.CityStreetProviders;
import com.huntersandgates.worldgen.WorldCityServer;
import com.huntersandgates.integration.IntegrationDiagnosticSnapshot.Row;
import com.huntersandgates.integration.IntegrationDiagnosticSnapshot.Section;
import com.huntersandgates.integration.IntegrationHealthReport.Level;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.fml.ModList;

/** On-demand operator diagnostics using the already-published owners.
 * Never call lazy SavedData getters, open a chunk, register a route or repair a save. */
public final class IntegrationDiagnosticCenter {
    private IntegrationDiagnosticCenter() {}

    // Internal mod IDs are the existing runtime/metadata IDs, not JAR names.
    private static final List<String> OBSERVED_MODS = List.of("huntersgates", "minecraft", "neoforge",
            "geckolib", "sololeveling", "hunter_society", "epicfight", "curios", "slrforge",
            "slrdungeons", "lostcities", "cityworld", "tellus", "roads", "automobility", "mtr", "simpleplanes");

    public record RuntimeMod(String id, boolean present, String version) {}

    public static List<RuntimeMod> runtimeMods(MinecraftServer server) {
        CountryServer.requireThread(server);
        var result = new ArrayList<RuntimeMod>();
        for (String id : OBSERVED_MODS) {
            var mod = ModList.get().getModContainerById(id);
            result.add(new RuntimeMod(id, mod.isPresent(),
                    mod.map(c -> c.getModInfo().getVersion().toString()).orElse("")));
        }
        return List.copyOf(result);
    }

    public static IntegrationHealthReport.Report collect(MinecraftServer server) {
        CountryServer.requireThread(server);
        var level = server.overworld();
        var audit = WorldInfrastructureRegistry.audit(level);
        var transport = TransportReadiness.providers(level);
        var metrics = IntegrationPerformance.snapshot(server).orElse(null);
        var directory = server.getWorldPath(LevelResource.ROOT).resolve("data");
        // Disk observations are limited to the known fixed checkpoint paths.
        // A new active world may not have flushed its primary file yet.
        boolean typedNative=com.huntersandgates.city.infrastructure.InfrastructureServer.checkpointFor(level)
                .filter(saved->saved.healthy()&&saved.nativeCommitted()&&saved.plan().nativePlan()
                        &&saved.plan().nativeBinding().filter(binding->com.huntersandgates.worldgen.provider.CityProviderServer.bindingFor(level).filter(binding::equals).isPresent()).isPresent()
                        &&audit.issues().isEmpty()).isPresent();
        boolean legacyDependent=java.util.List.of("huntersgates_road_construction","huntersgates_rail_infrastructure","huntersgates_waterway_survey","huntersgates_modern_generation_quarantine")
                .stream().anyMatch(name->SaveCheckpointGuard.mayHaveCheckpoint(directory,name));
        boolean orphan = !audit.modernActive()
                && !SaveCheckpointGuard.mayHaveCheckpoint(directory, ModernWorldSavedData.NAME)
                &&(legacyDependent||SaveCheckpointGuard.mayHaveCheckpoint(directory,com.huntersandgates.city.infrastructure.InfrastructureSavedData.NAME)&&!typedNative);
        boolean nativeSelected = com.huntersandgates.worldgen.provider.CityGenerationProviders.forWorld(level).isPresent();
        boolean nativeBound = com.huntersandgates.worldgen.provider.CityProviderServer.bindingFor(level).isPresent();
        var report = IntegrationHealthReport.classify(new IntegrationHealthReport.Inputs(
                audit.countries() > 0, WorldCityServer.planFor(level).isPresent(),
                nativeSelected ? nativeBound : CityStreetProviders.available(),
                audit.modernActive(), ModernWorldServer.available(), audit.issues(),
                transport.roadProvider(), transport.roadPlan(), TransportReadiness.nativeNetworkState(level),
                SaveCheckpointGuard.mayExist(directory.resolve(ModernGenerationQuarantine.FAILURE_MARKER)),
                orphan, metrics == null ? 0 : metrics.sampledTicks(),
                metrics == null ? 0 : metrics.aboveSoftTarget(), typedNative));
        var findings = new ArrayList<>(report.findings());
        IntegrationHealthReport.nativeCityServices(nativeSelected, nativeBound, audit.facilities() > 0)
                .ifPresent(findings::add);
        return new IntegrationHealthReport.Report(findings);
    }

    public static IntegrationDiagnosticSnapshot snapshot(MinecraftServer server) {
        CountryServer.requireThread(server);
        var report = collect(server);
        var rows = new ArrayList<Row>();
        for (var finding : report.findings())
            rows.add(new Row(Section.HEALTH, finding.code().name(), finding.level(), finding.detail()));

        var level = server.overworld();
        var clock = WorldClockDomains.routines(level.getGameTime(), level.getDayTime());
        rows.add(new Row(Section.CLOCK, "ELAPSED_SIMULATION", Level.READY,
                clock.elapsed().ticks() + " native ticks; " + clock.elapsed().transportSeconds()
                        + " transport seconds. Existing cooldown, movement and payment deadlines keep their original units."));
        rows.add(new Row(Section.CLOCK, "SOLAR_DIAL", Level.READY,
                "Native solar value " + clock.solar().dayTime() + "; dial minute " + clock.solar().civilMinute()
                        + "; routine part " + clock.dayPart() + ". This dial does not assign a new date to historical receipts."));
        var calendar = com.huntersandgates.evolution.time.LivingTimeServer.publishedObservation(server);
        if (calendar.isEmpty()) rows.add(new Row(Section.CLOCK, "LIVING_TIME", Level.UNOBSERVED,
                "The original calendar owner has not published a state. Inspection does not open its checkpoint or reconcile native time."));
        else {
            var status = calendar.get().status();
            boolean currentSample = calendar.get().clocks().calendar().isPresent();
            Level observed = !status.healthy() ? Level.BLOCKED : status.paused() ? Level.WARNING
                    : !status.enabled() ? Level.INACTIVE : currentSample ? Level.READY : Level.UNOBSERVED;
            rows.add(new Row(Section.CLOCK, "LIVING_TIME", observed, status.notice()
                    + (status.enabled() && !status.paused() && !currentSample
                    ? " No matching calendar sample is published for this native tick; reconciliation remains with its owner." : "")));
            calendar.get().clocks().calendar().ifPresent(value -> rows.add(new Row(Section.CLOCK, "CALENDAR_EPOCH", Level.READY,
                    "Original epoch " + value.epoch() + "; settings revision " + value.settingsRevision()
                            + "; civil day " + value.position().civilDay() + ". Historical Society and transport dates keep their native source units.")));
            calendar.get().clocks().ecology().ifPresent(value -> rows.add(new Row(Section.CLOCK, "ECOLOGY_ANCHOR", Level.READY,
                    "Original migrated ecology day " + value.day() + ". This counter is not reinterpreted as a civil calendar date.")));
        }

        if (!ModList.get().isLoaded("hunter_society")) {
            rows.add(new Row(Section.TRANSPORT, "SOCIETY_TRANSPORT", Level.INACTIVE,
                    "The optional Society owner is absent. No transport ledger was opened."));
        } else {
            var transport = com.huntersandgates.society.SocietyServices.publishedTransportDiagnostics(server);
            if (transport.isEmpty()) rows.add(new Row(Section.TRANSPORT, "SOCIETY_TRANSPORT", Level.UNOBSERVED,
                    "No healthy transport extension has been published by its owner. Inspection does not initialize or repair it."));
            else {
                var state = transport.get();
                rows.add(new Row(Section.TRANSPORT, "ROUTE_RECORDS", Level.READY,
                        state.routes() + " registered routes; " + state.readyRoutes() + " recorded ready. Ledger revision "
                                + state.revision() + ". Live endpoint access, pavement and native availability remain separate checks."));
                rows.add(new Row(Section.TRANSPORT, "ACTIVE_JOURNEYS", state.disruptedTrips() > 0 ? Level.WARNING : Level.READY,
                        state.activeTrips() + " active of " + state.trips() + " retained journeys; " + state.physicalTrips()
                                + " marked physical; " + state.disruptedTrips() + " disrupted."));
                rows.add(new Row(Section.TRANSPORT, "FREIGHT_AND_MEDICAL", Level.READY,
                        state.freightTrips() + " active freight journeys; " + state.medicalTrips()
                                + " active emergency or medical journeys. Cargo and patient records remain with their owners."));
                rows.add(new Row(Section.TRANSPORT, "PRIVATE_VEHICLES", Level.READY,
                        state.vehicles() + " registered vehicles; " + state.privateVehicles() + " player-owned; "
                                + state.rentedVehicles() + " with rental custody; " + state.recoveryVehicles()
                                + " recovering, wrecked or impounded."));
                rows.add(new Row(Section.TRANSPORT, "CLOSURES_AND_REFERENCES", state.brokenReferences() > 0 ? Level.BLOCKED : Level.READY,
                        state.closureRecords() + " source-scoped closure records; " + state.brokenReferences()
                                + " active journeys with missing route or physical vehicle linkage. Inspect one saved journey with /hgintegration trip <id>."));
                for (var entry : state.routeModes().entrySet())
                    rows.add(new Row(Section.TRANSPORT, "MODE_" + entry.getKey().name(), Level.READY,
                            entry.getValue() + " registered " + entry.getKey().name().toLowerCase(java.util.Locale.ROOT).replace('_', ' ')
                                    + " routes. Registration alone does not prove live boarding or arrival."));
            }
        }

        var directory = server.getWorldPath(LevelResource.ROOT).resolve("data");
        for (var file : CheckpointObservations.inspect(directory)) {
            Level observed = file.uncertain() ? Level.BLOCKED : file.recoveryOnly() ? Level.WARNING
                    : file.primary() == CheckpointObservations.Presence.ABSENT ? Level.INACTIVE : Level.UNOBSERVED;
            rows.add(new Row(Section.SAVES, file.name(), observed, file.owner() + ": primary " + presence(file.primary())
                    + "; recovery " + presence(file.recovery())
                    + (file.recoveryOnly() ? ". Keep the recovery copy; absence of the primary cannot authorize a fresh save."
                    : ". File presence is observed here; the owning loader validates its contents and schema.")));
        }

        var metrics = IntegrationPerformance.snapshot(server);
        if (metrics.isEmpty() || metrics.get().sampledTicks() == 0)
            rows.add(new Row(Section.PERFORMANCE, "INTEGRATION_WORK", Level.UNOBSERVED,
                    "No completed integration-work samples in the current window."));
        else {
            var measured = metrics.get();
            rows.add(new Row(Section.PERFORMANCE, "INTEGRATION_WORK", measured.aboveSoftTarget() > 0 ? Level.WARNING : Level.READY,
                    measured.sampledTicks() + " sampled ticks; mean " + millis(measured.meanNanos()) + " ms; maximum "
                            + millis(measured.maxNanos()) + " ms; " + measured.aboveSoftTarget()
                            + " above the advisory 10 ms target. This covers integration work, not whole-server TPS."));
            for (var domain : measured.domains())
                rows.add(new Row(Section.PERFORMANCE, domain.domain().name(), Level.READY,
                        domain.sampledTicks() + " sampled ticks; " + domain.calls() + " calls; mean "
                                + millis(domain.meanNanos()) + " ms; maximum " + millis(domain.maxNanos()) + " ms."));
        }
        for (var mod : runtimeMods(server))
            rows.add(new Row(Section.MODS, mod.id(), mod.present() ? Level.READY : Level.INACTIVE,
                    mod.present() ? "Loaded internal version: " + bounded(mod.version(), 300) : "Provider is not loaded."));
        String summary = rows.stream().anyMatch(row -> row.level() == Level.BLOCKED) ? "One or more checked owners are blocked."
                : rows.stream().anyMatch(row -> row.level() == Level.WARNING) ? "Some checked owners need attention."
                : rows.stream().anyMatch(row -> row.level() == Level.UNOBSERVED) ? "Some owner records have not been validated by these observations."
                : "No blockers observed in these checks.";
        return new IntegrationDiagnosticSnapshot(level.getGameTime(), summary, rows);
    }

    private static String presence(CheckpointObservations.Presence value) {
        return switch (value) {
            case ABSENT -> "absent"; case REGULAR_FILE -> "present";
            case UNEXPECTED_PATH -> "unexpected path type"; case UNKNOWN -> "unavailable";
        };
    }
    private static String millis(long nanos) { return String.format(java.util.Locale.ROOT, "%.3f", nanos / 1_000_000.0); }
    private static String bounded(String text, int maximum) { return text.length() <= maximum ? text : text.substring(0, maximum - 1) + "…"; }
}
