package com.huntersandgates.evolution.faction;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.country.CountryState;
import com.huntersandgates.evolution.EvolutionPolicyServer;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.civic.CivicCrimeState;
import com.huntersandgates.society.civic.CivicService;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.commerce.GuildOrganizationService;
import com.huntersandgates.society.life.LifeState;
import com.huntersandgates.tournament.TournamentService;
import com.nexshey.huntersociety.combat.HunterVisibilityManager;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.equipment.HunterEquipmentManager;
import com.nexshey.huntersociety.gate.GateEntryManager;
import com.nexshey.huntersociety.gate.GuildSupportManager;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.solocraft.entity.HunterEntity;
import net.solocraft.util.MageCombatHelper;

/**
 * A short-lived combat authorization for one real encounter, not another society
 * or an abstract casualty simulator. Native cells own the persisted attempt;
 * native entities own every attack, resource cost and death. Restart/unload ends
 * the encounter and the original cell's attempt watermark prevents its replay.
 */
public final class NativeFactionConflicts {
    private static final int MAX_ENCOUNTERS = 8, NEARBY_BUDGET = 128;
    private static final long DURATION_TICKS = 1200;
    private static final Map<MinecraftServer, Map<UUID, Encounter>> ACTIVE = new WeakHashMap<>();
    private static final Map<MinecraftServer, Map<UUID, DeathObservation>> DEATHS = new WeakHashMap<>();

    private static final class Encounter {
        final UUID id, cell, initiatorId, victimId;
        final HunterEntity initiator, victim;
        final HunterSocietySavedData nativeOwner;
        final SocietyServicesState services;
        final CountryState countries;
        final int country;
        final long cycle, started, expires;
        boolean harmRecorded;
        Encounter(UUID id, CivicCrimeState.Cell cell, HunterEntity initiator, HunterEntity victim,
                  SocietyHunterProfile a, SocietyHunterProfile b, HunterSocietySavedData nativeOwner,
                  SocietyServicesState services, CountryState countries, long cycle, long now) {
            this.id = id; this.cell = cell.id(); this.initiator = initiator; this.victim = victim;
            initiatorId = a.hunterId; victimId = b.hunterId; this.nativeOwner = nativeOwner;
            this.services = services; this.countries = countries; country = cell.country(); this.cycle = cycle;
            started = now; expires = Math.addExact(now, DURATION_TICKS);
        }
        boolean pair(Entity first, Entity second) {
            return first == initiator && second == victim || first == victim && second == initiator;
        }
    }
    private record DeathObservation(Encounter encounter, HunterEntity deceased, LivingDeathEvent event,
                                    List<UUID> witnesses, long tick) {}

    private NativeFactionConflicts() {}

