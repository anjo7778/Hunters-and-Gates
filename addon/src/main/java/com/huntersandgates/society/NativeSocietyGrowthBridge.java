package com.huntersandgates.society;

import com.huntersandgates.society.NpcGrowthProfile.HumanRank;
import com.huntersandgates.society.generation.SocietyGenerationCarrier;
import com.huntersandgates.society.generation.SocietyGenerationPlan;
import com.huntersandgates.society.generation.SocietyGenerationSettings;
import com.huntersandgates.evolution.EvolutionPolicyServer;
import com.mojang.logging.LogUtils;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.guild.NpcGuildBootstrap;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import net.solocraft.entity.HunterEntity;
import net.solocraft.guild.GuildSavedData;
import org.slf4j.Logger;

/**
 * Optional adapter for the hash-pinned Hunter Society binary. Native society
 * owns XP, personalities, equipment, combat AI, guilds and activity scheduling.
 * This class only extends the rank/ceiling rules of existing character records.
 */
public final class NativeSocietyGrowthBridge {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int PROFILES_PER_TICK = 32;
    private static List<UUID> pendingProfiles = List.of();
    private static int cursor;
    private static long nextSweep;
    private static final ArrayDeque<UUID> registrations = new ArrayDeque<>();
    private static final HashSet<UUID> queuedRegistrations = new HashSet<>();
    // Only the synchronous original award for an unadopted completed quest.
    // The generic return hook must not treat that source as migration admission.
    private static final java.util.Set<SocietyHunterProfile> systemNativeAwards =
            java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());

    private NativeSocietyGrowthBridge() {}

    private static NativeGrowthCarrier carrier(SocietyHunterProfile profile) {
        return (NativeGrowthCarrier) (Object) profile;
    }

    private static boolean onServerThread() {
        var server = ServerLifecycleHooks.getCurrentServer();
        return server != null && server.isSameThread();
    }

    /** Native factories may finish assigning canonical fields after registration. */
    public static void noteRegistered(SocietyHunterProfile profile) {
        if (profile == null || profile.hunterId == null || !onServerThread()) return;
        var carrier = carrier(profile);
        if (carrier.hg$getGrowth() == null && carrier.hg$getQuarantinedGrowth() == null
                && queuedRegistrations.add(profile.hunterId)) registrations.addLast(profile.hunterId);
    }

    /** Replacing an incarnation of the same native record cannot reroll its extension. */
    public static void preserveIdentity(SocietyHunterProfile existing, SocietyHunterProfile incoming) {
        if (!onServerThread() || existing == null || incoming == null
                || !existing.hunterId.equals(incoming.hunterId)) return;
        var source = carrier(existing);
        var target = carrier(incoming);
        if (source.hg$getGrowth() != null || source.hg$getQuarantinedGrowth() != null) {
            target.hg$setGrowth(source.hg$getGrowth());
            target.hg$setQuarantinedGrowth(source.hg$getQuarantinedGrowth() == null
                    ? null : source.hg$getQuarantinedGrowth().copy());
            restoreContinuation(incoming, source.hg$getGrowth());
        }
    }

    /** Called by the bounded reconciliation pass after native initialization. */
    public static void enroll(SocietyHunterProfile profile) {
        if (profile == null || !onServerThread()) return;
        var server = ServerLifecycleHooks.getCurrentServer();
        if (!NpcGuildBootstrap.isComplete(server)
                || !HunterSocietySavedData.get(server.overworld()).isWorldAgeInitialized()) return;
        var carrier = carrier(profile);
        if (carrier.hg$getGrowth() != null || carrier.hg$getQuarantinedGrowth() != null) return;
        try {
            HunterProgressionRules.ensureAwakeningPowerModel(profile);
            HumanRank start = HumanRank.valueOf(profile.rank.toUpperCase(Locale.ROOT));
            if (start.ordinal() > HumanRank.S.ordinal()) throw new IllegalArgumentException("Unsupported native rank");
            // Existing exceptional canonical hunters retain their real strength.
            // These provisional extension bands never change native rank strings.
            if (start == HumanRank.S) {
                if (profile.awakeningPower >= 240_000) start = HumanRank.X;
                else if (profile.awakeningPower >= 90_000) start = HumanRank.EX;
                else if (profile.awakeningPower >= 34_000) start = HumanRank.SSS;
                else if (profile.awakeningPower >= 13_000) start = HumanRank.SS;
            }
            carrier.hg$setGrowth(NativeGrowthState.enroll(profile.hunterId, start,
                    profile.awakeningPower, profile.powerCeiling, profile.potential,
                    profile.trainingSessions, profile.raids, profile.wins, Math.max(0, profile.createdCycle)));
            NativePowerStorage.bindPending(profile);
        } catch (RuntimeException invalid) {
            var marker = new CompoundTag();
            marker.putInt("schema", -1);
            marker.putString("reason", "invalid_native_baseline");
            quarantine(profile, marker, invalid);
        }
    }

    public static void writeProfile(SocietyHunterProfile profile, CompoundTag saved) {
        var carrier = carrier(profile);
        if (carrier.hg$getQuarantinedGrowth() != null) {
            saved.put(NativeGrowthCodec.TAG_KEY, carrier.hg$getQuarantinedGrowth().copy());
        } else if (carrier.hg$getGrowth() != null) {
            saved.put(NativeGrowthCodec.TAG_KEY, NativeGrowthCodec.write(carrier.hg$getGrowth()));
        }
        // Unregistered previews do not gain hidden profiles merely by saving.
    }

    public static void readProfile(SocietyHunterProfile profile, CompoundTag saved) {
        Tag encoded = saved.get(NativeGrowthCodec.TAG_KEY);
        if (encoded == null) {
            // Native population migrations and canonical initialization may still
            // change this baseline. The post-tick pass enrolls it after they finish.
            return;
        }
        try {
            if (!(encoded instanceof CompoundTag tag)) throw new IllegalArgumentException("Growth is not a compound");
            var state = NativeGrowthCodec.read(tag);
            if (!state.hunterId().equals(profile.hunterId)) throw new IllegalArgumentException("Growth identity mismatch");
            carrier(profile).hg$setGrowth(state);
            carrier(profile).hg$setQuarantinedGrowth(null);
            restoreContinuation(profile, state);
            if (onServerThread()) HunterProgressionRules.recalculatePower(profile);
        } catch (RuntimeException invalid) {
            // Native SavedData catches load exceptions and can recreate the
            // entire society. Never let one extension record trigger that path.
            quarantine(profile, encoded, invalid);
        }
    }

    private static void quarantine(SocietyHunterProfile profile, Tag encoded, RuntimeException reason) {
        var carrier = carrier(profile);
        carrier.hg$setGrowth(null);
        carrier.hg$setQuarantinedGrowth(encoded.copy());
        LOGGER.error("Hunters & Gates disabled growth for native hunter {}: {}. Preserving its saved extension.",
                profile.hunterId, reason.getMessage());
    }

    /** Observes committed native counters; never calls awardXp or changes its XP. */
    public static void onNativeAward(SocietyHunterProfile profile, long rawAmount) {
        if (profile == null || rawAmount <= 0 || !onServerThread() || systemNativeAwards.contains(profile)) return;
        // Only query the native save before observation when a growth extension
        // exists. Native bootstrap previews otherwise retain the old behavior.
        var server = ServerLifecycleHooks.getCurrentServer();
        var owner = carrier(profile).hg$getGrowth() == null || server.overworld() == null
                ? null : HunterSocietySavedData.get(server.overworld());
        if (observe(profile, owner)) {
            HunterProgressionRules.recalculatePower(profile);
            if (server.overworld() == null) return;
            if (owner == null) owner = HunterSocietySavedData.get(server.overworld());
            if (owner.getHunterProfile(profile.hunterId) == profile) owner.setDirty();
        }
    }

    /**
     * Replaces only an explicitly migrated actor's native award transaction.
     * Cancelling the original method prevents both its level-100 truncation and
     * a second award into the compatibility XP field. Unmigrated actors return
     * empty and execute the unchanged native method.
     */
    public static OptionalInt replaceNativeAward(SocietyHunterProfile profile, long rawAmount) {
        if (profile == null || !onServerThread()) return OptionalInt.empty();
        var state = carrier(profile).hg$getGrowth();
        if (state == null || state.evolution() == null) return OptionalInt.empty();
        var server = ServerLifecycleHooks.getCurrentServer();
        if (server.overworld() == null || rawAmount <= 0) return OptionalInt.of(0);
        var owner = HunterSocietySavedData.get(server.overworld());
        if (owner.getHunterProfile(profile.hunterId) != profile) return OptionalInt.of(0);
        try {
            boolean active = evolutionGrowthActive(server, profile);
            boolean talentsActive = EvolutionPolicyServer.npcTalentsEnabled(server);
            var lesson = com.huntersandgates.society.life.NativeLessonEvidence.currentAward(profile, rawAmount);
            var receipt = lesson == null ? null : lesson.consume();
            var next = state.awardEvolution(rawAmount, profile.trainingSessions, profile.raids,
                    profile.wins, active, receipt, talentsActive);
            if (!next.equals(state)) {
                carrier(profile).hg$setGrowth(next);
                restoreContinuation(profile, next);
                NativeSocietyPowerBridge.observeMastery(profile);
                HunterProgressionRules.recalculatePower(profile);
                owner.setDirty();
                if (!next.evolution().progress().level().equals(state.evolution().progress().level())) {
                    refreshMainPresence(server, profile);
                }
            } else {
                restoreContinuation(profile, state);
            }
            if (lesson != null) lesson.settled(next, active && talentsActive
                    && state.exactLesson(receipt, profile.trainingSessions, profile.raids, profile.wins));
            return OptionalInt.of(next.evolution().progress().level()
                    .subtract(state.evolution().progress().level())
                    .min(java.math.BigInteger.valueOf(Integer.MAX_VALUE)).intValueExact());
        } catch (RuntimeException invalid) {
            quarantine(profile, NativeGrowthCodec.write(state), invalid);
            owner.setDirty();
            return OptionalInt.of(0);
        }
    }

    /** Only the same native profile carries the primitive compatibility fields. */
    private static void restoreContinuation(SocietyHunterProfile profile, NativeGrowthState state) {
        if (state == null || state.evolution() == null) return;
        profile.level = state.evolution().progress().nativeLevelCarrier();
        profile.xp = state.evolution().progress().nativeXpCarrier();
    }

    /** No award is issued here: only future learning efficiency changes after the original payment and work commit. */
    public static void paidLessonCompleted(com.huntersandgates.society.life.NativeLessonEvidence.Completion completion) {
        if (completion == null) return;
        var receipt = completion.consume(); if (receipt == null) return;
        var profile = completion.hunter(); var server = completion.server(); var owner = completion.owner();
        var growthOwner = carrier(profile); var state = growthOwner.hg$getGrowth();
        if (growthOwner.hg$getQuarantinedGrowth() != null || state == null || state.evolution() == null) return;
        try {
            var next = state.completedLesson(receipt, completion.exactSource()
                    && EvolutionPolicyServer.npcTalentsEnabled(server) && evolutionGrowthActive(server, profile));
            if (next == state) return;
            growthOwner.hg$setGrowth(next); owner.setDirty();
        } catch (RuntimeException invalid) {
            quarantine(profile, NativeGrowthCodec.write(state), invalid); owner.setDirty();
        }
    }

    /** Original completed bout only. This improves a future learning rate without issuing XP or changing counters. */
    public static void sparringCompleted(com.huntersandgates.tournament.NativeSparringEvidence.Completion completion) {
        if (completion == null) return;
        var receipt = completion.consume(); if (receipt == null) return;
        var server = completion.server(); var owner = completion.owner(); var profile = completion.hunter();
        if (server == null || !server.isSameThread() || profile == null
                || owner != HunterSocietySavedData.get(server.overworld())
                || owner.getHunterProfile(receipt.hunter()) != profile) return;
        var growthOwner = carrier(profile); var state = growthOwner.hg$getGrowth();
        if (growthOwner.hg$getQuarantinedGrowth() != null || state == null || state != completion.baseline()
                || state.evolution() == null) return;
        try {
            var next = state.completedSparring(receipt, completion.mayLearn()
                    && EvolutionPolicyServer.npcTalentsEnabled(server) && evolutionGrowthActive(server, profile));
            if (next == state) return;
            growthOwner.hg$setGrowth(next); owner.setDirty();
        } catch (RuntimeException invalid) {
            quarantine(profile, NativeGrowthCodec.write(state), invalid); owner.setDirty();
        }
    }

    /** Only the original medical service can construct this completed native-health/work capability. */
    public static void medicalSupportCompleted(com.huntersandgates.immersion.MedicalSupportEvidence.Completion completion) {
        if (completion == null) return;
        var receipt = completion.consume(); if (receipt == null) return;
        var server = completion.server(); var owner = completion.owner(); var profile = completion.hunter();
        if (profile == null || !receipt.hunter().equals(profile.hunterId)) return;
        var growthOwner = carrier(profile);
        if (growthOwner.hg$getQuarantinedGrowth() != null) return;
        var state = growthOwner.hg$getGrowth();
        // No adoption, counter conversion or retrospective scan is performed by support work.
        if (state == null || state.evolution() == null) return;
        try {
            var next = state.medicalSupport(receipt, evolutionGrowthActive(server, profile), EvolutionPolicyServer.npcTalentsEnabled(server));
            if (next == state) return;
            carrier(profile).hg$setGrowth(next);
            restoreContinuation(profile, next);
            NativeSocietyPowerBridge.observeMastery(profile);
            HunterProgressionRules.recalculatePower(profile);
            owner.setDirty();
            if (!next.evolution().progress().level().equals(state.evolution().progress().level()))
                refreshMainPresence(server, profile);
        } catch (RuntimeException invalid) {
            quarantine(profile, NativeGrowthCodec.write(state), invalid);
            owner.setDirty();
        }
    }

    /** Actual local custody and the original Life work checkpoint own this prospective completion. */
    public static void localLogisticsCompleted(com.huntersandgates.immersion.NativeMiningWork.LocalCompletion completion) {
        if (completion == null) return;
        var receipt = completion.consume();
        if (receipt == null) return;
        var server = completion.server();
        var owner = completion.owner();
        var profile = completion.hunter();
        if (server == null || !server.isSameThread() || profile == null
                || owner != HunterSocietySavedData.get(server.overworld())
                || owner.getHunterProfile(receipt.hunter()) != profile) return;
        var carrier = carrier(profile);
        var state = carrier.hg$getGrowth();
        if (carrier.hg$getQuarantinedGrowth() != null || state == null
                || state != completion.baseline() || state.evolution() == null) return;
        try {
            var next = state.localLogistics(receipt, completion.mayLearn() && evolutionGrowthActive(server, profile));
            if (next == state) return;
            carrier.hg$setGrowth(next);
            restoreContinuation(profile, next);
            NativeSocietyPowerBridge.observeMastery(profile);
            HunterProgressionRules.recalculatePower(profile);
            owner.setDirty();
            if (!next.evolution().progress().level().equals(state.evolution().progress().level()))
                refreshMainPresence(server, profile);
        } catch (RuntimeException invalid) {
            quarantine(profile, NativeGrowthCodec.write(state), invalid);
            owner.setDirty();
        }
    }

    /** A private capability follows the real inspector's original professional-work commit. */
    public static void gateSurveyCompleted(com.huntersandgates.immersion.ProfessionDutyService.SurveyCompletion completion) {
        if (completion == null) return;
        var receipt = completion.consume(); if (receipt == null) return;
        var server = completion.server(); var owner = completion.owner(); var profile = completion.hunter();
        if (server == null || !server.isSameThread() || profile == null
                || owner != HunterSocietySavedData.get(server.overworld())
                || owner.getHunterProfile(receipt.hunter()) != profile) return;
        var carrier = carrier(profile); var state = carrier.hg$getGrowth();
        if (carrier.hg$getQuarantinedGrowth() != null || state == null
                || state != completion.baseline() || state.evolution() == null) return;
        try {
            var next = state.surveyedGate(receipt, completion.mayLearn() && evolutionGrowthActive(server, profile));
            if (next == state) return;
            carrier.hg$setGrowth(next); restoreContinuation(profile, next);
            NativeSocietyPowerBridge.observeMastery(profile); HunterProgressionRules.recalculatePower(profile);
            owner.setDirty();
            if (!next.evolution().progress().level().equals(state.evolution().progress().level())) refreshMainPresence(server, profile);
        } catch (RuntimeException invalid) {
            quarantine(profile, NativeGrowthCodec.write(state), invalid); owner.setDirty();
        }
    }

    /** Private owner command only; no growth enrollment, counter scan or reward. */
    public static String gateSurveyStatus(MinecraftServer server, java.util.UUID id) {
        if (server == null || !server.isSameThread()) throw new IllegalStateException("Survey records require the owning server thread.");
        var data = HunterSocietySavedData.get(server.overworld()); var profile = data.getHunterProfile(id);
        if (profile == null) return "No current native Hunter has that identity.";
        var holder = carrier(profile); var state = holder.hg$getGrowth();
        if (holder.hg$getQuarantinedGrowth() != null) return "The original growth record is preserved read-only and needs recovery.";
        if (state == null || state.evolution() == null || state.evolution().scouting() == null)
            return "No prospective Gate surveys are recorded for this Hunter. Existing work is not backfilled.";
        var surveys = state.evolution().scouting(); var policy = EvolutionPolicyServer.scouting(server);
        String status = !policy.healthy() ? "saved settings need recovery"
                : !policy.enabled() || !evolutionGrowthActive(server, profile) ? "paused; new observations do not earn XP"
                : surveys.full() ? "receipt capacity reached; new Gates earn no survey XP"
                : "enabled for first recorded local Gate assessments";
        return "Native Gate surveys: " + surveys.gates().size() + "/" + NativeGateSurveys.CAPACITY
                + " retained identities; " + status + ". Latest completed work cycle " + surveys.latest().cycle()
                + ". Original work and other progression keep their existing rules.";
    }

    /** Dedicated original-source settlement. Native training/raid checkpoint admission remains unchanged. */
    public static void systemQuestCompleted(NativeNpcSystemBridge.CompletedQuest completion) {
        if (completion == null) return;
        var plan = completion.consume(); if (plan == null) return;
        var profile = plan.profile(); var server = plan.server(); var owner = plan.owner();
        var growthOwner = carrier(profile); var previous = growthOwner.hg$getGrowth();
        var next = previous;
        var result = NativeNpcSystemState.Settlement.DISABLED;
        boolean nativeAward = false;
        try {
            if (growthOwner.hg$getQuarantinedGrowth() != null) result = NativeNpcSystemState.Settlement.QUARANTINED;
            else if (EvolutionPolicyServer.npcSystemsEnabled(server) && mayGrow(profile)) {
                if (previous != null && previous.evolution() != null) {
                    if (evolutionGrowthActive(server, profile)) {
                        next = previous.completedSystemQuest(); result = NativeNpcSystemState.Settlement.REWARDED;
                    }
                } else {
                    var settings = originalSettings(owner, profile);
                    boolean validNative = profile.level >= 1 && profile.level <= 100 && profile.potential >= 1 && profile.potential <= 100
                            && profile.xp >= 0 && (profile.level == 100 ? profile.xp == 0
                                : profile.xp < HunterProgressionRules.xpForNextLevel(profile.level));
                    if (!validNative) result = NativeNpcSystemState.Settlement.QUARANTINED;
                    else if (settings == null || settings.dynamicProgression()) {
                        nativeAward = true; result = NativeNpcSystemState.Settlement.NATIVE_SETTLED;
                    }
                }
            }
            // Precompute both independent records before any assignment or native callback.
            var terminal = plan.terminal(result);
            if (!plan.current() || growthOwner.hg$getGrowth() != previous) return;
            NativeNpcSystemStorage.carrier(profile).hg$setNpcSystem(terminal);
            if (next != previous) {
                growthOwner.hg$setGrowth(next); restoreContinuation(profile, next);
            }
            owner.setDirty();
            if (nativeAward) {
                if (!systemNativeAwards.add(profile)) throw new IllegalStateException("Native System award already active");
                try { HunterProgressionRules.awardXp(profile, NativeNpcSystemState.QUEST_RAW_XP); }
                finally { systemNativeAwards.remove(profile); }
            }
            else if (next != previous) {
                NativeSocietyPowerBridge.observeMastery(profile); HunterProgressionRules.recalculatePower(profile);
                if (!next.evolution().progress().level().equals(previous.evolution().progress().level())) refreshMainPresence(server, profile);
            }
        } catch (RuntimeException failure) {
            // A rejected numeric preflight still consumes this prospective
            // objective. Repairing progression later cannot bank the old work.
            if (plan.current() && growthOwner.hg$getGrowth() == previous)
                NativeNpcSystemStorage.carrier(profile).hg$setNpcSystem(plan.terminal(NativeNpcSystemState.Settlement.QUARANTINED));
            // A native callback may already have changed progression. Retain the terminal receipt; never retry or refund blindly.
            owner.setDirty();
            LOGGER.error("Native NPC System quest settlement failed for {}; retaining original records", profile.hunterId, failure);
        }
    }

    /** Server-only canonical progression lookup; no private state is sent to clients. */
    public static Optional<EvolutionProgress> evolutionProgress(MinecraftServer server, UUID hunterId) {
        if (server == null || hunterId == null || !server.isSameThread() || server.overworld() == null) {
            return Optional.empty();
        }
        var profile = HunterSocietySavedData.get(server.overworld()).getHunterProfile(hunterId);
        if (profile == null) return Optional.empty();
        var state = carrier(profile).hg$getGrowth();
        return state == null || state.evolution() == null ? Optional.empty()
                : Optional.of(state.evolution().progress());
    }

    /** Current admission for a real native actor, including the original world's progression policy. */
    public static boolean evolutionGrowthActive(MinecraftServer server, SocietyHunterProfile profile) {
        if (server == null || profile == null || !server.isSameThread() || server.overworld() == null) return false;
        var owner = HunterSocietySavedData.get(server.overworld());
        if (owner.getHunterProfile(profile.hunterId) != profile) return false;
        var settings = originalSettings(owner, profile);
        return EvolutionPolicyServer.npcGrowthEnabled(server) && mayGrow(profile)
                && (settings == null || settings.dynamicProgression());
    }

    /** A verified configured original world may control the existing extension.
     * Absent, legacy or unreadable settings keep published compatibility behavior.
     * This does not disable native XP awards, native mastery or the player's System.
     */
    private static SocietyGenerationSettings originalSettings(HunterSocietySavedData owner,
                                                              SocietyHunterProfile profile) {
        if (owner == null || owner.getHunterProfile(profile.hunterId) != profile) return null;
        var snapshot = ((SocietyGenerationCarrier) (Object) owner).hg$getGenerationSnapshot();
        var settings = snapshot.settings();
        return settings != null && settings.plan().mode() == SocietyGenerationPlan.Mode.ORIGINAL ? settings : null;
    }

    private static boolean observe(SocietyHunterProfile profile, HunterSocietySavedData owner) {
        boolean boundPending = NativePowerStorage.bindPending(profile);
        boundPending |= NativeSocietyPowerBridge.observeMastery(profile);
        var carrier = carrier(profile);
        var state = carrier.hg$getGrowth();
        if (state == null) return boundPending;
        try {
            var settings = originalSettings(owner, profile);
            boolean active = mayGrow(profile) && (settings == null || settings.dynamicProgression());
            boolean mayReawaken = settings == null || settings.exceptionalAwakenings();
            var next = state.observe(profile.trainingSessions, profile.raids, profile.wins,
                    profile.lastGateRank, active, mayReawaken);
            // Migrate only a registered, settled actor after normal native XP and
            // any bounded legacy backlog have been observed. No historical XP is
            // fabricated, and no existing family/mastery policy is changed.
            var server = ServerLifecycleHooks.getCurrentServer();
            if (next.evolution() == null && next.equals(state) && owner != null
                    && owner.getHunterProfile(profile.hunterId) == profile
                    && EvolutionPolicyServer.npcGrowthEnabled(server)
                    && next.trainingSessions() == profile.trainingSessions
                    && next.raids() == profile.raids && next.wins() == profile.wins) {
                next = next.enableEvolution(profile.level, profile.xp, profile.power,
                        profile.trainingSessions, profile.raids, profile.wins);
            }
            if (next.equals(state)) return boundPending;
            carrier.hg$setGrowth(next);
            restoreContinuation(profile, next);
            return true;
        } catch (RuntimeException invalid) {
            quarantine(profile, NativeGrowthCodec.write(state), invalid);
            return true;
        }
    }

    /** Called immediately before the native mastery, equipment and injury calculation. */
    public static void projectPower(SocietyHunterProfile profile) {
        if (profile == null || !onServerThread()) return;
        var state = carrier(profile).hg$getGrowth();
        if (state == null) return;
        restoreContinuation(profile, state);
        profile.awakeningPower = state.projectedAwakeningPower();
        profile.powerCeiling = state.projectedPowerCeiling();
    }

    public static Optional<NpcGrowthProfile.PublicStatus> publicStatus(Entity entity) {
        if (entity == null || !(entity.level() instanceof ServerLevel level) || !level.getServer().isSameThread()
                || !HunterPresenceManager.isSocietyCombatant(entity)) return Optional.empty();
        var profile = HunterPresenceManager.profileFor(HunterSocietySavedData.get(level.getServer().overworld()), entity);
        if (profile == null) return Optional.empty();
        var state = carrier(profile).hg$getGrowth();
        return state == null ? Optional.empty() : Optional.of(state.growth().publicStatus());
    }

    public static void start(MinecraftServer server) {
        reset();
        EvolutionCombatScaling.registerResolver(server, "huntersgates:npc", NativeEvolutionCombatResolver::resolve);
    }

    public static void reset() {
        pendingProfiles = List.of();
        cursor = 0;
        nextSweep = 0;
        registrations.clear();
        queuedRegistrations.clear();
        systemNativeAwards.clear();
    }

    /** Bounded reconciliation only. Native society remains the activity scheduler. */
    public static void tick(MinecraftServer server) {
        if (!server.isSameThread()) throw new IllegalStateException("Society bridge requires server thread");
        if (!NpcGuildBootstrap.isComplete(server)) return;
        var data = HunterSocietySavedData.get(server.overworld());
        // Native catch-up uses world history, not current play. Adopt its final
        // counters once, rather than granting new extension growth for that history.
        if (!data.isWorldAgeInitialized()) return;
        long now = server.overworld().getGameTime();
        for (int work = 0; work < PROFILES_PER_TICK; work++) {
            UUID id;
            if (!registrations.isEmpty()) {
                id = registrations.removeFirst();
                queuedRegistrations.remove(id);
            } else {
                if (cursor >= pendingProfiles.size()) {
                    if (now < nextSweep) break;
                    var ids = new ArrayList<UUID>();
                    for (var profile : data.allHunterProfiles()) ids.add(profile.hunterId);
                    pendingProfiles = ids;
                    cursor = 0;
                    nextSweep = now > Long.MAX_VALUE - 200 ? Long.MAX_VALUE : now + 200;
                    if (pendingProfiles.isEmpty()) break;
                }
                id = pendingProfiles.get(cursor++);
            }
            var profile = data.getHunterProfile(id);
            if (profile == null) continue;
            boolean changed = false;
            if (carrier(profile).hg$getGrowth() == null && carrier(profile).hg$getQuarantinedGrowth() == null) {
                enroll(profile);
                changed = true;
            }
            changed |= observe(profile, data);
            var state = carrier(profile).hg$getGrowth();
            if (state == null) {
                if (changed) data.setDirty();
                continue;
            }
            if (mayGrow(profile)
                    && profile.isOperationallyIdle()) {
                var evaluated = state.routineReassess(Math.max(0, data.getSimulationCycle()),
                        com.huntersandgates.immersion.NativeManaSignals.prefersLowProfile(profile));
                if (!evaluated.equals(state)) {
                    state = evaluated;
                    carrier(profile).hg$setGrowth(state);
                    changed = true;
                }
            }
            String nativeRank = state.nativeRegisteredRank();
            if (!nativeRank.equals(profile.rank)) {
                profile.rank = nativeRank;
                changed = true;
            }
            if (syncRoster(server, profile)) changed = true;
            if (changed) {
                HunterProgressionRules.recalculatePower(profile);
                data.setDirty();
                refreshMainPresence(server, profile);
            }
        }
    }

    private static boolean syncRoster(MinecraftServer server, SocietyHunterProfile profile) {
        if (profile.slrGuildId == null) return false;
        var slrData = GuildSavedData.get(server.overworld());
        var guild = slrData.getGuild(profile.slrGuildId);
        if (guild == null) return false;
        var hunter = guild.getHunter(profile.hunterId);
        if (hunter == null) hunter = guild.getRecruit(profile.hunterId);
        if (hunter == null || profile.rank.equals(hunter.rank)) return false;
        hunter.rank = profile.rank;
        slrData.markDirty();
        return true;
    }

    private static boolean mayGrow(SocietyHunterProfile profile) {
        return profile.status != HunterLifeStatus.DEAD && profile.status != HunterLifeStatus.RETIRED
                && !profile.retirementRequested;
    }

    private static void refreshMainPresence(MinecraftServer server, SocietyHunterProfile profile) {
        if (profile.presenceEntityId == null) return;
        // getEntity only observes loaded entities; this never requests a chunk.
        for (ServerLevel level : server.getAllLevels()) {
            if (level.getEntity(profile.presenceEntityId) instanceof HunterEntity hunter && hunter.isAlive()
                    && HunterPresenceManager.profileFor(HunterSocietySavedData.get(server.overworld()), hunter) == profile) {
                float health = hunter.getHealth();
                HunterPresenceManager.syncIdentity(profile, hunter, level.getGameTime());
                hunter.setHealth(Math.min(health, hunter.getHealth()));
            }
        }
    }
}
