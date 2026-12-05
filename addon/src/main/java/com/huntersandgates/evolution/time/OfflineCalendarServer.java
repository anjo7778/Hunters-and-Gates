package com.huntersandgates.evolution.time;

import com.huntersandgates.evolution.EvolutionPolicyData;
import com.huntersandgates.evolution.EvolutionPolicyServer;
import com.huntersandgates.monster.MonsterSocietySavedData;
import com.huntersandgates.monster.MonsterSocietyServer;
import com.huntersandgates.monster.MonsterSocietyState;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.IOUtilities;

/**
 * Explicit Limited ecology catch-up before native level loading. The server's
 * existing world lock and synchronous startup thread exclude ordinary owner
 * writes, level events, ticks and player admission throughout recovery.
 */
public final class OfflineCalendarServer {
    public static final String RECOVERY_ACTION_PROPERTY = "huntersgates.offlineRecoveryAction";
    private static final Map<MinecraftServer, Session> SESSIONS = new WeakHashMap<>();
    private static final long BATCH_TICKS = 24_000;
    private static final int MAX_UPDATES_PER_START = 100_000;
    private static final class Session {
        OfflineCalendarGameplayStore store;
        OfflineCalendarGameplayStore.Checkpoint checkpoint;
        boolean recovering, failed, stopping, cleanSaveObserved;
        String notice = "Offline progression is disabled.";
    }
    public record Result(boolean accepted, String message) {}
    private OfflineCalendarServer() {}

    /** Exact native loadLevel HEAD, before ServerLevel constructors or mod level-load callbacks. */
    public static void beforeLevelLoad(MinecraftServer server) {
        if (server == null || !server.isSameThread() || server.overworld() != null
                || server.getPlayerList() != null && !server.getPlayerList().getPlayers().isEmpty())
            throw new IllegalStateException("Offline recovery must precede all native level and player loading");
        if (SESSIONS.containsKey(server)) throw new IllegalStateException("Offline startup barrier was entered twice");
        var session = new Session(); SESSIONS.put(server, session); session.recovering = true;
        Path root = root(server); long seed = server.getWorldData().worldGenOptions().seed();
        session.store = store(root, seed);
        try {
            IOUtilities.waitUntilIOWorkerComplete();
            session.checkpoint = session.store.read();
            if (session.checkpoint == null) {
                if (session.store.batches().read() != null) throw new IOException("An orphaned offline batch needs its original journal");
                session.recovering = false; return;
            }
            var previous = session.checkpoint;
            var opened = previous.opened(Instant.now());
            if (!opened.equals(previous)) session.store.commit(previous, opened);
            session.checkpoint = opened;
            if (opened.journal().pending() || session.store.batches().read() != null) recover(server, session, root, seed);
            else {
                session.store.retireTerminal(opened);
                session.notice = describe(opened);
            }
            session.recovering = false;
        } catch (IOException | RuntimeException failure) {
            session.failed = true;
            String operation = session.checkpoint != null && session.checkpoint.journal().departure() != null
                    ? session.checkpoint.journal().departure().operationId().toString() : "unavailable";
            session.notice = "Offline recovery stopped before world admission: " + failure.getMessage();
            LogUtils.getLogger().error("{} Original records were retained. Operation {}. For a verified pending operation, "
                    + "the server owner may launch with -D{}=resume:{} or cancel:{}; cancellation finishes any prepared "
                    + "transaction and excludes only its uncommitted remainder.", session.notice, operation,
                    RECOVERY_ACTION_PROPERTY, operation, operation);
            // The saveAllChunks mixin refuses a shutdown write from this failed
            // startup. It must not overwrite a partly installed solar owner
            // with the metadata read by the launcher before recovery started.
            throw new IllegalStateException(session.notice, failure);
        }
    }

    public static boolean hasRecoveryLease(MinecraftServer server) {
        var session = SESSIONS.get(server);
        return session != null && session.recovering && !session.failed && server.isSameThread()
                && server.overworld() == null && (server.getPlayerList() == null || server.getPlayerList().getPlayers().isEmpty());
    }