    /** Called from the real native AI, before its normal target and action checks. */
    public static boolean consider(HunterEntity actor) {
        if (actor == null || !(actor.level() instanceof ServerLevel level) || !level.getServer().isSameThread()
                || !level.dimension().equals(Level.OVERWORLD) || actor.tickCount % 40 != 0
                || !EvolutionPolicyServer.factionsEnabled(level.getServer())) return false;
        var server = level.getServer();
        var services = SocietyServices.state(server); var countrySave = CountryServer.data(server);
        if (services == null || services.civic().crimeIntensity() == 0 || !countrySave.healthy()) return false;
        var data = SocietyServices.nativeData(server); var countries = countrySave.state();
        var profile = available(actor, data, services);
        if (profile == null || actor.getTarget() != null || profile.combatFatigue > 70
                || actor.getHealth() < actor.getMaxHealth() * .5F || busy(server, actor)) return false;
        var cell = services.civic().underground().cells().stream()
                .filter(c -> c.members().contains(profile.hunterId)).findFirst().orElse(null);
        long cycle = Math.max(0, data.getSimulationCycle()), now = level.getGameTime();
        if (cell == null || cell.lastAttemptCycle() >= cycle || now < 0 || now > Long.MAX_VALUE - DURATION_TICKS
                || ACTIVE.getOrDefault(server, Map.of()).size() >= MAX_ENCOUNTERS
                || !atHome(countries, profile.hunterId, cell, actor)) return false;
        var decisionActor = NativeFactionRuntime.assessedActor(server, profile, services.civic());
        if (decisionActor == null) return false;
        boolean directed = guildDirected(server, data, services, cell, profile);
        var nearby = level.getEntitiesOfClass(HunterEntity.class, actor.getBoundingBox().inflate(24));
        if (nearby.size() > NEARBY_BUDGET) return false;
        var candidates = new LinkedHashMap<UUID, HunterEntity>();
        var opportunities = new ArrayList<FactionDecisionRules.Opportunity>();
        for (HunterEntity target : nearby) {
            var other = available(target, data, services);
            if (other == null || target == actor || target.getTarget() != null || busy(server, target)
                    || !atHome(countries, other.hunterId, cell, target)
                    || !ordinaryProtections(actor, target, profile, other)
                    || !actor.hasLineOfSight(target) || !target.hasLineOfSight(actor)
                    || !HunterVisibilityManager.canDetect(actor, target) || !HunterVisibilityManager.canDetect(target, actor)) continue;
            var assessment = NativeFactionRuntime.assessedActor(server, other, services.civic());
            if (assessment == null) continue;
            if (candidates.putIfAbsent(other.hunterId, target) != null) return false;
            opportunities.add(new FactionDecisionRules.Opportunity(assessment,
                    NativeFactionRuntime.relationship(services, profile.hunterId, other.hunterId),
                    cell.members().contains(other.hunterId)));
        }
        var plan = FactionDecisionRules.chooseAssault(decisionActor, opportunities, services.civic().crimeIntensity(), directed);
        if (plan.isEmpty()) return false;
        HunterEntity victim = candidates.get(plan.get().target());
        var victimProfile = available(victim, data, services);
        if (victimProfile == null || !services.civic().underground().attempt(cell.id(), cycle)) return false;
        data.setDirty();
        UUID id = CivicState.derived(cell.id(), "physical_conflict:" + victimProfile.hunterId, cycle);
        var encounter = new Encounter(id, cell, actor, victim, profile, victimProfile, data, services, countries, cycle, now);
        ACTIVE.computeIfAbsent(server, ignored -> new LinkedHashMap<>()).put(id, encounter);
        // No health or damage is set here. The existing AI decides how to attack,
        // pays native costs, can fail, retreat, or lose to the intended victim.
        actor.setTarget(victim);
        victim.setTarget(actor);
        if (actor.getTarget() != victim || victim.getTarget() != actor) {
            end(server, encounter);
            return false;
        }
        HunterEquipmentManager.triggerCombat(actor); HunterEquipmentManager.triggerCombat(victim);
        return true;
    }

    /** Exact live pair only; no untrusted ID, packet or NBT tag can grant hostility. */
    public static boolean opponents(Entity first, Entity second) {
        Encounter encounter = raw(first, second);
        if (encounter == null || !(first instanceof HunterEntity a) || !(second instanceof HunterEntity b)) return false;
        var server = a.getServer(); var level = (ServerLevel) a.level();
        if (!EvolutionPolicyServer.factionsEnabled(server) || encounter.services != SocietyServices.state(server)
                || encounter.nativeOwner != SocietyServices.nativeData(server) || encounter.services.civic().crimeIntensity() == 0
                || !CountryServer.data(server).healthy() || encounter.countries != CountryServer.data(server).state()
                || level.getGameTime() < encounter.started || level.getGameTime() >= encounter.expires
                || a.distanceToSqr(b) > 48 * 48) return false;
        var pa = available(a, encounter.nativeOwner, encounter.services);
        var pb = available(b, encounter.nativeOwner, encounter.services);
        var cell = encounter.services.civic().underground().cell(encounter.cell);
        return pa != null && pb != null && cell != null && cell.lastAttemptCycle() == encounter.cycle
                && cell.members().contains(encounter.initiatorId)
                && ordinaryProtections(a, b, pa, pb)
                && atHome(encounter.countries, pa.hunterId, cell, a)
                && atHome(encounter.countries, pb.hunterId, cell, b);
    }

