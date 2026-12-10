package com.huntersandgates.food.compat;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Exact inspected fixture contract. Optional absence never creates replacement cuisine items. */
public final class FoodCompatibility {
    private FoodCompatibility() {}

    public enum Status { ABSENT, READY, WRONG_VERSION, MISSING_DEPENDENCY, CONFLICT }
    public record Requirement(String id, String version, Set<String> dependencies, Set<String> conflicts) {
        public Requirement { dependencies = Set.copyOf(dependencies); conflicts = Set.copyOf(conflicts); }
    }
    public record Result(String modId, String expectedVersion, String actualVersion, Status status, String reason) {}
    public record Report(Map<String, Result> mods) {
        public Report { mods = Map.copyOf(mods); }
        public boolean ready(String id) { return mods.containsKey(id) && mods.get(id).status() == Status.READY; }
        public boolean namespaceAvailable(String namespace) {
            return namespace.equals("minecraft") || namespace.equals("huntersgates") || ready(namespace);
        }
        public boolean hasIncompatibleInstalledMods() {
            return mods.values().stream().anyMatch(value -> value.status() != Status.ABSENT && value.status() != Status.READY);
        }
    }

    public static List<Requirement> requirements() {
        return List.of(
                requirement("farmersdelight", "1.3.4"),
                requirement("korean_food", "2.0.0-b1", "farmersdelight"),
                new Requirement("culturaldelights", "0.19.8", Set.of("farmersdelight"), Set.of("cookscollection")),
                new Requirement("youkaisfeasts", "1.1.3", Set.of("farmersdelight"), Set.of("youkaishomecoming")),
                requirement("roll_delight", "1.3.0", "farmersdelight"),
                requirement("architectury", "13.0.12"),
                requirement("foundation", "1.1.0", "architectury"),
                requirement("farm_and_charm", "1.1.30", "architectury", "foundation"),
                requirement("bakery", "2.1.12", "architectury", "foundation", "farm_and_charm"));
    }

    private static Requirement requirement(String id, String version, String... dependencies) {
        return new Requirement(id, version, Set.of(dependencies), Set.of());
    }

    public static Report inspect(Map<String, String> installed) {
        var results = new LinkedHashMap<String, Result>();
        for (Requirement requirement : requirements()) {
            String actual = installed.get(requirement.id());
            Status status = actual == null ? Status.ABSENT : actual.equals(requirement.version()) ? Status.READY : Status.WRONG_VERSION;
            String reason = status == Status.ABSENT ? "Optional cuisine is not installed"
                    : status == Status.WRONG_VERSION ? "Version differs from the inspected food fixture" : "Exact inspected version";
            if (status == Status.READY && requirement.conflicts().stream().anyMatch(installed::containsKey)) {
                status = Status.CONFLICT; reason = "A declared incompatible mod is installed";
            }
            results.put(requirement.id(), new Result(requirement.id(), requirement.version(), actual == null ? "" : actual, status, reason));
        }
        // Resolve transitively so a broken base library also disables its dependants.
        for (int pass = 0; pass < requirements().size(); pass++) {
            boolean changed = false;
            for (Requirement requirement : requirements()) {
                Result current = results.get(requirement.id());
                if (current.status() == Status.READY && requirement.dependencies().stream()
                        .anyMatch(id -> results.get(id).status() != Status.READY)) {
                    results.put(requirement.id(), new Result(requirement.id(), requirement.version(), current.actualVersion(),
                            Status.MISSING_DEPENDENCY, "A required food fixture dependency is absent or incompatible"));
                    changed = true;
                }
            }
            if (!changed) break;
        }
        return new Report(results);
    }
}
