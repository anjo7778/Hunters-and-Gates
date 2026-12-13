package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.appearance.*;
import com.huntersandgates.platform.extensions.*;
import com.huntersandgates.power.NativeCastCommits;
import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

/** A single anchored prepaid source. Gates are visual mouths, never travel
 * entities. Each pulse uses its original server line, live loaded collision,
 * shared work limits and a single-use portion of the same native exposure. */
public final class RangedGateController extends LeasedFamilyController implements RangedCombatRuntime.PendingWork {
    private static final EntityDataAccessor<CompoundTag> SKULLS=SynchedEntityData.defineId(RangedGateController.class,EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<CompoundTag> BONES=SynchedEntityData.defineId(RangedGateController.class,EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<String> STYLE=SynchedEntityData.defineId(RangedGateController.class,EntityDataSerializers.STRING);
    private RangedNativeAdmission.Prepared plan;
    private FamilyExecution.Exposure exposure;
    private final BitSet ended=new BitSet(),spent=new BitSet();
    private final Map<Integer,Vec3> fired=new HashMap<>();
    private final IdentityHashMap<LivingEntity,BitSet> contacts=new IdentityHashMap<>();
    private int lastAge=-1,started=-1;
    public RangedGateController(EntityType<? extends RangedGateController> type,Level world){super(type,world);}
    @Override protected void defineFamilyData(SynchedEntityData.Builder data){
        data.define(SKULLS,new CompoundTag());data.define(BONES,new CompoundTag());data.define(STYLE,"");
    }
    @Override public AABB getBoundingBoxForCulling(){return getBoundingBox().inflate(128);}
    public Optional<RangedBlasterFrame> skulls(){return RangedBlasterFrame.decode(entityData.get(SKULLS));}
    public Optional<RangedBoneFrame> rods(){return RangedBoneFrame.decode(entityData.get(BONES));}
    public SansAppearance appearance(){return SansAppearance.decode(entityData.get(STYLE)).orElse(SansAppearance.CLASSIC);}
    @Override protected boolean initialize(FamilyExecution e){
        plan=NativeCastCommits.rangedPlan(e);
        if(plan==null||!plan.gateAction()||!plan.reserve(e.lease().nativeCastIdentity(),getUUID())||!plan.runtime().stageGate(this))return false;
        entityData.set(STYLE,AppearanceProfiles.snapshotForCast(e.actor()).encode());return true;
    }
    @Override protected boolean validateFundedPlan(FamilyExecution e){return plan!=null&&plan.gateAction()&&plan.validatePending(getUUID());}
    boolean serving(ServerPlayer owner){return plan!=null&&owner==plan.owner()&&active();}
    private boolean active(){
        return plan!=null&&plan.runtime().gate()==this&&fundedActive()&&leaseValid()
                &&plan.capacityActive(getUUID())&&committedPlayerMana()==plan.nativePrice()&&RangedGatePlanning.qualified(plan.owner());
    }
    List<RangedGasterController.ObservedCharge> observedCharges(ServerPlayer observer){
        if(observer==null||level()!=observer.level()||!active()||started<0||plan.owner()==observer
                ||!com.huntersandgates.integration.NativeHunterAccess.isValidTarget(plan.owner(),observer))return List.of();
        var out=new ArrayList<RangedGasterController.ObservedCharge>();
        int age=elapsedNativePaidTicks();
        for(var node:plan.gate().geometry().nodes()){
            int left=plan.gate().layout().zones().get(node.index()).fireTick()-age;
            if(left>0&&left<=4&&!spent.get(node.index()))out.add(new RangedGasterController.ObservedCharge(left,node.origin(),node.committedAim(),node.kind().beamWidth));
        }
        var touched=contacts.get(observer);
        for(var b:plan.gate().bones()){
            if(ended.get(b.id())||age>=b.lastTick()||b.fireTick()>age+4
                    ||touched!=null&&touched.get(JudgmentGateLayout.ZONES+b.id()))continue;
            out.add(new RangedGasterController.ObservedCharge(Math.max(1,b.fireTick()-age),
                    b.baseAt(age),b.tipAt(age+4),b.kind().radius*2,b,age));
        }
        return out;
    }
    @Override protected void serverTick(FamilyExecution e,int ignored){
        int age=elapsedNativePaidTicks();
        if(!active()||!e.paidSource()||age<0||age>=RangedGatePlanning.LIFETIME||age<=lastAge
                ||lastAge>=0&&age!=lastAge+1||!plan.gate().geometry().loadedMuzzles()){discard();return;}
        lastAge=age;
        if(started<0){
            if(age>1){discard();return;}
            exposure=e.claimExposure("entry");if(exposure==null){discard();return;}
            started=age;plan.runtime().track(this,this);
        }
        var gate=plan.gate();var skulls=new ArrayList<RangedBlasterFrame.Node>();
        var rods=new ArrayList<RangedBoneFrame.Node>();var damage=new IdentityHashMap<LivingEntity,Double>();
        for(var n:gate.geometry().nodes()){
            int index=n.index(),fire=gate.layout().zones().get(index).fireTick();
            if(age>=fire+6)continue;
            var ray=RangedLoadedBeamTrace.clip(e.actor(),n.origin(),n.committedAim(),n.kind().beamWidth).trace().orElse(null);
            if(ray==null){discard();return;}
            if(age==fire&&!spent.get(index)){
                spent.set(index);fired.put(index,ray.end());
                contacts(e,ray.start(),ray.end(),ray.width(),index,gate.beam(n),damage);
            }
            var phase=age<fire?RangedBlasterFrame.Phase.CHARGING:age<fire+4?RangedBlasterFrame.Phase.FIRING:RangedBlasterFrame.Phase.DISSIPATING;
            var end=fired.getOrDefault(index,ray.end());
            if(ray.end().distanceToSqr(n.origin())<end.distanceToSqr(n.origin()))end=ray.end();
            skulls.add(new RangedBlasterFrame.Node(index,n.kind(),n.origin(),end,age,fire,phase));
        }
        for(var b:gate.bones()){
            if(ended.get(b.id())||age>b.lastTick())continue;
            var from=b.baseAt(Math.max(b.fireTick(),age-1));var to=b.tipAt(age);
            var ray=RangedLoadedBeamTrace.clip(e.actor(),from,to,b.kind().radius*2).trace().orElse(null);
            if(ray==null||ray.obstructed()&&age<b.fireTick()){ended.set(b.id());continue;}
            if(ray.obstructed())ended.set(b.id());
            rods.add(new RangedBoneFrame.Node(b.id(),b.kind(),b.color(),ray.start(),ray.end(),age<b.fireTick()));
            if(age>=b.fireTick())contacts(e,ray.start(),ray.end(),ray.width(),JudgmentGateLayout.ZONES+b.id(),gate.bone(b),damage);
        }
        if(rods.isEmpty()&&skulls.isEmpty()){discard();return;}
        entityData.set(SKULLS,new RangedBlasterFrame(age+1L,position(),skulls,gate.geometry().fullSize()).encode());
        entityData.set(BONES,new RangedBoneFrame(age+1L,position(),rods).encode());
        for(var hit:damage.entrySet()){
            if(!active()||!e.paidSource())return;
            e.hitExposure(exposure,hit.getKey(),Math.min(1,hit.getValue()/exposure.nativeBudget()));
        }
    }
    private void contacts(FamilyExecution e,Vec3 from,Vec3 to,double width,int id,double amount,Map<LivingEntity,Double> damage){
        var box=new AABB(from,to).inflate(width*.5);
        var query=RangedNativeEntities.query(e.actor(),box,128);
        if(query.denial()!=RangedNativeEntities.Denial.NONE)return;
        for(var body:query.entities()){
            if(!RangedWorldWorkBudget.tryUse(e.actor(),box,1))return;
            if(!(body instanceof LivingEntity target)||target.isInvisible()
                    ||!e.level().getWorldBorder().isWithinBounds(target.getBoundingBox())
                    ||!RangedHostility.allowed(e.actor(),target,plan.gate().geometry().originalFocus(target))
                    ||!RangedBeamGeometry.intersects(from,to,width,target.getBoundingBox()))continue;
            if(!contacts.containsKey(target)&&contacts.size()>=128)continue;
            var seen=contacts.computeIfAbsent(target,k->new BitSet());
            if(!seen.get(id)){seen.set(id);damage.merge(target,amount,Double::sum);}
        }
    }
    @Override public Map<UUID,Double> committedDamage(){
        if(plan==null||lastAge<0)return Map.of();
        var totals=new HashMap<UUID,Double>();var gate=plan.gate();
        for(var n:gate.geometry().nodes())if(!spent.get(n.index()))totals.merge(n.originalTarget(),gate.beam(n),Double::sum);
        for(var b:gate.bones())if(!ended.get(b.id())&&lastAge<b.fireTick())totals.merge(b.originalTarget(),gate.bone(b),Double::sum);
        return Map.copyOf(totals);
    }
    @Override protected void cleanup(FamilyExecution e){
        contacts.clear();if(plan!=null)try{plan.runtime().removed(this);}finally{plan.close();}
    }
}
