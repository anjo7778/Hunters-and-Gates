package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.platform.extensions.*;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.power.PowerCombat;
import java.util.*;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** One native paid personal displacement; no position changes before the real
 * native MP/cooldown commit and no retries/refunds from a later failed route. */
public final class RangedShortcutController extends LeasedFamilyController implements RangedCombatRuntime.PendingWork {
    private RangedNativeAdmission.Prepared plan;private boolean attempted;
    private PaidEvasion publishingEvasion;
    private static final ThreadLocal<MotionHealth> IN_MOTION=new ThreadLocal<>();
    private static final class MotionHealth {
        final ServerPlayer owner;boolean damaged;
        MotionHealth(ServerPlayer owner){this.owner=owner;}
    }
    /** Only fails a pending proof; it never changes native health or motion. */
    static void observedEvasionDamage(ServerPlayer owner){var current=IN_MOTION.get();if(current!=null&&current.owner==owner)current.damaged=true;}
    /** Created only after this original controller's real native debit and
     * displacement. It is current solely during the synchronous publication;
     * copied movement observations cannot arm an encounter witness. */
    static final class PaidEvasion {
        private final RangedShortcutController source;private final NativeCastCommits.Receipt receipt;
        private final RangedNativeAdmission.Prepared plan;private final int tick;private final long at;
        private final Vec3 origin,arrival;private final AABB before,after;
        private final float health,absorption;
        private PaidEvasion(RangedShortcutController source,NativeCastCommits.Receipt receipt,Vec3 origin,AABB before,float health,float absorption){
            this.source=source;this.receipt=receipt;plan=source.plan;var owner=plan.owner();
            tick=owner.server.getTickCount();at=owner.server.overworld().getGameTime();
            this.origin=origin;arrival=owner.position();this.before=before;after=owner.getBoundingBox();this.health=health;this.absorption=absorption;
        }
        boolean current(ServerPlayer owner){return owner==plan.owner()&&source.publishingEvasion==this&&source.plan==plan
                &&owner.server.isSameThread()&&owner.server.getTickCount()==tick&&source.ownedBy(owner)
                &&source.fundedActive()&&source.leaseValid()&&plan.runtime().live()&&arrival.equals(owner.position())
                &&after.equals(owner.getBoundingBox())&&arrival.distanceToSqr(origin)>.0025
                &&receipt.paymentKind()==NativeCastCommits.PaymentKind.PLAYER_MANA&&!receipt.borrowed()
                &&receipt.paidAmount()>0&&source.committedPlayerMana()==receipt.paidAmount()
                &&receipt.actorId().equals(owner.getUUID())&&receipt.level()==owner.serverLevel()
                &&receipt.tick()==owner.serverLevel().getGameTime()&&receipt.abilityId().equals(source.sourceAbility())
                &&PowerCombat.isCurrentSession(owner,receipt.castSession());}
        ServerPlayer owner(){return plan.owner();}UUID source(){return source.getUUID();}UUID cast(){return receipt.eventId();}
        UUID session(){return receipt.castSession();}int mana(){return receipt.paidAmount();}int tick(){return tick;}long at(){return at;}
        AABB before(){return before;}AABB after(){return after;}float health(){return health;}float absorption(){return absorption;}
        double distance(){return origin.distanceTo(arrival);}
        List<RangedLastJudgeBoss.Threat> threats(){return plan.evasion().observation().originalTrialThreats();}
    }
    public RangedShortcutController(EntityType<? extends RangedShortcutController> type,Level level){super(type,level);}
    @Override protected void defineFamilyData(SynchedEntityData.Builder b){}
    @Override protected boolean followsOwner(){return true;}
    @Override protected boolean initialize(FamilyExecution e){
        plan=NativeCastCommits.rangedPlan(e);
        if(plan==null||!plan.movementAction()||!plan.reserve(e.lease().nativeCastIdentity(),getUUID()))return false;
        return NativeCastCommits.afterCommit(e.actor(),e.lease(),receipt->{
            if(attempted||!leaseValid()||!fundedActive()||!plan.capacityActive(getUUID())||committedPlayerMana()!=plan.nativePrice())return;
            attempted=true;plan.runtime().track(this,this);
            if(plan.evasionAction()){
                var escape=plan.evasion();var origin=e.actor().position();
                var motionBefore=RangedCombatRuntime.NativeMotion.capture(plan.owner());
                var originalBody=plan.owner().getBoundingBox();float health=plan.owner().getHealth(),absorption=plan.owner().getAbsorptionAmount();
                int before=RangedWorldWorkBudget.observedOwnerUse(plan.owner());var status=escape.activationStatus(plan.owner());boolean moved=false;
                if(status==RangedEvasionPlanning.Activation.CURRENT){
                    var motionHealth=new MotionHealth(plan.owner());boolean observing=IN_MOTION.get()==null;
                    if(observing)IN_MOTION.set(motionHealth);
                    try{
                        moved=escape.kind()==RangedEvasionPlanning.Kind.STEP?e.rangedEvasionStep(escape.destination()):e.teleport(escape.destination());
                        if(moved&&e.actor().position().distanceToSqr(origin)>.0025){
                            setPos(e.actor().position());plan.runtime().evaded(this,origin);
                            if(observing&&!motionHealth.damaged&&receipt.eventId().equals(e.lease().nativeCastIdentity())){
                                publishingEvasion=new PaidEvasion(this,receipt,origin,originalBody,health,absorption);
                                try{RangedLastJudgeBoss.paidEvasion(publishingEvasion);}finally{publishingEvasion=null;}
                            }
                        }
                    }finally{if(observing)IN_MOTION.remove();}
                }
                plan.runtime().recordMovement(this,escape.airborne()?"AERIAL_STEP":escape.kind().name(),status==RangedEvasionPlanning.Activation.CURRENT&&!moved?"NATIVE_MOVEMENT_VETO":status.name(),before,origin,escape.destination(),moved,escape.observation().stationaryThreatSources(),motionBefore);
            }else if(plan.runtime().movementAvailable()&&plan.shortcut().currentObservation(plan.owner())){var origin=e.actor().position();if(e.teleport(plan.shortcut().destination())){setPos(e.actor().position());plan.runtime().personallyMoved(this,origin);}}
        });
    }
    @Override protected boolean validateFundedPlan(FamilyExecution e){return plan!=null&&plan.movementAction()&&plan.validatePending(getUUID());}
    @Override protected void serverTick(FamilyExecution e,int age){discard();}
    @Override public Map<UUID,Double> committedDamage(){return Map.of();}
    @Override protected void cleanup(FamilyExecution e){if(plan!=null)try{plan.runtime().removed(this);}finally{plan.close();}}
}
