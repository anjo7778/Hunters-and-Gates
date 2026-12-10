package com.huntersandgates.integration;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Fixed-scope health classification. No native runtime, IO, repairs or acceptance claims. */
public final class IntegrationHealthReport {
    private IntegrationHealthReport() {}

    public enum Level { BLOCKED, WARNING, UNOBSERVED, INACTIVE, READY }
    public enum Overall { BLOCKED, ATTENTION, LIMITED_OBSERVATION, NO_BLOCKERS_OBSERVED }
    public enum NativeNetwork { PROVIDER_ABSENT, NOT_PUBLISHED, PREPARING, FAILED, READY }

    public enum Code {
        COUNTRY_RECORDS, CITY_PROVIDER, MODERN_PROVIDERS, PLAN_IDENTITIES,
        ROAD_CONSTRUCTION, NATIVE_NETWORK, SAVE_RECOVERY, PERFORMANCE, NATIVE_CITY_SERVICES
    }

    public record Inputs(boolean countryPublished, boolean cityPublished, boolean cityProvider,
                         boolean modernActive, boolean modernProviders, List<WorldPlanAudit.Issue> planIssues,
                         boolean roadProvider, boolean roadPlan, NativeNetwork network,
                         boolean failureMarker, boolean orphanModernRecords,
                         int performanceSamples, int performanceOverruns, boolean nativePlanPublished) {
        /** Preserve callers that classify only the original legacy owners. */
        public Inputs(boolean countryPublished, boolean cityPublished, boolean cityProvider,
                      boolean modernActive, boolean modernProviders, List<WorldPlanAudit.Issue> planIssues,
                      boolean roadProvider, boolean roadPlan, NativeNetwork network,
                      boolean failureMarker, boolean orphanModernRecords,
                      int performanceSamples, int performanceOverruns) {
            this(countryPublished, cityPublished, cityProvider, modernActive, modernProviders, planIssues,
                    roadProvider, roadPlan, network, failureMarker, orphanModernRecords,
                    performanceSamples, performanceOverruns, false);
        }
        public Inputs {
            planIssues = List.copyOf(planIssues);
            Objects.requireNonNull(network);
            if (performanceSamples < 0 || performanceSamples > IntegrationTickMetrics.WINDOW_TICKS
                    || performanceOverruns < 0 || performanceOverruns > performanceSamples)
                throw new IllegalArgumentException("Invalid completed performance observations");
        }
    }

    public record Finding(Code code, Level level, String detail) {
        public Finding {
            Objects.requireNonNull(code);
            Objects.requireNonNull(level);
            Objects.requireNonNull(detail);
        }
    }

    public record Report(List<Finding> findings) {
        public Report { findings = List.copyOf(findings); }
        public Overall overall() {
            if (has(Level.BLOCKED)) return Overall.BLOCKED;
            if (has(Level.WARNING)) return Overall.ATTENTION;
            if (has(Level.UNOBSERVED)) return Overall.LIMITED_OBSERVATION;
            return Overall.NO_BLOCKERS_OBSERVED;
        }
        private boolean has(Level level) { return findings.stream().anyMatch(f -> f.level() == level); }
        public List<Finding> problems() {
            return findings.stream().filter(f -> f.level() == Level.BLOCKED
                    || f.level() == Level.WARNING || f.level() == Level.UNOBSERVED).toList();
        }
    }

