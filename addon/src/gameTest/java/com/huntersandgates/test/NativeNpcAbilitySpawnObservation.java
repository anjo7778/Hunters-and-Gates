package com.huntersandgates.test;

import fr.saruki.slrdungeons.combat.ability.MobAbility;
import fr.saruki.slrdungeons.entity.mob.DungeonMobEntity;
import java.util.Objects;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;

/** Test-only passive native spawn boundaries. The fixture owns all authority.
 * Observation faults are retained for its verifier, never thrown into native
 * spawning. No controller is initialized and no native body is changed. */
public final class NativeNpcAbilitySpawnObservation {
    public interface Listener {
        Object before(String callsite, Object ability, String abilityId,
                DungeonMobEntity owner, ServerLevel level, Entity child);
        void after(Object proof, boolean added);
    }

    public static final class Scope implements AutoCloseable {
        private final ServerLevel level;
        private final Listener listener;
        private volatile String failure = "none";

        private Scope(ServerLevel level, Listener listener) {
            this.level = level;
            this.listener = listener;
        }

        public boolean failed() { return !failure.equals("none"); }
        public String failure() { return failure; }

        private void fail(Throwable error) {
            if (failed()) return;
            failure = "java.lang.Throwable";
            try {
                String name = error.getClass().getName();
                failure = name.substring(0, Math.min(name.length(), 160));
            } catch (Throwable ignored) {
                // The already-latched literal still invalidates the evidence.
            }
        }

        private void invalidScope() {
            if (!failed()) failure = "java.lang.IllegalStateException";
        }

        @Override public void close() {
            synchronized (NativeNpcAbilitySpawnObservation.class) {
                if (current == this) current = null;
            }
        }
    }

    /** Opaque, one-use pairing of the pre-call witness and its original scope. */
    public static final class Call {
        private final Scope scope;
        private final Object proof;
        private boolean finished;

        private Call(Scope scope, Object proof) {
            this.scope = scope;
            this.proof = proof;
        }
    }

    private static volatile Scope current;
    private NativeNpcAbilitySpawnObservation() {}

    public static synchronized Scope open(ServerLevel level, Listener listener) {
        Objects.requireNonNull(level);
        Objects.requireNonNull(listener);
        if (current != null || !level.getServer().isSameThread())
            throw new IllegalStateException("A native NPC spawn observer requires its sole server-thread scope");
        current = new Scope(level, listener);
        return current;
    }

    public static Call before(String callsite, MobAbility ability, DungeonMobEntity owner,
            ServerLevel level, Entity child) {
        Scope scope = current;
        if (scope == null || scope.level != level || scope.failed()) return null;
        try {
            if (!level.getServer().isSameThread()) { scope.invalidScope(); return null; }
            Object proof = scope.listener.before(callsite, ability, ability.id(), owner, level, child);
            return proof == null ? null : new Call(scope, proof);
        } catch (Throwable error) {
            scope.fail(error);
            return null;
        }
    }

    public static void after(Call call, boolean added) {
        if (call == null) return;
        Scope scope = call.scope;
        try {
            if (call.finished || current != scope || !scope.level.getServer().isSameThread()) {
                scope.invalidScope();
                return;
            }
            call.finished = true;
            if (scope.failed()) return;
            scope.listener.after(call.proof, added);
        } catch (Throwable error) {
            scope.fail(error);
        }
    }
}
