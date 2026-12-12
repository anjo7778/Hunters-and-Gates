package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Bounded, loaded native hostile observations for one owner and cast session.
 * No damage, targeting permission, action, prediction payment or ability grant.
 * Revalidate original targets at commitment; never substitute an unseen target
 * after a plan is paid. Anonymous hostile geometry does not reveal identity. */
public final class RangedCombatObservation {
    public static final int MAX_CANDIDATES=128,MAX_TARGETS=32;
    private static final double MAX_RANGE=128;
    public record Target(UUID id,Vec3 position,Vec3 eye,AABB body,Vec3 observedVelocity,
            float health,float absorption,boolean focused) {}
    private final LivingEntity actor;
    private final ServerLevel level;
    private final UUID session;
    private final long tick;
    private final int serverTick;
    private final double range;
    private final Predicate<LivingEntity> nativeEncounterBoundary;
    private final List<Target> targets;
    private final Map<UUID,LivingEntity> originalBodies;
    private final int candidates;
    private RangedCombatObservation(LivingEntity actor,ServerLevel level,UUID session,long tick,double range,
            Predicate<LivingEntity> nativeEncounterBoundary,List<Target> targets,Map<UUID,LivingEntity> originalBodies,int candidates){
        this.actor=actor;this.level=level;this.session=session;this.tick=tick;this.range=range;
        serverTick=level.getServer().getTickCount();
        this.nativeEncounterBoundary=nativeEncounterBoundary;this.targets=List.copyOf(targets);
        this.originalBodies=Map.copyOf(originalBodies);this.candidates=candidates;
    }
    private static boolean finite(Vec3 point){return point!=null&&Double.isFinite(point.lengthSqr());}
    private static boolean usable(LivingEntity actor,ServerLevel level){
        return actor!=null&&actor.level()==level&&level.getServer().isSameThread()
                &&actor.isAlive()&&!actor.isRemoved()&&!actor.isSpectator()&&finite(actor.position())
                &&PowerCombat.eligible(actor,PowerFamily.SANS)&&level.isPositionEntityTicking(actor.blockPosition());
    }
    private static boolean visibleHostile(LivingEntity actor,ServerLevel level,LivingEntity target,double range,
            Predicate<LivingEntity> boundary,boolean focused){
        return target!=null&&target!=actor&&target.level()==level&&target.isAlive()&&!target.isRemoved()
                &&!target.isSpectator()&&!target.isInvisible()&&finite(target.position())&&finite(target.getEyePosition())
                &&Float.isFinite(target.getHealth())&&Float.isFinite(target.getAbsorptionAmount())
                &&target.getHealth()>0&&target.getAbsorptionAmount()>=0&&actor.distanceToSqr(target)<=range*range
                &&level.isPositionEntityTicking(target.blockPosition())&&level.getWorldBorder().isWithinBounds(target.getBoundingBox())
                &&RangedHostility.allowed(actor,target,focused)&&boundary.test(target)
                &&RangedWorldWorkBudget.tryUse(actor,new AABB(actor.getEyePosition(),target.getEyePosition()),
                    8+3*(int)Math.ceil(actor.getEyePosition().distanceTo(target.getEyePosition())))
                &&PowerCombat.hasLoadedLineOfSight(actor,target);
    }
    /** A server-owned focus is checked before the bounded area scan so crowds
     * of neutral bystanders cannot displace a genuinely visible focus target.
     * Invisible targets are conservatively excluded. Future earned sensing must
     * supply actual native reveal evidence; a setting cannot bypass this rule. */
    public static Optional<RangedCombatObservation> capture(LivingEntity actor,double range,UUID serverFocus,
            Predicate<LivingEntity> nativeEncounterBoundary){
        return capture(actor,range,serverFocus,nativeEncounterBoundary,MAX_TARGETS);
    }
    /** For actions whose existing targeting rule uses ONLY an explicit focus.
     * There is no area-completeness or other-target claim to prove: avoid
     * scanning/LOS-testing a crowd that the paid workload cannot use. The
     * original focused body still pays its full native LOS work and must pass
     * all original visibility, hostility, range and encounter guards. */
    static Optional<RangedCombatObservation> captureForAction(LivingEntity actor,double range,UUID serverFocus,
            Predicate<LivingEntity> nativeEncounterBoundary,int targetLimit){
        if(serverFocus==null)return capture(actor,range,null,nativeEncounterBoundary,targetLimit);
        if(!(actor!=null&&actor.level() instanceof ServerLevel level)||nativeEncounterBoundary==null
                ||targetLimit<1||targetLimit>MAX_TARGETS||!Double.isFinite(range)||range<=0||range>MAX_RANGE||!usable(actor,level))return Optional.empty();
        UUID session=PowerCombat.castSession(actor);long now=level.getGameTime();
        if(now<0||!(level.getEntity(serverFocus) instanceof LivingEntity focus)
                ||!visibleHostile(actor,level,focus,range,nativeEncounterBoundary,true)||!PowerCombat.isCurrentSession(actor,session))return Optional.empty();
        return Optional.of(new RangedCombatObservation(actor,level,session,now,range,nativeEncounterBoundary,
                List.of(observe(focus,true)),Map.of(serverFocus,focus),1));
    }
    /** Preceding paid-volley body hints only. Order the SAME bounded native
     * query, then apply every original current hostility/visibility/range/
     * encounter/work guard. Hints confer no focus or paid target permission.
     * Object identity prevents priority transfer through a replacement UUID. */
    static Optional<RangedCombatObservation> captureForContinuation(LivingEntity actor,double range,UUID serverFocus,
            Predicate<LivingEntity> boundary,int limit,List<LivingEntity> precedingBodies){
        if(precedingBodies==null||precedingBodies.size()>MAX_TARGETS||precedingBodies.stream().anyMatch(java.util.Objects::isNull))return Optional.empty();
        if(serverFocus!=null)return captureForAction(actor,range,serverFocus,boundary,limit);
        return capture(actor,range,null,boundary,limit,precedingBodies);
    }
    private static int precedingIndex(List<LivingEntity> bodies,LivingEntity candidate){
        for(int i=0;i<bodies.size();i++)if(bodies.get(i)==candidate)return i;
        return bodies.size();
    }
    /** Observe only the bounded number of original targets the caller can
     * actually use. This is a verified subset, never complete threat coverage.
     * Native storage inspection, focus, hostility and LOS guards stay intact. */
    public static Optional<RangedCombatObservation> capture(LivingEntity actor,double range,UUID serverFocus,
            Predicate<LivingEntity> nativeEncounterBoundary,int targetLimit){
        return capture(actor,range,serverFocus,nativeEncounterBoundary,targetLimit,List.of());
    }
    private static Optional<RangedCombatObservation> capture(LivingEntity actor,double range,UUID serverFocus,
            Predicate<LivingEntity> nativeEncounterBoundary,int targetLimit,List<LivingEntity> precedingBodies){
        if(!(actor!=null&&actor.level() instanceof ServerLevel level)||nativeEncounterBoundary==null
                ||targetLimit<1||targetLimit>MAX_TARGETS||!Double.isFinite(range)||range<=0||range>MAX_RANGE||!usable(actor,level))return Optional.empty();
        UUID session=PowerCombat.castSession(actor);long now=level.getGameTime();
        if(now<0)return Optional.empty();
        var candidates=new ArrayList<LivingEntity>();
        var bounds=actor.getBoundingBox().inflate(range);
        var query=RangedNativeEntities.query(actor,bounds,MAX_CANDIDATES);
        if(query.denial()!=RangedNativeEntities.Denial.NONE)return Optional.empty();
        // Observing a bounded verified subset is allowed; completeness is not
        // claimed. Focus remains separately validated before crowd selection.
        for(var entity:query.entities())if(entity instanceof LivingEntity living)candidates.add(living);
        candidates.sort(Comparator.<LivingEntity>comparingInt(body->precedingIndex(precedingBodies,body)).thenComparingDouble(actor::distanceToSqr).thenComparing(LivingEntity::getUUID));
        var selected=new ArrayList<Target>();
        var originalBodies=new HashMap<UUID,LivingEntity>();
        LivingEntity focus=serverFocus!=null&&level.getEntity(serverFocus) instanceof LivingEntity living?living:null;
        if(visibleHostile(actor,level,focus,range,nativeEncounterBoundary,true)){
            selected.add(observe(focus,true));originalBodies.put(focus.getUUID(),focus);
        }
        for(var target:candidates){
            if(selected.size()>=targetLimit)break;
            if(target!=focus&&visibleHostile(actor,level,target,range,nativeEncounterBoundary,false)){
                selected.add(observe(target,false));originalBodies.put(target.getUUID(),target);
            }
        }
        if(!PowerCombat.isCurrentSession(actor,session))return Optional.empty();
        return Optional.of(new RangedCombatObservation(actor,level,session,now,range,nativeEncounterBoundary,
                selected,originalBodies,candidates.size()));
    }
    private static Target observe(LivingEntity target,boolean focused){
        Vec3 velocity=target.getDeltaMovement();
        // At most three blocks/tick of *observed* motion can influence a later
        // bounded prediction. Never infer an unobserved skill or future input.
        if(!finite(velocity))velocity=Vec3.ZERO;
        else if(velocity.lengthSqr()>9)velocity=velocity.normalize().scale(3);
        return new Target(target.getUUID(),target.position(),target.getEyePosition(),target.getBoundingBox(),
                velocity,target.getHealth(),target.getAbsorptionAmount(),focused);
    }
    public List<Target> targets(){return targets;}
    /** Prevent an owner's planner from accidentally consuming another actor's
     * genuine but unrelated target observation. This grants no action lease. */
    public boolean belongsTo(LivingEntity owner){return actor==owner&&current();}
    public long tick(){return tick;}
    public int inspectedCandidates(){return candidates;}
    public boolean current(){
        long now=level.getGameTime();
        return usable(actor,level)&&now>=tick&&now-tick<=2
                &&Integer.toUnsignedLong(level.getServer().getTickCount()-serverTick)<=2
                &&PowerCombat.isCurrentSession(actor,session);
    }
    /** Resolve only an original snapshot target. This is a fresh read-only
     * hostility/visibility/boundary check, not a lease or permission to hit. */
    public Optional<LivingEntity> resolve(UUID targetId){
        if(targetId==null||!current()||targets.stream().noneMatch(target->target.id().equals(targetId)))return Optional.empty();
        // Respawn/rejoin may replace a body while retaining its native UUID.
        // Such a replacement was never observed or committed by this plan.
        return level.getEntity(targetId) instanceof LivingEntity target&&target==originalBodies.get(targetId)
                &&visibleHostile(actor,level,target,range,nativeEncounterBoundary,
                    targets.stream().anyMatch(observed->observed.id().equals(targetId)&&observed.focused()))?Optional.of(target):Optional.empty();
    }
}
