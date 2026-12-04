package com.huntersandgates.evolution.time;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

/**
 * Opt-in, audit-only stop/reopen integration. No absent time is simulated.
 * No player logout/login listener, XP, economy, monster, clock or story write.
 */
public final class OfflineCalendarAuditServer {
    private static final Map<MinecraftServer, Session> SESSIONS = new WeakHashMap<>();
    private static final class Session {
        OfflineCalendarAuditStore.Checkpoint checkpoint;
        boolean blocked, stopping;
        String notice = "";
    }
    public record Result(boolean accepted, String message) {}

    private OfflineCalendarAuditServer() {}

    /** Called once at native server startup, before ordinary gameplay ticks. */
    public static void started(MinecraftServer server) {
        requireThread(server);
        if (SESSIONS.containsKey(server)) return;
        var session = new Session(); SESSIONS.put(server, session);
        try {
            var before = OfflineCalendarAuditStore.read(path(server), seed(server));
            if (before == null) return; // untouched worlds get no new file
            var next = before.opened(Instant.now());
            if (!next.equals(before)) OfflineCalendarAuditStore.commit(path(server), seed(server), before, next);
            session.checkpoint = next;
        } catch (IOException | RuntimeException failure) {
            block(session, failure);
        }
    }

    /** Call only from the owner command; enabling starts future accounting, never a backfill. */
    public static Result capture(CommandSourceStack source, boolean enabled) {
        if (!LivingTimeServer.canEdit(source)) return new Result(false, "Only the world owner or level-four operator may change offline audit capture.");
        var server = source.getServer(); requireThread(server);
        var session = SESSIONS.get(server);
        if (session == null || session.stopping || session.blocked)
            return new Result(false, "Offline audit is unavailable or read-only for this server session.");
        try {
            var before = session.checkpoint;
            if (before == null && !enabled) return new Result(true, "Offline audit is already disabled; no journal was created.");
            var next = before == null ? OfflineCalendarAuditStore.Checkpoint.create(seed(server), UUID.randomUUID()) : before.withCapture(enabled);
            if (!next.equals(before)) OfflineCalendarAuditStore.commit(path(server), seed(server), before, next);
            session.checkpoint = next;
            return new Result(true, enabled
                    ? "Offline audit enabled for future clean stops. This audit records excluded intervals and never grants catch-up or rewards; gameplay has a separate saved policy."
                    : "Offline audit disabled. Previous receipts remain preserved; no new stopped intervals will be recorded.");
        } catch (IOException | RuntimeException failure) {
            block(session, failure);
            return new Result(false, session.notice);
        }
    }

    public static Result status(CommandSourceStack source) {
        if (!LivingTimeServer.canEdit(source)) return new Result(false, "Only the world owner or level-four operator may inspect the offline audit.");
        var server = source.getServer(); requireThread(server);
        var session = SESSIONS.get(server);
        if (session == null) return new Result(false, "Offline audit startup has not been observed.");
        if (session.blocked) return new Result(false, session.notice);
        var checkpoint = session.checkpoint;
        if (checkpoint == null) return new Result(true, "Offline audit capture is disabled. No audit departure has been recorded.");
        var journal = checkpoint.journal();
        String detail = journal.status().name();
        var proposal = journal.proposal();
        if (proposal != null)
            detail += " | observed " + proposal.observedNativeTicks() + " nominal ticks | excluded "
                    + proposal.excludedNativeTicks() + " ticks and " + proposal.excludedSubTickNanos() + " ns";
        return new Result(true, "Offline audit " + (checkpoint.capturing() ? "enabled" : "disabled")
                + " | receipt " + journal.sequence() + ": " + detail + " | simulated 0 ticks");
    }

    /** Only a real native server stop records a departure; an unclean crash has no new departure. */
    public static void stopping(MinecraftServer server) {
        requireThread(server);
        var session = SESSIONS.get(server);
        if (session == null || session.stopping) return;
        session.stopping = true;
        var before = session.checkpoint;
        if (session.blocked || before == null || !before.capturing()) return;
        try {
            var clock = LivingTimeServer.status(server);
            if (!clock.healthy() || clock.paused() || clock.position() == null)
                throw new IllegalStateException("Healthy clock position unavailable at shutdown");
            var next = before.stopped(Instant.now(), clock.epoch(), clock.settingsRevision(), clock.position(), clock.settings());
            OfflineCalendarAuditStore.commit(path(server), seed(server), before, next);
            session.checkpoint = next;
        } catch (IOException | RuntimeException failure) {
            block(session, failure);
        }
    }

    public static void stopped(MinecraftServer server) { SESSIONS.remove(server); }

    private static Path path(MinecraftServer server) {
        return server.getWorldPath(LevelResource.ROOT).resolve("data").resolve(OfflineCalendarAuditStore.FILE_NAME);
    }
    private static long seed(MinecraftServer server) { return server.overworld().getSeed(); }
    private static void block(Session session, Exception failure) {
        session.blocked = true;
        session.notice = "Offline audit read-only for this session; its checkpoint could not be verified. No absent time or outcomes were applied.";
        LogUtils.getLogger().warn("Hunters & Gates offline audit blocked: {}", failure.toString());
    }
    private static void requireThread(MinecraftServer server) {
        if (server == null || !server.isSameThread() || server.overworld() == null)
            throw new IllegalStateException("Offline audit requires the owning server thread and overworld");
    }
}
