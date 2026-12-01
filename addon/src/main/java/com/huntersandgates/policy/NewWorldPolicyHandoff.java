package com.huntersandgates.policy;

import java.nio.file.Path;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

/** One immutable, exact-world handoff from confirmed local creation to the server. */
public final class NewWorldPolicyHandoff {
    private record Pending(Path world, UUID owner, PowerPolicy policy) {}
    private static final AtomicReference<Pending> PENDING = new AtomicReference<>();

    private NewWorldPolicyHandoff() {}

    public static void stage(Path world, UUID owner, PowerPolicy policy) {
        PENDING.set(new Pending(normalize(world), Objects.requireNonNull(owner), Objects.requireNonNull(policy)));
    }

    /** Consumes once, even on a mismatch; another world can never inherit a stale creation draft. */
    public static Optional<PowerPolicy> consume(Path world, UUID owner) {
        Pending pending = PENDING.getAndSet(null);
        return pending != null && pending.world().equals(normalize(world)) && pending.owner().equals(owner)
                ? Optional.of(pending.policy()) : Optional.empty();
    }

    public static void cancel() { PENDING.set(null); }

    private static Path normalize(Path path) { return Objects.requireNonNull(path).toAbsolutePath().normalize(); }
}
