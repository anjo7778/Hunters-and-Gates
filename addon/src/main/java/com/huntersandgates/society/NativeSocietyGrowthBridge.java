package com.huntersandgates.society;

import com.huntersandgates.society.NpcGrowthProfile.HumanRank;
import com.huntersandgates.society.generation.SocietyGenerationCarrier;
import com.huntersandgates.society.generation.SocietyGenerationPlan;
import com.huntersandgates.society.generation.SocietyGenerationSettings;
import com.huntersandgates.monarch.MonarchWorldSettings;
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
        NativeSocietyMonarchAccess.preserveIdentity(existing, incoming);
        var source = carrier(existing);
        var target = carrier(incoming);
        if (source.hg$getGrowth() != null || source.hg$getQuarantinedGrowth() != null) {
            target.hg$setGrowth(source.hg$getGrowth());
            target.hg$setQuarantinedGrowth(source.hg$getQuarantinedGrowth() == null
                    ? null : source.hg$getQuarantinedGrowth().copy());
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
            // A detached record cannot authenticate its saved Monarch boost.
            // Keep that power boundary, but do not refresh a native economy
            // cache merely because unchanged growth was decoded. The bounded
            // published-owner sweep still restores authenticated projections.
            if(onServerThread()){
                long awakening=profile.awakeningPower,ceiling=profile.powerCeiling;
                projectPower(profile);
                if(profile.awakeningPower!=awakening||profile.powerCeiling!=ceiling)
                    HunterProgressionRules.recalculatePower(profile);
            }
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
        if (profile == null || rawAmount <= 0 || !onServerThread()) return;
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
        var server = ServerLifecycleHooks.getCurrentServer();
        // Existing candidacy must consume paused/deceased/retired history too.
        // Its adapter independently gates new enrollment and earned advancement.
        if (server != null && owner != null && owner.getHunterProfile(profile.hunterId) == profile)
            boundPending |= NativeSocietyMonarchAccess.observeCareer(server, profile);
        var carrier = carrier(profile);
        var state = carrier.hg$getGrowth();
        if (state == null) return boundPending;
        try {
            var settings = originalSettings(owner, profile);
            boolean active = mayGrow(profile) && (settings == null || settings.dynamicProgression());
            boolean mayReawaken = settings == null || settings.exceptionalAwakenings();
            boolean adoptedWorld = server != null && owner != null
                    && owner.getHunterProfile(profile.hunterId) == profile
                    && MonarchWorldSettings.active(server);
            NativeGrowthState next;
            if (adoptedWorld) {
                next = state.adoptBounded(profile.trainingSessions, profile.raids, profile.wins);
                // A regressed native counter cannot trigger adoption or replay
                // old-policy growth while the explicit new mode is requested.
                if (!next.bounded()) return boundPending;
                // Acquisition modes may suspend future NPC Monarch awards without revoking
                // an already earned identity or the power projection that it authenticates.
                String sovereign = MonarchWorldSettings.mode(server).allowsNpcs()
                        ? NativeSocietyMonarchAccess.identity(server, profile).orElse(null) : null;
                next = next.observeBounded(profile.trainingSessions, profile.raids, profile.wins,
                        profile.lastGateRank, active,
                        mayReawaken && MonarchWorldSettings.exceptionalAwakenings(server), sovereign);
            } else if (state.bounded()) {
                // Disabling the world policy suspends new extension rewards;
                // it never converts a saved v2 character back to rank grinding.
                next = state.observeBounded(profile.trainingSessions, profile.raids, profile.wins,
                        profile.lastGateRank, false, false, null);
            } else {
                next = state.observe(profile.trainingSessions, profile.raids, profile.wins,
                        profile.lastGateRank, active, mayReawaken);
            }
            if (next.equals(state)) return boundPending;
            carrier.hg$setGrowth(next);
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
        var server = ServerLifecycleHooks.getCurrentServer();
        String sovereign = state.bounded() && com.huntersandgates.policy.PowerPolicyServer.healthy(server)
                ? NativeSocietyMonarchAccess.identity(server, profile).orElse(null)
                : null;
        profile.awakeningPower = state.projectedAwakeningPower(sovereign);
        profile.powerCeiling = state.projectedPowerCeiling(sovereign);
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
    }

    public static void reset() {
        pendingProfiles = List.of();
        cursor = 0;
        nextSweep = 0;
        registrations.clear();
        queuedRegistrations.clear();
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
            if (state.bounded()) {
                // Profile decoding cannot authenticate an owner that has not yet been
                // published. Restore its earned projection on the bounded sweep even
                // when a paused, fully checkpointed character has no new activity.
                String sovereign = com.huntersandgates.policy.PowerPolicyServer.healthy(server)
                        ? NativeSocietyMonarchAccess.identity(server, profile).orElse(null) : null;
                if (profile.awakeningPower != state.projectedAwakeningPower(sovereign)
                        || profile.powerCeiling != state.projectedPowerCeiling(sovereign)) changed = true;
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
