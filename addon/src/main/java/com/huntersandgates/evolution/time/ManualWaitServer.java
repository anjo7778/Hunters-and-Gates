package com.huntersandgates.evolution.time;

import java.nio.file.Files;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;

/** Owner-requested bounded native fast-forward. Normal ticks/rate, receipts and rewards retain their native owners. */
public final class ManualWaitServer {
    public static final int BURST_TICKS = 20;
    private static final Map<MinecraftServer, ManualWaitSavedData> DATA = new WeakHashMap<>();
    private static final Map<MinecraftServer, Session> SESSIONS = new WeakHashMap<>();
    private static final class Session {
        final UUID id;
        NativeWaitSafety.Baseline baseline;
        final SavedPlayerTimeProtection.Audit savedPlayers;
        NativeSprintLease burst;
        ManualWaitState.Reason pendingStop;
        long nativeMorningWakeTick = -1;
        float observedFoodHealing;
        String notice = "Native wait running.";
        Session(UUID id, NativeWaitSafety.Baseline baseline, SavedPlayerTimeProtection.Audit savedPlayers) {
            this.id = id; this.baseline = baseline; this.savedPlayers = savedPlayers;
        }
    }
    public record Snapshot(boolean healthy, ManualWaitState state, String notice) {}
    public record Result(boolean accepted, String code, String message, Snapshot snapshot) {}
    private ManualWaitServer() {}

