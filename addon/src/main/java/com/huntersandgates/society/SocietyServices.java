package com.huntersandgates.society;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.integration.WorldClockDomains;
import com.huntersandgates.integration.IntegrationPerformance;
import com.huntersandgates.integration.IntegrationTickMetrics.Domain;
import com.huntersandgates.integration.SimulationWorkBudget;
import com.huntersandgates.history.NativeChronicleRuntime;
import com.huntersandgates.society.civic.CivicService;
import com.huntersandgates.society.commerce.CommerceService;
import com.huntersandgates.society.life.LifeService;
import com.huntersandgates.transport.service.TransportDiagnostics;
import com.huntersandgates.transport.service.VehicleRecoveryService;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.guild.NpcGuildBootstrap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;

/** Server-thread service coordination; the native world cycle remains the clock. */
public final class SocietyServices {
    public static final int DOMAIN_BUDGET = SimulationWorkBudget.SOCIETY_DOMAIN_WORK;
    private static final java.util.Map<MinecraftServer, HunterSocietySavedData> PUBLISHED = new java.util.WeakHashMap<>();
    private SocietyServices() {}

    public static HunterSocietySavedData nativeData(MinecraftServer server) {
        CountryServer.requireThread(server);
        var data = HunterSocietySavedData.get(server.overworld());
        PUBLISHED.put(server, data);
        return data;
    }

    /** Only observes records already obtained by their normal owner. Never calls a SavedData getter. */
    public static java.util.Optional<com.huntersandgates.transport.service.TransportDiagnostics.Summary>
    publishedTransportDiagnostics(MinecraftServer server) {
        CountryServer.requireThread(server);
        var services = publishedServices(server);
        return services == null ? java.util.Optional.empty() : java.util.Optional.of(
                com.huntersandgates.transport.service.TransportDiagnostics.summarize(services.transport()));
    }

    public static java.util.Optional<com.huntersandgates.transport.service.TransportDiagnostics.TripView>
    publishedTripDiagnostics(MinecraftServer server, java.util.UUID id) {
        CountryServer.requireThread(server);
        var services = publishedServices(server);
        return services == null ? java.util.Optional.empty()
                : com.huntersandgates.transport.service.TransportDiagnostics.trip(services.transport(), id);
    }

    public record RoadDiagnosticSnapshot(TransportDiagnostics.RegistrationView registration, Map<String, String> facts) {
        public RoadDiagnosticSnapshot { facts = Map.copyOf(facts); }
    }

    /** Locates an already-published registration without decoding its saved native body. */
    public static Optional<RoadDiagnosticSnapshot> publishedRoadRegistrationDiagnostics(MinecraftServer server, UUID id) {
        CountryServer.requireThread(server);
        var services = publishedServices(server);
        if (services == null) return Optional.empty();
        var registration = TransportDiagnostics.registration(services.transport(), id).orElse(null);
        return Optional.of(new RoadDiagnosticSnapshot(registration, registrationFacts(registration, id)));
    }

