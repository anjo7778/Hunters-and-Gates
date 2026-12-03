package com.huntersandgates.families.sans;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.power.PowerCombat;
import java.util.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** One-landing relief for height actually added by a paid Judgment motion.
 * It never resets fallDistance, changes gravity, cancels damage or persists to disk.
 * Cancellation retains a short consequence grace: ending a cast must not add a
 * separate, unbudgeted fall hit to the victim it has already lifted. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class SansJudgmentFalls {
    private record Tracked(ServerLevel level,SansJudgmentFallAllowance allowance) {}
    private static final Map<LivingEntity,Tracked> TRACKED=new WeakHashMap<>();
    private SansJudgmentFalls() {}

    /** Called only after the movement token verifies the actual server displacement.
     * Source liveness is intentionally not required here: a native relocation hook
     * may revoke the source after the lift has already happened. */
    public static void recordRise(UUID source,LivingEntity target,double actualDeltaY) {
        if(source==null||target==null||!target.isAlive()||target.isRemoved()
                ||!(target.level() instanceof ServerLevel level)||!level.getServer().isSameThread()
                ||!SansJudgmentFallAllowance.validRise(actualDeltaY)||!Float.isFinite(target.fallDistance)||target.fallDistance<0)return;
        long now=level.getGameTime();String dimension=level.dimension().location().toString();
        var tracked=TRACKED.get(target);
        if(tracked!=null) {
            // A small landing may never have emitted LivingFallEvent. Inspect
            // the actual departure feet, not the stale onGround flag left by a teleport.
            boolean landed=now>tracked.allowance.lastRise()
                    &&target.onGround()&&supported(level,target,target.getBoundingBox().move(0,-actualDeltaY,0));
            if(tracked.level!=level||!tracked.allowance.observe(target.getUUID(),dimension,now,
                    target.fallDistance,landed,nativeReset(target))) {
                TRACKED.remove(target);tracked=null;
            }
        }
        if(tracked==null) {
            tracked=new Tracked(level,new SansJudgmentFallAllowance(target.getUUID(),dimension,target.fallDistance));
            TRACKED.put(target,tracked);
        }
        tracked.allowance.record(source,actualDeltaY,now);
    }

    /** The native fall calculation, safe-fall attribute and multiplier still apply. */
    @SubscribeEvent(priority=EventPriority.LOWEST,receiveCanceled=true)
    public static void fall(LivingFallEvent event) {
        var target=event.getEntity();if(!(target.level() instanceof ServerLevel level))return;
        var tracked=TRACKED.remove(target);if(tracked==null||tracked.level!=level)return;
        float distance=tracked.allowance.consume(target.getUUID(),level.dimension().location().toString(),
                level.getGameTime(),event.getDistance());
        if(!event.isCanceled()&&distance<event.getDistance())event.setDistance(distance);
    }

    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        for(var entry:List.copyOf(TRACKED.entrySet())) {
            var target=entry.getKey();var tracked=entry.getValue();
            if(tracked.level.getServer()!=event.getServer())continue;
            if(target==null||!target.isAlive()||target.isRemoved()||target.level()!=tracked.level) {
                TRACKED.remove(target);continue;
            }
            long now=tracked.level.getGameTime();
            // On the lift's own tick onGround can still describe the old location.
            boolean landed=now>tracked.allowance.lastRise()&&target.onGround()
                    &&supported(tracked.level,target,target.getBoundingBox());
            if(!tracked.allowance.observe(target.getUUID(),tracked.level.dimension().location().toString(),
                    now,target.fallDistance,landed,nativeReset(target)))TRACKED.remove(target);
        }
    }

    private static boolean supported(ServerLevel level,LivingEntity target,AABB body) {
        var feet=new AABB(body.minX+.001,body.minY-.03,body.minZ+.001,
                body.maxX-.001,body.minY,body.maxZ-.001);
        // Unavailable terrain is not evidence of a landing. The guarded view
        // also prevents neighbor-reading collision shapes from loading chunks.
        return PowerCombat.loadedClearance(level,target,feet)==PowerCombat.LoadedClearance.BLOCKED;
    }
    private static boolean nativeReset(LivingEntity target) {
        return target.isInWaterOrBubble()||target.onClimbable()||target.isFallFlying()||target.isPassenger()
                ||target.hasEffect(MobEffects.SLOW_FALLING)||target.hasEffect(MobEffects.LEVITATION);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void death(LivingDeathEvent event) {TRACKED.remove(event.getEntity());}
    @SubscribeEvent public static void departed(EntityLeaveLevelEvent event) {TRACKED.remove(event.getEntity());}
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) {
        TRACKED.entrySet().removeIf(e->e.getValue().level.getServer()==event.getServer());
    }
}

/** Pure accounting for one target/dimension's current airborne interval. */
final class SansJudgmentFallAllowance {
    static final long GRACE_TICKS=80;
    static final double MAX_SOURCE_RISE=36,MAX_STEP_RISE=12;
    private record Credit(double rise,long lastRise) {}
    private final UUID target;
    private final String dimension;
    private final float preexistingFall;
    private final Map<UUID,Credit> sources=new LinkedHashMap<>();
    private float observedFall;
    private long lastRise=Long.MIN_VALUE;

    SansJudgmentFallAllowance(UUID target,String dimension,float preexistingFall) {
        this.target=Objects.requireNonNull(target);this.dimension=Objects.requireNonNull(dimension);
        if(!Float.isFinite(preexistingFall)||preexistingFall<0)throw new IllegalArgumentException("Invalid existing fall distance");
        this.preexistingFall=this.observedFall=preexistingFall;
    }
    static boolean validRise(double rise) {return Double.isFinite(rise)&&rise>0&&rise<=MAX_STEP_RISE;}
    long lastRise() {return lastRise;}
    boolean record(UUID source,double actualRise,long now) {
        if(source==null||!validRise(actualRise)||now<0||now<lastRise)return false;
        prune(now);
        var previous=sources.get(source);double before=previous==null?0:previous.rise;
        double added=Math.min(MAX_SOURCE_RISE-before,actualRise);
        if(added<=0)return false; // A full allowance cannot extend its own expiry.
        sources.put(source,new Credit(before+added,now));lastRise=now;return true;
    }
    boolean observe(UUID target,String dimension,long now,float nativeFall,boolean landed,boolean nativeReset) {
        if(!matches(target,dimension)||!Float.isFinite(nativeFall)||nativeFall<0||now<lastRise)return false;
        if(now>lastRise&&(landed||nativeReset||nativeFall+.0001f<observedFall)) {sources.clear();return false;}
        observedFall=nativeFall;prune(now);return !sources.isEmpty();
    }
    float consume(UUID target,String dimension,long now,float distance) {
        if(!matches(target,dimension))return distance;
        prune(now);double rise=sources.values().stream().mapToDouble(Credit::rise).sum();sources.clear();
        if(!Float.isFinite(distance)||distance<=0)return distance;
        // Landing above the original departure height must not erase a fall
        // already underway when the first forced rise occurred. Other mods may
        // have reduced distance further; this method must never increase it.
        return (float)Math.min(distance,Math.max(preexistingFall,distance-rise));
    }
    private boolean matches(UUID target,String dimension) {return this.target.equals(target)&&this.dimension.equals(dimension);}
    private void prune(long now) {sources.values().removeIf(c->now<c.lastRise||now-c.lastRise>=GRACE_TICKS);}
}
