package com.huntersandgates.country;

import java.nio.file.Path;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

/** One immutable country-generation draft, tied to the confirmed local world and owner. */
public final class NewWorldCountryHandoff {
    private record Pending(Path world, UUID owner, CountryConfig config) {}
    private static final AtomicReference<Pending> PENDING = new AtomicReference<>();

    private NewWorldCountryHandoff() {}

    public static void stage(Path world, UUID owner, CountryConfig config) {
        PENDING.set(new Pending(normalize(world), Objects.requireNonNull(owner), Objects.requireNonNull(config)));
    }

    /** A mismatch consumes the stale draft too, so another world cannot inherit it. */
    public static Optional<CountryConfig> consume(Path world, UUID owner) {
        Pending pending = PENDING.getAndSet(null);
        return pending != null && pending.world().equals(normalize(world)) && pending.owner().equals(owner)
                ? Optional.of(pending.config()) : Optional.empty();
    }

    public static void cancel() { PENDING.set(null); }

    private static Path normalize(Path path) { return Objects.requireNonNull(path).toAbsolutePath().normalize(); }
}
