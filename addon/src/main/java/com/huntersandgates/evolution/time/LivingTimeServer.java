package com.huntersandgates.evolution.time;

import com.huntersandgates.integration.WorldClockDomains;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.storage.LevelResource;

/**
 * Opt-in native solar-clock adapter. The shared event owner invokes beforeTick /
 * afterTick from overworld LevelTickEvent.Pre/Post, before native autosave.
 * ServerTickEvent.Post is too late: it is after autosave in the pinned runtime.
 * This class never registers itself, edits game
 * time, advances Society cycles, completes a task, or computes offline rewards.
 */
public final class LivingTimeServer {
    private static final Map<MinecraftServer, LivingTimeSavedData> ACTIVE = new WeakHashMap<>();
    private static final Map<MinecraftServer, TickStart> TICKS = new WeakHashMap<>();
    private record TickStart(LivingTimeState state, long gameTime, long dayTime, boolean daylightCycle,
                             long nativeIncrement, float nativeRate, float expectedNativeFraction) {}
    public record Snapshot(boolean healthy, boolean enabled, boolean paused, long settingsRevision,
                           LivingTimeSettings settings, UUID epoch, CalendarPosition position,
                           LivingTimeState.PauseReason pauseReason, String notice) {}
    public record Result(String code, String message, Snapshot snapshot) {}
    public record PublishedObservation(Snapshot status, WorldClockDomains.LivingSample clocks) {
        public PublishedObservation { Objects.requireNonNull(status); Objects.requireNonNull(clocks); }
    }
    private LivingTimeServer() {}

