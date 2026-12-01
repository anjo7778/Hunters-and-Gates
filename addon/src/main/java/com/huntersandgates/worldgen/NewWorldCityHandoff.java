package com.huntersandgates.worldgen;

import java.nio.file.Path;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

/** One immutable request tied to a newly confirmed local world, never an existing save. */
public final class NewWorldCityHandoff {
    private record Pending(Path world, UUID owner, boolean enabled) {}
    private static final AtomicReference<Pending> PENDING = new AtomicReference<>();
    private NewWorldCityHandoff() {}
    public static void stage(Path world, UUID owner, boolean enabled) {
        PENDING.set(new Pending(normalize(world), Objects.requireNonNull(owner), enabled));
    }
    public static Optional<Boolean> consume(Path world, UUID owner) {
        Pending pending = PENDING.getAndSet(null);
        return pending != null && pending.world().equals(normalize(world)) && pending.owner().equals(owner)
                ? Optional.of(pending.enabled()) : Optional.empty();
    }
    public static void cancel() { PENDING.set(null); }
    private static Path normalize(Path world) { return Objects.requireNonNull(world).toAbsolutePath().normalize(); }
}
