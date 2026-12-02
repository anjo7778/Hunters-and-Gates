package com.huntersandgates.monster;

import java.util.*;

/** Local public projections of existing detected, still-dangerous incidents. No new incident owner. */
public final class GateEmergencyAdvisory {
    public static final double RADIUS = 512;
    public record Report(UUID id, int episode, MonsterDisasters.Phase phase, int severity,
                         String name, List<MonsterDisasters.BlockAnchor> observedAreas) {
        public Report { observedAreas = List.copyOf(observedAreas); }
        public double distanceSquared(double x, double z) {
            return observedAreas.stream().mapToDouble(a -> {
                double dx = x - a.x(), dz = z - a.z();
                return dx * dx + dz * dz;
            }).min().orElse(Double.POSITIVE_INFINITY);
        }
        public String message() {
            return "Association emergency: " + name + " · "
                    + phase.name().toLowerCase(Locale.ROOT) + " · assessed threat " + severity
                    + ". Keep clear of the affected area and follow current Association reports.";
        }
    }
    private GateEmergencyAdvisory() {}

    /** Only the native disaster owner's public evidence and actual unresolved threats qualify. */
    public static List<Report> activeReports(MonsterSocietyState state) {
        var ledger = state.disasters();
        var reports = new ArrayList<Report>();
        for (var incident : ledger.incidents()) {
            if (!incident.detected() || ledger.canResolve(state, incident.id())) continue;
            var phase = ledger.reportedPhase(incident.id());
            if (phase == MonsterDisasters.Phase.RECLAMATION || phase == MonsterDisasters.Phase.RECOVERY
                    || phase == MonsterDisasters.Phase.RESOLVED) continue;
            var areas = new ArrayList<MonsterDisasters.BlockAnchor>();
            areas.add(incident.anchor());
            for (var territory : ledger.knownTerritories(incident.id()))
                if (!territory.equals(incident.anchor().region()) && state.totalRegionPopulation(territory) > 0)
                    ledger.anchor(territory).ifPresent(areas::add);
            reports.add(new Report(incident.id(), incident.civilEpisode(), phase,
                    ledger.reportedSeverity(incident.id()), incident.name(), areas));
        }
        return List.copyOf(reports);
    }

    public static Optional<Report> nearest(List<Report> reports, double x, double z, double range) {
        if (!Double.isFinite(x) || !Double.isFinite(z) || !Double.isFinite(range) || range < 0) return Optional.empty();
        return reports.stream().filter(r -> r.distanceSquared(x,z) <= range * range)
                .min(Comparator.comparingDouble((Report r) -> r.distanceSquared(x,z)).thenComparing(Report::id));
    }

    /** Session-only receipts, bounded by online players and the existing capped incident list. */
    public static final class History {
        private record Stamp(int episode, MonsterDisasters.Phase phase, int severity) {
            static Stamp of(Report report) { return new Stamp(report.episode(),report.phase(),report.severity()); }
        }
        private final Map<UUID,Map<UUID,Stamp>> sent = new HashMap<>();

        public void prune(Set<UUID> online, List<Report> reports) {
            sent.keySet().retainAll(online);
            var active = new HashSet<UUID>();
            for (Report report : reports) active.add(report.id());
            for (var receipts : sent.values()) receipts.keySet().retainAll(active);
        }

        /** One new alert per player per call; late arrivals hear the same real incident once. */
        public Optional<Report> next(UUID player, double x, double z, List<Report> reports) {
            var receipts = sent.computeIfAbsent(player, ignored -> new HashMap<>());
            var candidates = reports.stream()
                    .filter(r -> !Stamp.of(r).equals(receipts.get(r.id()))).toList();
            return nearest(candidates,x,z,RADIUS);
        }

        /** Only called after delivery. Moving away and returning does not repeat the same alert. */
        public void delivered(UUID player, Report report) {
            var receipts = sent.computeIfAbsent(player, ignored -> new HashMap<>());
            if (receipts.containsKey(report.id()) || receipts.size() < MonsterDisasters.MAX_INCIDENTS)
                receipts.put(report.id(),Stamp.of(report));
        }
    }
}
