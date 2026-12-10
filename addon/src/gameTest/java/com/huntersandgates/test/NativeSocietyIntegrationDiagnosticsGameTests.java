package com.huntersandgates.test;

import com.huntersandgates.integration.IntegrationDiagnosticCenter;
import com.huntersandgates.integration.IntegrationDiagnosticSnapshot;
import com.huntersandgates.integration.IntegrationHealthReport;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.transport.service.TransportState;
import java.util.List;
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
                    0, 48, 7, 12, 1, TransportState.ServiceStatus.READY, "component-fixture", List.of("cell/9/9"));
            state.register(route);
            var trip = state.book(UUID.randomUUID(), new TransportState.Actor(TransportState.ActorKind.PLAYER, UUID.randomUUID()),
                    TransportState.Purpose.FREIGHT, List.of(route), 0, "original-native-parcel");
            var before = fixture.data.save(new CompoundTag(), fixture.level.registryAccess());
            fixture.data.setDirty(false);
            for (int i = 0; i < 3; i++) {
                var summary = SocietyServices.publishedTransportDiagnostics(server).orElseThrow();
                var view = SocietyServices.publishedTripDiagnostics(server, trip.id()).orElseThrow();
                helper.assertTrue(summary.freightTrips() == 1 && view.refundable() == 7 && view.referencesPresent(),
                        "The published native carrier exposes only the exact retained funded trip observations");
                IntegrationDiagnosticCenter.snapshot(server);
                helper.assertTrue(carrier.hg$getServices() == services && state.trip(trip.id()) == trip
                                && before.equals(fixture.data.save(new CompoundTag(), fixture.level.registryAccess())) && !fixture.data.isDirty(),
                        "The actual Society save, ticket, escrow and cargo remain identical through repeated complete inspection");
            }
            carrier.hg$setServices(null);
            helper.assertTrue(SocietyServices.publishedTransportDiagnostics(server).isEmpty(), "An unpublished extension is not invented by inspection");
            IntegrationDiagnosticCenter.snapshot(server);
            helper.assertTrue(carrier.hg$getServices() == null && !fixture.data.isDirty(), "Snapshot cannot initialize a missing services extension");
            var quarantine = new CompoundTag(); quarantine.putInt("schema", 999); quarantine.putString("owner", "future-original-record");
            carrier.hg$setServices(services); carrier.hg$setQuarantinedServices(quarantine);
            var snapshot = IntegrationDiagnosticCenter.snapshot(server);
            helper.assertTrue(SocietyServices.publishedTransportDiagnostics(server).isEmpty()
                            && SocietyServices.publishedTripDiagnostics(server, trip.id()).isEmpty()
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
