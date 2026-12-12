package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.families.sans.JudgmentNativeAccess;
import com.huntersandgates.platform.extensions.FamilyExecution;
import com.huntersandgates.power.PowerCombat;
import java.util.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.LivingEntity;

/** Private current-body encounter proof. Not a saved certificate, native job
 * assignment, resource grant or caller-constructible witness. The new arena
 * owner must still register actual enemies, observe native deaths and persist
 * completed custody before the original native claim may accept anything. */
final class RangedJobAttempt {
    enum Chamber { GASTER,BONES,GRAVITY,EVASION,COMBINED,GUARDIAN }
    private final ServerPlayer owner;
    private final ServerLevel world;
    private final UUID id,session;
    private final RangedPlayerSessions.Ready ready;
    private final IdentityHashMap<Mob,Boolean> enemies=new IdentityHashMap<>();
    private final Set<UUID> damageEvents=new HashSet<>();
    private final EnumSet<RangedLegacyRoutes.Destination> roots=EnumSet.noneOf(RangedLegacyRoutes.Destination.class);
    private int chamber,startTick;
    private boolean motion,evasion,closed;
    private RangedJobAttempt(ServerPlayer p,RangedPlayerSessions.Ready ready,RangedJobJournal.Checkpoint saved){owner=p;world=p.serverLevel();session=PowerCombat.castSession(p);this.ready=ready;id=saved.attempt();chamber=saved.completed();}
    static Optional<RangedJobAttempt> begin(ServerPlayer p,RangedJobJournal.Checkpoint saved){
        var ready=RangedPlayerSessions.ready(p).orElse(null);
        var nativeJob=JudgmentNativeAccess.view(p).orElse(null);
        if(saved==null||!saved.owner().equals(p.getUUID())||!saved.pendingReturn()||saved.completed()>=6
                ||!RangedJobJournal.get(p.server).matches(saved)||ready==null||nativeJob==null||!nativeJob.ownsSans()||!nativeJob.system()||!nativeJob.vacant()
                ||!nativeJob.selectionPending()||!nativeJob.nativePointsMet()||nativeJob.nativeFinished()
                ||nativeJob.jobLevel()<1||nativeJob.level()<nativeJob.jobLevel())return Optional.empty();
        return Optional.of(new RangedJobAttempt(p,ready,saved));
    }
    UUID id(){return id;}
    UUID ownerId(){return owner.getUUID();}
    int completed(){return chamber;}
    boolean gasterObserved(){return roots.contains(RangedLegacyRoutes.Destination.GASTER_DOMINION);}
    boolean bonesObserved(){return roots.contains(RangedLegacyRoutes.Destination.BONE_DOMINION);}
    boolean gravityObserved(){return motion;}
    boolean evasionObserved(){return evasion;}
    Chamber chamber(){if(chamber>=Chamber.values().length)throw new IllegalStateException("Attempt complete");return Chamber.values()[chamber];}
    boolean current(){return !closed&&owner.server.isSameThread()&&owner.serverLevel()==world&&ready.current(owner)&&PowerCombat.isCurrentSession(owner,session);}
    boolean beginChamber(List<? extends Mob> actual){
        if(!current()||!enemies.isEmpty()||chamber>=Chamber.values().length||actual==null||actual.isEmpty()||actual.size()>4)return false;
        var unique=Collections.newSetFromMap(new IdentityHashMap<Mob,Boolean>());
        for(var body:actual)if(body==null||!unique.add(body)||body.level()!=world||world.getEntity(body.getUUID())!=body
                ||!body.isAlive()||body.isRemoved()||body.isNoAi()||body.noPhysics||body.isInvulnerable()
                ||!RangedHostility.allowed(owner,body,true))return false;
        for(var body:actual)enemies.put(body,false);
        startTick=owner.server.getTickCount();damageEvents.clear();roots.clear();motion=false;evasion=false;return true;
    }
    boolean accepts(LivingEntity body){return current()&&body instanceof Mob mob&&enemies.containsKey(mob)&&body.level()==world&&world.getEntity(body.getUUID())==body;}
    void paidDamage(FamilyExecution.PaidDamage fact){
        if(!current()||fact==null||!fact.current()||fact.actor()!=owner||!accepts(fact.originalTarget())
                ||fact.nativeServerTick()<startTick||fact.entryManaPaid()<1||fact.actualHealthAndAbsorptionLost()<=0
                ||damageEvents.size()>=256||!damageEvents.add(fact.event()))return;
        RangedLegacyRoutes.route(fact.abilityId()).map(RangedLegacyRoutes.Route::destination).ifPresent(roots::add);
    }
    void nativeDeath(Mob original,LivingEntity actualAttacker){
        if(current()&&original!=null&&actualAttacker==owner&&enemies.containsKey(original)&&original.level()==world
                &&!original.isAlive())enemies.put(original,true);
    }
    void gravityOutcome(RangedGravityController source){
        if(!current()||source==null||!source.ownedBy(owner)||source.level()!=world||!source.fundedActive()||!source.leaseValid())return;
        for(var observed:source.observations())if(observed.impulses()>0&&observed.actualDirectionalMotionObserved()&&!observed.noAi()&&!observed.noGravity()
                &&enemies.keySet().stream().anyMatch(body->body.getUUID().equals(observed.id())&&accepts(body)))motion=true;
    }
    /** Reads only the actual coordinator's privately stored paid movement;
     * a caller-created diagnostic record is never accepted as a witness. */
    void evasionOutcome(){
        if(!current())return;var runtime=RangedCombatRuntime.current(owner).orElse(null);if(runtime==null)return;
        var move=runtime.observation().lastMovement();
        if(move==null||move.nativeTick()<startTick||move.nativeTick()!=owner.server.getTickCount()||!move.moved()||!move.result().equals("CURRENT")
                ||move.origin().distanceToSqr(move.positionAfter())<=.0025)return;
        for(var id:move.originalThreatSources()){
            var entity=world.getEntity(id);
            if(entity instanceof net.minecraft.world.entity.projectile.AbstractArrow arrow&&arrow.isAlive()&&!arrow.isRemoved()
                    &&arrow.getOwner() instanceof Mob shooter&&enemies.containsKey(shooter)&&accepts(shooter))evasion=true;
        }
    }
    boolean objectives(){
        if(!current()||enemies.isEmpty())return false;
        return switch(chamber()){
            case GASTER->roots.contains(RangedLegacyRoutes.Destination.GASTER_DOMINION);
            case BONES->roots.contains(RangedLegacyRoutes.Destination.BONE_DOMINION);
            case GRAVITY->motion;
            case EVASION->evasion;
            case COMBINED->motion&&evasion&&roots.contains(RangedLegacyRoutes.Destination.GASTER_DOMINION)&&roots.contains(RangedLegacyRoutes.Destination.BONE_DOMINION);
            case GUARDIAN->!damageEvents.isEmpty();
        };
    }
    boolean advance(){
        if(!objectives()||enemies.values().stream().anyMatch(defeated->!defeated))return false;
        enemies.clear();chamber++;return true;
    }
    boolean complete(){return current()&&chamber==Chamber.values().length&&enemies.isEmpty();}
    void close(){closed=true;enemies.clear();damageEvents.clear();roots.clear();}
}