    public static Result start(ServerPlayer owner, int simulationMinutes) {
        if (simulationMinutes < 1 || simulationMinutes > ManualWaitState.MAX_MINUTES)
            return rejected(owner.getServer(), "duration", "Choose 1–105 minutes of actual native simulation.");
        return begin(owner, simulationMinutes * 1_200, ManualWaitActivity.waiting());
    }
    public static Result rest(ServerPlayer owner, int simulationMinutes) {
        requireThread(owner.getServer());
        if (simulationMinutes < 1 || simulationMinutes > ManualWaitState.MAX_MINUTES)
            return rejected(owner.server, "duration", "Choose a recovery-rest limit of 1–105 native simulation minutes.");
        if (!owner.isHurt() || !Float.isFinite(owner.getHealth()) || !Float.isFinite(owner.getMaxHealth()))
            return rejected(owner.server, "injury", "Recovery rest requires an actual native injury.");
        return begin(owner, simulationMinutes * 1_200, ManualWaitActivity.resting(owner.getMaxHealth()));
    }
    /** Invoked after original successful bed admission; no bed eligibility or health is created here. */
    public static Result sleepInBed(ServerPlayer owner) {
        var server = owner.getServer(); requireThread(server);
        if (!owner.isSleeping() || owner.getSleepingPos().isEmpty())
            return rejected(server, "bed", "Enter an eligible native bed before requesting sleep progression.");
        var clock = LivingTimeServer.status(server);
        if (!clock.healthy() || !clock.enabled() || clock.paused() || clock.position() == null)
            return rejected(server, "clock", "Sleep progression requires the active Living Time clock.");
        long ticks = clock.position().ticksUntilNext(CalendarPhase.DAYLIGHT, clock.settings());
        if (ticks > ManualWaitState.MAX_TICKS)
            return rejected(server, "duration", "The daylight boundary exceeds the 105-minute native sleep limit.");
        return begin(owner, Math.toIntExact(ticks), ManualWaitActivity.sleeping(owner.getSleepingPos().orElseThrow().asLong()));
    }
    public static Result untilMorning(ServerPlayer owner) {
        var server = owner.getServer(); requireThread(server);
        var clock = LivingTimeServer.status(server);
        if (!clock.healthy() || !clock.enabled() || clock.paused() || clock.position() == null)
            return rejected(server, "clock", "Enable a healthy Living Time clock before waiting until daylight.");
        long ticks = clock.position().ticksUntilNext(CalendarPhase.DAYLIGHT, clock.settings());
        if (ticks > ManualWaitState.MAX_TICKS)
            return rejected(server, "duration", "The next daylight boundary exceeds the 105-minute wait limit for these custom durations.");
        return begin(owner, Math.toIntExact(ticks), ManualWaitActivity.waiting());
    }
    private static Result begin(ServerPlayer owner, int ticks, ManualWaitActivity activity) {
        var server = owner.getServer(); requireThread(server);
        var prior = data(server);
        if (prior != null && !prior.healthy(server.overworld().getSeed()))
            return rejected(server, "quarantined", "The native wait receipt is preserved read-only.");
        if (prior != null && prior.state().running()) return rejected(server, "running", "A native wait is already running; inspect or cancel it first.");
        var manager = server.tickRateManager();
        if (!(manager instanceof NativeSprintControl control) || control.hg$sprintGeneration() < 0
                || control.hg$sprintGeneration() > Long.MAX_VALUE - ManualWaitState.MAX_TICKS * 3L - 4)
            return rejected(server, "unsupported", "The native sprint ownership adapter is unavailable.");
        if (manager.isSprinting()) return rejected(server, "busy", "Another native sprint is already running.");
        NativeWaitSafety.Check safety;
        try { safety = NativeWaitSafety.inspect(owner, null, activity, false); }
        catch (RuntimeException invalid) { return rejected(server, "unknown", "A native owner could not prove that waiting is safe."); }
        if (!safety.safe()) return rejected(server, "protected", safety.message());
        var audit = SavedPlayerTimeProtection.inspect(server.getWorldPath(LevelResource.PLAYER_DATA_DIR), owner.getUUID());
        if (!audit.check().safe()) return rejected(server, "saved_players", audit.check().reason());
        var clock = LivingTimeServer.status(server);
        final ManualWaitState next;
        try { next = ManualWaitState.start(server.overworld().getSeed(), UUID.randomUUID(), owner.getUUID(), clock.epoch(),
                clock.settingsRevision(), server.overworld().getGameTime(), ticks, activity); }
        catch (IllegalArgumentException | ArithmeticException invalid) { return rejected(server, "capacity", "The native wait timeline cannot represent that target."); }
        if (prior == null) {
            prior = ManualWaitSavedData.create(next); server.overworld().getDataStorage().set(ManualWaitSavedData.NAME, prior); DATA.put(server, prior);
        } else prior.replace(prior.state(), next);
        var session = new Session(next.id(), NativeWaitSafety.Baseline.capture(owner), audit.audit());
        SESSIONS.put(server, session); requestBurst(server, prior, session);
        String message = activity.kind() == ManualWaitActivity.Kind.WAIT
                ? "Waiting through " + ticks + " actual native ticks (maximum 105 simulation minutes). World activity continues; "
                    + "new combat, emergencies or protected dependencies interrupt the wait. No extra rewards are issued."
                : activity.kind() == ManualWaitActivity.Kind.SLEEP
                    ? "Sleeping through actual native ticks until the original morning wake or the next daylight boundary (at most " + ticks
                        + " ticks). Leaving the bed, damage or a new unsafe dependency interrupts progression."
                    : "Resting for original food regeneration, with a limit of " + ticks
                        + " native ticks. Recovery ends at actual full health; food costs and healing remain native.";
        return new Result(true, "started", message, status(server));
    }

    public static Result cancel(ServerPlayer owner) {
        var server = owner.getServer(); requireThread(server);
        if (!LivingTimeServer.canEdit(owner) || server.isDedicatedServer()) return rejected(server, "denied", "Only the integrated world owner may cancel this wait.");
        var saved = data(server);
        if (saved == null || !saved.healthy(server.overworld().getSeed()) || !saved.state().running())
            return rejected(server, "inactive", "No healthy native wait is running.");
        var session = SESSIONS.get(server); releaseOwnedSprint(server, session);
        var current = saved.state(); var next = current.stopAfterObservation(server.overworld().getGameTime(), ManualWaitState.Reason.OWNER_CANCELLED);
        saved.replace(current, next); SESSIONS.remove(server);
        wakeOwnedBed(owner, next);
        return new Result(true, "cancelled", "Wait cancelled. Its receipt retains only observed native ticks; an already executing native tick may still finish.", status(server));
    }

