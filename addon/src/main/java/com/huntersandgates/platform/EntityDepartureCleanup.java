package com.huntersandgates.platform;

import com.huntersandgates.HuntersGates;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.ArrayDeque;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Native chunk demotion posts leave events while iterating live entity sections.
 * Revoke authority immediately; remove bodies and restore positions only after
 * that traversal has returned. This queue never replaces a saved ownership record. */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class EntityDepartureCleanup {
    public enum Owner { COMBAT, TOURNAMENT }
    private static final Map<LivingEntity, Pending> PENDING = new IdentityHashMap<>();
    private static final ArrayDeque<Pending> ORDER = new ArrayDeque<>();
    private static final class Pending {
        final LivingEntity actor;
        final MinecraftServer server;
        final Map<Owner, Runnable> actions = new EnumMap<>(Owner.class);
        Pending(LivingEntity actor, MinecraftServer server) { this.actor = actor; this.server = server; }
    }
    private EntityDepartureCleanup() {}

    public static void defer(LivingEntity actor, Owner owner, Runnable cleanup) {
        if (!(actor.level() instanceof ServerLevel level) || !level.getServer().isSameThread()
                || actor.isAlwaysTicking()) throw new IllegalStateException("Only a server-owned non-player departure may be queued");
        var work = PENDING.get(actor);
        if (work == null) {
            work = new Pending(actor, level.getServer()); PENDING.put(actor, work); ORDER.addLast(work);
        }
        work.actions.putIfAbsent(owner, cleanup);
    }
    public static boolean pending(Entity actor) { return actor != null && !actor.level().isClientSide && PENDING.containsKey(actor); }
    public static boolean pending(Entity actor, Owner owner) {
        if (actor == null || actor.level().isClientSide) return false;
        var work = PENDING.get(actor); return work != null && work.actions.containsKey(owner);
    }
    private static void drain(MinecraftServer server) {
        for (var work : List.copyOf(ORDER)) {
            if (work.server != server || PENDING.get(work.actor) != work) continue;
            var completed = EnumSet.noneOf(Owner.class);
            // At most the two owned lifecycle hooks. Keep the fence installed
            // through every callback, including callbacks queued by cleanup.
            while (true) {
                Owner next = null;
                for (var owner : Owner.values()) if (work.actions.containsKey(owner) && !completed.contains(owner)) { next = owner; break; }
                if (next == null) break;
                completed.add(next); work.actions.get(next).run();
            }
            PENDING.remove(work.actor, work);
            ORDER.removeFirstOccurrence(work);
        }
    }
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void tick(ServerTickEvent.Post event) { drain(event.getServer()); }
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void stopping(ServerStoppingEvent event) { drain(event.getServer()); }
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void stopped(ServerStoppedEvent event) {
        // Level shutdown can emit further leaves after the final ordinary tick.
        // Native world teardown and each owner's stop hook have already retired
        // those bodies; do not retain their old server or actor references.
        PENDING.values().removeIf(work -> work.server == event.getServer());
        ORDER.removeIf(work -> work.server == event.getServer());
    }
}
