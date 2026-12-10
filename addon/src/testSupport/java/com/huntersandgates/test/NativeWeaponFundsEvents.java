package com.huntersandgates.test;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiConsumer;

/** Test-only notifications from the unchanged native market method. The hub
 * has no Society types, wallet access, native owner lookup or acceptance role. */
public final class NativeWeaponFundsEvents {
    private static final int MAX_OBSERVERS = 16;
    private static final Map<Object, Registration> ACTIVE = new IdentityHashMap<>();

    static Subscription listen(Object originalServer, Object originalOwner, BiConsumer<Boolean, Long> observer) {
        Objects.requireNonNull(originalServer);
        Objects.requireNonNull(originalOwner);
        Objects.requireNonNull(observer);
        if (ACTIVE.containsKey(originalOwner)) return new Subscription(null, null, "duplicate_owner");
        if (ACTIVE.size() >= MAX_OBSERVERS) return new Subscription(null, null, "observer_capacity");
        var registration = new Registration(originalServer, observer);
        ACTIVE.put(originalOwner, registration);
        return new Subscription(originalOwner, registration, "registered");
    }

    /** Called at HEAD/RETURN, never cancellable and never supplies a value. */
    public static void nativeMarketDaily(Object server, long cycle, boolean entering) {
        for (var registration : ACTIVE.values().toArray(Registration[]::new)) {
            if (registration.server != server) continue;
            try { registration.observer.accept(entering, cycle); }
            catch (RuntimeException ignored) { /* Observation cannot replace native execution. */ }
        }
    }

    private record Registration(Object server, BiConsumer<Boolean, Long> observer) {}

    static final class Subscription implements AutoCloseable {
        private final Object owner;
        private final Registration registration;
        final String availability;
        private Subscription(Object owner, Registration registration, String availability) {
            this.owner = owner; this.registration = registration; this.availability = availability;
        }
        boolean active() { return registration != null && ACTIVE.get(owner) == registration; }
        @Override public void close() {
            if (active()) ACTIVE.remove(owner); // Exact registration identity; stale close cannot remove a new listener.
        }
    }
    private NativeWeaponFundsEvents() {}
}
