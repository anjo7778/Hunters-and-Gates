package com.huntersandgates.currency;

import java.nio.file.Path;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

/** A confirmed local creation choice belongs to one exact world directory and owner. */
public final class NewWorldCurrencyHandoff {
    public enum Choice {
        CREDITS, CLASSIC_GOLD;
        public CreditsLedger.Backend authority(boolean lightmanPresent) {
            return this == CLASSIC_GOLD ? CreditsLedger.Backend.LEGACY
                    : lightmanPresent ? CreditsLedger.Backend.LIGHTMANS_CURRENCY : CreditsLedger.Backend.BUILTIN;
        }
    }
    private record Draft(Path world, UUID owner, Choice choice) {}
    private static final AtomicReference<Draft> PENDING = new AtomicReference<>();
    private NewWorldCurrencyHandoff() {}
    public static void stage(Path world, UUID owner, Choice choice) {
        PENDING.set(new Draft(normalize(world), Objects.requireNonNull(owner), Objects.requireNonNull(choice)));
    }
    /** Consume once even on mismatch; stale drafts never apply to a later world or another owner. */
    public static Optional<Choice> consume(Path world, UUID owner, boolean fresh) {
        Draft draft = PENDING.getAndSet(null);
        return fresh && draft != null && draft.world().equals(normalize(world)) && draft.owner().equals(owner)
                ? Optional.of(draft.choice()) : Optional.empty();
    }
    public static void cancel() { PENDING.set(null); }
    private static Path normalize(Path path) { return Objects.requireNonNull(path).toAbsolutePath().normalize(); }
}
