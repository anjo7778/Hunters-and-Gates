package com.huntersandgates.integration;

import java.util.List;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.integration.IntegrationHealthReport.*;
import static org.junit.jupiter.api.Assertions.*;

final class IntegrationHealthReportTest {
    private static Inputs input(boolean active, boolean city, boolean providers, NativeNetwork network,
                                List<WorldPlanAudit.Issue> issues, boolean recovery, int samples, int overruns) {
        return new Inputs(true, city, providers, active, providers, issues, providers, active,
                network, recovery, false, samples, overruns);
    }
    private static Level level(Report report, Code code) {
        return report.findings().stream().filter(f -> f.code() == code).findFirst().orElseThrow().level();
    }

    @Test void optionalAbsenceInNonModernWorldIsNotAnErrorOrReadinessClaim() {
        var report = classify(input(false, false, false, NativeNetwork.PROVIDER_ABSENT, List.of(), false, 0, 0));
        assertEquals(Overall.LIMITED_OBSERVATION, report.overall());
        assertEquals(Level.INACTIVE, level(report, Code.CITY_PROVIDER));
        assertEquals(Level.INACTIVE, level(report, Code.NATIVE_NETWORK));
        assertEquals(Level.INACTIVE, level(report, Code.PLAN_IDENTITIES));
        assertEquals(Level.UNOBSERVED, level(report, Code.PERFORMANCE));
        assertEquals(List.of(Code.PERFORMANCE), report.problems().stream().map(Finding::code).toList());
    }

    @Test void activeModernWorldRequiresItsProvidersAndPublishedPlans() {
        var report = classify(input(true, true, false, NativeNetwork.PROVIDER_ABSENT,
                List.of(WorldPlanAudit.Issue.MODERN_ROADS_MISSING), false, 0, 0));
        assertEquals(Overall.BLOCKED, report.overall());
        for (var code : List.of(Code.CITY_PROVIDER, Code.MODERN_PROVIDERS, Code.PLAN_IDENTITIES,
                Code.ROAD_CONSTRUCTION, Code.NATIVE_NETWORK)) assertEquals(Level.BLOCKED, level(report, code));
    }

    @Test void nativeInitializationIsDifferentFromFailureAndReady() {
        var pending = classify(input(true, true, true, NativeNetwork.PREPARING, List.of(), false, 10, 0));
        assertEquals(Overall.ATTENTION, pending.overall());
        assertEquals(Level.WARNING, level(pending, Code.NATIVE_NETWORK));
        var failed = classify(input(true, true, true, NativeNetwork.FAILED, List.of(), false, 10, 0));
        assertEquals(Overall.BLOCKED, failed.overall());
        var ready = classify(input(true, true, true, NativeNetwork.READY, List.of(), false, 10, 0));
        assertEquals(Overall.NO_BLOCKERS_OBSERVED, ready.overall());
        assertTrue(ready.problems().isEmpty());
    }

    @Test void saveAndPerformanceWarningsNeverMaskARecoveryBlock() {
        var report = classify(input(true, true, true, NativeNetwork.READY, List.of(), true, 120, 9));
        assertEquals(Overall.BLOCKED, report.overall());
        assertEquals(Level.BLOCKED, level(report, Code.SAVE_RECOVERY));
        assertEquals(Level.WARNING, level(report, Code.PERFORMANCE));
        var orphan = classify(new Inputs(true, false, false, false, false, List.of(),
                false, false, NativeNetwork.NOT_PUBLISHED, false, true, 0, 0));
        assertEquals(Level.BLOCKED, level(orphan, Code.SAVE_RECOVERY));
        assertThrows(IllegalArgumentException.class, () -> input(false, false, false,
                NativeNetwork.PROVIDER_ABSENT, List.of(), false, 1, 2));
    }

    @Test void nativeGeneratorAdmissionNeverMasqueradesAsCommissionedTransport() {
        assertTrue(nativeCityServices(false, false, false).isEmpty());
        assertEquals(Level.BLOCKED, nativeCityServices(false, true, true).orElseThrow().level());
        assertEquals(Level.BLOCKED, nativeCityServices(true, false, true).orElseThrow().level());
        var missing = nativeCityServices(true, true, false).orElseThrow();
        assertEquals(Code.NATIVE_CITY_SERVICES, missing.code());
        assertEquals(Level.BLOCKED, missing.level());
        assertEquals(Overall.BLOCKED, new Report(List.of(missing)).overall());
        var published = nativeCityServices(true, true, true).orElseThrow();
        assertEquals(Level.UNOBSERVED, published.level());
        assertEquals(Overall.LIMITED_OBSERVATION, new Report(List.of(published)).overall());
    }

    @Test void validatedNativeManifestQualifiesIdentityWithoutInventingLegacyConstructionOrTravel() {
        var report = classify(new Inputs(true, false, true, false, false, List.of(),
                true, false, NativeNetwork.NOT_PUBLISHED, false, false, 10, 0, true));
        assertEquals(Level.READY, level(report, Code.PLAN_IDENTITIES));
        assertEquals(Level.READY, level(report, Code.CITY_PROVIDER));
        assertEquals(Level.INACTIVE, level(report, Code.ROAD_CONSTRUCTION));
        assertTrue(report.findings().stream().filter(f -> f.code() == Code.ROAD_CONSTRUCTION)
                .findFirst().orElseThrow().detail().contains("Legacy road construction"));
        assertEquals(Level.UNOBSERVED, nativeCityServices(true, true, true).orElseThrow().level());
        var conflict = classify(new Inputs(true, false, true, false, false,
                List.of(WorldPlanAudit.Issue.NATIVE_FACILITY_PROVIDER), true, false,
                NativeNetwork.NOT_PUBLISHED, false, false, 10, 0, true));
        assertEquals(Level.BLOCKED, level(conflict, Code.PLAN_IDENTITIES));
    }
}