    public static boolean blocksNativeSave(MinecraftServer server) {
        var session = SESSIONS.get(server);
        return session != null && (session.recovering || session.failed);
    }

    private static void recover(MinecraftServer server, Session session, Path root, long seed) throws IOException {
        var checkpoint = session.checkpoint; var frozen = checkpoint.departure();
        var batchStore = session.store.batches(); var batch = batchStore.read();
        var journal = checkpoint.journal().pending() ? checkpoint.journal() : batch == null ? null : batch.journal();
        if (journal == null || frozen == null || !journal.pending()) throw new IOException("Offline batch has no original admitted departure");
        if (!checkpoint.journal().pending() && !checkpoint.journal().equals(journal.resolve(batch)))
            throw new IOException("Retained terminal batch differs from its consumed journal proof");
        var lease = (java.util.function.BooleanSupplier) () -> hasRecoveryLease(server);
        var nativeTime = new OfflineCalendarNativeTimeOwner(root, seed, journal, frozen.nativeGameTime(), lease);
        nativeTime.verifyLoadedMetadata(server.getWorldData().overworldData());
        var clock = new OfflineCalendarLivingTimeOwner(root, seed, journal, frozen.nativeGameTime(), frozen.departureEcologyDay(), lease);
        var nativeEcology = OfflineCalendarNativeMonsterOwner.beforeLevelLoad(root, seed, lease);
        // The exact clean-departure snapshot digest below authenticates this embedded policy.
        // A resumed batch also binds its explicit revision/mode in the durable owner roster.
        var ecologyState = com.huntersandgates.monster.MonsterSocietyState.decode(nativeEcology.readDurable().getByteArray("state"));
        var ecology = new OfflineCalendarMonsterBatchOwner(nativeEcology,
                seed, journal, frozen.departureEcologyDay(), true, frozen.monsterGrowthEnabled(), ecologyState.difficulty(), ecologyState.essenceGrowth().policy());
        List<OfflineCalendarBatchCoordinator.Owner> owners = List.of(nativeTime, clock, ecology);
        var policy = readGrowth(root);
        if (!policy.healthy() || policy.policy().revision() != frozen.growthSettingsRevision()
                || policy.policy().monsterGrowth() != frozen.monsterGrowthEnabled())
            throw new IOException("Growth settings changed after the clean departure");
        if (batch == null || batch.committedNativeTicks() == 0 && batch.intent() == null) {
            if (!OfflineCalendarNativeFile.digest(nativeTime.readDurable()).equals(frozen.nativeSolarSnapshotSha256())
                    || !OfflineCalendarNativeFile.digest(clock.readDurable()).equals(frozen.livingTimeSnapshotSha256())
                    || !OfflineCalendarNativeFile.digest(ecology.readDurable()).equals(frozen.ecologySnapshotSha256()))
                throw new IOException("An original native owner differs from its verified departure snapshot");
            if (batch == null) {
                batch = OfflineCalendarBatch.start(journal, owners.stream().map(OfflineCalendarBatchCoordinator.Owner::id).sorted().toList());
                batchStore.commit(null, batch);
            }
        }
        if (!batch.journal().equals(journal)) throw new IOException("Offline batch does not belong to this sealed interval");
        String action = System.getProperty(RECOVERY_ACTION_PROPERTY, "");
        boolean cancel = action.equals("cancel:" + batch.operationId());
        boolean resume = action.equals("resume:" + batch.operationId());
        if (!action.isEmpty() && !cancel && !resume) throw new IOException("Offline recovery action does not identify this exact operation");
        if (resume || cancel) {
            if (batch.disposition() == OfflineCalendarBatch.Disposition.BLOCKED || batch.disposition() == OfflineCalendarBatch.Disposition.PAUSED) {
                var next = batch.resume(); batchStore.commit(batch, next); batch = next;
            }
        }
        var protection = OfflineCalendarWorldProtection.inspect(root, seed, ModList.get().isLoaded("hunter_society"));
        if (!protection.check().safe()) throw new IOException(protection.check().reason());
        if (!protection.audit().fingerprint().equals(frozen.protectionSnapshotSha256()))
            throw new IOException("Protected player or native world dependencies changed after the verified departure");
        var coordinator = new OfflineCalendarBatchCoordinator(batchStore, owners, new OfflineCalendarBatchCoordinator.Protection() {
            @Override public String exclusiveLeaseBlocker() {
                return hasRecoveryLease(server) ? "" : "The original startup world lease was lost";
            }
            @Override public String admissionBlocker(OfflineCalendarBatchCoordinator.Slice slice) {
                var current = protection.audit().recheck(); return current.safe() ? "" : current.reason();
            }
            @Override public String ownerCandidateBlocker(String owner, CompoundTag after) {
                if (!owner.equals(ecology.id())) return "";
                var check = protection.audit().ecologyCandidate(after); return check.safe() ? "" : check.reason();
            }
        });
        long lastReport = System.nanoTime();
        for (int update = 0; update < MAX_UPDATES_PER_START; update++) {
            if (cancel && batch.disposition() == OfflineCalendarBatch.Disposition.RUNNING
                    && (batch.intent() == null || !batch.intent().applying())) {
                var next = batch.cancel(); batchStore.commit(batch, next); batch = next;
            }
            if (batch.disposition() == OfflineCalendarBatch.Disposition.COMPLETED
                    || batch.disposition() == OfflineCalendarBatch.Disposition.CANCELLED) {
                batch = coordinator.verifyTerminal();
                var finalProtection = protection.audit().recheck();
                if (!finalProtection.safe()) throw new IOException(finalProtection.reason());
                if (batch.committedNativeTicks() == 0
                        && (!OfflineCalendarNativeFile.digest(nativeTime.readDurable()).equals(frozen.nativeSolarSnapshotSha256())
                            || !OfflineCalendarNativeFile.digest(clock.readDurable()).equals(frozen.livingTimeSnapshotSha256())
                            || !OfflineCalendarNativeFile.digest(ecology.readDurable()).equals(frozen.ecologySnapshotSha256())))
                    throw new IOException("Original departure owners changed before cancellation");
                verifyCommittedPosition(batch, nativeTime, clock, ecology, frozen);
                var resolved = checkpoint.resolved(batch);
                if (!resolved.equals(checkpoint)) session.store.commit(checkpoint, resolved);
                session.checkpoint = resolved;
                session.store.retireTerminal(resolved);
                nativeTime.synchronizeLoadedMetadata(server.getWorldData().overworldData());
                session.notice = describe(resolved); LogUtils.getLogger().info("{}", session.notice); return;
            }
            if (batch.disposition() != OfflineCalendarBatch.Disposition.RUNNING)
                throw new IOException(batch.reason());
            if (Thread.currentThread().isInterrupted() || !server.isRunning())
                throw new IOException("Offline startup was interrupted; the saved cursor is retained");
            batch = coordinator.step(OfflineCalendarBatch.MAX_WORK_PER_UPDATE, BATCH_TICKS).state();
            if (System.nanoTime() - lastReport >= 2_000_000_000L) {
                LogUtils.getLogger().info("Offline ecology operation {}: {} / {} admitted nominal ticks committed; world loading remains held",
                        batch.operationId(), batch.committedNativeTicks(), journal.proposal().admittedNativeTicks());
                lastReport = System.nanoTime();
            }
        }
        throw new IOException("Offline startup reached its bounded update budget; restart resumes the same retained cursor");
    }