    public static Report classify(Inputs in) {
        var f = new ArrayList<Finding>();
        f.add(new Finding(Code.COUNTRY_RECORDS, in.countryPublished() ? Level.READY : Level.BLOCKED,
                in.countryPublished() ? "Country owner published healthy records."
                        : "Country records are not published or are quarantined. Inspect the existing owner and save evidence."));

        boolean needsCity = in.cityPublished() || in.modernActive() || in.nativePlanPublished();
        f.add(new Finding(Code.CITY_PROVIDER, in.cityProvider() ? Level.READY : needsCity ? Level.BLOCKED : Level.INACTIVE,
                in.cityProvider() ? "Reviewed city street provider available."
                        : needsCity ? "Published physical city policy requires its reviewed provider."
                        : "No active physical city plan requires this optional provider."));

        f.add(new Finding(Code.MODERN_PROVIDERS, in.modernActive()
                ? in.modernProviders() ? Level.READY : Level.BLOCKED : Level.INACTIVE,
                in.modernActive() ? in.modernProviders() ? "Modern activation provider gate satisfied."
                        : "Modern activation provider gate no longer satisfied."
                        : "Full modern infrastructure is not active."));

        Level planLevel = !in.planIssues().isEmpty() ? Level.BLOCKED
                : in.cityPublished() || in.modernActive() || in.nativePlanPublished() ? Level.READY : Level.INACTIVE;
        f.add(new Finding(Code.PLAN_IDENTITIES, planLevel, !in.planIssues().isEmpty()
                ? "Mismatched or missing published plan components: " + in.planIssues()
                : planLevel == Level.READY ? "Checked published plan identities agree; not construction or travel proof."
                : "No active city plan to qualify."));

        Level roadLevel = in.roadProvider() && in.roadPlan() ? Level.READY
                : in.modernActive() ? Level.BLOCKED : Level.INACTIVE;
        f.add(new Finding(Code.ROAD_CONSTRUCTION, roadLevel, roadLevel == Level.READY
                ? "Road provider and construction plan published; individual paths require proof."
                : roadLevel == Level.BLOCKED ? "Active modern infrastructure lacks its road provider or construction plan."
                : "Legacy road construction is not active. Native endpoint access and observed road service are checked separately."));

        Level networkLevel = switch (in.network()) {
            case FAILED -> Level.BLOCKED;
            case READY -> Level.READY;
            case PREPARING -> Level.WARNING;
            case PROVIDER_ABSENT, NOT_PUBLISHED -> in.modernActive() ? Level.BLOCKED : Level.INACTIVE;
        };
        f.add(new Finding(Code.NATIVE_NETWORK, networkLevel, switch (in.network()) {
            case FAILED -> "Native network owner reports a failure; inspect /hgintegration transport.";
            case READY -> "Native network reports ready; not a seat or arrival guarantee.";
            case PREPARING -> "Native network registration or fleet preparation is still incomplete.";
            case PROVIDER_ABSENT -> "Optional native network provider is absent.";
            case NOT_PUBLISHED -> "No native network plan is published.";
        }));

        boolean recovery = in.failureMarker() || in.orphanModernRecords();
        f.add(new Finding(Code.SAVE_RECOVERY, recovery ? Level.BLOCKED : Level.READY,
                recovery ? "Generation failure marker or orphaned modern checkpoints require explicit recovery."
                        : "No checked modern failure marker or orphaned checkpoint detected; save bytes and schemas not verified."));

        Level performance = in.performanceSamples() == 0 ? Level.UNOBSERVED
                : in.performanceOverruns() > 0 ? Level.WARNING : Level.READY;
        f.add(new Finding(Code.PERFORMANCE, performance, in.performanceSamples() == 0
                ? "No completed integration-work samples in the current window."
                : in.performanceOverruns() + "/" + in.performanceSamples()
                + " observed ticks above the advisory integration-work target; not whole-server TPS."));
        return new Report(f);
    }

    /** Native generation admission and service commissioning are separate.
     * A healthy generator must not hide missing transport/facility integration. */
    public static java.util.Optional<Finding> nativeCityServices(boolean selected, boolean bound,
                                                                boolean facilitiesPublished) {
        if (!selected && !bound) return java.util.Optional.empty();
        if (!selected) return java.util.Optional.of(new Finding(Code.NATIVE_CITY_SERVICES, Level.BLOCKED,
                "The saved native city binding has no matching loaded generator."));
        if (!bound) return java.util.Optional.of(new Finding(Code.NATIVE_CITY_SERVICES, Level.BLOCKED,
                "Native generation is present without an admitted saved binding. Transport cannot adopt this world."));
        if (!facilitiesPublished) return java.util.Optional.of(new Finding(Code.NATIVE_CITY_SERVICES, Level.BLOCKED,
                "Native streets can be observed, but no commissioned facility plan is published. Public transport is not activated."));
        return java.util.Optional.of(new Finding(Code.NATIVE_CITY_SERVICES, Level.UNOBSERVED,
                "Native provider and facility owners are published. Exact endpoint access, route commissioning and live travel still require verification."));
    }
}
