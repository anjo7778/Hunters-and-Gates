package com.huntersandgates.immersion;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.tournament.TournamentService;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.fml.ModList;
import net.solocraft.entity.HunterEntity;

/** Deliberate local mana sense: server only, no glowing, chunk loads, or private stat payload. */
public final class ManaPerceptionService {
    public record Result(boolean ok, String message) {}
    private static final Map<ServerPlayer,Long> LAST = new WeakHashMap<>();
    private ManaPerceptionService() {}

    private static boolean eligible(ServerPlayer observer) {
        return observer != null && observer.getServer()!=null && observer.getServer().isSameThread()
                && observer.isAlive() && !observer.isRemoved() && !observer.isSpectator()
                && NativeHunterAccess.isAwakened(observer) && !TournamentService.protectedEntity(observer);
    }

    // A hidden body must not consume one of the 32 local inspection slots.
    // Keep the same inexpensive checks for both the broad query and a direct
    // inspection. Only the bounded inspection does tracing and profile reads.
    private static boolean visibleCandidate(ServerPlayer observer, LivingEntity target) {
        return target != null && target != observer && target.level()==observer.level()
                && target.isAlive() && !target.isRemoved() && !target.isSpectator() && !target.isInvisible();
    }

    public static ManaPerceptionPolicy.Signal inspect(ServerPlayer observer, LivingEntity target) {
        if (!eligible(observer) || !visibleCandidate(observer,target)
                || TournamentService.protectedEntity(target)) return ManaPerceptionPolicy.Signal.NONE;
        double range = ManaPerceptionPolicy.range(NativeHunterAccess.perception(observer));
        if (observer.distanceToSqr(target)>range*range || !PowerCombat.hasLoadedLineOfSight(observer,target))
            return ManaPerceptionPolicy.Signal.NONE;
        if (MagicalBeastImmunity.isMagicalBeast(target)) return ManaPerceptionPolicy.Signal.MAGICAL_BEAST;
        if (target instanceof HunterEntity hunter && ModList.get().isLoaded("hunter_society"))
            return NativeManaSignals.signal(hunter);
        if (target instanceof ServerPlayer player && NativeHunterAccess.isAwakened(target)) {
            var controlled=com.huntersandgates.families.sans.ranged.RangedPresence.forVisibleWitness(player);
            if(controlled.isPresent())return controlled.orElseThrow();
            return ManaPerceptionPolicy.Signal.INDETERMINATE;
        }
        return ManaPerceptionPolicy.Signal.NONE;
    }

    public static Result sense(ServerPlayer observer) {
        if (!eligible(observer)) return new Result(false,"Mana sense requires an active awakened Hunter outside protected tournament activity.");
        long now = observer.level().getGameTime();
        Long last = LAST.get(observer);
        if (last != null && now >= last && now-last < ManaPerceptionPolicy.COOLDOWN_TICKS)
            return new Result(false,"Mana sense is recovering.");
        LAST.put(observer,now);
        double range = ManaPerceptionPolicy.range(NativeHunterAccess.perception(observer));
        var candidates = observer.level().getEntitiesOfClass(LivingEntity.class,
                observer.getBoundingBox().inflate(range),
                target -> visibleCandidate(observer,target)
                        && observer.distanceToSqr(target)<=range*range)
                .stream().sorted(Comparator.comparingDouble((LivingEntity e) -> observer.distanceToSqr(e))
                        .thenComparing(LivingEntity::getUUID)).limit(32).toList();
        var counts = new EnumMap<ManaPerceptionPolicy.Signal,Integer>(ManaPerceptionPolicy.Signal.class);
        int observed = 0;
        for (var candidate : candidates) {
            var signal = inspect(observer,candidate);
            if (signal == ManaPerceptionPolicy.Signal.NONE) continue;
            counts.merge(signal,1,Integer::sum);
            if (++observed >= ManaPerceptionPolicy.MAX_VISIBLE_SIGNALS) break;
        }
        if (observed == 0) return new Result(true,"Mana sense: no readable visible signature nearby. This does not prove the area is safe.");
        var result = new java.util.StringJoiner("; ", "Mana sense (approximate, visible only): ", ".");
        for (var entry : counts.entrySet())
            result.add(entry.getValue() + " " + entry.getKey().name()
                    .toLowerCase(java.util.Locale.ROOT).replace('_',' '));
        return new Result(true,result.toString());
    }
}