    /** Invoke before the overworld tick, after LivingTimeServer.beforeTick has reconciled its owner. */
    public static void beforeTick(MinecraftServer server) {
        requireThread(server); var saved = data(server); var session = SESSIONS.get(server);
        if (saved == null || !saved.healthy(server.overworld().getSeed()) || !saved.state().running() || session == null) return;
        session.nativeMorningWakeTick = -1;
        session.observedFoodHealing = 0;
        if (!verifySprint(server, session)) {
            pending(server, session, ManualWaitState.Reason.SPRINT_OWNERSHIP_CHANGED, "Another native control changed the sprint; its new settings were left intact."); return;
        }
        checkLive(server, saved.state(), session, false);
    }

    /** Invoke after the original connection loop completes Player.tick, before native autosave. */
    public static void afterTick(MinecraftServer server) {
        requireThread(server); var saved = data(server); var session = SESSIONS.get(server);
        if (saved == null || !saved.healthy(server.overworld().getSeed()) || !saved.state().running() || session == null) return;
        var old = saved.state();
        if (session.pendingStop == null && !verifySprint(server, session))
            pending(server, session, ManualWaitState.Reason.SPRINT_OWNERSHIP_CHANGED, "Another native control changed the sprint; its new settings were left intact.");
        var actualOwner = server.getPlayerList().getPlayer(old.owner());
        boolean morningWake = old.activity().kind() == ManualWaitActivity.Kind.SLEEP && actualOwner != null && !actualOwner.isSleeping()
                && session.nativeMorningWakeTick == server.overworld().getGameTime()
                && session.nativeMorningWakeTick == old.lastGameTime() + 1;
        if (session.pendingStop == null) checkLive(server, old, session, morningWake);
        long actualTime = server.overworld().getGameTime();
        ManualWaitState.Reason outcome = session.pendingStop != null ? session.pendingStop
                : morningWake ? ManualWaitState.Reason.NATIVE_MORNING_WAKE
                : old.activity().kind() == ManualWaitActivity.Kind.REST && actualOwner != null
                && actualOwner.getHealth() >= old.activity().healthTarget() && session.observedFoodHealing > 0
                    ? ManualWaitState.Reason.NATIVE_FOOD_RECOVERED : ManualWaitState.Reason.NONE;
        ManualWaitState next;
        try { next = old.observeActivity(actualTime, session.observedFoodHealing, outcome); }
        catch (IllegalArgumentException invalid) {
            var reason = old.activity().kind() == ManualWaitActivity.Kind.WAIT
                    ? ManualWaitState.Reason.UNSAFE_WORLD : ManualWaitState.Reason.ACTIVITY_CHANGED;
            pending(server, session, reason, "Native recovery evidence exceeded its valid range.");
            next = old.stopAfterObservation(actualTime, reason);
        }
        saved.replace(old, next);
        if (!next.running()) {
            releaseOwnedSprint(server, session); SESSIONS.remove(server);
            var owner = server.getPlayerList().getPlayer(next.owner());
            if (owner != null) {
                wakeOwnedBed(owner, next);
                owner.sendSystemMessage(Component.literal(receipt(next) + " "
                        + (next.status() == ManualWaitState.Status.COMPLETED ? "The target was reached through native simulation."
                            : next.reason() == ManualWaitState.Reason.TIME_LIMIT_REACHED ? "The finite rest limit ended before full native recovery." : session.notice)));
            }
            return;
        }
        if (session.burst != null) {
            var control = (NativeSprintControl) server.tickRateManager();
            session.burst = session.burst.observed(control.hg$remainingSprintTicks());
        }
        var observedOwner = server.getPlayerList().getPlayer(next.owner());
        if (observedOwner != null && observedOwner.getHealth() > session.baseline.health())
            session.baseline = new NativeWaitSafety.Baseline(session.baseline.position(), observedOwner.getHealth(), session.baseline.hurtBy(), session.baseline.hurtOther());
        if (!server.tickRateManager().isSprinting()) {
            if (!session.savedPlayers.unchanged()) {
                pending(server, session, ManualWaitState.Reason.UNSAFE_WORLD, "Saved player records changed; a new protection audit is required.");
                var interrupted = next.interrupt(ManualWaitState.Reason.UNSAFE_WORLD);
                saved.replace(next, interrupted); SESSIONS.remove(server);
                if (observedOwner != null) {
                    wakeOwnedBed(observedOwner, interrupted);
                    observedOwner.sendSystemMessage(Component.literal(receipt(interrupted) + " " + session.notice));
                }
                return;
            } else requestBurst(server, saved, session);
        }
        if (next.reachedTicks() % 1_200 == 0) {
            var owner = server.getPlayerList().getPlayer(next.owner());
            if (owner != null) owner.displayClientMessage(Component.literal(receipt(next)), true);
        }
    }

