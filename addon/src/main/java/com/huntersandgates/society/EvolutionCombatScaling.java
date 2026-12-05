package com.huntersandgates.society;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.progression.NativePhysicalObservations;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Function;
import java.util.function.BiFunction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * One shared projection for independently owned player, NPC and monster state. Native hit admission,
 * dodge, blocking, armor, invulnerability and death remain authoritative. There
 * is no second HP balance and no mutation of the server tick rate or attributes.
 */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class EvolutionCombatScaling {
    private static final Map<MinecraftServer, Map<String, BiFunction<LivingEntity, LivingDamageEvent.Pre, EvolutionCombatMath.Scale>>>
            RESOLVERS = new WeakHashMap<>();
    private static final Map<LivingDamageEvent.Pre, Boolean> APPLIED = new WeakHashMap<>();

    /** Return null from a resolver for actors it does not own. */
    public static void registerResolver(MinecraftServer server, String id,
                                        Function<LivingEntity, EvolutionCombatMath.Scale> resolver) {
        if (resolver == null) throw new IllegalArgumentException("Invalid combat resolver");
        registerContextResolver(server, id, (actor, event) -> resolver.apply(actor));
    }

    /** Source-specific native projections share this one final relative-damage calculation. */
    public static void registerContextResolver(MinecraftServer server, String id,
            BiFunction<LivingEntity, LivingDamageEvent.Pre, EvolutionCombatMath.Scale> resolver) {
        if (server == null || !server.isSameThread() || id == null || id.isBlank()
                || id.length() > 128 || resolver == null) throw new IllegalArgumentException("Invalid combat resolver");
        var map = RESOLVERS.computeIfAbsent(server, unused -> new LinkedHashMap<>());
        if (!map.containsKey(id) && map.size() >= 16) throw new IllegalStateException("Too many combat resolvers");
        map.put(id, resolver);
    }

    /** HIGH precedes equipment/arena LOWEST fatal-hit protections. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void damage(LivingDamageEvent.Pre event) {
        LivingEntity target = event.getEntity();
        if (!(target.level() instanceof ServerLevel level) || !level.getServer().isSameThread()
                || !target.isAlive() || target.isRemoved() || event.getNewDamage() <= 0
                || !Float.isFinite(event.getNewDamage())
                || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        var map = RESOLVERS.get(level.getServer());
        if (map == null || map.isEmpty() || APPLIED.put(event, Boolean.TRUE) != null) return;
        LivingEntity attacker = damageOwner(event.getSource(), level);
        // Environmental damage and administrative kills do not manufacture an
        // attacking progression identity or an implicit supernatural defense.
        if (attacker == null) return;
        var output = resolve(map, attacker, event);
        var durability = resolve(map, target, event);
        if (output == null || durability == null) return; // conflicting ownership: preserve native result
        float input = event.getNewDamage();
        float projected = EvolutionCombatMath.damage(input, output, durability);
        if (Float.isFinite(projected) && projected >= 0) {
            event.setNewDamage(projected);
            NativePhysicalObservations.projected(event, attacker, input, event.getNewDamage(), output, durability);
        }
    }

    private static EvolutionCombatMath.Scale resolve(
            Map<String, BiFunction<LivingEntity, LivingDamageEvent.Pre, EvolutionCombatMath.Scale>> map,
            LivingEntity actor, LivingDamageEvent.Pre event) {
        EvolutionCombatMath.Scale found = null;
        for (var resolver : map.values()) {
            var candidate = resolver.apply(actor, event);
            if (candidate == null) continue;
            if (found != null) return null;
            found = candidate;
        }
        return found == null ? EvolutionCombatMath.Scale.IDENTITY : found;
    }

    private static LivingEntity damageOwner(DamageSource source, ServerLevel level) {
        Entity direct = source.getDirectEntity();
        Entity claimed = source.getEntity();
        if (direct instanceof Projectile projectile) {
            Entity actual = projectile.getOwner();
            if (claimed != null && actual != null && claimed != actual) return null;
            if (claimed == null) claimed = actual;
        }
        if (claimed == null && direct instanceof LivingEntity) claimed = direct;
        return claimed instanceof LivingEntity living && living.level() == level
                && living.isAlive() && !living.isRemoved() ? living : null;
    }

    @SubscribeEvent public static void stopped(ServerStoppedEvent event) {
        RESOLVERS.remove(event.getServer());
        APPLIED.clear();
    }

    private EvolutionCombatScaling() {}
}
