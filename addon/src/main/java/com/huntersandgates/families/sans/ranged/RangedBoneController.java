package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.platform.PowerOperations;
import com.huntersandgates.platform.extensions.*;
import com.huntersandgates.power.*;
import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

/** One finite genuinely paid source. Bones are bounded data, never hundreds
 * of independent ticking entities. Contact never bypasses native hit rules. */
public final class RangedBoneController extends LeasedFamilyController implements RangedCombatRuntime.PendingWork {
    private static final EntityDataAccessor<CompoundTag> FRAME=SynchedEntityData.defineId(RangedBoneController.class,EntityDataSerializers.COMPOUND_TAG);
    static final class Contact {
        private final RangedBoneController source;private final RangedBoneProgram.Bone bone;private final LivingEntity body;
        private final Vec3 from,to;private final int tick;
        private Contact(RangedBoneController source,RangedBoneProgram.Bone bone,LivingEntity body,Vec3 from,Vec3 to,int tick){
            this.source=source;this.bone=bone;this.body=body;this.from=from;this.to=to;this.tick=tick;
        }
        LivingEntity body(){return body;}RangedBoneProgram.Bone bone(){return bone;}
    }
    private RangedNativeAdmission.Prepared plan;
    private FamilyExecution execution;private FamilyExecution.Exposure exposure;
    private final BitSet ended=new BitSet(384);
    private final IdentityHashMap<LivingEntity,BitSet> attempted=new IdentityHashMap<>();
    private final List<Contact> pending=new ArrayList<>();
    private final Set<Contact> identities=Collections.newSetFromMap(new IdentityHashMap<>());
    private final Map<UUID,RangedPrisonCore> cores=new HashMap<>();
    private final Map<Integer,RangedBoneFrame.Node> visible=new HashMap<>();
    private boolean tracked,expiring;private long revision;
    public RangedBoneController(EntityType<? extends RangedBoneController> type,Level level){super(type,level);}
    @Override protected void defineFamilyData(SynchedEntityData.Builder b){b.define(FRAME,new CompoundTag());}
    public Optional<RangedBoneFrame> frame(){return RangedBoneFrame.decode(entityData.get(FRAME));}
    @Override protected boolean initialize(FamilyExecution e){
        plan=NativeCastCommits.rangedPlan(e);execution=e;
        if(plan==null||!plan.boneAction()||!plan.reserve(e.lease().nativeCastIdentity(),getUUID()))return false;
        if(plan.bones().program().pattern()==RangedPreferences.BonePattern.PRISON){
            var targets=new LinkedHashMap<UUID,LivingEntity>();
            for(var bone:plan.bones().program().bones())plan.bones().originalTarget(bone.originalTarget()).ifPresent(b->targets.put(b.getUUID(),b));
            if(targets.isEmpty()||targets.size()>16||!PowerCombat.constructBudget(e.actor(),targets.size()))return false;
            for(var target:targets.values()){
                var core=new RangedPrisonCore(RangedBoneRegistration.CORE.get(),level());
                if(!core.bind(this,target))return false;
                cores.put(target.getUUID(),core);PowerCombat.trackSharedConstruct(core);
            }
        }
        return true;
    }
    @Override protected boolean validateFundedPlan(FamilyExecution e){
        return plan!=null&&plan.boneAction()&&plan.validatePending(getUUID())&&cores.values().stream().allMatch(c->c.retainedBy(this));
    }
    @Override protected void serverTick(FamilyExecution e,int age){
        pending.clear();identities.clear();
        if(plan==null||!plan.capacityActive(getUUID())||committedPlayerMana()!=plan.nativePrice()){discard();return;}
        age=elapsedNativePaidTicks();if(age<0){discard();return;}
        if(!tracked){
            exposure=e.claimExposure("entry");if(exposure==null){discard();return;}
            var originals=plan.bones().program().bones().stream().map(b->plan.bones().originalTarget(b.originalTarget()).orElse(null)).filter(Objects::nonNull).distinct().toList();
            if(!RangedBoneContacts.join(this,originals)){discard();return;}
            plan.runtime().track(this,this);tracked=true;
            for(var core:cores.values())if(!e.level().addFreshEntity(core)){discard();return;}
        }
        for(var bone:plan.bones().program().bones()){
            var core=cores.get(bone.originalTarget());
            if(ended.get(bone.id())||core!=null&&core.isRemoved()){visible.remove(bone.id());continue;}
            if(age<bone.fireTick()){
                // A real block can change after native entry. Never draw an
                // unpaid replacement or keep a charging rod inside new solid
                // terrain. The already committed cost is not refunded.
                var space=RangedLoadedBeamTrace.clip(e.actor(),bone.origin(),bone.tipAt(age),bone.kind().radius*2).trace().orElse(null);
                if(space==null||space.obstructed()){ended.set(bone.id());visible.remove(bone.id());continue;}
                visible.put(bone.id(),new RangedBoneFrame.Node(bone.id(),bone.kind(),bone.color(),bone.origin(),bone.tipAt(age),true));continue;
            }
            if(age>bone.lastTick()){ended.set(bone.id());visible.remove(bone.id());continue;}
            // Motion and rod axis are collinear in every authored moving
            // pattern. This capsule is their complete current swept envelope.
            Vec3 from=bone.baseAt(Math.max(bone.fireTick(),age-1)),to=bone.tipAt(age);
            if(from.distanceToSqr(position())>128*128||to.distanceToSqr(position())>128*128){ended.set(bone.id());visible.remove(bone.id());continue;}
            var ray=RangedLoadedBeamTrace.clip(e.actor(),from,to,bone.kind().radius*2).trace().orElse(null);
            if(ray==null){ended.set(bone.id());visible.remove(bone.id());continue;}
            if(ray.obstructed())ended.set(bone.id());
            visible.put(bone.id(),new RangedBoneFrame.Node(bone.id(),bone.kind(),bone.color(),from,ray.end(),false));
            var found=RangedNativeEntities.query(e.actor(),new AABB(ray.start(),ray.end()).inflate(bone.kind().radius),128);
            if(found.denial()!=RangedNativeEntities.Denial.NONE)continue;
            for(var entity:found.entities())if(entity instanceof LivingEntity body&&legal(body)
                    &&!attempted.getOrDefault(body,new BitSet()).get(bone.id())
                    &&RangedBeamGeometry.intersects(from,ray.end(),bone.kind().radius*2,body.getBoundingBox())
                    &&RangedBoneContacts.watch(this,body)){
                var contact=new Contact(this,bone,body,from,ray.end(),e.level().getServer().getTickCount());pending.add(contact);identities.add(contact);
            }
            if(core!=null&&age==bone.fireTick()&&bone.id()==firstBone(bone.originalTarget())&&legal(core.target()))
                e.controlNew(core.target(),"root",10);
        }
        entityData.set(FRAME,new RangedBoneFrame(++revision,position(),visible.values().stream().sorted(Comparator.comparingInt(RangedBoneFrame.Node::id)).toList()).encode());
        expiring=age>=plan.bones().program().expiresAtTick();
    }
    private int firstBone(UUID target){return plan.bones().program().bones().stream().filter(b->b.originalTarget().equals(target)).mapToInt(RangedBoneProgram.Bone::id).min().orElse(-1);}
    private boolean legal(LivingEntity body){
        return body!=null&&body.level()==level()&&body.isAlive()&&!body.isRemoved()&&execution.level().getEntity(body.getUUID())==body
                &&RangedHostility.allowed(execution.actor(),body,plan.bones().originalFocus(body))
                &&execution.level().getWorldBorder().isWithinBounds(body.getBoundingBox());
    }
    List<Contact> contacts(){return List.copyOf(pending);}
    boolean current(Contact contact){
        return contact!=null&&contact.source==this&&identities.contains(contact)&&fundedActive()&&leaseValid()
                &&contact.tick==execution.level().getServer().getTickCount()&&legal(contact.body)
                &&(cores.get(contact.bone.originalTarget())==null||!cores.get(contact.bone.originalTarget()).isRemoved())
                &&RangedBeamGeometry.intersects(contact.from,contact.to,contact.bone.kind().radius*2,contact.body.getBoundingBox());
    }
    void deliver(IdentityHashMap<LivingEntity,Double> movement,IdentityHashMap<LivingEntity,Integer> masks,int tick){
        var amounts=new IdentityHashMap<LivingEntity,Double>();
        for(var contact:List.copyOf(pending))if(contact.tick==tick&&current(contact)){
            var color=contact.bone.color();int mask=masks.getOrDefault(contact.body,0);
            boolean opposed=(mask&(1<<RangedBoneProgram.Color.BLUE.ordinal()))!=0&&(mask&(1<<RangedBoneProgram.Color.ORANGE.ordinal()))!=0;
            if(color!=RangedBoneProgram.Color.WHITE&&(opposed||!RangedBoneProgram.condition(color,movement.getOrDefault(contact.body,Double.NaN))))continue;
            var used=attempted.get(contact.body);
            if(used==null){if(attempted.size()>=128)continue;used=new BitSet(384);attempted.put(contact.body,used);}
            if(used.get(contact.bone.id()))continue;
            used.set(contact.bone.id());amounts.merge(contact.body,(double)plan.bones().program().nativeDamage(contact.bone),Double::sum);
        }
        pending.clear();identities.clear();
        // Native resistance, i-frames, armor, incoming events and attribution
        // remain native. One attempted aggregate cannot bank retries.
        for(var entry:amounts.entrySet())if(execution.valid())execution.hitExposure(exposure,entry.getKey(),Math.min(1,entry.getValue()/exposure.nativeBudget()));
        if(expiring)discard();
    }
    boolean ownsCore(RangedPrisonCore core){return core!=null&&cores.get(core.targetId())==core&&!isRemoved();}
    boolean coreActive(RangedPrisonCore core){return ownsCore(core)&&fundedActive()&&leaseValid()&&plan.capacityActive(getUUID());}
    LivingEntity sourceOwner(){return execution==null?null:execution.actor();}
    void coreBroken(RangedPrisonCore core){
        if(!ownsCore(core)||!fundedActive()||!leaseValid())return;
        for(var bone:plan.bones().program().bones())if(bone.originalTarget().equals(core.targetId())){ended.set(bone.id());visible.remove(bone.id());}
        PowerOperations.releaseControl(execution.actor(),core.target(),execution.lease());
        if(plan.bones().program().bones().stream().allMatch(b->ended.get(b.id())))discard();
    }
    @Override public Map<UUID,Double> committedDamage(){
        if(plan==null||!fundedActive()||!leaseValid())return Map.of();var result=new HashMap<UUID,Double>();
        int paidAge=elapsedNativePaidTicks();if(paidAge<0)return Map.of();
        for(var bone:plan.bones().program().bones())if(!ended.get(bone.id())&&bone.fireTick()>paidAge)
            plan.bones().originalTarget(bone.originalTarget()).ifPresent(body->result.merge(body.getUUID(),(double)plan.bones().program().nativeDamage(bone),Double::sum));
        return Map.copyOf(result);
    }
    @Override protected void cleanup(FamilyExecution e){
        RangedBoneContacts.removed(this);pending.clear();identities.clear();
        try{for(var core:cores.values())core.discard();PowerOperations.releaseControls(e.actor(),e.lease());}
        finally{if(plan!=null)try{plan.runtime().removed(this);}finally{plan.close();}}
    }
    @Override public AABB getBoundingBoxForCulling(){return getBoundingBox().inflate(128);}
}