    private static void checkLive(MinecraftServer server, ManualWaitState state, Session session, boolean morningWake) {
        if (session.pendingStop != null) return;
        var owner = server.getPlayerList().getPlayer(state.owner());
        if (owner == null || !state.id().equals(session.id)) {
            pending(server, session, ManualWaitState.Reason.OWNER_UNAVAILABLE, "The owner is no longer available."); return;
        }
        var clock = LivingTimeServer.status(server);
        if (!clock.healthy() || !clock.enabled() || clock.paused() || !state.calendarEpoch().equals(clock.epoch())
                || state.settingsRevision() != clock.settingsRevision()) {
            pending(server, session, ManualWaitState.Reason.CLOCK_CHANGED, "The selected clock changed or paused."); return;
        }
        try {
            if (state.activity().kind() == ManualWaitActivity.Kind.REST && (owner.getFoodData().getFoodLevel() < 18
                    || !owner.level().getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_NATURAL_REGENERATION)
                    || owner.level().getDifficulty() == net.minecraft.world.Difficulty.PEACEFUL)) {
                pending(server, session, ManualWaitState.Reason.RECOVERY_RESOURCES_CHANGED,
                        "Original food regeneration or its required resources changed."); return;
            }
            if (state.activity().kind() == ManualWaitActivity.Kind.REST
                    && Float.compare(owner.getHealth() - session.baseline.health(), session.observedFoodHealing) != 0) {
                pending(server, session, ManualWaitState.Reason.ACTIVITY_CHANGED, "Recovery health changed outside observed native food regeneration."); return;
            }
            var check = NativeWaitSafety.inspect(owner, session.baseline, state.activity(), morningWake);
            if (!check.safe()) pending(server, session, ManualWaitState.Reason.UNSAFE_WORLD, check.message());
        } catch (RuntimeException unavailable) {
            pending(server, session, ManualWaitState.Reason.UNSAFE_WORLD, "A protected native dependency became unavailable.");
        }
    }
    private static void pending(MinecraftServer server, Session session, ManualWaitState.Reason reason, String message) {
        if (session.pendingStop == null) { session.pendingStop = reason; session.notice = message; }
        releaseOwnedSprint(server, session);
    }
    private static boolean verifySprint(MinecraftServer server, Session session) {
        var manager = server.tickRateManager();
        if (!(manager instanceof NativeSprintControl control)) return false;
        NativeSprintLease owned = session.burst;
        if (owned == null) return !manager.isSprinting();
        var observation = owned.inspect(control.hg$sprintGeneration(), control.hg$scheduledSprintTicks(), control.hg$remainingSprintTicks(), manager.isSprinting());
        if (observation == NativeSprintLease.Observation.FINISHED) session.burst = null;
        return observation != NativeSprintLease.Observation.LOST;
    }
    private static void requestBurst(MinecraftServer server, ManualWaitSavedData saved, Session session) {
        var manager = server.tickRateManager();
        if (manager.isSprinting() || !saved.state().running()) return;
        int count = Math.min(BURST_TICKS, saved.state().remainingTicks());
        manager.requestGameToSprint(count);
        var control = (NativeSprintControl) manager;
        session.burst = new NativeSprintLease(control.hg$sprintGeneration(), control.hg$scheduledSprintTicks(), control.hg$remainingSprintTicks());
        control.hg$quietOwnedBurst(session.burst);
    }
    /** Called only by the pinned manager's presentation marker; a fabricated matching counter is insufficient. */
    public static boolean ownsBurstFeedback(MinecraftServer server, NativeSprintLease exactLease) {
        if (server == null || !server.isSameThread() || server.overworld() == null) return false;
        var session = SESSIONS.get(server); var saved = DATA.get(server);
        return exactLease != null && session != null && session.burst == exactLease && saved != null
                && saved.healthy(server.overworld().getSeed()) && saved.state().running() && session.id.equals(saved.state().id());
    }
    /** Observation of Player.tick's exact NOT_POSSIBLE_NOW branch immediately before its original wake call. */
    public static void observedNativeMorningWake(ServerPlayer owner) {
        var server = owner.getServer();
        if (server == null || !server.isSameThread()) return;
        var session = SESSIONS.get(server); var saved = DATA.get(server);
        if (session == null || saved == null || !saved.healthy(server.overworld().getSeed()) || session.pendingStop != null) return;
        var state = saved.state();
        if (!state.running() || state.activity().kind() != ManualWaitActivity.Kind.SLEEP || !state.owner().equals(owner.getUUID())
                || server.overworld().getGameTime() != state.lastGameTime() + 1) return;
        try {
            if (NativeWaitSafety.inspect(owner, session.baseline, state.activity(), false).safe())
                session.nativeMorningWakeTick = server.overworld().getGameTime();
        } catch (RuntimeException unavailable) { /* Post-tick protection interrupts without accepting an unproved wake. */ }
    }
    /** Observation of the original FoodData.heal call; this does not heal, charge resources or finish the request. */
    public static void observedNativeFoodHealing(ServerPlayer owner, float before, float after) {
        var server = owner.getServer();
        if (server == null || !server.isSameThread() || server.overworld() == null
                || !Float.isFinite(before) || !Float.isFinite(after) || after <= before
                || server.getPlayerList().getPlayer(owner.getUUID()) != owner) return;
        var session = SESSIONS.get(server); var saved = DATA.get(server);
        if (session == null || saved == null || !saved.healthy(server.overworld().getSeed())) return;
        var state = saved.state();
        if (state.running() && state.id().equals(session.id) && state.activity().kind() == ManualWaitActivity.Kind.REST && state.owner().equals(owner.getUUID())
                && server.overworld().getGameTime() == state.lastGameTime() + 1)
            session.observedFoodHealing += after - before;
    }
    /** Chained from Player.actuallyHurt's actual health write; a same-tick later heal cannot erase this interruption. */
    public static void observedNativeDamage(ServerPlayer owner, float before, float after) {
        var server = owner.getServer();
        if (server == null || !server.isSameThread() || server.overworld() == null
                || !Float.isFinite(before) || !Float.isFinite(after) || before <= 0 || after < 0 || after >= before
                || server.getPlayerList().getPlayer(owner.getUUID()) != owner) return;
        var session = SESSIONS.get(server); var saved = DATA.get(server);
        if (session == null || saved == null || !saved.healthy(server.overworld().getSeed())) return;
        var state = saved.state();
        if (state.running() && state.id().equals(session.id) && state.owner().equals(owner.getUUID())
                && (state.activity().kind() == ManualWaitActivity.Kind.SLEEP || state.activity().kind() == ManualWaitActivity.Kind.REST))
            pending(server, session, ManualWaitState.Reason.UNSAFE_WORLD, "Actual native damage interrupted the activity.");
    }
    private static void wakeOwnedBed(ServerPlayer owner, ManualWaitState receipt) {
        if (receipt.activity().kind() == ManualWaitActivity.Kind.SLEEP && owner.isSleeping()
                && owner.getSleepingPos().filter(pos -> pos.asLong() == receipt.activity().bedPosition()).isPresent())
            owner.stopSleepInBed(true, true);
    }
    private static void releaseOwnedSprint(MinecraftServer server, Session session) {
        if (session == null || session.burst == null) return;
        var manager = server.tickRateManager();
        var owned = session.burst;
        if (manager instanceof NativeSprintControl control && control.hg$remainingSprintTicks() > 0
                && owned.inspect(control.hg$sprintGeneration(), control.hg$scheduledSprintTicks(), control.hg$remainingSprintTicks(), manager.isSprinting())
                    == NativeSprintLease.Observation.OWNED) manager.stopSprinting();
        session.burst = null;
    }

    public static Snapshot status(MinecraftServer server) {
        requireThread(server); var saved = data(server);
        if (saved == null) return new Snapshot(true, null, "No native wait has been requested. Offline advancement has its own per-world policy.");
        if (!saved.healthy(server.overworld().getSeed())) return new Snapshot(false, null, "The original native wait receipt is unreadable or belongs to another world and remains read-only.");
        return new Snapshot(true, saved.state(), receipt(saved.state()));
    }
    private static String receipt(ManualWaitState state) {
        if (state.activity().kind() != ManualWaitActivity.Kind.WAIT)
            return "Native " + state.activity().kind().name().toLowerCase(java.util.Locale.ROOT) + " "
                    + state.status().name().toLowerCase(java.util.Locale.ROOT) + ": " + state.reachedTicks() + "/" + state.requestedTicks()
                    + " observed ticks within the limit; " + state.reason().name().toLowerCase(java.util.Locale.ROOT) + "."
                    + (state.activity().kind() == ManualWaitActivity.Kind.REST ? " Original food regeneration restored "
                        + state.activity().nativeFoodHealing() + " health." : "");
        return "Native wait " + state.status().name().toLowerCase(java.util.Locale.ROOT) + ": " + state.reachedTicks() + "/"
                + state.requestedTicks() + " observed ticks; " + state.reason().name().toLowerCase(java.util.Locale.ROOT) + ".";
    }
    /** Call during server stopping if available; loading a running receipt also interrupts it without replay. */
    public static void stopping(MinecraftServer server) {
        requireThread(server); var session = SESSIONS.get(server); releaseOwnedSprint(server, session);
        var saved = DATA.get(server);
        if (saved != null && saved.healthy(server.overworld().getSeed()) && saved.state().running()) {
            var state = saved.state(); saved.replace(state, state.interrupt(ManualWaitState.Reason.SERVER_STOPPED));
        }
        SESSIONS.remove(server);
    }
    public static void stop(MinecraftServer server) { SESSIONS.remove(server); DATA.remove(server); }
    private static ManualWaitSavedData data(MinecraftServer server) {
        if (DATA.containsKey(server)) return DATA.get(server);
        var level = server.overworld();
        var saved = level.getDataStorage().get(new SavedData.Factory<>(ManualWaitSavedData::unreadableFile, ManualWaitSavedData::load, null), ManualWaitSavedData.NAME);
        if (saved == null && !Files.notExists(server.getWorldPath(LevelResource.ROOT).resolve("data").resolve(ManualWaitSavedData.NAME + ".dat")))
            saved = ManualWaitSavedData.unreadableFile();
        if (saved != null && saved.healthy(level.getSeed()) && saved.state().running()) {
            var prior = saved.state(); saved.replace(prior, prior.interrupt(ManualWaitState.Reason.SERVER_RESTART));
        }
        DATA.put(server, saved); return saved;
    }
    private static Result rejected(MinecraftServer server, String code, String message) {
        return new Result(false, code, message, status(server));
    }
    private static void requireThread(MinecraftServer server) {
        if (server == null || !server.isSameThread() || server.overworld() == null)
            throw new IllegalStateException("Native waits require the owning server thread and overworld");
    }
}
