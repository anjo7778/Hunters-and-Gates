package com.huntersandgates.destruction;

import java.nio.file.Path;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

/** One confirmed creation draft, bound to the exact local save and its owner. */
public final class NewWorldDestructionHandoff {
    private record Pending(Path world, UUID owner, DestructionPolicy policy) {}
    private static final AtomicReference<Pending> PENDING = new AtomicReference<>();
    private NewWorldDestructionHandoff() {}

    public static void stage(Path world, UUID owner, DestructionPolicy policy) {
        PENDING.set(new Pending(normalize(world), Objects.requireNonNull(owner), Objects.requireNonNull(policy)));
    }
    /** A mismatched startup also discards the stale draft. Existing worlds never inherit it. */
    public static Optional<DestructionPolicy> consume(Path world, UUID owner) {
        Pending pending = PENDING.getAndSet(null);
        return pending != null && pending.world().equals(normalize(world)) && pending.owner().equals(owner)
                ? Optional.of(pending.policy()) : Optional.empty();
    }
    public static void cancel() { PENDING.set(null); }
    private static Path normalize(Path path) { return Objects.requireNonNull(path).toAbsolutePath().normalize(); }
}
