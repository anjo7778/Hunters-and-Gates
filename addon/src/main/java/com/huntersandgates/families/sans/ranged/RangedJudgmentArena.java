package com.huntersandgates.families.sans.ranged;

import java.util.IdentityHashMap;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;

/** One live owner of the shared native Job/Last Judgment arena. Tags and saved
 * UUIDs never authorize an entity join or displace an original live session. */
final class RangedJudgmentArena {
    enum Kind { JOB_CHANGE, LAST_JUDGMENT, BEYOND_SOVEREIGN, DIVINE }
    private static final IdentityHashMap<MinecraftServer, Lease> ACTIVE = new IdentityHashMap<>();
    private RangedJudgmentArena() {}

    static final class Lease implements AutoCloseable {
        final MinecraftServer server;
        final ServerPlayer owner;
        final UUID attempt;
        final Kind kind;
        private final Predicate<Mob> originals;
        private boolean closed;
        private Lease(ServerPlayer owner, UUID attempt, Kind kind, Predicate<Mob> originals) {
            this.server = owner.server; this.owner = owner; this.attempt = attempt; this.kind = kind; this.originals = originals;
        }
        boolean current() { return !closed && server.isSameThread() && ACTIVE.get(server) == this; }
        @Override public void close() {
            if (!server.isSameThread()) throw new IllegalStateException("Original arena lease closes on its server thread");
            closed = true; ACTIVE.remove(server, this);
        }
    }

    static boolean busy(MinecraftServer server) { return server == null || !server.isSameThread() || ACTIVE.containsKey(server); }
    static Optional<Lease> acquire(ServerPlayer owner, UUID attempt, Kind kind, Predicate<Mob> originals) {
        if (owner == null || owner.server == null || !owner.server.isSameThread() || attempt == null || kind == null
                || originals == null || ACTIVE.containsKey(owner.server)
                || owner.server.getPlayerList().getPlayer(owner.getUUID()) != owner) return Optional.empty();
        var lease = new Lease(owner, attempt, kind, originals); ACTIVE.put(owner.server, lease); return Optional.of(lease);
    }
    static boolean owns(Mob body) {
        if (body == null || body.getServer() == null || !body.level().dimension().equals(RangedJobTrial.DIMENSION)) return false;
        var lease = ACTIVE.get(body.getServer());
        return lease != null && lease.current() && lease.originals.test(body);
    }
}
