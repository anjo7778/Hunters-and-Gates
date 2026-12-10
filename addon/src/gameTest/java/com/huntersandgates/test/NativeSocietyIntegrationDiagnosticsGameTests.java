package com.huntersandgates.test;

import com.huntersandgates.integration.IntegrationDiagnosticCenter;
import com.huntersandgates.integration.IntegrationDiagnosticSnapshot;
import com.huntersandgates.integration.IntegrationHealthReport;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.transport.service.TransportState;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Reads the actual transformed Society carrier; never substitutes a fake save. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyIntegrationDiagnosticsGameTests {
    @GameTest(template = "empty", timeoutTicks = 100, batch = "huntersgates_native_integration_diagnostics")
    public static void nativePublishedDiagnosticsPreserveTicketsCargoAndQuarantine(GameTestHelper helper) throws Exception {
        try (var fixture = new NativeSocietyCityLifeGameTests.Fixture(helper, false)) {
            var server = fixture.level.getServer(); var carrier = fixture.carrier;
            var services = carrier.hg$getServices(); var state = services.transport();
            var route = new TransportState.Route("diagnostic/freight", "parking/a", "parking/b", TransportState.Mode.FREIGHT_ROAD,
                    0, 48, 7, 12, 1, TransportState.ServiceStatus.READY, "component-fixture", List.of("cell/9/9", "cell/9/10"));
            state.register(route);
            var trip = state.book(UUID.randomUUID(), new TransportState.Actor(TransportState.ActorKind.PLAYER, UUID.randomUUID()),
                    TransportState.Purpose.FREIGHT, List.of(route), 0, "original-native-parcel");
            var vehicle = new TransportState.Vehicle(UUID.randomUUID(),
                    new TransportState.Actor(TransportState.ActorKind.PUBLIC, UUID.randomUUID()), "huntersgates:city_car",
                    "parking/a", TransportState.VehicleStatus.PARKED, UUID.randomUUID(), null, null, -1, 300, true,
                    Set.of(), 17, 99, "{original_cargo:1b}");
            state.registerVehicle(vehicle);
            UUID observedIncident = UUID.randomUUID(), closureIncident = UUID.randomUUID();
            var incidentKind = com.huntersandgates.citylife.CityLifeState.IncidentKind.ROAD_ACCIDENT;
            var incidentPosition = new com.huntersandgates.citylife.CityLifeState.Position(16, 64, 16);
            services.cityLife().reportIncident(observedIncident, incidentKind, 0, 0, "native-vehicle:" + vehicle.id(), incidentPosition, 0);
            services.cityLife().reportIncident(closureIncident, incidentKind, 0, 0, "native-vehicle:" + UUID.randomUUID(), incidentPosition, 0);
            state.closeRoad("incident/" + closureIncident + "/cell/9/9", true);
            state.closeRoad("incident/" + closureIncident + "/cell/9/10", true);
            state.closeRoad("manual/cell/9/9", true);
            state.destructionProjectionReady(false);
            var before = fixture.data.save(new CompoundTag(), fixture.level.registryAccess());
            fixture.data.setDirty(false);
            for (int i = 0; i < 3; i++) {
                var summary = SocietyServices.publishedTransportDiagnostics(server).orElseThrow();
                var view = SocietyServices.publishedTripDiagnostics(server, trip.id()).orElseThrow();
                helper.assertTrue(summary.freightTrips() == 1 && view.refundable() == 7 && view.referencesPresent(),
                        "The published native carrier exposes only the exact retained funded trip observations");
                var registration = SocietyServices.publishedRoadRegistrationDiagnostics(server, vehicle.id()).orElseThrow();
                helper.assertTrue(registration.registration().entityId().equals(vehicle.entityId())
                                && !registration.facts().containsKey("recoveryObserved"),
                        "The initial exact registration lookup does not decode or interpret recovery contents");
                var road = SocietyServices.publishedRoadDiagnostics(server, vehicle.id(), trip.id(), observedIncident, true).orElseThrow();
                var facts = road.facts();
                helper.assertTrue("PUBLIC".equals(facts.get("registrationOwnerKind")) && "PARKED".equals(facts.get("registrationStatus"))
                                && "destruction_projection".equals(facts.get("routeFirstFailedGuard"))
                                && "false".equals(facts.get("routeClosuresClear")) && "3".equals(facts.get("routeMatchingClosureRecords"))
                                && observedIncident.toString().equals(facts.get("incidentId"))
                                && closureIncident.toString().equals(facts.get("routeClosure0IncidentId"))
                                && "REPORTED".equals(facts.get("routeClosure0IncidentStatus"))
                                && "false".equals(facts.get("routeClosure0MatchesObservedIncident"))
                                && "0".equals(facts.get("routeClosure1IncidentDetailsAt"))
                                && "1".equals(facts.get("routeRetainedIncidentOwners"))
                                && "".equals(facts.get("routeClosure0IncidentResponder")),
                        "The exact first guard, independent raw closure owner, unresolved lifecycle and empty facility assignment remain distinguishable");
                boolean nativeRecovery = net.neoforged.fml.ModList.get().isLoaded("automobility");
                helper.assertTrue(Boolean.toString(nativeRecovery).equals(facts.get("recoveryObserved"))
                                && (nativeRecovery ? "false".equals(facts.get("recoveryActive")) : !facts.containsKey("recoveryActive")),
                        "Recovery inspection does not require or invent an absent optional native transport runtime");
                var noDrive = SocietyServices.publishedRoadDiagnostics(server, vehicle.id(), null, observedIncident, true).orElseThrow();
                var missingTrip = SocietyServices.publishedRoadDiagnostics(server, vehicle.id(), UUID.randomUUID(), observedIncident, true).orElseThrow();
                var blocker = SocietyServices.publishedRoadDiagnostics(server, vehicle.id(), trip.id(), observedIncident, false).orElseThrow();
                helper.assertTrue(List.of(noDrive, missingTrip, blocker).stream().allMatch(row ->
                                "false".equals(row.facts().get("routeDetailsObserved")) && !row.facts().containsKey("routeAvailable")),
                        "Absent actual ACTIVE-trip context and deliberately uninspected blocker routes cannot claim route unavailability");
                var absent = SocietyServices.publishedRoadDiagnostics(server, UUID.randomUUID(), null, null, false).orElseThrow();
                helper.assertTrue(absent.registration() == null && "false".equals(absent.facts().get("registrationPresent")),
                        "An observed missing registration remains distinct from an unpublished services owner");
                IntegrationDiagnosticCenter.snapshot(server);
                helper.assertTrue(carrier.hg$getServices() == services && state.trip(trip.id()) == trip
                                && state.vehicle(vehicle.id()) == vehicle && !state.destructionProjectionReady()
                                && before.equals(fixture.data.save(new CompoundTag(), fixture.level.registryAccess())) && !fixture.data.isDirty(),
                        "The actual Society save, ticket, escrow and cargo remain identical through repeated complete inspection");
            }
            var routesField = TransportState.class.getDeclaredField("routes"); routesField.setAccessible(true);
            @SuppressWarnings("unchecked") var originalRoutes = (java.util.Map<String, TransportState.Route>) routesField.get(state);
            originalRoutes.remove(route.id());
            try {
                var missingRoute = SocietyServices.publishedRoadDiagnostics(server, vehicle.id(), trip.id(), observedIncident, true).orElseThrow();
                helper.assertTrue("true".equals(missingRoute.facts().get("activeTripPresent"))
                                && "true".equals(missingRoute.facts().get("routeDetailsObserved"))
                                && "missing_route".equals(missingRoute.facts().get("routeFirstFailedGuard"))
                                && "false".equals(missingRoute.facts().get("routeAvailable")) && state.route(route.id()) == null,
                        "A real original trip referencing a missing route reports the first guard without repairing its owner");
            } finally { originalRoutes.put(route.id(), route); }
            carrier.hg$setServices(null);
            helper.assertTrue(SocietyServices.publishedTransportDiagnostics(server).isEmpty()
                            && SocietyServices.publishedRoadRegistrationDiagnostics(server, vehicle.id()).isEmpty()
                            && SocietyServices.publishedRoadDiagnostics(server, vehicle.id(), trip.id(), observedIncident, true).isEmpty(),
                    "An unpublished extension is not invented by inspection");
            IntegrationDiagnosticCenter.snapshot(server);
            helper.assertTrue(carrier.hg$getServices() == null && !fixture.data.isDirty(), "Snapshot cannot initialize a missing services extension");
            var quarantine = new CompoundTag(); quarantine.putInt("schema", 999); quarantine.putString("owner", "future-original-record");
            carrier.hg$setServices(services); carrier.hg$setQuarantinedServices(quarantine);
            var snapshot = IntegrationDiagnosticCenter.snapshot(server);
            helper.assertTrue(SocietyServices.publishedTransportDiagnostics(server).isEmpty()
                            && SocietyServices.publishedTripDiagnostics(server, trip.id()).isEmpty()
                            && SocietyServices.publishedRoadRegistrationDiagnostics(server, vehicle.id()).isEmpty()
                            && SocietyServices.publishedRoadDiagnostics(server, vehicle.id(), trip.id(), observedIncident, true).isEmpty()
                            && snapshot.rows().stream().anyMatch(row -> row.section() == IntegrationDiagnosticSnapshot.Section.TRANSPORT
                            && row.level() == IntegrationHealthReport.Level.UNOBSERVED),
                    "A quarantined native owner is unobserved even when an older in-memory projection exists");
            helper.assertTrue(carrier.hg$getQuarantinedServices() == quarantine && carrier.hg$getServices() == services
                            && !fixture.data.isDirty() && "future-original-record".equals(quarantine.getString("owner")),
                    "Read-only diagnostics cannot replace, reinterpret, clear or dirty a future original payload");
            System.out.println("HG_NATIVE_INTEGRATION_DIAGNOSTICS_PASSED reads=3 escrow_unchanged=true cargo_unchanged=true quarantine_preserved=true");
            helper.succeed();
        }
    }
}
