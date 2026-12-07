package com.huntersandgates.society;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.monarch.MonarchRetainers;
import com.huntersandgates.monarch.MonarchFormationRules;
import com.huntersandgates.monarch.MonarchTechniques;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.platform.PowerRuntime;
import com.huntersandgates.platform.PowerTargets;
import com.huntersandgates.power.PowerCombat;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.solocraft.entity.HunterEntity;

/**
 * An NPC retainer is earned from a witnessed hostile defeat on the exact native character.
 * Records persist; deployment bodies belong exclusively to the ordinary paid summon runtime.
 * No player capability, native Ashborn entity tag or second resource ledger is used here.
 */
public final class NativeSocietyShadowRetainers {
    private static final int MAX_WITNESSES = 128, MAX_PENDING = 64, WORK_PER_TICK = 16;
    private record Witness(HunterEntity hunter, SocietyHunterProfile profile, LivingEntity victim,
                           NativeMonarchState.Retainer retainer, long tick) {}
    private record Pending(Witness witness, LivingDeathEvent event) {}
    private static final class World {
        final LinkedHashMap<UUID, Witness> witnesses = new LinkedHashMap<>();
        final LinkedHashMap<UUID, Pending> pending = new LinkedHashMap<>();
    }
    private static final Map<MinecraftServer, World> WORLDS = new IdentityHashMap<>();
    private NativeSocietyShadowRetainers() {}

    public static void beforeDamage(LivingDamageEvent.Pre event) {
        var victim = event.getEntity();
        if (!(victim.level() instanceof ServerLevel level) || !level.getServer().isSameThread()
                || !Float.isFinite(event.getNewDamage()) || event.getNewDamage() <= 0
                || !(event.getSource().getEntity() instanceof HunterEntity hunter)
                || hunter.level() != level || !victim.isAlive() || victim.isRemoved()
                || level.getEntity(victim.getUUID()) != victim || !eligibleVictim(victim)
                || !NativeHunterAccess.isValidTarget(hunter, victim)) return;
        var profile = NativeSocietyMonarchAccess.profile(hunter);
        if (!NativeSocietyMonarchAccess.retainerAllowed(hunter, profile)) return;
        var state = ((NativeGrowthCarrier) (Object) profile).hg$getMonarch();
        if (state.retainers().size() >= state.army().rosterCapacity()
                || state.retainers().stream().anyMatch(r -> r.id().equals(victim.getUUID()))) return;
        String type = BuiltInRegistries.ENTITY_TYPE.getKey(victim.getType()).toString();
        var kind = kind(victim, type);
        String name = switch (kind) {
            case GUARD -> "Shadow Guard"; case ARCHER -> "Shadow Archer";
            case SPECTER -> "Shadow Specter"; case BEAST -> "Shadow Beast";
        };
        long now = level.getServer().overworld().getGameTime();
        var record = new NativeMonarchState.Retainer(victim.getUUID(), type,
                name + " " + victim.getUUID().toString().substring(0, 8), kind, now);
        var world = WORLDS.computeIfAbsent(level.getServer(), ignored -> new World());
        if (world.witnesses.size() >= MAX_WITNESSES && !world.witnesses.containsKey(victim.getUUID()))
            world.witnesses.pollFirstEntry();
        world.witnesses.put(victim.getUUID(), new Witness(hunter, profile, victim, record, now));
    }

    private static boolean eligibleVictim(LivingEntity victim) {
        var tags = victim.getPersistentData();
        return victim instanceof Enemy && !(victim instanceof HunterEntity)
                && !(victim instanceof com.huntersandgates.entity.PowerDecoyEntity)
                && !(victim instanceof com.huntersandgates.entity.PowerSummonEntity)
                && !tags.contains("huntersgates_summoner") && !tags.getBoolean("huntersgates_temporary_summon")
                && !tags.getBoolean("huntersgates_mastery_farm");
    }

    private static NativeMonarchState.RetainerKind kind(LivingEntity victim, String type) {
        if (type.equals("minecraft:phantom") || type.equals("minecraft:vex") || type.equals("minecraft:ghast"))
            return NativeMonarchState.RetainerKind.SPECTER;
        if (type.contains("spider") || type.contains("wolf") || type.contains("ant") || type.contains("beast"))
            return NativeMonarchState.RetainerKind.BEAST;
        return victim instanceof RangedAttackMob ? NativeMonarchState.RetainerKind.ARCHER : NativeMonarchState.RetainerKind.GUARD;
    }

