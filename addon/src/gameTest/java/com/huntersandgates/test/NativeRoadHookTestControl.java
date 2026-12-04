package com.huntersandgates.test;

import java.util.Objects;
import net.minecraft.server.level.ServerLevel;

/** Development-only inputs for synchronous native road-hook queries. */
public final class NativeRoadHookTestControl {
    public enum Owner { MODERN, CITY, ROAD }
    private static final ThreadLocal<Scope> CURRENT = new ThreadLocal<>();

    private NativeRoadHookTestControl() {}

    public static Scope open(ServerLevel level, Object city, Object road) {
        return install(level, Objects.requireNonNull(city), Objects.requireNonNull(road));
    }

    /** Existing transaction fixtures keep their real city/road inputs. */
    public static Scope activationOnly(ServerLevel level) { return install(level, null, null); }

    private static Scope install(ServerLevel level, Object city, Object road) {
        if (!level.getServer().isSameThread() || CURRENT.get() != null)
            throw new IllegalStateException("Native road-hook inputs require one synchronous server-thread scope");
        var scope = new Scope(level, city, road);
        CURRENT.set(scope);
        return scope;
    }

    /** The caller has already performed the original Map.get. */
    public static Object lookup(Owner owner, Object key, Object original) {
        var scope = CURRENT.get();
        if (scope == null || key != scope.level) return original;
        return switch (owner) {
            case MODERN -> scope.modern ? Boolean.TRUE : null;
            case CITY -> scope.city == null ? original : scope.city;
            case ROAD -> scope.road == null ? original : scope.road;
        };
    }

    public static final class Scope implements AutoCloseable {
        private final Thread thread = Thread.currentThread();
        private final ServerLevel level;
        private final Object city, road;
        private boolean modern = true, closed;

        private Scope(ServerLevel level, Object city, Object road) {
            this.level = Objects.requireNonNull(level);
            this.city = city;
            this.road = road;
        }

        public void disableModern() { requireCurrent(); modern = false; }

        private void requireCurrent() {
            if (Thread.currentThread() != thread || CURRENT.get() != this || closed)
                throw new IllegalStateException("Native road-hook inputs escaped their owning scope");
        }

        @Override public void close() {
            if (Thread.currentThread() != thread)
                throw new IllegalStateException("Native road-hook inputs must close on their owning thread");
            if (closed) return;
            requireCurrent();
            CURRENT.remove();
            closed = true;
        }
    }
}