    /** Reads already-published owners. Missing publication is distinct from an observed missing registration. */
    public static Optional<RoadDiagnosticSnapshot> publishedRoadDiagnostics(MinecraftServer server, UUID registrationId,
            UUID activeTripId, UUID incidentId, boolean routeDetails) {
        CountryServer.requireThread(server);
        var services = publishedServices(server);
        if (services == null) return Optional.empty();
        var state = services.transport();
        var registration = TransportDiagnostics.registration(state, registrationId).orElse(null);
        var facts = new LinkedHashMap<>(registrationFacts(registration, registrationId));
        facts.put("transportRevision", Long.toString(state.changes()));
        facts.put("cityRevision", Long.toString(services.cityLife().changes()));
        boolean recoveryObserved = net.neoforged.fml.ModList.get().isLoaded("automobility");
        facts.put("recoveryObserved", Boolean.toString(recoveryObserved));
        if (recoveryObserved) {
            var recovery = VehicleRecoveryService.status(state.vehicle(registrationId));
            facts.put("recoveryActive", Boolean.toString(recovery.recovering()));
            facts.put("recoveryMessage", recovery.message());
            facts.put("recoveryDestination", recovery.destination());
            facts.put("recoveryElapsed", Long.toString(recovery.elapsed()));
            facts.put("recoveryDuration", Long.toString(recovery.duration()));
        }
        var trip = state.trip(activeTripId);
        facts.put("activeTripRequested", activeTripId == null ? "none" : activeTripId.toString());
        facts.put("activeTripPresent", Boolean.toString(trip != null));
        facts.put("trip", trip == null ? "none" : trip.id() + "/" + trip.actor() + "/" + trip.status() + "/route=" + trip.currentRoute());
        if (trip != null) {
            facts.put("activeTripMaterialized", Boolean.toString(trip.materialized()));
            facts.put("activeTripVehicle", String.valueOf(trip.vehicle()));
        }
        incidentFacts(facts, "incident", services.cityLife(), incidentId);
        var incident = services.cityLife().incident(incidentId);
        facts.put("incidentVehicleSourceMatches", incident == null || registration == null ? "unobserved"
                : Boolean.toString(incident.source().equals("native-vehicle:" + registration.id())));
        facts.put("routeDetailsObserved", Boolean.toString(routeDetails && trip != null));
        if (routeDetails && trip != null) {
            facts.putAll(TransportDiagnostics.availability(state, trip == null ? null : trip.currentRoute()));
            var retainedOwners = new LinkedHashMap<UUID, Integer>();
            int count = Integer.parseInt(facts.get("routeClosureSamples"));
            for (int i = 0; i < count; i++) {
                String prefix = "routeClosure" + i;
                String raw = facts.get(prefix + "Raw"), edge = facts.get(prefix + "Edge");
                UUID owner = incidentClosureOwner(raw, edge);
                facts.put(prefix + "OwnerType", owner != null ? "incident" : raw.startsWith("incident/") ? "unreadable_incident" : "other");
                if (owner == null) continue;
                facts.put(prefix + "IncidentId", owner.toString());
                facts.put(prefix + "MatchesObservedIncident", incidentId == null ? "unobserved" : Boolean.toString(owner.equals(incidentId)));
                Integer first = retainedOwners.putIfAbsent(owner, i);
                facts.put(prefix + "IncidentDetailsAt", Integer.toString(first == null ? i : first));
                if (first == null) incidentFacts(facts, prefix + "Incident", services.cityLife(), owner);
            }
            facts.put("routeRetainedIncidentOwners", Integer.toString(retainedOwners.size()));
        }
        return Optional.of(new RoadDiagnosticSnapshot(registration, facts));
    }

    private static Map<String, String> registrationFacts(TransportDiagnostics.RegistrationView registration, UUID id) {
        var facts = new LinkedHashMap<String, String>();
        facts.put("registrationRequested", id == null ? "none" : id.toString());
        facts.put("registrationPresent", Boolean.toString(registration != null));
        if (registration != null) {
            facts.put("registrationId", registration.id().toString());
            facts.put("registrationEntity", registration.entityId().toString());
            facts.put("registrationOwnerKind", registration.owner().kind().name());
            facts.put("registrationOwner", registration.owner().id().toString());
            facts.put("registrationStatus", registration.status().name());
            facts.put("registrationModel", registration.model());
            facts.put("registrationGarage", registration.garage());
            facts.put("registrationTrip", String.valueOf(registration.trip()));
            facts.put("registrationRenter", String.valueOf(registration.renter()));
        }
        return facts;
    }

    private static void incidentFacts(Map<String, String> facts, String prefix,
            com.huntersandgates.citylife.CityLifeState state, UUID id) {
        facts.put(prefix + "Id", id == null ? "none" : id.toString());
        var incident = state.incident(id);
        facts.put(prefix + "Present", Boolean.toString(incident != null));
        if (incident == null) return;
        facts.put(prefix + "Kind", incident.kind().name());
        facts.put(prefix + "Status", incident.status().name());
        facts.put(prefix + "NativeResolved", Boolean.toString(incident.nativeResolved()));
        facts.put(prefix + "Source", incident.source());
        facts.put(prefix + "Shelter", incident.shelter());
        facts.put(prefix + "Hospital", incident.hospital());
        facts.put(prefix + "Responder", incident.responder());
    }

    private static UUID incidentClosureOwner(String raw, String edge) {
        if (!raw.startsWith("incident/")) return null;
        int end = raw.indexOf('/', "incident/".length());
        if (end < 0) return null;
        try {
            UUID id = UUID.fromString(raw.substring("incident/".length(), end));
            return raw.equals("incident/" + id + "/" + edge) ? id : null;
        } catch (IllegalArgumentException malformed) { return null; }
    }

    /** Verify the original server-owned phone session without creating or loading a service state. */
    public static boolean currentPhoneViewer(net.minecraft.server.level.ServerPlayer viewer, SocietyServicesState expected) {
        var server=viewer.getServer();
        if (server==null || expected==null) return false;
        CountryServer.requireThread(server);
        return !viewer.isRemoved() && server.getPlayerList().getPlayer(viewer.getUUID())==viewer
                && publishedServices(server)==expected;
    }

