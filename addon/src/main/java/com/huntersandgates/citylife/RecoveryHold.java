package com.huntersandgates.citylife;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;

/** Bounded, short-lived hold on already loaded arrival chunks between death and respawn.
 * A hold conveys no site approval. A later death has a different ticket key.
 */
public final class RecoveryHold implements AutoCloseable {
    private static final TicketType<UUID> TYPE = TicketType.create("hg_recovery", UUID::compareTo, 600);
    private final UUID key = UUID.randomUUID();
    private final ServerLevel world;
    private final Set<ChunkPos> held = new LinkedHashSet<>();

    private RecoveryHold(ServerLevel world) {
        this.world = world;
    }

    public static RecoveryHold begin(ServerPlayer dead, List<ArchipelagoRecovery.Site> sites,
                                     Optional<BlockPos> enteredOrigin) {
        if (!dead.server.isSameThread() || !dead.isDeadOrDying()) throw new IllegalStateException("Invalid death");
        var hold = new RecoveryHold(dead.server.overworld());
        var origin = enteredOrigin.orElseGet(() -> dead.serverLevel() == hold.world ? dead.blockPosition() : null);
        try {
            for (var kind : ArchipelagoRecovery.Kind.values()) {
                if (kind == ArchipelagoRecovery.Kind.HOSPITAL && origin == null) continue;
                int count = 0;
                int limit = kind == ArchipelagoRecovery.Kind.HOSPITAL ? 3 : 1;
                for (var site : sites.stream().filter(s -> s.kind() == kind)
                        .sorted(Comparator.comparingDouble((ArchipelagoRecovery.Site s) ->
                                origin == null ? 0 : origin.distSqr(s.feet())).thenComparing(ArchipelagoRecovery.Site::id))
                        .toList()) {
                    var chunk = new ChunkPos(site.feet());
                    var cache = hold.world.getChunkSource();
                    if (hold.held.contains(chunk) || cache.getChunkNow(chunk.x,chunk.z) == null) continue;
                    hold.held.add(chunk);
                    cache.addRegionTicket(TYPE, chunk, 0, hold.key);
                    if (++count == limit) break;
                }
            }
            return hold;
        } catch (RuntimeException ex) {
            hold.close();
            throw ex;
        }
    }

    public int count() { return held.size(); }

    @Override public void close() {
        if (!world.getServer().isSameThread()) throw new IllegalStateException("Wrong thread");
        for (var pos : held) world.getChunkSource().removeRegionTicket(TYPE,pos,0,key);
        held.clear();
    }
}
