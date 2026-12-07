package com.huntersandgates.monarch;

import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.policy.PowerHolder;
import com.huntersandgates.society.NativeSocietyShadowRetainers;
import com.huntersandgates.society.SocietyPowerAccess;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.fml.ModList;
import net.solocraft.entity.HunterEntity;

/**
 * Read-only earned roster plans and transient bindings for the existing summon runtime.
 * A lease's invocation ID is not payment. PowerRuntime may call bind only inside its matching
 * NativeCastCommits.afterCommit callback, after checking the positive, unborrowed native receipt.
 * This class never creates, admits, ticks, funds or persists a deployment entity.
 */
public final class MonarchRetainers {
    public record Deployment(UUID id, String entityType, String name, boolean ranged, MonarchFormationRules.Role role) {
        public Deployment(UUID id, String entityType, String name, boolean ranged) {
            this(id, entityType, name, ranged, MonarchFormationRules.Role.STANDARD);
        }
        public Deployment {
            if (id == null || role == null || id.equals(new UUID(0, 0)) || !SAFE_TYPES.contains(entityType)
                    || name == null || name.isBlank() || name.length() > 64
                    || name.chars().anyMatch(c -> Character.isISOControl(c) || c == 167))
                throw new IllegalArgumentException("Invalid reviewed Monarch deployment");
        }
    }
    private static final Set<String> SAFE_TYPES = Set.of("minecraft:skeleton", "minecraft:phantom", "minecraft:wolf",
            "minecraft:polar_bear", "huntersgates:young_dragon");
    private static final Map<String, String> SOURCES = Map.of("monarch_shadow_retinue", "shadow",
            "monarch_destruction_manifestation", "destruction", "monarch_evolution_pack", "evolution");
    private static final int MAX_BINDINGS = 1536;
    private record Key(PowerHolder owner, UUID record) {}
    private static final class Binding {
        final Key key;
        final WeakReference<LivingEntity> actor, body;
        final PowerEngine.StepLease lease;
        final Deployment deployment;
        final long tick;
        Binding(Key key, LivingEntity actor, LivingEntity body, PowerEngine.StepLease lease, Deployment deployment) {
            this.key = key; this.actor = new WeakReference<>(actor); this.body = new WeakReference<>(body);
            this.lease = lease; this.deployment = deployment; tick = actor.level().getGameTime();
        }
        boolean live() {
            var owner = actor.get(); var entity = body.get();
            if (owner == null || entity == null || owner.level() != entity.level() || !owner.isAlive()
                    || owner.isRemoved() || !entity.isAlive() || entity.isRemoved() || !lease.valid(owner)
                    || !(owner.level() instanceof ServerLevel level)) return false;
            return entity.isAddedToLevel() ? level.getEntity(entity.getUUID()) == entity : level.getGameTime() == tick;
        }
    }
    private static final Map<MinecraftServer, LinkedHashMap<Key, Binding>> BINDINGS = new IdentityHashMap<>();
    private static final Map<LivingEntity, Binding> BODIES = new WeakHashMap<>();
    private static final Map<LivingEntity, List<Binding>> OWNERS = new WeakHashMap<>();
    private MonarchRetainers() {}

    public static boolean source(String abilityId) { return SOURCES.containsKey(abilityId); }

    /** Authored work remains finite; earned Shadow tiers affect only their original NPC adapter. */
    public static int activeLimit(LivingEntity actor) {
        return actor instanceof HunterEntity && ModList.get().isLoaded("hunter_society")
                && MonarchNativeAccess.identity(actor).filter("shadow"::equals).isPresent()
                ? Math.clamp(NativeSocietyShadowRetainers.activeLimit(actor), 3, 6)
                : MonarchFormationRules.ACTIVE_LIMIT;
    }

    /** Keep the original three-body tournament admission floor and the existing division ceiling. */
    public static int admissionCount(LivingEntity actor, PowerCatalog.Step step) {
        int authored = step.integer("count", 1);
        var ability = PowerCatalog.get().abilities().get(MonarchTechniques.SHADOW_RETINUE);
        if (ability == null || ability.steps().size() != 1 || ability.steps().getFirst() != step)
            return authored;
        int requested = Math.min(authored, activeLimit(actor));
        if (com.huntersandgates.tournament.TournamentSuppression.limited(actor))
            requested = Math.min(requested, Math.max(3,
                    com.huntersandgates.tournament.TournamentSuppression.summonLimit(actor)));
        return requested;
    }