    /** Freight must not rebind history or initialize a service state when given an obsolete city. */
    public static boolean currentFreightCity(MinecraftServer server, com.huntersandgates.citylife.CityLifeState expected) {
        if (server == null || !server.isSameThread() || expected == null) return false;
        var services = publishedServices(server);
        return services != null && services.cityLife() == expected
                && PUBLISHED.get(server) == HunterSocietySavedData.get(server.overworld());
    }

    private static SocietyServicesState publishedServices(MinecraftServer server) {
        var data = PUBLISHED.get(server);
        if (data == null) return null;
        var carrier = (SocietyServicesCarrier) (Object) data;
        return carrier.hg$getQuarantinedServices() == null ? carrier.hg$getServices() : null;
    }

    /** A short-lived observation on the server thread. Never initializes or publishes saved data. */
    public static final class CitySurveyGeneration {
        private final SocietyServicesState owner;
        private final String fingerprint;

        private CitySurveyGeneration(SocietyServicesState owner) {
            this.owner=owner;
            this.fingerprint=owner.cityLife().infrastructureFingerprint();
        }

        public String fingerprint() { return fingerprint; }

        public boolean current(MinecraftServer server) {
            CountryServer.requireThread(server);
            return publishedServices(server)==owner && fingerprint.equals(owner.cityLife().infrastructureFingerprint());
        }
    }

    public static Optional<CitySurveyGeneration> publishedCitySurvey(MinecraftServer server) {
        CountryServer.requireThread(server);
        var services=publishedServices(server);
        if (services==null || services.cityLife().infrastructureFingerprint()==null
                || services.cityLife().infrastructureFingerprint().isBlank()) return Optional.empty();
        return Optional.of(new CitySurveyGeneration(services));
    }

    public static void stopPublication(MinecraftServer server) { PUBLISHED.remove(server); }

    /** Null means preserved, unreadable data; callers must not synthesize defaults. */
    public static SocietyServicesState state(MinecraftServer server) {
        var data = nativeData(server);
        var carrier = (SocietyServicesCarrier) (Object) data;
        if (carrier.hg$getQuarantinedServices() != null) return null;
        if (carrier.hg$getServices() == null) {
            carrier.hg$setServices(new SocietyServicesState());
            data.setDirty();
        }
        NativeChronicleRuntime.bind(server, data, carrier.hg$getServices().civic());
        com.huntersandgates.destruction.DestructionService.prepareTransport(server, carrier.hg$getServices().transport());
        return carrier.hg$getServices();
    }

    public static void changed(MinecraftServer server) { nativeData(server).setDirty(); }

    public static void tick(MinecraftServer server) {
        var data = nativeData(server);
        if (!NpcGuildBootstrap.isComplete(server) || !data.isWorldAgeInitialized()) return;
        var state = state(server);
        if (state == null) return;
        long lifeBefore = state.life().changes();
        long civicBefore = state.civic().changes();
        long commerceBefore = state.commerce().changes();
        long cityBefore = state.cityLife().changes();
        long transportBefore = state.transport().changes();
        long cycle = WorldClockDomains.serviceCycle(data.getSimulationCycle());
        IntegrationPerformance.measure(server, Domain.LIFE, () -> LifeService.advance(server, data, state.life(), cycle, DOMAIN_BUDGET));
        IntegrationPerformance.measure(server, Domain.CIVIC, () -> CivicService.advance(server, data, state.civic(), cycle, DOMAIN_BUDGET));
        IntegrationPerformance.measure(server, Domain.COMMERCE, () -> CommerceService.advance(server, data, state.commerce(), cycle, DOMAIN_BUDGET));
        IntegrationPerformance.measure(server, Domain.CITY, () -> com.huntersandgates.citylife.CityLifeService.advance(server,data,state.cityLife(),cycle,DOMAIN_BUDGET));
        IntegrationPerformance.measure(server, Domain.TRANSPORT_LEDGER, () -> com.huntersandgates.transport.service.TransportService.advance(server,data,cycle,DOMAIN_BUDGET));
        IntegrationPerformance.measure(server, Domain.WORKSHOPS, () -> com.huntersandgates.society.commerce.WorkshopScheduler.tick(server,data,state.commerce(),cycle));
        IntegrationPerformance.measure(server, Domain.HISTORY, () -> NativeChronicleRuntime.tick(server, data));
        if (lifeBefore != state.life().changes() || civicBefore != state.civic().changes()
                || commerceBefore != state.commerce().changes() || cityBefore != state.cityLife().changes()
                || transportBefore != state.transport().changes()) data.setDirty();
    }
}
