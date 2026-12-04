package com.huntersandgates.transport.vehicle;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.transport.vehicle.RegionalVehicleSelector.*;

final class RegionalVehicleSelectorTest {
    private static final String STACK = "a".repeat(64);
    private static final String OLD_STACK = "b".repeat(64);
    private static final Set<String> PACKS = Set.of("local", "imported");

    private static Model model(String key, String pack, Role role,
                               Set<TrafficSide> sides, int seats, int cargo,
                               int width, int grade, String stack, boolean manual, boolean npc) {
        return new Model(key, pack, "fixture/" + key, Set.of(role), sides,
                seats, cargo, width, grade, stack, manual, npc);
    }
    private static Model car(String key, String pack) {
        return model(key, pack, Role.PRIVATE_CAR, Set.of(TrafficSide.LEFT, TrafficSide.RIGHT),
                4, 8, 2000, 1200, STACK, true, true);
    }
    private static Request request(long sequence, Set<String> available, boolean autonomous,
                                   Role role, TrafficSide side, int seats, int cargo,
                                   int width, int grade, Set<String> allowed) {
        return new Request(197L, 7, new UUID(0, sequence), role, side, seats,
                cargo, width, grade, autonomous, STACK, Set.of("local"), allowed, available);
    }
    private static Request carRequest(long sequence, Set<String> available) {
        return request(sequence, available, true, Role.PRIVATE_CAR, TrafficSide.LEFT,
                2, 3, 2500, 1000, PACKS);
    }

    @Test void seededRegionalPreferenceAndImportsAreIndependentOfRegistryOrder() {
        var models = new ArrayList<>(List.of(car("local-car", "local"), car("import-car", "imported")));
        var reversed = new ArrayList<>(models); Collections.reverse(reversed);
        int locals = 0;
        for (long n = 0; n < 512; n++) {
            var request = carRequest(n, Set.of("local-car", "import-car"));
            var first = select(request, models).orElseThrow();
            assertEquals(first, select(request, reversed).orElseThrow());
            if (first.packId().equals("local")) locals++;
        }
        assertTrue(locals > 300 && locals < 460, "Regional bias is not a country-exclusive ban");
    }

    @Test void importedFallbackRequiresActualAvailableStock() {
        var models = List.of(car("local-car", "local"), car("import-car", "imported"));
        assertEquals("import-car", select(carRequest(4, Set.of("import-car")), models)
                .orElseThrow().logicalId());
        assertTrue(select(carRequest(4, Set.of()), models).isEmpty());
        var forbidden = request(4, Set.of("import-car"), true, Role.PRIVATE_CAR, TrafficSide.LEFT,
                2, 3, 2500, 1000, Set.of("local"));
        assertTrue(select(forbidden, models).isEmpty());
    }

    @Test void refusesStaleQualificationAndWrongRole() {
        var stale = model("old", "local", Role.PRIVATE_CAR, Set.of(TrafficSide.LEFT),
                4, 8, 2000, 1200, OLD_STACK, true, true);
        var taxi = model("taxi", "local", Role.TAXI, Set.of(TrafficSide.LEFT),
                4, 8, 2000, 1200, STACK, true, true);
        assertTrue(select(carRequest(1, Set.of("old", "taxi")), List.of(stale, taxi)).isEmpty());
    }

    @Test void excludesUnsafeTrafficSideCapacityClearanceAndSlope() {
        var models = List.of(
                model("right-only", "local", Role.PRIVATE_CAR, Set.of(TrafficSide.RIGHT),
                        4, 8, 2000, 1200, STACK, true, true),
                model("small", "local", Role.PRIVATE_CAR, Set.of(TrafficSide.LEFT),
                        1, 8, 2000, 1200, STACK, true, true),
                model("no-cargo", "local", Role.PRIVATE_CAR, Set.of(TrafficSide.LEFT),
                        4, 2, 2000, 1200, STACK, true, true),
                model("wide", "local", Role.PRIVATE_CAR, Set.of(TrafficSide.LEFT),
                        4, 8, 2501, 1200, STACK, true, true),
                model("flat-only", "local", Role.PRIVATE_CAR, Set.of(TrafficSide.LEFT),
                        4, 8, 2000, 999, STACK, true, true));
        assertTrue(select(carRequest(2, Set.of("right-only", "small", "no-cargo", "wide", "flat-only")),
                models).isEmpty());
    }

    @Test void manualProofDoesNotAuthorizeNpcDriving() {
        var manual = model("manual", "local", Role.PRIVATE_CAR, Set.of(TrafficSide.LEFT),
                4, 8, 2000, 1200, STACK, true, false);
        assertTrue(select(carRequest(1, Set.of("manual")), List.of(manual)).isEmpty());
        var player = request(1, Set.of("manual"), false, Role.PRIVATE_CAR,
                TrafficSide.LEFT, 2, 3, 2500, 1000, PACKS);
        assertEquals(manual, select(player, List.of(manual)).orElseThrow());
        var noManual = model("bad", "local", Role.PRIVATE_CAR, Set.of(TrafficSide.LEFT),
                4, 8, 2000, 1200, STACK, false, true);
        assertTrue(select(carRequest(1, Set.of("bad")), List.of(noManual)).isEmpty());
    }

    @Test void duplicateLogicalOrNativeIdentitiesRejectWholeRegistry() {
        var a = car("same", "local");
        assertThrows(IllegalArgumentException.class,
                () -> select(carRequest(1, Set.of("same")), List.of(a, car("same", "imported"))));
        var alias = new Model("alias", a.packId(), a.nativeKey(), a.roles(), a.testedSides(),
                a.passengerSeats(), a.cargoSlots(), a.widthMilliblocks(),
                a.maximumGradeBasisPoints(), STACK, true, true);
        assertThrows(IllegalArgumentException.class,
                () -> select(carRequest(1, Set.of("same")), List.of(a, alias)));
    }

    @Test void absentRegistryFailsClosedWithoutInventingVehicle() {
        assertTrue(select(carRequest(1, Set.of("missing")), List.of()).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> new Request(197L, 7, UUID.randomUUID(),
                Role.PRIVATE_CAR, TrafficSide.LEFT, 2, 3, 2500, 1000, true,
                "unverified", Set.of(), PACKS, Set.of()));
    }
}