    public static void beforeTick(MinecraftServer server) {
        requireThread(server);
        TICKS.remove(server);
        var data = data(server);
        if (data == null || !data.healthy(server.overworld().getSeed())) return;
        var state = data.state();
        if (!state.settings().enabled() || state.pauseReason() != LivingTimeState.PauseReason.NONE) return;
        var level = server.overworld();
        LivingTimeState.PauseReason conflict = null;
        if (level.getGameTime() != state.lastGameTime()) conflict = LivingTimeState.PauseReason.GAME_TIME_DISCONTINUITY;
        else if (level.getDayTime() != state.lastDayTime()) conflict = LivingTimeState.PauseReason.EXTERNAL_TIME_CHANGE;
        else if (Float.floatToIntBits(level.getDayTimePerTick()) != Float.floatToIntBits(state.position().nativeRate(state.settings()))
                || Float.floatToIntBits(level.getDayTimeFraction()) != Float.floatToIntBits(state.position().nativeFraction()))
            conflict = LivingTimeState.PauseReason.EXTERNAL_CLOCK_SPEED_CHANGE;
        if (conflict != null) {
            data.replace(state, state.pause(conflict)); releaseNativeRate(server, state); return;
        }
        float nativeAdvance = level.getDayTimeFraction() + level.getDayTimePerTick();
        long nativeIncrement = (long) nativeAdvance;
        boolean daylight = level.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT);
        TICKS.put(server, new TickStart(state, level.getGameTime(), level.getDayTime(),
                daylight, nativeIncrement, level.getDayTimePerTick(),
                daylight ? nativeAdvance - nativeIncrement : level.getDayTimeFraction()));
    }

    public static void afterTick(MinecraftServer server) {
        requireThread(server);
        TickStart start = TICKS.remove(server);
        if (start == null) return;
        var data = data(server);
        if (data == null || !data.healthy(server.overworld().getSeed()) || data.state() != start.state()) return;
        var level = server.overworld();
        if (Float.floatToIntBits(level.getDayTimePerTick()) != Float.floatToIntBits(start.nativeRate())) {
            data.replace(start.state(), start.state().pause(LivingTimeState.PauseReason.EXTERNAL_CLOCK_SPEED_CHANGE)); return;
        }
        if (level.getGameTime() == start.gameTime() + 1
                && level.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT) == start.daylightCycle()
                && Float.floatToIntBits(level.getDayTimeFraction()) != Float.floatToIntBits(start.expectedNativeFraction())) {
            data.replace(start.state(), start.state().pause(LivingTimeState.PauseReason.EXTERNAL_CLOCK_SPEED_CHANGE));
            releaseNativeRate(server, start.state()); return;
        }
        var result = start.state().tick(start.gameTime(), start.dayTime(), start.daylightCycle(),
                level.getGameTime(), level.getDayTime(), level.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT), start.nativeIncrement());
        // A native setter is non-throwing for the already checked long value.
        // SavedData + level data still require actual process-restart acceptance.
        result.dayTimeToSet().ifPresent(level::setDayTime);
        data.replace(start.state(), result.state());
        if (result.state().pauseReason() != LivingTimeState.PauseReason.NONE) releaseNativeRate(server, start.state());
        else if (result.dayTimeToSet().isPresent()) {
            installNativeRate(server, result.state());
            if (level.getGameTime() % 20 == 0) synchronize(server);
        }
    }

    public static Snapshot status(MinecraftServer server) {
        requireThread(server);
        return status(server, data(server));
    }

    private static Snapshot status(MinecraftServer server, LivingTimeSavedData data) {
        if (data == null) {
            CalendarPosition point = null;
            try { point = CalendarPosition.fromNativeDayTime(server.overworld().getDayTime()); }
            catch (IllegalArgumentException ignored) { /* Explicit unavailable projection below. */ }
            return new Snapshot(true, false, false, 0, LivingTimeSettings.defaults(), null, point,
                    LivingTimeState.PauseReason.NONE, "Living Time is disabled. Selected durations are 60/35/5/5 minutes; enabling starts a new calendar epoch. Offline advancement is disabled.");
        }
        if (!data.healthy(server.overworld().getSeed()))
            return new Snapshot(false, false, true, -1, LivingTimeSettings.defaults(), null, null,
                    LivingTimeState.PauseReason.SAVE_TIME_MISMATCH, "Living Time data is unreadable or belongs to another seed; its original record is preserved read-only.");
        var state = data.state();
        boolean paused = state.pauseReason() != LivingTimeState.PauseReason.NONE;
        String notice = paused ? "Living Time paused: " + state.pauseReason()
                + ". Inspect native time; disable then explicitly enable to establish a new epoch. No missing time or world outcomes were applied."
                : state.settings().enabled() ? "Solar clock active. Native combat, vehicle ticks and Society cycles retain their existing units. Ecology advances from the migrated day anchor; offline advancement is disabled."
                : "Living Time disabled; native solar progression remains active. Offline progression and manual catch-up are not applied.";
        CalendarPosition displayed = state.position();
        if (!state.settings().enabled()) {
            try { displayed = CalendarPosition.fromNativeDayTime(server.overworld().getDayTime()); }
            catch (IllegalArgumentException invalid) { displayed = null; }
        }
        return new Snapshot(true, state.settings().enabled(), paused, state.settingsRevision(), state.settings(),
                state.epoch(), displayed, state.pauseReason(), notice);
    }

    /** Empty means ecology mutations must defer; never substitute a faster fallback for corrupt clock data. */
    public static OptionalLong ecologyDay(MinecraftServer server) {
        var sample = clocks(server).ecology();
        return sample.isPresent() ? OptionalLong.of(sample.get().day()) : OptionalLong.empty();
    }

    /** Owner lifecycle adapters; may initialize/reconcile this clock, but never load Society or rescale/replay its time. */
    public static WorldClockDomains.LivingSample clocks(MinecraftServer server) {
        requireThread(server);
        return clocks(server, data(server));
    }

    /**
     * Strict diagnostic read of an already-published owner. Empty means the
     * lifecycle has not observed this world yet; a present disabled snapshot
     * may represent its confirmed absence. This method never loads SavedData,
     * creates a cache entry, reconciles an anchor, changes a rate or marks dirty.
     */
    public static Optional<PublishedObservation> publishedObservation(MinecraftServer server) {
        requireThread(server);
        if (!ACTIVE.containsKey(server)) return Optional.empty();
        var saved = ACTIVE.get(server);
        return Optional.of(new PublishedObservation(status(server, saved), clocks(server, saved)));
    }

    private static WorldClockDomains.LivingSample clocks(MinecraftServer server, LivingTimeSavedData saved) {
        var level = server.overworld();
        var elapsed = new WorldClockDomains.Elapsed(level.getGameTime());
        var solar = new WorldClockDomains.Solar(level.getDayTime());
        if (saved != null && !saved.healthy(level.getSeed()))
            return WorldClockDomains.unavailableLivingTime(elapsed, solar);
        return WorldClockDomains.livingTime(elapsed, solar, saved == null ? Optional.empty() : Optional.of(saved.state()));
    }

    /** Only the integrated owner or a level-four dedicated operator may edit this world. */
    public static boolean canEdit(ServerPlayer actor) {
        return actor != null && actor.getServer() != null && canEdit(actor.createCommandSourceStack());
    }

    public static boolean canEdit(CommandSourceStack source) {
        if (source == null || source.getServer() == null) return false;
        var server = source.getServer();
        if (server.isDedicatedServer()) return source.hasPermission(4);
        if (!(source.getEntity() instanceof ServerPlayer actor)) return false;
        var owner = server.getSingleplayerProfile();
        return owner != null && owner.getId() != null && owner.getId().equals(actor.getUUID());
    }

    public static Result apply(ServerPlayer actor, long expectedSettingsRevision, LivingTimeSettings settings) {
        Objects.requireNonNull(actor, "actor");
        return apply(actor.createCommandSourceStack(), expectedSettingsRevision, settings);
    }

    public static Result apply(CommandSourceStack source, long expectedSettingsRevision, LivingTimeSettings settings) {
        Objects.requireNonNull(source, "source"); Objects.requireNonNull(settings, "settings");
        var server = source.getServer(); requireThread(server);
        if (!canEdit(source)) return new Result("denied", "Only the world owner or level-four dedicated operator can edit Living Time.", status(server));
        // Check absence/revision before creating a record for a stale or invalid edit.
        var current = data(server);
        if (current != null && !current.healthy(server.overworld().getSeed()))
            return new Result("quarantined", "Living Time data is preserved read-only.", status(server));
        long revision = current == null ? 0 : current.state().settingsRevision();
        if (expectedSettingsRevision != revision)
            return new Result("conflict", "Clock settings changed; reload before applying.", status(server));
        try {
            var level = server.overworld();
            LivingTimeState previous = current == null ? LivingTimeState.create(level.getSeed(), level.getGameTime(), level.getDayTime(), UUID.randomUUID()) : current.state();
            NativeTimeBaseline baseline = settings.enabled() && !previous.settings().enabled()
                    ? new NativeTimeBaseline(level.getDayTimePerTick(), level.getDayTimeFraction()) : previous.nativeBaseline();
            LivingTimeState next = previous.configure(expectedSettingsRevision, settings, level.getGameTime(), level.getDayTime(), UUID.randomUUID(), baseline);
            if (next.equals(previous)) return new Result("unchanged", "Clock settings are already current.", status(server));
            if (current == null) {
                current = LivingTimeSavedData.create(next);
                level.getDataStorage().set(LivingTimeSavedData.NAME, current); ACTIVE.put(server, current);
            } else current.replace(previous, next);
            TICKS.remove(server);
            if (settings.enabled()) installNativeRate(server, next); else releaseNativeRate(server, previous);
            synchronize(server);
            return new Result("applied", settings.enabled() ? "Living Time enabled for this world with the selected solar durations. Native gameplay ticks are unchanged."
                    : "Living Time disabled for this world.", status(server));
        } catch (IllegalArgumentException | IllegalStateException | ArithmeticException invalid) {
            return new Result("invalid", invalid.getMessage(), status(server));
        }
    }

    /** Only a positively identified brand-new Alpha 3 world may acquire a default.
     * Missing files on an initialized save are never a creation request. */
    static void newWorld(net.minecraft.server.level.ServerLevel level, boolean initialized) {
        if (!Boolean.getBoolean("huntersgates.alpha3.newWorldTime") || initialized
                || com.huntersandgates.release.Alpha1Profile.reducedRuntime()) return;
        var server=level.getServer();
        requireThread(server);
        if (level!=server.overworld() || server.getWorldData().overworldData().isInitialized())return;
        var path=server.getWorldPath(LevelResource.ROOT);
        if (!eligibleForDefault(path,initialized,level.getGameTime(),level.getDayTime(),
                level.getDayTimePerTick(),level.getDayTimeFraction()) || data(server)!=null) return;
        var original=LivingTimeState.create(level.getSeed(),0,0,UUID.randomUUID());
        var next=original.configure(0,LivingTimeSettings.uniform(true,LivingTimeSettings.NEW_WORLD_MINUTES),
                0,0,UUID.randomUUID(),new NativeTimeBaseline(level.getDayTimePerTick(),level.getDayTimeFraction()));
        var saved=LivingTimeSavedData.create(next);
        level.getDataStorage().set(LivingTimeSavedData.NAME,saved);
        ACTIVE.put(server,saved);
        installNativeRate(server,next);
    }

    static boolean eligibleForDefault(java.nio.file.Path path,boolean initialized,long elapsed,long solar,float rate,float fraction) {
        if(initialized || elapsed!=0 || solar!=0 || rate!=-1.0f || fraction!=0.0f)return false;
        for(String file:new String[]{"level.dat","level.dat_old","level.dat_new"}) {
            if(!java.nio.file.Files.notExists(path.resolve(file),java.nio.file.LinkOption.NOFOLLOW_LINKS))return false;
        }
        for(String folder:new String[]{"region","playerdata","entities"}) {
            var dir=path.resolve(folder);
            if(java.nio.file.Files.notExists(dir,java.nio.file.LinkOption.NOFOLLOW_LINKS))continue;
            if(!java.nio.file.Files.isDirectory(dir,java.nio.file.LinkOption.NOFOLLOW_LINKS))return false;
            try(var contents=java.nio.file.Files.newDirectoryStream(dir)) {
                if(contents.iterator().hasNext())return false;
            } catch(java.io.IOException | java.nio.file.DirectoryIteratorException inaccessible) {return false;}
        }
        return true;
    }

    public static void stop(MinecraftServer server) { TICKS.remove(server); ACTIVE.remove(server); }

    private static LivingTimeSavedData data(MinecraftServer server) {
        requireThread(server);
        if (ACTIVE.containsKey(server)) return ACTIVE.get(server);
        var level = server.overworld();
        var saved = LivingTimeSavedData.readExisting(level.getDataStorage(), server.getWorldPath(LevelResource.ROOT).resolve("data"));
        if (saved != null && saved.healthy(level.getSeed()) && saved.state().settings().enabled()
                && saved.state().pauseReason() == LivingTimeState.PauseReason.NONE
                && (saved.state().lastGameTime() != level.getGameTime() || saved.state().lastDayTime() != level.getDayTime())) {
            var old = saved.state(); saved.replace(old, old.pause(LivingTimeState.PauseReason.SAVE_TIME_MISMATCH));
            releaseNativeRate(server, old);
        }
        ACTIVE.put(server, saved); return saved;
    }

    private static void synchronize(MinecraftServer server) {
        // NeoForge's existing payload preserves fraction/rate for supported
        // clients and uses the ordinary packet for an unsupported client.
        server.forceTimeSynchronization();
    }

    private static void installNativeRate(MinecraftServer server, LivingTimeState state) {
        var level = server.overworld();
        // Exact rational state owns accumulated progress; the pinned native
        // float is a bounded projection for actual level ticks and clients.
        level.setDayTimeFraction(state.position().nativeFraction());
        level.setDayTimePerTick(state.position().nativeRate(state.settings()));
    }

    private static void releaseNativeRate(MinecraftServer server, LivingTimeState state) {
        if (!state.settings().enabled()) return;
        var level = server.overworld();
        // Do not overwrite a rate changed by another command/mod. A clock that
        // still has our exact rate returns to its pre-activation provider.
        if (Float.floatToIntBits(level.getDayTimePerTick()) == Float.floatToIntBits(state.position().nativeRate(state.settings())))
            level.setDayTimePerTick(state.nativeBaseline().rate());
    }

    private static void requireThread(MinecraftServer server) {
        if (server == null || !server.isSameThread() || server.overworld() == null)
            throw new IllegalStateException("Living Time requires the owning server thread and overworld");
    }
}
