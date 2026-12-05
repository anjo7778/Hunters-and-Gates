package com.huntersandgates.monster.trial;

import com.huntersandgates.integration.NativeGatePreparation;
import com.huntersandgates.mixin.AdaptiveTrialGateAccess;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.solocraft.dungeon.DatapackDungeonGateHandler;
import net.solocraft.dungeon.ProceduralDungeonRank;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;
import net.solocraft.dungeon.runtime.DungeonLevelHelper;
import net.solocraft.dungeon.runtime.DungeonRuntimeGenerator;
import net.solocraft.dungeon.runtime.layout.DungeonLayoutTopology;
import net.solocraft.entity.DatapackGateEntity;
import net.solocraft.util.UrgentQuestManager;

/**
 * Admission around the original native gate queue and generator. Scale, native
 * fees, placement, spawn, combat, completion, return and pruning stay native.
 * Pending consent is bounded and ephemeral; the original Instance alone owns
 * the frozen admitted record.
 */
public final class AdaptiveTrialRuntime {
    private static final Map<MinecraftServer, State> STATES = new IdentityHashMap<>();
    private static final ThreadLocal<Generation> GENERATING = new ThreadLocal<>();
    private static final StackWalker CALLER = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);
    private static final long PREPARATION_TICKS = 20;
    public static final String NPC_HELPERS_BLOCKED = "Adaptive Practice v1 admits consenting players only; native NPC helper reservations are unavailable for this trial";

    private record Observation(DatapackGateEntity gate, ServerPlayer actor, AdaptiveTrialConsents.Offer offer,
                               Map<UUID, ServerPlayer> sessions, Map<UUID, String> parties, long lastConsent) {}
    private record Preparation(Observation observed, long started) {}
    private static final class State {
        final AdaptiveTrialConsents consents = new AdaptiveTrialConsents();
        final Map<UUID, Observation> observations = new HashMap<>();
        final Map<UUID, Preparation> preparations = new HashMap<>();
        void revoke(UUID gate) { consents.revoke(gate); observations.remove(gate); preparations.remove(gate); }
    }
    private static final class Generation {
        final DatapackGateEntity gate;
        final ServerLevel destination;
        final BlockPos origin;
        final long seed;
        final List<ServerPlayer> entrants;
        final AdaptiveTrialConsents.Offer offer;
        boolean entered;
        DungeonInstanceSavedData.Instance created;
        Generation(DatapackGateEntity gate, ServerLevel destination, BlockPos origin, long seed,
                   List<ServerPlayer> entrants, AdaptiveTrialConsents.Offer offer) {
            this.gate = gate; this.destination = destination; this.origin = origin.immutable(); this.seed = seed;
            this.entrants = List.copyOf(entrants); this.offer = offer;
        }
    }

    /** Unconstructible outside this owner, exact-instance bound, consumed once at the real creation return. */
    public static final class CreationPermit {
        private final Generation generation;
        private final DungeonInstanceSavedData.Instance instance;
        private final AdaptiveTrialAdmission admission;
        private boolean used;
        private CreationPermit(Generation generation, DungeonInstanceSavedData.Instance instance, AdaptiveTrialAdmission admission) {
            this.generation = generation; this.instance = instance; this.admission = admission;
        }
        public AdaptiveTrialSlot claim(DungeonInstanceSavedData.Instance actual) {
            if (used || GENERATING.get() != generation || actual != instance || !generation.entered
                    || generation.created != null || !generation.destination.getServer().isSameThread())
                throw new IllegalStateException("No exact original native trial creation permission");
            used = true; return AdaptiveTrialSlot.created(admission);
        }
    }

    public static boolean isTrial(ResourceLocation dungeon) { return AdaptiveTrialProfile.DUNGEON.equals(dungeon); }
    public static boolean isTrial(DungeonInstanceSavedData.Instance instance) { return instance != null && isTrial(instance.dungeonId()); }
    public static boolean isTrial(DatapackGateEntity gate) {
        return gate != null && DatapackDungeonGateHandler.binding(gate).filter(AdaptiveTrialRuntime::isTrial).isPresent();
    }
    public static Optional<DungeonInstanceSavedData.Instance> boundInstance(Entity entity) {
        if (entity == null || !(entity.level() instanceof ServerLevel level)) return Optional.empty();
        String raw = entity.getPersistentData().getString("slr_dungeon_instance");
        if (raw.length() != 36) return Optional.empty();
        try {
            var id = UUID.fromString(raw);
            return id.toString().equals(raw) ? DungeonInstanceSavedData.get(level).getInstance(id) : Optional.empty();
        } catch (IllegalArgumentException invalid) { return Optional.empty(); }
    }
    public static boolean isTrial(Entity entity) { return boundInstance(entity).filter(AdaptiveTrialRuntime::isTrial).isPresent(); }

    public static String rules() {
        return "Adaptive Practice v1: 1–4 consenting players; original highest admitted level, rounded and capped at 1–1000; "
                + "two native Vindicators then one Vindicator champion. Frozen once on entry. No progression, loot, currency, "
                + "skill, or campaign rewards. Original entry fees, combat costs, injuries and death still apply. "
                + "NPC helper parties are unavailable. The D label routes the native dimension; it is not this trial's strength.";
    }

    /** Called by the actual registered command or native reader interaction, for this canonical player only. */
    public static String inspect(ServerPlayer player) {
        if (!canonical(player)) return "A current original player session is required";
        var inside = boundInstance(player).filter(AdaptiveTrialRuntime::isTrial).orElse(null);
        if (inside != null) {
            String blocker = instanceBlocker(player.serverLevel(), inside);
            var admission = (Object) inside instanceof AdaptiveTrialCarrier carrier ? carrier.hg$adaptiveTrial().admission() : null;
            return rules() + "\n" + (blocker.isEmpty() ? "Native instance " + inside.id() + ": frozen level "
                    + admission.effectiveLevel() + ", admitted players " + admission.members().size() + ", completed "
                    + inside.completed() + "." : blocker);
        }
        var gate = nearbyGate(player);
        if (gate == null) return "Stand within ten blocks of a manually selected Adaptive Practice v1 gate";
        return inspect(player, gate);
    }
    public static String inspect(ServerPlayer player, DatapackGateEntity gate) {
        String context = gateContext(player, gate); if (!context.isEmpty()) return rejectPending(gate, context);
        String profile = pendingProfileBlocker(player.serverLevel(), gate); if (!profile.isEmpty()) return rules() + "\n" + profile;
        if (DatapackDungeonGateHandler.isGenerated(gate)) {
            var destination = destination(player.getServer());
            var instance = destination == null ? null : AdaptiveTrialGateAccess.hg$boundInstance(gate, destination).orElse(null);
            String blocker = instanceBlocker(destination, instance);
            return rules() + "\nGate " + gate.getUUID() + ": " + (blocker.isEmpty()
                    ? "frozen native level " + instance.effectiveLevel() + "; original admitted roster only." : blocker);
        }
        try {
            var party = AdaptiveTrialGateAccess.hg$nearbyPartyMembers(gate, player);
            String ready = rosterBlocker(gate, party); if (!ready.isEmpty()) return rules() + "\n" + rejectPending(gate, ready);
            observePending(gate, party);
            var offer = offer(gate, party);
            return rules() + "\nGate " + gate.getUUID() + ": current native level "
                    + AdaptiveTrialAdmission.expectedNativeLevel(offer.members()) + ", players " + offer.members().size()
                    + ". Each player must use /huntertrial consent; then interact with this gate within 200 native ticks.";
        } catch (RuntimeException invalid) { return "The original native practice roster could not be verified"; }
    }

    public static String consent(ServerPlayer player) {
        if (!canonical(player)) return "A current original player session is required";
        var gate = nearbyGate(player); String context = gateContext(player, gate);
        if (!context.isEmpty()) return rejectPending(gate, context);
        if (DatapackDungeonGateHandler.isGenerated(gate)) return "This native instance already has a frozen roster; inspect it for reentry";
        if (gate.getPersistentData().getBoolean("slr_datapack_gate_generating")) return "The native gate is already preparing entry";
        String profile = pendingProfileBlocker(player.serverLevel(), gate); if (!profile.isEmpty()) return profile;
        tick(player.getServer());
        var party = AdaptiveTrialGateAccess.hg$nearbyPartyMembers(gate, player);
        String ready = rosterBlocker(gate, party); if (!ready.isEmpty()) return rejectPending(gate, ready);
        observePending(gate, party);
        var state = STATES.computeIfAbsent(player.getServer(), ignored -> new State());
        var offer = offer(gate, party); long now = player.getServer().overworld().getGameTime();
        String blocked = state.consents.consent(offer, player.getUUID(), player, now);
        if (!blocked.isEmpty()) return blocked;
        state.observations.put(gate.getUUID(), new Observation(gate, player, offer, sessions(party), parties(party), now));
        return "Consented only your current player session to gate " + gate.getUUID() + ", native level "
                + AdaptiveTrialAdmission.expectedNativeLevel(offer.members()) + ", " + offer.members().size()
                + " players. Consent expires after 200 native ticks and any observed roster, level, session, or rule change.\n" + rules();
    }

    /** Injected immediately before the original guild entry permission/payment call. */
    public static String beforeNativeEntry(ServerPlayer player, DatapackGateEntity gate) {
        if (!isTrial(gate)) return "";
        if (!boundary(DatapackDungeonGateHandler.class, "enter")) return "Only the original native gate entry can admit this practice";
        return entryBlocker(player, gate, true);
    }

    /** A read-only recheck before optional Society reservations or permit payment; it cannot create a native admission. */
    public static String beforeNativeReservation(ServerPlayer player, Entity rawGate, List<?> helpers) {
        if (!(rawGate instanceof DatapackGateEntity gate) || !isTrial(gate)) return "";
        if (helpers == null || !helpers.isEmpty()) return rejectPending(gate, NPC_HELPERS_BLOCKED);
        return entryBlocker(player, gate, false);
    }

    private static String entryBlocker(ServerPlayer player, DatapackGateEntity gate, boolean preparing) {
        String context = gateContext(player, gate); if (!context.isEmpty()) return rejectPending(gate, context);
        String profile = pendingProfileBlocker(player.serverLevel(), gate); if (!profile.isEmpty()) return profile;
        var party = AdaptiveTrialGateAccess.hg$nearbyPartyMembers(gate, player);
        String roster = rosterBlocker(gate, party); if (!roster.isEmpty()) return rejectPending(gate, roster);
        observePending(gate, party);
        if (DatapackDungeonGateHandler.isGenerated(gate)) {
            var destination = destination(player.getServer());
            var instance = destination == null ? null : AdaptiveTrialGateAccess.hg$boundInstance(gate, destination).orElse(null);
            String blocker = instanceBlocker(destination, instance); if (!blocker.isEmpty()) return blocker;
            var admission = ((AdaptiveTrialCarrier) (Object) instance).hg$adaptiveTrial().admission();
            return admission.gate().equals(gate.getUUID()) && party.stream().allMatch(p -> admission.admits(p.getUUID()))
                    ? "" : "Only this native gate's frozen admitted roster may reenter";
        }
        if (gate.getPersistentData().getBoolean("slr_datapack_gate_generating")) return "The native gate is already preparing entry";
        tick(player.getServer()); var state = STATES.get(player.getServer());
        if (state == null) return "Every current native participant must first use /huntertrial consent";
        var offer = offer(gate, party); long now = player.getServer().overworld().getGameTime();
        String blocker = state.consents.blocker(offer, sessions(party), now);
        if (!blocker.isEmpty()) return blocker;
        if (preparing) {
            var observed = new Observation(gate, player, offer, sessions(party), parties(party), now);
            state.preparations.put(gate.getUUID(), new Preparation(observed, now));
        }
        return "";
    }

    /** Runs only around the native delayed callback's unchanged original generator invocation. */
    public static DungeonRuntimeGenerator.GenerationResult nativeGeneration(DatapackGateEntity gate, ServerLevel destination,
            ResourceLocation dungeon, BlockPos origin, long seed, Collection<ServerPlayer> entrants, Integer forced,
            Supplier<DungeonRuntimeGenerator.GenerationResult> original) {
        if (!isTrial(dungeon)) return original.get();
        if (destination == null || !destination.getServer().isSameThread()
                || !boundary(DatapackDungeonGateHandler.class, "lambda$teleportEntrants$3") || GENERATING.get() != null)
            return failure("Only the exact original delayed gate entry can generate this trial");
        var state = STATES.get(destination.getServer());
        var preparation = state == null || gate == null ? null : state.preparations.get(gate.getUUID());
        String blocked = delayedBlocker(preparation, gate, destination, entrants, forced);
        if (blocked.isEmpty() && seed != (gate.getUUID().getMostSignificantBits()
                ^ gate.getUUID().getLeastSignificantBits() ^ destination.getSeed())) blocked = "The original native gate seed changed";
        if (blocked.isEmpty()) blocked = AdaptiveTrialProfile.blocker(destination);
        if (!blocked.isEmpty()) {
            if (state != null && gate != null) state.revoke(gate.getUUID());
            return failure(blocked);
        }
        var list = List.copyOf(entrants); var offer = preparation.observed().offer();
        if (!state.consents.consume(offer, sessions(list), destination.getServer().overworld().getGameTime())) {
            state.revoke(gate.getUUID()); return failure("The exact participant consents expired or changed before native generation");
        }
        var generation = new Generation(gate, destination, origin, seed, list, offer); GENERATING.set(generation);
        try {
            var result = original.get();
            if (result.success() && (generation.created == null || !generation.created.id().equals(result.instanceId())
                    || ((AdaptiveTrialCarrier) (Object) generation.created).hg$adaptiveTrial().admission() == null))
                return failure("The original generator did not preserve its exact frozen admission");
            return result;
        } finally { GENERATING.remove(); state.revoke(gate.getUUID()); }
    }

    /** A direct generator call, forced level, nested generation, or alternate topology cannot manufacture consent. */
    public static String generatorBlocker(ServerLevel level, ResourceLocation dungeon, BlockPos origin, long seed,
                                           Collection<ServerPlayer> entrants, Integer forced, DungeonLayoutTopology topology) {
        if (!isTrial(dungeon)) return "";
        var generation = GENERATING.get();
        if (generation == null || generation.entered || forced != null || topology != null || level != generation.destination
                || !generation.origin.equals(origin) || seed != generation.seed || entrants == null
                || !sameEntrants(generation.entrants, entrants) || !level.getServer().isSameThread())
            return "This trial requires the exact original gate generation admission";
        generation.entered = true; return "";
    }

    /** Observe the exact original create result before the generator adds any participant or places any block. */
    public static DungeonInstanceSavedData.MutationResult<DungeonInstanceSavedData.Instance> created(
            DungeonInstanceSavedData owner, ResourceLocation dungeon, ResourceKey<Level> dimension, long seed, int level, long created,
            DungeonInstanceSavedData.MutationResult<DungeonInstanceSavedData.Instance> original) {
        if (!isTrial(dungeon) || !original.success() || original.value() == null) return original;
        var generation = GENERATING.get(); var instance = original.value();
        if (!boundary(DungeonRuntimeGenerator.class, "generate") || generation == null || !generation.entered
                || generation.created != null || owner != DungeonInstanceSavedData.get(generation.destination)
                || owner.getInstance(instance.id()).orElse(null) != instance)
            return new DungeonInstanceSavedData.MutationResult<>(false, "No original native trial creation admission", null);
        try {
            if (!generation.destination.dimension().equals(dimension) || seed != generation.seed
                    || created != generation.destination.getGameTime() || !instance.participants().isEmpty())
                throw new IllegalArgumentException("Native trial creation context changed");
            var admission = new AdaptiveTrialAdmission(instance.id(), generation.gate.getUUID(), seed, created,
                    level, AdaptiveTrialProfile.SHA256, generation.offer.members());
            if (!AdaptiveTrialSlot.matches(admission, identity(instance)))
                throw new IllegalArgumentException("Native trial creation returned a foreign instance");
            ((AdaptiveTrialCarrier) (Object) instance).hg$freezeAdaptiveTrial(new CreationPermit(generation, instance, admission));
            generation.created = instance; return original;
        } catch (RuntimeException invalid) {
            // The actual native create just made this empty Instance. Use the
            // same owner removal as native pre-placement failures; no old or
            // already placed identity is ever replaced by this adapter.
            if (owner.getInstance(instance.id()).orElse(null) == instance && instance.participants().isEmpty()
                    && instance.rooms().isEmpty() && instance.encounters().isEmpty()) owner.remove(instance.id());
            return new DungeonInstanceSavedData.MutationResult<>(false, "The original trial admission could not be frozen", null);
        }
    }

    public static String instanceBlocker(ServerLevel level, DungeonInstanceSavedData.Instance instance) {
        if (level == null || !level.getServer().isSameThread() || !isTrial(instance)
                || !AdaptiveTrialProfile.DIMENSION.equals(level.dimension().location())
                || DungeonInstanceSavedData.get(level).getInstance(instance.id()).orElse(null) != instance
                || instance.createdGameTime() > level.getGameTime() || !((Object) instance instanceof AdaptiveTrialCarrier carrier))
            return "The exact original native trial instance is unavailable";
        var admission = carrier.hg$adaptiveTrial().admission();
        if (carrier.hg$adaptiveTrial().quarantined() || !AdaptiveTrialSlot.matches(admission, identity(instance))
                || !AdaptiveTrialProfile.SHA256.equals(admission.profileSha256()))
            return "The original native trial receipt is missing, changed, or quarantined";
        return AdaptiveTrialProfile.blocker(level);
    }

    public static String reentryBlocker(ServerLevel level, DatapackGateEntity gate,
                                       DungeonInstanceSavedData.Instance instance, ServerPlayer player) {
        if (!isTrial(instance) && !isTrial(gate)) return "";
        String blocker = instanceBlocker(level, instance); if (!blocker.isEmpty()) return blocker;
        var admission = ((AdaptiveTrialCarrier) (Object) instance).hg$adaptiveTrial().admission();
        return canonical(player) && isTrial(gate) && admission.gate().equals(gate.getUUID()) && admission.admits(player.getUUID())
                ? "" : "This player is outside the original frozen native trial roster";
    }

    /** Recheck the original callback's actual prepared subset before it changes return portals or any participant. */
    public static String beforeNativeArrival(ServerLevel level, DatapackGateEntity gate,
                                              DungeonInstanceSavedData.Instance instance, List<ServerPlayer> entrants) {
        if (!isTrial(instance) && !isTrial(gate)) return "";
        String blocker = instanceBlocker(level, instance); if (!blocker.isEmpty()) return blocker;
        if (gate == null || !DatapackDungeonGateHandler.isGenerated(gate)
                || !gate.getPersistentData().getBoolean("slr_datapack_gate_generating")
                || AdaptiveTrialGateAccess.hg$boundInstance(gate, level).orElse(null) != instance)
            return "The exact native gate no longer owns this trial instance";
        String roster = rosterBlocker(gate, entrants); if (!roster.isEmpty()) return roster;
        for (var player : entrants) {
            String context = gateContext(player, gate); if (!context.isEmpty()) return context;
            String member = reentryBlocker(level, gate, instance, player); if (!member.isEmpty()) return member;
        }
        return "";
    }

    /** Observe changes while consent is pending; an observed invalidity cannot revive after values return. */
    public static void tick(MinecraftServer server) {
        if (server == null || !server.isSameThread()) return;
        var state = STATES.get(server); if (state == null) return;
        long now = server.overworld().getGameTime();
        for (var observation : List.copyOf(state.observations.values())) {
            var gate = observation.gate(); var preparation = state.preparations.get(gate.getUUID());
            boolean preparing = preparation != null && gate.getPersistentData().getBoolean("slr_datapack_gate_generating");
            if (now < observation.lastConsent() || now - observation.lastConsent() > AdaptiveTrialConsents.CONSENT_TICKS
                    || !gateContext(observation.actor(), gate).isEmpty() || DatapackDungeonGateHandler.isGenerated(gate)) {
                state.revoke(gate.getUUID()); continue;
            }
            if (preparing) {
                if (!delayedRosterBlocker(preparation, gate, new ArrayList<>(preparation.observed().sessions().values()), now).isEmpty())
                    state.revoke(gate.getUUID());
            } else {
                var current = AdaptiveTrialGateAccess.hg$nearbyPartyMembers(gate, observation.actor());
                if (!rosterBlocker(gate, current).isEmpty() || !observation.parties().equals(parties(current))
                        || !observation.offer().equals(offer(gate, current)) || !sameSessions(observation.sessions(), sessions(current)))
                    state.revoke(gate.getUUID());
            }
        }
        state.preparations.values().removeIf(p -> now < p.started() || now - p.started() > PREPARATION_TICKS);
    }
    public static void invalidate(MinecraftServer server) { if (server != null && server.isSameThread()) STATES.remove(server); }

    private static String delayedBlocker(Preparation preparation, DatapackGateEntity gate, ServerLevel destination,
                                         Collection<ServerPlayer> entrants, Integer forced) {
        if (preparation == null || gate == null || forced != null || !AdaptiveTrialProfile.DIMENSION.equals(destination.dimension().location())
                || gate.getServer() != destination.getServer() || !gate.getPersistentData().getBoolean("slr_datapack_gate_generating")
                || DatapackDungeonGateHandler.isGenerated(gate)) return "The original delayed gate admission is unavailable";
        return delayedRosterBlocker(preparation, gate, entrants, destination.getServer().overworld().getGameTime());
    }
    private static String delayedRosterBlocker(Preparation preparation, DatapackGateEntity gate,
                                               Collection<ServerPlayer> entrants, long now) {
        var observed = preparation.observed();
        if (gate != observed.gate() || now < preparation.started() || now - preparation.started() > PREPARATION_TICKS
                || entrants == null || !gateContext(observed.actor(), gate).isEmpty()) return "The original delayed gate context changed";
        var list = List.copyOf(entrants);
        String ready = rosterBlocker(gate, list); if (!ready.isEmpty()) return ready;
        if (!sameSessions(observed.sessions(), sessions(list)) || !observed.parties().equals(parties(list))
                || !observed.offer().equals(offer(gate, list)) || list.stream().anyMatch(p -> !NativeGatePreparation.retainsPreparedState(p)))
            return "The actual prepared native roster, level, session, or party changed";
        // Prepared partners are already dungeon-bound and therefore omitted
        // by this original native query. Any other returned partner is a new
        // unprepared party member and requires an entirely fresh admission.
        var newlyNearby = AdaptiveTrialGateAccess.hg$nearbyPartyMembers(gate, observed.actor());
        return newlyNearby.size() == 1 && newlyNearby.getFirst() == observed.actor()
                ? "" : "The native party gained an unprepared participant before generation";
    }

    private static String gateContext(ServerPlayer player, DatapackGateEntity gate) {
        if (!canonical(player) || gate == null || !(gate.level() instanceof ServerLevel source) || gate.isRemoved()
                || source.getEntity(gate.getUUID()) != gate || player.serverLevel() != source || player.distanceToSqr(gate) > 100
                || !isTrial(gate) || !DatapackDungeonGateHandler.isManual(gate)
                || DatapackDungeonGateHandler.rank(gate).filter(rank -> rank == ProceduralDungeonRank.D).isEmpty())
            return "Use the actual nearby, manually selected Adaptive Practice v1 gate";
        return "";
    }
    private static String rosterBlocker(DatapackGateEntity gate, List<ServerPlayer> party) {
        if (party == null || party.isEmpty() || party.size() > AdaptiveTrialAdmission.MAX_PARTICIPANTS)
            return "This practice supports one to four individually consenting native players";
        var ids = new java.util.HashSet<UUID>();
        for (var player : party) {
            if (!canonical(player) || player.level() != gate.level() || player.distanceToSqr(gate) > 100 || !ids.add(player.getUUID()))
                return "A current native participant is unavailable or outside the original gate radius";
            if (UrgentQuestManager.hasActiveQuest(player)) return "Finish active native urgent quests before entering this practice";
        }
        return "";
    }
    private static boolean canonical(ServerPlayer player) {
        return player != null && player.getServer() != null && player.getServer().isSameThread()
                && player.getServer().getPlayerList().getPlayer(player.getUUID()) == player
                && player.isAlive() && !player.isRemoved() && !player.hasDisconnected() && !player.isSpectator();
    }
    private static AdaptiveTrialConsents.Offer offer(DatapackGateEntity gate, List<ServerPlayer> party) {
        return new AdaptiveTrialConsents.Offer(gate.getUUID(), AdaptiveTrialProfile.SHA256,
                AdaptiveTrialAdmission.sortedMembers(party.stream()
                        .map(p -> new AdaptiveTrialAdmission.Member(p.getUUID(), DungeonLevelHelper.playerLevel(p))).toList()));
    }
    private static Map<UUID, ServerPlayer> sessions(List<ServerPlayer> players) {
        var result = new HashMap<UUID, ServerPlayer>(); players.forEach(player -> result.put(player.getUUID(), player)); return Map.copyOf(result);
    }
    private static boolean sameSessions(Map<UUID, ServerPlayer> expected, Map<UUID, ServerPlayer> actual) {
        return expected.keySet().equals(actual.keySet()) && expected.entrySet().stream().allMatch(e -> actual.get(e.getKey()) == e.getValue());
    }
    private static boolean sameEntrants(List<ServerPlayer> expected, Collection<ServerPlayer> actual) {
        if (expected.size() != actual.size()) return false;
        var iterator = actual.iterator();
        for (var player : expected) if (iterator.next() != player) return false;
        return true;
    }
    private static String pendingProfileBlocker(ServerLevel level, DatapackGateEntity gate) {
        String blocker = AdaptiveTrialProfile.blocker(level);
        if (!blocker.isEmpty()) rejectPending(gate, blocker);
        return blocker;
    }
    /** The command preview and pre-payment checks also observe changes; A -> invalid -> A cannot revive an old offer. */
    private static void observePending(DatapackGateEntity gate, List<ServerPlayer> current) {
        var state = STATES.get(gate.getServer());
        var observed = state == null ? null : state.observations.get(gate.getUUID());
        if (observed != null && (!observed.offer().equals(offer(gate, current))
                || !observed.parties().equals(parties(current)) || !sameSessions(observed.sessions(), sessions(current))))
            state.revoke(gate.getUUID());
    }
    private static String rejectPending(DatapackGateEntity gate, String reason) {
        if (gate != null && gate.getServer() != null && gate.getServer().isSameThread()) {
            var state = STATES.get(gate.getServer()); if (state != null) state.revoke(gate.getUUID());
        }
        return reason;
    }
    private static Map<UUID, String> parties(List<ServerPlayer> players) {
        var result = new HashMap<UUID, String>(); players.forEach(p -> result.put(p.getUUID(), AdaptiveTrialGateAccess.hg$partyOf(p))); return Map.copyOf(result);
    }
    private static DatapackGateEntity nearbyGate(ServerPlayer player) {
        return player.serverLevel().getEntitiesOfClass(DatapackGateEntity.class, player.getBoundingBox().inflate(10),
                gate -> isTrial(gate) && DatapackDungeonGateHandler.isManual(gate) && player.distanceToSqr(gate) <= 100)
                .stream().min(java.util.Comparator.comparingDouble(player::distanceToSqr)).orElse(null);
    }
    private static ServerLevel destination(MinecraftServer server) {
        return server == null ? null : server.getLevel(ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,
                AdaptiveTrialProfile.DIMENSION));
    }
    private static AdaptiveTrialSlot.NativeIdentity identity(DungeonInstanceSavedData.Instance instance) {
        return new AdaptiveTrialSlot.NativeIdentity(instance.id(), instance.dungeonId().toString(), instance.dimension().location().toString(),
                instance.seed(), instance.createdGameTime(), instance.effectiveLevel(), instance.participants());
    }
    private static boolean boundary(Class<?> owner, String method) {
        return CALLER.walk(frames -> frames.limit(24).anyMatch(frame -> frame.getDeclaringClass() == owner && frame.getMethodName().equals(method)));
    }
    private static DungeonRuntimeGenerator.GenerationResult failure(String reason) {
        return new DungeonRuntimeGenerator.GenerationResult(false, DungeonRuntimeGenerator.GenerationFailure.INVALID_ARGUMENT,
                reason, null, null, null, null, 0, 0, 0, 0);
    }
    private AdaptiveTrialRuntime() {}
}