    public static List<Deployment> plan(LivingEntity actor, PowerEngine.StepLease lease, int maximum) {
        if (maximum < 1 || !qualified(actor, lease)) return List.of();
        var plans = owned(actor, SOURCES.get(lease.abilityId()));
        var holder = holder(actor); if (holder == null || plans.isEmpty()) return List.of();
        if (!lease.abilityId().equals(MonarchTechniques.SHADOW_RETINUE)) {
            var guard = MonarchArmyOrders.defensive(actor);
            if (guard.isEmpty()) return List.of();
            plans = MonarchFormationRules.formation(plans, Deployment::role, guard.get());
        }
        var current = BINDINGS.get(actor.getServer());
        var result = new ArrayList<Deployment>();
        // Shadow's authoritative roster is already ordered by ready general, service and doctrine.
        // Do not randomize that command decision using a cast UUID.
        int live = (int) OWNERS.getOrDefault(actor, List.of()).stream().filter(Binding::live).count();
        int available = Math.max(0, activeLimit(actor) - live);
        for (int i = 0; i < plans.size() && result.size() < Math.min(available, maximum); i++) {
            var plan = plans.get(i);
            var binding = current == null ? null : current.get(new Key(holder, plan.id()));
            if (binding == null || !binding.live()) result.add(plan);
        }
        return List.copyOf(result);
    }

    /** Reserve before addFreshEntity, so a reentrant join cannot deploy one earned record twice. */
    public static boolean bind(LivingEntity actor, PowerEngine.StepLease lease, LivingEntity body, Deployment deployment) {
        if (!qualified(actor, lease) || lease.nativeCastIdentity() == null || body == null || deployment == null
                || body == actor || body.level() != actor.level() || body.isAddedToLevel() || body.isRemoved()
                || BODIES.containsKey(body) || !BuiltInRegistries.ENTITY_TYPE.getKey(body.getType()).toString().equals(deployment.entityType())
                || !owned(actor, SOURCES.get(lease.abilityId())).contains(deployment)) return false;
        var holder = holder(actor); if (holder == null) return false;
        var world = BINDINGS.computeIfAbsent(actor.getServer(), ignored -> new LinkedHashMap<>());
        var key = new Key(holder, deployment.id()); var old = world.get(key);
        if (old != null && old.live()) return false;
        if (old != null) retire(world, old);
        // A bounded rotating cleanup prevents stale bodies from exhausting future admissions.
        for (int work = 0, limit = Math.min(12, world.size()); work < limit; work++) {
            var entry = world.pollFirstEntry(); if (entry == null) break;
            if (entry.getValue().live()) world.put(entry.getKey(), entry.getValue());
            else retire(world, entry.getValue());
        }
        var ownerBindings = OWNERS.computeIfAbsent(actor, ignored -> new ArrayList<>());
        ownerBindings.removeIf(binding -> !binding.live());
        if (world.size() >= MAX_BINDINGS || ownerBindings.size() >= activeLimit(actor)) return false;
        var binding = new Binding(key, actor, body, lease, deployment);
        world.put(key, binding); BODIES.put(body, binding); ownerBindings.add(binding);
        body.setCustomName(Component.literal(deployment.name())); body.setCustomNameVisible(true);
        return true;
    }

    public static boolean ranged(LivingEntity body) {
        var binding = body == null ? null : BODIES.get(body);
        return binding != null && binding.body.get() == body && binding.live() && binding.deployment.ranged();
    }

    /** A tactical role can only come from the original live authenticated binding. */
    public static MonarchFormationRules.Role role(LivingEntity body) {
        var binding = body == null ? null : BODIES.get(body);
        return binding != null && binding.body.get() == body && binding.live()
                ? binding.deployment.role() : MonarchFormationRules.Role.STANDARD;
    }

    /** Service evidence must name the exact still-live paid body, owner and original summon lease. */
    public static Optional<UUID> record(LivingEntity actor, LivingEntity body, PowerEngine.StepLease lease) {
        var binding = authenticated(actor, body, lease);
        return binding != null && binding.live() ? Optional.of(binding.deployment.id()) : Optional.empty();
    }

    /** All three cohort tactics require the exact original paid runtime binding, never an entity tag or a copied plan. */
    public static Optional<Deployment> boundDeployment(LivingEntity actor, LivingEntity body, PowerEngine.StepLease lease) {
        if (!qualified(actor, lease) || body == null || body.level() != actor.level()
                || !com.huntersandgates.platform.PowerRuntime.ownsPaidMonarchLease(actor, lease)) return Optional.empty();
        var binding = BODIES.get(body);
        return binding != null && binding.actor.get() == actor && binding.body.get() == body && binding.lease == lease && binding.live()
                ? Optional.of(binding.deployment) : Optional.empty();
    }

