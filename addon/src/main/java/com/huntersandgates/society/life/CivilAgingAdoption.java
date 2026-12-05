package com.huntersandgates.society.life;

import java.util.UUID;
import java.util.function.Function;

/** Read-only preflight against the original native status owner, never a second population ledger. */
final class CivilAgingAdoption {
    record NativeStatus(boolean active, boolean dead) {
        NativeStatus { if (active && dead) throw new IllegalArgumentException("Invalid original native status"); }
    }
    private CivilAgingAdoption() {}
    static String issue(LifeState life, Function<UUID, NativeStatus> originalStatus) {
        if (life.backlog() != 0 || life.families().nextWork() != null)
            return "Original life or family work is still pending. Retry after its native cursor settles.";
        for (var person : life.people()) {
            NativeStatus status = originalStatus.apply(person.id());
            if (status == null ? person.active() : person.dead() != status.dead() || person.active() != status.active())
                return "A biography has not yet observed its original native death/retirement status. Civil adoption is deferred.";
        }
        return "";
    }
}
