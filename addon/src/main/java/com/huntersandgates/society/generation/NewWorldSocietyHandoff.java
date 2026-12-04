package com.huntersandgates.society.generation;

import java.nio.file.Path;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

/** Exact-world, exact-owner local creation draft. No packet or runtime policy edit can stage this. */
public final class NewWorldSocietyHandoff {
    private record Pending(Path world, UUID owner, SocietyGenerationDraft draft) {}
    private static final AtomicReference<Pending> PENDING = new AtomicReference<>();

    private NewWorldSocietyHandoff() {}

    /** Reserved for a future confirmed original-world creation screen; not exposed to players yet. */
    public static void stage(Path world, UUID owner, SocietyGenerationDraft draft) {
        PENDING.set(new Pending(normalize(world), Objects.requireNonNull(owner), Objects.requireNonNull(draft)));
    }

    /** Wrong world, owner or existing world consumes the pending draft without applying it. */
    public static Optional<SocietyGenerationDraft> consume(Path world, UUID owner, boolean fresh) {
        Pending pending = PENDING.getAndSet(null);
        return fresh && pending != null && pending.world().equals(normalize(world)) && pending.owner().equals(owner)
                ? Optional.of(pending.draft()) : Optional.empty();
    }

    public static void cancel() { PENDING.set(null); }
    private static Path normalize(Path path) { return Objects.requireNonNull(path).toAbsolutePath().normalize(); }
}