    /**
     * The pinned native identity-restoration handler has a separate managed-peer
     * veto after its normal hostility check. Its exact call site uses this seam;
     * the native identity predicate itself and every other caller are unchanged.
     */
    public static boolean nativeIdentityRejectsPeer(Entity target, HunterEntity actor) {
        return HunterPresenceManager.isSocietyCombatant(target) && !opponents(actor, target);
    }

    /** The source must identify the actual participant or its actual owned projectile. */
    public static boolean authorizedDamage(DamageSource source, LivingEntity target) {
        HunterEntity owner = sourceOwner(source);
        return owner != null && opponents(owner, target)
                && HunterVisibilityManager.canDetect(owner, target);
    }

    private static HunterEntity sourceOwner(DamageSource source) {
        if (source == null || !(source.getEntity() instanceof HunterEntity actor)) return null;
        Entity direct = source.getDirectEntity();
        if (direct != actor && !(direct instanceof Projectile projectile && projectile.getOwner() == actor)) return null;
        return actor;
    }

    /** Called only by the uncancellable post-damage event after actual health loss. */
    static void committedDamage(DamageSource source, LivingEntity target, float damage) {
        if (!Float.isFinite(damage) || damage <= 0) return;
        HunterEntity actor = sourceOwner(source); Encounter encounter = raw(actor, target);
        if (encounter == null || actor != encounter.initiator || target != encounter.victim) return;
        var server = actor.getServer();
        if (!EvolutionPolicyServer.factionsEnabled(server) || encounter.nativeOwner != SocietyServices.nativeData(server)
                || encounter.services != SocietyServices.state(server)) return;
        for (UUID witness : witnesses(encounter, false))
            CivicService.observedOffense(server, CivicState.derived(encounter.id, "assault", encounter.cycle),
                    encounter.initiatorId, witness, encounter.country, CivicState.Offense.ASSAULT, CivicState.Source.WITNESS);
        if (encounter.harmRecorded) return;
        encounter.harmRecorded = true;
        // Behavior affects the existing personality once per committed encounter.
        // The defender's resistance is not recorded as another criminal assault.
        var profile = encounter.nativeOwner.getHunterProfile(encounter.initiatorId);
        if (profile != null) profile.morality = Math.max(0, profile.morality - 1);
        encounter.services.life().relationshipEvent(encounter.initiatorId, encounter.victimId,
                LifeState.Activity.BETRAYAL, encounter.cycle, "physical_assault", encounter.cycle);
        encounter.nativeOwner.setDirty();
    }

    /** A death event can still be cancelled. Retain an observation, then verify the native result. */
    static void observeDeath(LivingDeathEvent event) {
        if (event == null || event.isCanceled()) return;
        HunterEntity actor = sourceOwner(event.getSource()); Encounter encounter = raw(actor, event.getEntity());
        if (encounter == null || actor != encounter.initiator || event.getEntity() != encounter.victim) return;
        var server = actor.getServer();
        DEATHS.computeIfAbsent(server, ignored -> new LinkedHashMap<>()).putIfAbsent(encounter.id,
                new DeathObservation(encounter, encounter.victim, event, witnesses(encounter, true), actor.level().getGameTime()));
    }

    static void tick(MinecraftServer server) {
        if (!server.isSameThread()) throw new IllegalStateException("Conflict observations require the server thread");
        var pending = DEATHS.remove(server);
        if (pending != null) for (DeathObservation observation : pending.values()) {
            Encounter encounter = observation.encounter();
            var nativeVictim = encounter.nativeOwner.getHunterProfile(encounter.victimId);
            // LOWEST does not prevent a later listener at that priority from
            // cancelling. Preserve and inspect the original final event state.
            if (observation.event().isCanceled() || observation.event().getEntity() != observation.deceased()
                    || encounter.nativeOwner != SocietyServices.nativeData(server) || encounter.services != SocietyServices.state(server)
                    || nativeVictim == null || nativeVictim.status != HunterLifeStatus.DEAD
                    || observation.deceased().isAlive() || server.overworld().getGameTime() < observation.tick()) continue;
            // A normal civic pass may already have seen this actor alive today.
            // Confirm the original permanent death now without replaying that
            // completed pass or inventing a later native simulation cycle.
            CivicService.observeConfirmedNativeDeath(server, encounter.nativeOwner, nativeVictim);
            for (UUID witness : observation.witnesses())
                CivicService.observedOffense(server, CivicState.derived(encounter.id, "killing", encounter.cycle),
                        encounter.initiatorId, witness, encounter.country, CivicState.Offense.KILLING, CivicState.Source.WITNESS);
        }
        var active = ACTIVE.get(server);
        if (active == null) return;
        for (Encounter encounter : List.copyOf(active.values()))
            if (!opponents(encounter.initiator, encounter.victim)
                    || encounter.initiator.getTarget() != encounter.victim
                    || encounter.victim.getTarget() != encounter.initiator) end(server, encounter);
    }

