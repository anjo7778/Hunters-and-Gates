package com.huntersandgates.integration;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.country.CountryServer;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import net.minecraft.server.MinecraftServer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** One bounded measurement owner per running server. No asynchronous work,
 * saved metrics, forced chunks, or adaptive suppression of native operations. */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class IntegrationPerformance {
    private static final Map<MinecraftServer, Session> SESSIONS = new WeakHashMap<>();
    private static final class Session {
        final IntegrationTickMetrics metrics = new IntegrationTickMetrics();
        boolean measuring;
    }
    private IntegrationPerformance() {}

    public static void measure(MinecraftServer server, IntegrationTickMetrics.Domain domain, Runnable work) {
        CountryServer.requireThread(server);
        var session = SESSIONS.computeIfAbsent(server, ignored -> new Session());
        // Count only the outer measured operation, not callbacks inside it.
        if (session.measuring) {
            work.run();
            return;
        }
        long tick = Integer.toUnsignedLong(server.getTickCount());
        session.measuring = true;
        long start = System.nanoTime();
        try {
            work.run();
        } finally {
            session.measuring = false;
            session.metrics.record(tick, domain, Math.max(0, System.nanoTime() - start));
        }
    }

    public static Optional<IntegrationTickMetrics.Snapshot> snapshot(MinecraftServer server) {
        CountryServer.requireThread(server);
        var session = SESSIONS.get(server);
        return session == null ? Optional.empty() : Optional.of(
                session.metrics.snapshot(Integer.toUnsignedLong(server.getTickCount())));
    }

    @SubscribeEvent public static void stopped(ServerStoppedEvent event) {
        SESSIONS.remove(event.getServer());
    }
}