    private static void verifyCommittedPosition(OfflineCalendarBatch batch, OfflineCalendarNativeTimeOwner nativeTime,
            OfflineCalendarLivingTimeOwner clock, OfflineCalendarMonsterBatchOwner ecology,
            OfflineCalendarGameplayStore.Frozen frozen) throws IOException {
        var point = batch.committedPosition(); var solar = nativeTime.readDurable();
        var saved = LivingTimeSavedData.load(clock.readDurable(), null).state();
        var monsters = MonsterSocietyState.decode(ecology.readDurable().getByteArray("state"));
        long ecologyDay = Math.addExact(frozen.departureEcologyDay(), point.civilDay() - batch.journal().departure().position().civilDay());
        if (solar.getLong("day_time") != point.nativeDayTime() || !saved.position().equals(point)
                || Float.floatToIntBits(solar.getFloat("fraction")) != Float.floatToIntBits(point.nativeFraction())
                || Float.floatToIntBits(solar.getFloat("rate")) != Float.floatToIntBits(point.nativeRate(saved.settings()))
                || monsters.completedDay() != ecologyDay || monsters.summary().pending())
            throw new IOException("Offline owners disagree about their last committed calendar boundary");
    }

    /** Enabling records only future verified stops, never the current or a previously disabled absence. */
    public static Result configureLimitedEcology(CommandSourceStack source, BigDecimal days) {
        return configure(source, OfflineCalendarGameplayStore.Configuration.limited(days));
    }
    public static Result disable(CommandSourceStack source) {
        return configure(source, OfflineCalendarGameplayStore.Configuration.disabled());
    }
    private static Result configure(CommandSourceStack source, OfflineCalendarGameplayStore.Configuration config) {
        if (!LivingTimeServer.canEdit(source)) return new Result(false, "Only the world owner or level-four operator may change offline progression.");
        var server = source.getServer(); requireRunningThread(server);
        var session = SESSIONS.get(server);
        if (session == null || session.failed || session.stopping) return new Result(false, "Offline progression is unavailable for this server session.");
        try {
            if (config.enabled()) {
                var clock = LivingTimeServer.status(server);
                if (!clock.healthy() || !clock.enabled() || clock.paused())
                    return new Result(false, "Enable a healthy Living Time clock before selecting Limited ecology.");
                if (!server.overworld().getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DAYLIGHT))
                    return new Result(false, "The world daylight-cycle rule must allow calendar progression before selecting offline ecology.");
                var monsters = MonsterSocietyServer.existingData(server);
                if (monsters == null || !monsters.healthy(server.overworld().getSeed()))
                    return new Result(false, "An existing healthy native ecology is required before selecting offline ecology.");
                if (!EvolutionPolicyServer.snapshot(server).healthy()) return new Result(false, "Growth settings need recovery first.");
            }
            var before = session.checkpoint;
            if (before == null && !config.enabled()) return new Result(true, "Offline progression is already disabled; no gameplay journal was created.");
            var next = before == null ? OfflineCalendarGameplayStore.Checkpoint.create(server.overworld().getSeed(), UUID.randomUUID(), config)
                    : before.configure(config);
            if (!next.equals(before)) session.store.commit(before, next);
            session.checkpoint = next; session.notice = describe(next);
            return new Result(true, config.enabled()
                    ? "Limited offline ecology selected with a maximum of " + days(config) + " calendar days per verified stop. "
                      + "Only the original ecology and calendar participate; finite supplies and protected story dependencies are checked. "
                      + "This selection starts with the next verified clean stop."
                    : "Future offline progression disabled. Existing completed and excluded interval receipts remain preserved.");
        } catch (IOException | RuntimeException failure) {
            return new Result(false, "Offline progression settings were not changed: " + failure.getMessage());
        }
    }

    public static Result status(CommandSourceStack source) {
        if (!LivingTimeServer.canEdit(source)) return new Result(false, "Only the world owner or level-four operator may inspect offline progression.");
        requireRunningThread(source.getServer());
        var session = SESSIONS.get(source.getServer());
        if (session == null) return new Result(true, "Offline progression is disabled; no startup journal has been adopted.");
        return new Result(!session.failed, session.notice);
    }

    public static void stopping(MinecraftServer server) {
        var session = SESSIONS.get(server);
        if (session != null && !session.failed && !session.recovering) session.stopping = true;
    }

    /** Native stopServer, after final saveAllChunks and before world unload/lock release. */
    public static void afterFinalNativeSave(MinecraftServer server) {
        var session = SESSIONS.get(server);
        if (session == null || !session.stopping || session.failed || session.recovering || session.cleanSaveObserved) return;
        session.cleanSaveObserved = true;
        var before = session.checkpoint;
        if (before == null || !before.configuration().enabled()) return;
        try {
            requireRunningThread(server); IOUtilities.waitUntilIOWorkerComplete();
            Path root = root(server); long seed = server.overworld().getSeed();
            var clock = LivingTimeServer.status(server);
            if (!clock.healthy() || !clock.enabled() || clock.paused() || clock.position() == null)
                throw new IOException("A healthy enabled calendar is required at departure");
            if (!server.overworld().getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DAYLIGHT))
                throw new IOException("The world daylight-cycle rule pauses calendar progression");
            var levelRoot = OfflineCalendarNativeFile.read(root.resolve("level.dat"));
            var solar = OfflineCalendarNativeTimeOwner.snapshot(levelRoot, seed);
            var savedClockRoot = OfflineCalendarNativeFile.read(root.resolve("data").resolve(LivingTimeSavedData.NAME + ".dat"));
            if (!savedClockRoot.contains("data", Tag.TAG_COMPOUND)) throw new IOException("Native calendar save is missing");
            var savedClock = savedClockRoot.getCompound("data"); var loadedClock = LivingTimeSavedData.load(savedClock, null);
            if (!loadedClock.healthy(seed)) throw new IOException("Native calendar save cannot be verified");
            var state = loadedClock.state();
            if (!state.settings().equals(clock.settings()) || !state.epoch().equals(clock.epoch())
                    || state.settingsRevision() != clock.settingsRevision() || !state.position().equals(clock.position())
                    || state.pauseReason() != LivingTimeState.PauseReason.NONE
                    || state.lastGameTime() != server.overworld().getGameTime() || solar.getLong("game_time") != state.lastGameTime()
                    || solar.getLong("day_time") != state.lastDayTime()
                    || Float.floatToIntBits(solar.getFloat("fraction")) != Float.floatToIntBits(state.position().nativeFraction())
                    || Float.floatToIntBits(solar.getFloat("rate")) != Float.floatToIntBits(state.position().nativeRate(state.settings())))
                throw new IOException("Final native calendar snapshots do not agree");
            var growth = EvolutionPolicyServer.snapshot(server); var durableGrowth = readGrowth(root);
            if (!growth.healthy() || !durableGrowth.healthy() || !growth.policy().equals(durableGrowth.policy()))
                throw new IOException("Final native growth settings were not verified");
            var ecology = MonsterSocietyServer.offlineDepartureSnapshot(server);
            var ecologyState = com.huntersandgates.monster.MonsterSocietyState.decode(ecology.getByteArray("state"));
            long day = state.ecology().day(state.lastGameTime(), state.position().civilDay());
            var check = OfflineCalendarMonsterPlanner.stage(ecology,
                    new OfflineCalendarMonsterPlanner.Request(OfflineProgressionPolicy.Mode.LIMITED, true, day, day,
                            growth.policy().monsterGrowth(), ecologyState.difficulty(), ecologyState.essenceGrowth().policy()), 0);
            if (!check.check().clear() || !check.ready()) throw new IOException(check.check().reason());
            var protection = OfflineCalendarWorldProtection.inspect(root, seed, ModList.get().isLoaded("hunter_society"));
            if (!protection.check().safe()) throw new IOException(protection.check().reason());
            force(root.resolve("level.dat"));
            force(root.resolve("data").resolve(LivingTimeSavedData.NAME + ".dat"));
            force(root.resolve("data").resolve(MonsterSocietySavedData.NAME + ".dat"));
            var next = before.stopped(Instant.now(), state.epoch(), state.settingsRevision(), state.position(), state.settings(),
                    growth.policy().monsterGrowth(), growth.policy().revision(), day, state.lastGameTime(),
                    OfflineCalendarNativeFile.digest(ecology), OfflineCalendarNativeFile.digest(savedClock), OfflineCalendarNativeFile.digest(solar),
                    protection.audit().fingerprint());
            if (!protection.audit().recheck().safe()) throw new IOException("Protected native dependencies changed during final capture");
            session.store.commit(before, next); session.checkpoint = next;
            session.notice = "Verified offline departure " + next.journal().sequence() + " recorded for future Limited ecology.";
            LogUtils.getLogger().info("{}", session.notice);
        } catch (IOException | RuntimeException failure) {
            session.notice = "No offline departure was admitted: " + failure.getMessage();
            LogUtils.getLogger().warn("{} The next opening will not backfill this stop.", session.notice);
        }
    }

    public static void stopped(MinecraftServer server) { SESSIONS.remove(server); }

    private static EvolutionPolicyServer.View readGrowth(Path root) throws IOException {
        Path path = root.resolve("data").resolve(EvolutionPolicyData.NAME + ".dat");
        if (Files.notExists(path, LinkOption.NOFOLLOW_LINKS))
            return new EvolutionPolicyServer.View(true, com.huntersandgates.evolution.EvolutionPolicy.disabled());
        var tag = OfflineCalendarNativeFile.read(path);
        if (!tag.contains("data", Tag.TAG_COMPOUND)) throw new IOException("Native growth settings envelope is invalid");
        var data = EvolutionPolicyData.load(tag.getCompound("data"), null);
        return new EvolutionPolicyServer.View(data.healthy(), data.healthy() ? data.policy() : com.huntersandgates.evolution.EvolutionPolicy.disabled());
    }

    private static String describe(OfflineCalendarGameplayStore.Checkpoint checkpoint) {
        String mode = checkpoint.configuration().enabled() ? "Limited ecology, cap " + days(checkpoint.configuration()) + " calendar days" : "Disabled";
        var journal = checkpoint.journal();
        String receipt = "Offline progression: " + mode + " | receipt " + journal.sequence() + ": " + journal.status();
        if (journal.departure() != null) receipt += " | start " + date(journal.departure().position());
        if (journal.proposal() != null) receipt += " | admitted target " + date(journal.proposal().proposedEnd())
                + " (" + journal.proposal().admittedNativeTicks() + " nominal ticks) | excluded "
                + journal.proposal().excludedNativeTicks() + " ticks and " + journal.proposal().excludedSubTickNanos() + " ns";
        if (journal.resolution() != null) {
            var resolution = journal.resolution();
            receipt += " | committed " + resolution.committedNativeTicks() + " nominal ticks through "
                    + date(journal.departure().position().advance(resolution.committedNativeTicks(), journal.departure().settings()))
                    + " | cancelled remainder " + resolution.cancelledNativeTicks() + " nominal ticks";
            if (!resolution.reason().isBlank()) receipt += " | " + resolution.reason();
        }
        return receipt;
    }
    private static String date(CalendarPosition point) {
        return "day " + (point.civilDay() + 1) + " "
                + String.format(java.util.Locale.ROOT, "%02d:%02d", point.civilMinute() / 60, point.civilMinute() % 60);
    }
    private static String days(OfflineCalendarGameplayStore.Configuration configuration) {
        return configuration.policy().maximumCalendarDays().toPlainString();
    }
    private static void force(Path path) throws IOException {
        try (var channel = FileChannel.open(path, StandardOpenOption.WRITE)) { channel.force(true); }
    }
    private static Path root(MinecraftServer server) { return server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize(); }
    private static OfflineCalendarGameplayStore store(Path root, long seed) {
        return new OfflineCalendarGameplayStore(root.resolve("data").resolve(OfflineCalendarGameplayStore.FILE_NAME), seed);
    }
    private static void requireRunningThread(MinecraftServer server) {
        if (server == null || !server.isSameThread() || server.overworld() == null)
            throw new IllegalStateException("Offline controls require the owning server thread and overworld");
    }
}