    /** Server shutdown and test disposal release only targets owned by these exact encounters. */
    public static void clear(MinecraftServer server) {
        if (server == null || !server.isSameThread()) return;
        var active = ACTIVE.get(server);
        if (active != null) for (Encounter encounter : List.copyOf(active.values())) end(server, encounter);
        ACTIVE.remove(server); DEATHS.remove(server);
    }

    private static void end(MinecraftServer server, Encounter encounter) {
        var active = ACTIVE.get(server);
        if (active != null) { active.remove(encounter.id); if (active.isEmpty()) ACTIVE.remove(server); }
        if (encounter.initiator.getTarget() == encounter.victim) encounter.initiator.setTarget(null);
        if (encounter.victim.getTarget() == encounter.initiator) encounter.victim.setTarget(null);
    }

    private static Encounter raw(Entity first, Entity second) {
        if (!(first instanceof HunterEntity a) || !(second instanceof HunterEntity b)
                || !(a.level() instanceof ServerLevel level) || a.level() != b.level()
                || !level.getServer().isSameThread()) return null;
        var active = ACTIVE.get(level.getServer());
        if (active == null) return null;
        for (Encounter encounter : active.values()) if (encounter.pair(a, b)) return encounter;
        return null;
    }
    private static boolean busy(MinecraftServer server, HunterEntity actor) {
        var active = ACTIVE.get(server);
        return active != null && active.values().stream().anyMatch(e -> e.initiator == actor || e.victim == actor);
    }

    private static SocietyHunterProfile available(HunterEntity entity, HunterSocietySavedData data, SocietyServicesState services) {
        if (entity == null || !(entity.level() instanceof ServerLevel level) || !level.dimension().equals(Level.OVERWORLD)
                || !entity.isAlive() || entity.isRemoved() || entity.isNoAi() || entity.isInvulnerable()
                || entity.isBaby() || entity.isTame() || entity.getOwnerUUID() != null || entity.isStoryTempleFollower()
                || !HunterPresenceManager.isManagedPresence(entity) || level.getEntity(entity.getUUID()) != entity
                || !level.hasChunkAt(entity.blockPosition()) || TournamentService.protectedEntity(entity)
                || GateEntryManager.isOccupied(entity) || entity.getPersistentData().hasUUID("hs_party_owner")
                || entity.getPersistentData().hasUUID("hs_support_owner")
                || entity.getPersistentData().getBoolean("hs_gate_entry_pending")
                || entity.getPersistentData().getBoolean("hs_gate_staging_helper")
                || entity.getPersistentData().getBoolean("hs_raid_helper") || entity.getPersistentData().getBoolean("hs_support_helper")) return null;
        var profile = HunterPresenceManager.profileFor(data, entity);
        if (profile == null || profile.canonical || profile.status != HunterLifeStatus.ACTIVE || profile.retirementRequested
                || profile.injuryDaysRemaining > 0 || !profile.isOperationallyIdle() || data.isHunterMining(profile.hunterId)
                || !entity.getUUID().equals(profile.presenceEntityId) || TournamentService.reserved(profile.hunterId)) return null;
        var registration = services.civic().registration(profile.hunterId); var life = services.life().person(profile.hunterId);
        return registration != null && !registration.player() && registration.status() != CivicState.LicenseStatus.DECEASED
                && registration.status() != CivicState.LicenseStatus.RETIRED && life != null && life.active()
                && life.career() == LifeState.Career.HUNTER ? profile : null;
    }