    /** Native target/melee paths do not pass through addon effect targeting.
     * Only the actual owner's still-live, paid NPC Shadow binding is protected.
     * Copied tags, other casters and expired sources never gain this permission. */
    public static boolean protectsOwnedShadow(Entity actor, LivingEntity body) {
        if (!(actor instanceof HunterEntity hunter) || body == null
                || !ModList.get().isLoaded("hunter_society")) return false;
        var binding = BODIES.get(body);
        return binding != null && record(hunter, body, binding.lease).isPresent();
    }

    /** Only the runtime's final disposition of its own defeated body may place a record in recovery. */
    public static Optional<UUID> terminalRecord(LivingEntity actor, LivingEntity body, PowerEngine.StepLease lease) {
        var binding = authenticated(actor, body, lease);
        return binding != null && body.getHealth() <= 0 && !body.isRemoved() && body.isAddedToLevel()
                && actor.level() instanceof ServerLevel level && level.getEntity(body.getUUID()) == body
                ? Optional.of(binding.deployment.id()) : Optional.empty();
    }

    private static Binding authenticated(LivingEntity actor, LivingEntity body, PowerEngine.StepLease lease) {
        if (!qualified(actor, lease) || body == null || body.level() != actor.level()
                || !MonarchTechniques.SHADOW_RETINUE.equals(lease.abilityId())
                || !com.huntersandgates.platform.PowerRuntime.ownsPaidMonarchLease(actor, lease)) return null;
        var binding = BODIES.get(body);
        return binding != null && binding.actor.get() == actor && binding.body.get() == body && binding.lease == lease
                ? binding : null;
    }

    /** Called immediately before the existing temporary-summon death handler discards this exact body. */
    public static void defeated(LivingEntity body) {
        var binding = body == null ? null : BODIES.get(body);
        if (binding == null || !ModList.get().isLoaded("hunter_society")) return;
        var actor = binding.actor.get();
        if (terminalRecord(actor, body, binding.lease).isPresent())
            NativeSocietyShadowRetainers.defeated(actor, body, binding.lease);
    }

    /** Failed joins, failed timed admission and ordinary lease cleanup retire only their own bindings. */
    public static void release(LivingEntity actor, PowerEngine.StepLease lease) {
        if (actor == null || actor.getServer() == null || !actor.getServer().isSameThread() || lease == null) return;
        var world = BINDINGS.get(actor.getServer()); var owned = OWNERS.get(actor);
        if (world == null || owned == null) return;
        for (var binding : List.copyOf(owned)) if (binding.lease == lease) retire(world, binding);
        if (world.isEmpty()) BINDINGS.remove(actor.getServer());
    }

    private static void retire(Map<Key, Binding> world, Binding binding) {
        world.remove(binding.key, binding);
        var body = binding.body.get(); if (body != null) BODIES.remove(body, binding);
        var actor = binding.actor.get(); var owner = actor == null ? null : OWNERS.get(actor);
        if (owner != null) { owner.remove(binding); if (owner.isEmpty()) OWNERS.remove(actor); }
    }

    private static boolean qualified(LivingEntity actor, PowerEngine.StepLease lease) {
        if (actor == null || lease == null || !(actor.level() instanceof ServerLevel level) || !level.getServer().isSameThread()
                || !lease.valid(actor) || lease.step().type() != PowerCatalog.Operator.SUMMON) return false;
        String identity = SOURCES.get(lease.abilityId());
        return identity != null && MonarchNativeAccess.identity(actor).filter(identity::equals).isPresent()
                && (!identity.equals("shadow") || actor instanceof HunterEntity);
    }

    private static List<Deployment> owned(LivingEntity actor, String identity) {
        if (identity.equals("shadow")) return actor instanceof HunterEntity hunter && ModList.get().isLoaded("hunter_society")
                ? NativeSocietyShadowRetainers.deployments(hunter, 128) : List.of();
        return MonarchLineages.deployments(actor, identity, MonarchFormationRules.ROSTER_LIMIT);
    }

    private static PowerHolder holder(LivingEntity actor) {
        return actor instanceof ServerPlayer player ? PowerHolder.player(player.getUUID())
                : actor instanceof HunterEntity hunter ? SocietyPowerAccess.holder(hunter) : null;
    }

    public static void stopped(MinecraftServer server) {
        var world = BINDINGS.remove(server);
        if (world != null) for (var binding : List.copyOf(world.values())) retire(world, binding);
    }
}