    public static void deathPending(LivingDeathEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel level) || !level.getServer().isSameThread()) return;
        var world = WORLDS.get(level.getServer()); if (world == null) return;
        var witness = world.witnesses.remove(event.getEntity().getUUID());
        if (witness == null || witness.victim() != event.getEntity() || event.getSource().getEntity() != witness.hunter()
                || witness.tick() != level.getServer().overworld().getGameTime() || world.pending.size() >= MAX_PENDING) return;
        world.pending.put(event.getEntity().getUUID(), new Pending(witness, event));
    }

    public static void tick(MinecraftServer server) {
        if (server == null || !server.isSameThread() || server.overworld() == null) return;
        var world = WORLDS.get(server); if (world == null) return;
        long now = server.overworld().getGameTime();
        for (int work = 0; work < WORK_PER_TICK && !world.pending.isEmpty(); work++) {
            var pending = world.pending.pollFirstEntry().getValue();
            var witness = pending.witness(); var event = pending.event();
            // Read cancellation after every native/addon subscriber had its opportunity to rescue the victim.
            if (event.isCanceled() || now < witness.tick() || now - witness.tick() > 20
                    || event.getEntity() != witness.victim() || !witness.victim().isDeadOrDying()
                    || witness.victim().getHealth() > 0 || witness.hunter().level() != witness.victim().level()
                    || !eligibleVictim(witness.victim())) continue;
            NativeSocietyMonarchAccess.recordRetainer(witness.hunter(), witness.profile(), witness.retainer());
        }
        for (int work = 0; work < WORK_PER_TICK && !world.witnesses.isEmpty(); work++) {
            var oldest = world.witnesses.firstEntry();
            if (oldest.getValue().tick() >= now - 1) break;
            world.witnesses.pollFirstEntry();
        }
        if (world.pending.isEmpty() && world.witnesses.isEmpty()) WORLDS.remove(server);
    }

    public static List<MonarchRetainers.Deployment> deployments(HunterEntity hunter, int maximum) {
        var profile = NativeSocietyMonarchAccess.profile(hunter);
        if (profile == null || maximum < 1 || !NativeSocietyMonarchAccess.identity(hunter.getServer(), profile)
                .filter("shadow"::equals).isPresent()) return List.of();
        var state = ((NativeGrowthCarrier) (Object) profile).hg$getMonarch();
        var army = state.army();
        long now = hunter.getServer().overworld().getGameTime();
        var result = new ArrayList<MonarchRetainers.Deployment>();
        var ready = state.retainers().stream().filter(r -> !army.recovering(r.id(), now))
                .sorted(Comparator.<NativeMonarchState.Retainer>comparingInt(r -> r.id().equals(army.general()) ? 0 : 1)
                        .thenComparing(Comparator.comparingInt((NativeMonarchState.Retainer r) -> army.service(r.id())).reversed())
                        .thenComparingLong(NativeMonarchState.Retainer::earnedTick).thenComparing(r -> r.id().toString())).toList();
        for (var retainer : ready) {
            String entityType = switch (retainer.kind()) {
                case GUARD, ARCHER -> "minecraft:skeleton"; case SPECTER -> "minecraft:phantom"; case BEAST -> "minecraft:wolf";
            };
            boolean general = army.commandLearned() && retainer.id().equals(army.general());
            var role = !general ? MonarchFormationRules.Role.STANDARD
                    : army.doctrine() == NativeShadowArmy.Doctrine.SCREEN ? MonarchFormationRules.Role.GUARD : MonarchFormationRules.Role.ASSAULT;
            String name = general ? "General " + retainer.name().substring(0, Math.min(56, retainer.name().length())) : retainer.name();
            result.add(new MonarchRetainers.Deployment(retainer.id(), entityType, name,
                    retainer.kind() == NativeMonarchState.RetainerKind.ARCHER || retainer.kind() == NativeMonarchState.RetainerKind.SPECTER, role));
            if (result.size() >= Math.min(NativeMonarchState.MAX_RETAINERS, maximum)) break;
        }
        return List.copyOf(result);
    }

    public static int activeLimit(LivingEntity actor) {
        if (!(actor instanceof HunterEntity hunter)) return 0;
        var profile = NativeSocietyMonarchAccess.profile(hunter);
        return authenticated(hunter, profile) ? ((NativeGrowthCarrier) (Object) profile).hg$getMonarch().army().activeLimit() : 0;
    }

    /** Commands belong to the sovereign's existing native target; no observer can issue orders to it. */
    public static NativeShadowOrders.Order order(LivingEntity actor, LivingEntity body, PowerEngine.StepLease lease) {
        if (!(actor instanceof HunterEntity hunter) || MonarchRetainers.record(actor, body, lease).isEmpty()
                || !PowerRuntime.ownsPaidMonarchLease(actor, lease)) return NativeShadowOrders.Order.STANDARD;
        var profile = NativeSocietyMonarchAccess.profile(hunter);
        if (!authenticated(hunter, profile)) return NativeShadowOrders.Order.STANDARD;
        var army = ((NativeGrowthCarrier) (Object) profile).hg$getMonarch().army();
        var target = hunter.getTarget();
        boolean nativeTarget = target != null && NativeHunterAccess.isValidTarget(hunter, target)
                && hunter.distanceToSqr(target) <= 144 && PowerCombat.hasLoadedLineOfSight(hunter, target);
        return NativeShadowOrders.choose(army.commandLearned(), army.doctrine(), actor.getHealth(), actor.getMaxHealth(),
                body.getHealth(), body.getMaxHealth(), nativeTarget);
    }

    /** A one-use native hit witness. Capture immediately before and complete immediately after the existing hit. */
    public static Assistance captureAssistance(LivingEntity actor, LivingEntity body, PowerEngine.StepLease lease, LivingEntity target) {
        if (!(actor instanceof HunterEntity hunter) || target == null || lease == null
                || !MonarchTechniques.SHADOW_RETINUE.equals(lease.abilityId()) || !PowerRuntime.ownsPaidMonarchLease(actor, lease)
                || lease.nativeCastIdentity() == null || !target.isAlive() || target.isRemoved()
                || target.level() != actor.level() || target instanceof com.huntersandgates.entity.PowerDecoyEntity
                || target instanceof com.huntersandgates.entity.PowerSummonEntity || temporary(target)
                || !NativeHunterAccess.isValidTarget(hunter, target) || actor.distanceToSqr(target) > 144
                || body == null || body.distanceToSqr(target) >= 100 || !PowerCombat.hasLoadedLineOfSight(body, target)
                || !(actor.level() instanceof ServerLevel level) || level.getEntity(target.getUUID()) != target) return null;
        var record = MonarchRetainers.record(actor, body, lease);
        var profile = NativeSocietyMonarchAccess.profile(hunter);
        if (record.isEmpty() || !authenticated(hunter, profile) || !NativeSocietyMonarchAccess.researchAllowed(hunter)) return null;
        float health = target.getHealth() + target.getAbsorptionAmount();
        if (!Float.isFinite(health) || health <= 0) return null;
        return new Assistance(hunter, body, lease, target, profile, record.get(), health);
    }

    public static final class Assistance {
        private final HunterEntity hunter;
        private final LivingEntity body, target;
        private final PowerEngine.StepLease lease;
        private final SocietyHunterProfile profile;
        private final UUID record;
        private final long tick;
        private final float health;
        private boolean consumed;
        private Assistance(HunterEntity hunter, LivingEntity body, PowerEngine.StepLease lease, LivingEntity target,
                           SocietyHunterProfile profile, UUID record, float health) {
            this.hunter = hunter; this.body = body; this.lease = lease; this.target = target;
            this.profile = profile; this.record = record; this.health = health;
            tick = hunter.getServer().overworld().getGameTime();
        }
        public boolean complete() {
            if (consumed) return false;
            consumed = true;
            if (hunter.getServer() == null || !hunter.getServer().isSameThread()
                    || hunter.getServer().overworld().getGameTime() != tick || !authenticated(hunter, profile)
                    || !NativeSocietyMonarchAccess.researchAllowed(hunter) || !PowerRuntime.ownsPaidMonarchLease(hunter, lease)
                    || !MonarchRetainers.record(hunter, body, lease).filter(record::equals).isPresent()
                    || hunter.level() != target.level() || ((ServerLevel) hunter.level()).getEntity(target.getUUID()) != target
                    || temporary(target) || PowerTargets.ally(hunter, target)) return false;
            float loss = health - target.getHealth() - target.getAbsorptionAmount();
            if (!Float.isFinite(loss) || loss <= 0) return false;
            var previous = ((NativeGrowthCarrier) (Object) profile).hg$getMonarch();
            return update(hunter, profile, previous, previous.army().observe(record, target.getUUID(), lease.nativeCastIdentity(), tick, previous.retainers()));
        }
    }

    /** Called by the existing summon owner immediately before its terminal discard, never ordinary lease cleanup. */
    public static boolean defeated(LivingEntity actor, LivingEntity body, PowerEngine.StepLease lease) {
        if (!(actor instanceof HunterEntity hunter) || body == null || body.getHealth() > 0 || !body.isDeadOrDying()
                || lease == null || !MonarchTechniques.SHADOW_RETINUE.equals(lease.abilityId())
                || !PowerRuntime.ownsPaidMonarchLease(actor, lease)) return false;
        var record = MonarchRetainers.terminalRecord(actor, body, lease);
        var profile = NativeSocietyMonarchAccess.profile(hunter);
        if (record.isEmpty() || !authenticated(hunter, profile)) return false;
        var previous = ((NativeGrowthCarrier) (Object) profile).hg$getMonarch();
        return update(hunter, profile, previous, previous.army().defeated(record.get(), hunter.getServer().overworld().getGameTime()));
    }

    private static boolean authenticated(HunterEntity hunter, SocietyHunterProfile profile) {
        return profile != null && NativeSocietyMonarchAccess.profile(hunter) == profile
                && NativeSocietyMonarchAccess.identity(hunter.getServer(), profile).filter("shadow"::equals).isPresent();
    }
    private static boolean temporary(LivingEntity target) {
        var tags = target.getPersistentData();
        return tags.contains("huntersgates_summoner") || tags.getBoolean("huntersgates_temporary_summon")
                || tags.getBoolean("huntersgates_mastery_farm");
    }
    private static boolean update(HunterEntity hunter, SocietyHunterProfile profile, NativeMonarchState expected, NativeShadowArmy next) {
        if (!authenticated(hunter, profile)) return false;
        var carrier = (NativeGrowthCarrier) (Object) profile;
        if (carrier.hg$getMonarch() != expected || expected.revision() == Long.MAX_VALUE || expected.army().equals(next)) return false;
        var owner = NativeSocietyMonarchAccess.owner(hunter.getServer(), profile);
        if (owner == null) return false;
        carrier.hg$setMonarch(expected.withArmy(next)); owner.setDirty(); return true;
    }

    public static List<String> describe(HunterEntity hunter) {
        var profile = NativeSocietyMonarchAccess.profile(hunter);
        if (!authenticated(hunter, profile)) return List.of("An authenticated Shadow sovereign is required to inspect its army.");
        var state = ((NativeGrowthCarrier) (Object) profile).hg$getMonarch(); var army = state.army();
        long now = hunter.getServer().overworld().getGameTime();
        long recovering = state.retainers().stream().filter(r -> army.recovering(r.id(), now)).count();
        var lines = new ArrayList<String>();
        lines.add("Shadow army: " + state.retainers().size() + "/" + army.rosterCapacity() + " earned retainers; up to "
                + army.activeLimit() + " active paid deployments; " + recovering + " recovering.");
        lines.add("Command: " + (army.commandLearned() ? "learned" : Math.min(12, army.battles().size()) + "/12 useful outcomes, "
                + Math.min(4, army.targets()) + "/4 opponents, " + Math.min(3, army.encounters()) + "/3 encounters")
                + ". Unlocks 32 stored retainers, four active bodies and native focus, guard and recall orders.");
        lines.add("Legion: " + (army.legionLearned() ? "learned" : army.battles().size() + "/24 useful outcomes, "
                + Math.min(8, army.targets()) + "/8 opponents, " + Math.min(6, army.encounters()) + "/6 encounters")
                + ". Unlocks 128 stored retainers and six active bodies within finite summon and regional budgets.");
        String general = army.general() == null ? "unearned: one retainer needs four useful outcomes, three opponents and three encounters"
                : state.retainers().stream().filter(r -> r.id().equals(army.general())).map(NativeMonarchState.Retainer::name).findFirst().orElseThrow();
        lines.add("General: " + general + ". Its command role and saved " + army.doctrine().name().toLowerCase(java.util.Locale.ROOT)
                + " doctrine activate with Command; a defeated general recovers in 15 seconds, other records in 30 seconds.");
        lines.add("Only actual paid retainer hits earn service. One opponent counts once per encounter; encounters need over 30 seconds without useful retainer combat. Death never refunds a cast or recreates a body.");
        return List.copyOf(lines);
    }

    public static void stopped(MinecraftServer server) { WORLDS.remove(server); }
}