    /** These checks are deliberately independent of the hostility rules this adapter extends. */
    private static boolean ordinaryProtections(HunterEntity a, HunterEntity b, SocietyHunterProfile pa, SocietyHunterProfile pb) {
        return a != b && a.level() == b.level() && !pa.hunterId.equals(pb.hunterId)
                && (pa.slrGuildId == null || !pa.slrGuildId.equals(pb.slrGuildId))
                && (pa.presenceGroupId == null || !pa.presenceGroupId.equals(pb.presenceGroupId))
                && !GateEntryManager.areRaidAllies(a, b)
                && !GuildSupportManager.isSupportFriendlyFire(b, a.damageSources().mobAttack(a))
                && !GuildSupportManager.isSupportFriendlyFire(a, b.damageSources().mobAttack(b))
                && !a.isAlliedTo(b) && !b.isAlliedTo(a)
                && MageCombatHelper.isValidTarget(a, b) && MageCombatHelper.isValidTarget(b, a)
                && !NativeFactionRuntime.relationship(SocietyServices.state(a.getServer()), pa.hunterId, pb.hunterId).protectedBond();
    }

    private static boolean atHome(CountryState countries, UUID id, CivicCrimeState.Cell cell, HunterEntity entity) {
        var citizen = countries.citizen(id);
        return citizen != null && !citizen.player() && citizen.residence() == cell.country() && citizen.city() == cell.city()
                && countries.countryAt(entity.getX(), entity.getZ()) == cell.country();
    }

    private static boolean guildDirected(MinecraftServer server, HunterSocietySavedData data,
                                         SocietyServicesState services, CivicCrimeState.Cell cell, SocietyHunterProfile initiator) {
        if (initiator.slrGuildId == null || !initiator.hunterId.equals(GuildOrganizationService.leaderId(server, initiator.slrGuildId))) return false;
        var members = new ArrayList<FactionDecisionRules.Actor>();
        for (UUID id : cell.members()) {
            var profile = data.getHunterProfile(id);
            if (profile == null || profile.status != HunterLifeStatus.ACTIVE || !initiator.slrGuildId.equals(profile.slrGuildId)) continue;
            var actor = NativeFactionRuntime.assessedActor(server, profile, services.civic());
            if (actor != null) members.add(actor);
        }
        return FactionDecisionRules.guildIntent(initiator.slrGuildId, initiator.hunterId, members).disposition()
                == FactionDecisionRules.GuildDisposition.CRIMINAL_LEADERSHIP;
    }

    private static List<UUID> witnesses(Encounter encounter, boolean death) {
        var level = (ServerLevel) encounter.initiator.level(); var result = new ArrayList<UUID>();
        var nearby = level.getEntitiesOfClass(LivingEntity.class, encounter.victim.getBoundingBox().inflate(24));
        if (nearby.size() > NEARBY_BUDGET) return List.of();
        nearby.sort(Comparator.comparing(Entity::getUUID));
        for (LivingEntity witness : nearby) {
            if (result.size() == 8) break;
            if (witness == encounter.initiator || death && witness == encounter.victim || !witness.isAlive()
                    || witness.distanceToSqr(encounter.victim) > 24 * 24 || !witness.hasLineOfSight(encounter.initiator)
                    || witness != encounter.victim && !witness.hasLineOfSight(encounter.victim)
                    || !HunterVisibilityManager.canDetect(witness, encounter.initiator)) continue;
            UUID id = null;
            if (witness instanceof ServerPlayer player && !player.isSpectator()) id = player.getUUID();
            else if (witness instanceof HunterEntity hunter && HunterPresenceManager.isManagedPresence(hunter)) {
                var profile = HunterPresenceManager.profileFor(encounter.nativeOwner, hunter);
                if (profile != null && hunter.getUUID().equals(profile.presenceEntityId)) id = profile.hunterId;
            }
            if (id != null && encounter.services.civic().registration(id) != null && !result.contains(id)) result.add(id);
        }
        return List.copyOf(result);
    }
}
