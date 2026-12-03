package com.huntersandgates.families.sans;

import com.huntersandgates.appearance.AppearanceProfiles;
import com.huntersandgates.appearance.SansAppearance;
import com.huntersandgates.entity.PowerConstructEntity;
import com.huntersandgates.entity.PowerEffectEntity;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerTargets;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.extensions.FamilyExecution;
import com.huntersandgates.platform.extensions.LeasedFamilyController;
import com.huntersandgates.power.PowerCombat;
import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

/** One authoritative body with bounded logical skulls. Paid exposure is divided across nodes, never copied per skull. */
public final class SansGasterController extends LeasedFamilyController {
    public enum Mode {
        CONSTELLATION("gaster_constellation",12,1200), FINAL("final_judgment",12,240), ARMAGEDDON("gaster_armageddon",48,360);
        public final String handler;public final int nodes,lifetime;
        Mode(String handler,int nodes,int lifetime){this.handler=handler;this.nodes=nodes;this.lifetime=lifetime;}
    }
    public record VisualNode(Vec3 position,Vec3 direction,float length,int age,int charge,int kind,float width,int profile) {}
    public record VisualBeam(Vec3 start,Vec3 end,float width) {}
    private static final EntityDataAccessor<CompoundTag> FRAME=SynchedEntityData.defineId(SansGasterController.class,EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<String> APPEARANCE=SynchedEntityData.defineId(SansGasterController.class,EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Optional<UUID>> OWNER=SynchedEntityData.defineId(SansGasterController.class,EntityDataSerializers.OPTIONAL_UUID);
    private static final int STRIDE=12;
    private static final class Shot {
        final int index,start,charge,end,kind;final Vec3 origin;final UUID target;final FamilyExecution.Exposure exposure;
        final double fraction;final Set<UUID> attempted=new HashSet<>();Vec3 direction;double length;
        SansBlasterPlacement.Mode placementMode=SansBlasterPlacement.Mode.PERSONAL;
        List<SansCorridorGeometry.Segment> rays=List.of();
        Shot(int index,int start,int charge,int fire,int kind,Vec3 origin,LivingEntity target,FamilyExecution.Exposure exposure,double fraction){
            this.index=index;this.start=start;this.charge=charge;end=start+charge+fire;this.kind=kind;this.origin=origin;this.target=target.getUUID();
            this.exposure=exposure;this.fraction=fraction;direction=target.getEyePosition().subtract(origin).normalize();
        }
    }
    private Mode mode;private FamilyExecution retained;private UUID targetId;private SansBlasterProfiles.Quote profiles;
    private SansJudgmentTimeline.Plane judgmentPlane;
    private record JudgmentThrow(Vec3 start,Vec3 delta) {}
    private final Map<Integer,JudgmentThrow> judgmentThrows=new HashMap<>();
    private FamilyExecution.TargetMotion judgmentMotion;
    private SansBlasterPlacement.Director director;
    private final List<Shot> shots=new ArrayList<>();private int nextVolley,nextNode;private FamilyExecution.Exposure packageExposure;
    private float startHealth;private Vec3 startPosition,cachedPosition;private CompoundTag cachedFrame;private List<VisualNode> cached=List.of();
    public SansGasterController(EntityType<? extends SansGasterController> type,Level level){super(type,level);}
    @Override protected void defineFamilyData(SynchedEntityData.Builder b){b.define(FRAME,new CompoundTag());b.define(APPEARANCE,"");b.define(OWNER,Optional.empty());}
    @Override protected boolean followsOwner(){return true;}
    @Override protected boolean sustainedLifetime(){return mode==Mode.CONSTELLATION;}
    public Mode mode(){return mode;}
    public SansAppearance appearance(){return SansAppearance.decode(entityData.get(APPEARANCE)).orElse(SansAppearance.CLASSIC);}
    public Optional<UUID> visualOwner(){return entityData.get(OWNER);}
    @Override protected boolean initialize(FamilyExecution e){
        mode=Arrays.stream(Mode.values()).filter(m->e.step().text("handler","").equals("sans:"+m.handler)).findFirst().orElse(null);
        if(mode==null||!(e.actor() instanceof ServerPlayer p)||!SansCombatStates.safeExit(p)||mode==Mode.FINAL&&!SansNativeEvade.ready(p))return false;
        if(e.level().getEntitiesOfClass(SansGasterController.class,p.getBoundingBox().inflate(512),s->s.ownedBy(p)&&s.mode==mode&&!s.isRemoved()).size()>0)return false;
        retained=e;profiles=e.lease().blasters();if(profiles==null||profiles.size()!=mode.nodes||!profiles.eligible(p))return false;
        director=new SansBlasterPlacement.Director(getUUID(),profiles.placement());
        setPos(p.position());entityData.set(APPEARANCE,AppearanceProfiles.snapshotForCast(p).encode());entityData.set(OWNER,Optional.of(p.getUUID()));
        startHealth=p.getHealth()+p.getAbsorptionAmount();startPosition=p.position();
        if(mode!=Mode.CONSTELLATION){var target=SansBlasterProfiles.aimed(p,acquisition());if(target==null)return false;targetId=target.getUUID();
            if(mode==Mode.FINAL)judgmentPlane=SansJudgmentNativePlan.plane(point(p.position()),point(target.position()),p.getYRot());}
        return validateFundedPlan(e)&&SansFormationAdmission.reserve(p,e.lease(),this,mode.nodes);
    }
    private static SansJudgmentTimeline.Point point(Vec3 v){return new SansJudgmentTimeline.Point(v.x,v.y,v.z);}
    private void judgmentCue(FamilyExecution e,ServerPlayer owner,int age){
        var direction=SansJudgmentNativePlan.command(age);if(direction.isEmpty()||!e.paidSource())return;
        var active=SansCastMotions.cue(owner);
        if(active.isPresent()&&active.get().lease()!=e.lease())return;
        var ability=PowerCatalog.get().abilities().get(e.abilityId());
        if(ability!=null)SansCastMotions.startScoped(owner,ability,e.lease(),SansCastGesture.judgment(
                SansJudgmentNativePlan.relativeDirection(judgmentPlane,direction.get(),owner.yBodyRot)));
    }
    private void judgmentLift(FamilyExecution e,LivingEntity victim,int ticks){
        var plan=SansJudgmentEnvironment.plan(e,victim,judgmentPlane,SansJudgmentTimeline.Direction.UP);
        if(plan.isEmpty())return;
        Vec3 delta=plan.get().delta();if(delta.length()>2.4)delta=delta.normalize().scale(2.4);
        var motion=e.beginJudgmentMotion(victim,delta,ticks);
        if(motion!=null){judgmentMotion=motion;motion.advance();}
    }
    private void judgmentBone(FamilyExecution e,LivingEntity victim,SansJudgmentNativePlan.Bone bone,int age){
        var planned=SansJudgmentEnvironment.plan(e,victim,judgmentPlane,bone.direction());
        if(planned.isEmpty())return;
        var plan=planned.get();
        int ticks=e.judgmentMotionTicks(victim,plan.delta(),SansJudgmentTimeline.FLIGHT);
        Vec3 forecast=plan.delta().scale(ticks/(double)SansJudgmentTimeline.FLIGHT);
        Vec3 origin=victim.position(),axis=new Vec3(0,1,0);
        if(ticks>0){
            var geometry=SansJudgmentBones.at(victim.getBoundingBox().move(forecast),plan.direction());
            origin=geometry.origin();axis=geometry.direction();
            judgmentThrows.put(bone.slot(),new JudgmentThrow(plan.start(),plan.delta()));
        }
        var shot=new Shot(bone.slot(),age,SansJudgmentNativePlan.BONE_CHARGE,SansJudgmentNativePlan.BONE_FIRE,
                PowerConstructEntity.BONE,origin,victim,packageExposure,.30/6);
        shot.direction=axis;
        // The published warning never chases the victim. A changed resistance,
        // independent displacement or a new obstacle can make this strike miss.
        if(clearShot(e,shot))shots.add(shot);else judgmentThrows.remove(bone.slot());
    }
    private void judgmentLaunch(FamilyExecution e,LivingEntity victim,int slot){
        var plan=judgmentThrows.remove(slot);
        if(plan==null||victim.position().distanceToSqr(plan.start())>.0025)return;
        var motion=e.beginJudgmentMotion(victim,plan.delta(),SansJudgmentTimeline.FLIGHT);
        if(motion!=null){judgmentMotion=motion;motion.advance();}
    }
    private void judgmentTick(FamilyExecution e,ServerPlayer owner,LivingEntity victim,int age){
        judgmentCue(e,owner,age);
        if(judgmentMotion!=null&&judgmentMotion.status()==FamilyExecution.MotionResult.ACTIVE)judgmentMotion.advance();
        if(age==SansJudgmentTimeline.LIFT_START)judgmentLift(e,victim,5);
        // A short, separately resisted re-lift follows the ground strike. It
        // never turns the interval between attacks into a cinematic hard lock.
        if(age==SansJudgmentTimeline.strikes().get(3).impact()+1)judgmentLift(e,victim,3);
        SansJudgmentNativePlan.spawn(age).ifPresent(b->judgmentBone(e,victim,b,age));
        for(var strike:SansJudgmentTimeline.strikes())if(age==strike.launch()+1)judgmentLaunch(e,victim,strike.index());
        if(age==SansJudgmentTimeline.finale().command()){
            SansJudgmentEnvironment.plan(e,victim,judgmentPlane,SansJudgmentTimeline.Direction.DOWN)
                    .ifPresent(plan->judgmentThrows.put(6,new JudgmentThrow(plan.start(),plan.delta())));
        }
        if(age==SansJudgmentTimeline.finale().launch()+1)judgmentLaunch(e,victim,6);
    }
    private double acquisition(){return mode==Mode.FINAL?SansQualification.godQualified((ServerPlayer)retained.actor())?128:64
            :Math.min(512,SansBlasterProfiles.generalRange(retained.actor()));}
    private double nodeRange(int index){return mode==Mode.FINAL?acquisition():profiles.range(retained.actor(),index);}
    @Override protected boolean validateFundedPlan(FamilyExecution e){
        return mode!=null&&e.planningValid()&&e.actor() instanceof ServerPlayer p&&SansCombatStates.safeExit(p)
                &&(mode!=Mode.FINAL||SansNativeEvade.ready(p))
                &&(mode==Mode.CONSTELLATION||target(e,targetId)!=null);
    }
    private LivingEntity target(FamilyExecution e,UUID id){
        var value=id==null?null:e.level().getEntity(id);
        return value instanceof LivingEntity t&&t.isAlive()&&!t.isRemoved()&&t.distanceToSqr(e.actor())<=acquisition()*acquisition()
                &&SansBlasterProfiles.observed(e.actor(),t,acquisition())?t:null;
    }
    private Vec3 muzzle(LivingEntity owner,int index,int total){
        double angle=2*Math.PI*index/total;
        return owner.position().add(Math.cos(angle)*3,3.5+Math.sin(angle*3)*.6,Math.sin(angle)*3);
    }
    private boolean clearMuzzle(FamilyExecution e,Vec3 origin){
        return e.loaded(new AABB(origin.subtract(.4,.4,.4),origin.add(.4,.4,.4)))
                &&PowerCombat.blockedEnd(e.level(),this,e.actor().getEyePosition(),origin).distanceToSqr(origin)<.001;
    }
    private boolean clearShot(FamilyExecution e,Shot shot){
        if(shot.kind!=PowerConstructEntity.BONE)return clearMuzzle(e,shot.origin)
                &&e.loaded(new AABB(shot.origin.subtract(.35*profiles.width(shot.index),.35*profiles.width(shot.index),.35*profiles.width(shot.index)),
                        shot.origin.add(.35*profiles.width(shot.index),.35*profiles.width(shot.index),.35*profiles.width(shot.index))))
                &&shot.origin.distanceToSqr(e.actor().position())<=Math.pow(nodeRange(shot.index)+12,2);
        Vec3 point=shot.origin.add(shot.direction.scale(1));
        return e.loaded(SansJudgmentBones.bounds(shot.origin,shot.direction))
                &&PowerCombat.blockedEnd(e.level(),this,e.actor().getEyePosition(),point).distanceToSqr(point)<.001;
    }
    /** One explicit voluntary shot request against a current observed target; it does not arm independent offense. */
    public boolean volley(ServerPlayer player){
        if(mode!=Mode.CONSTELLATION||!ownedBy(player)||retained==null||!fundedActive()||!leaseValid()||controllerAge()<nextVolley)return false;
        var target=SansBlasterProfiles.aimed(player,acquisition());return target!=null&&volley(target,false);
    }
    private boolean volley(LivingEntity target,boolean automatic){
        var owner=(ServerPlayer)retained.actor();int start=controllerAge();
        if(start<nextVolley||target(retained,target.getUUID())==null)return false;
        int[] indices=new int[]{nextNode,(nextNode+1)%12,(nextNode+2)%12};
        var placements=new ArrayList<SansBlasterPlacement.Placement>();for(int index:indices){
            var placement=director.place(owner,target,index,12,muzzle(owner,index,12),nodeRange(index),acquisition(),profiles.width(index),profiles.chargeTicks(index,20));
            if(placement==null||!clearMuzzle(retained,placement.origin()))return false;placements.add(placement);}
        if(!retained.spendBlasterVolley(automatic?SansAutomaticControls.reserve(owner):0,indices))return false;
        var allocation=retained.claimBlasterExposure("volley",indices);if(allocation==null)return false;
        double weights=Arrays.stream(indices).mapToDouble(profiles::damageMultiplier).sum();
        for(int i=0;i<3;i++){int index=indices[i];var placement=placements.get(i);
            var shot=new Shot(index,start,profiles.chargeTicks(index,20),20,PowerConstructEntity.BLASTER,placement.origin(),target,allocation,profiles.damageMultiplier(index)/weights);
            shot.placementMode=placement.mode();shot.direction=placement.aimPoint().subtract(shot.origin).normalize();shots.add(shot);}
        nextNode=(nextNode+3)%12;nextVolley=start+40;return true;
    }
    @Override protected void serverTick(FamilyExecution e,int age){
        var owner=(ServerPlayer)e.actor();var victim=mode==Mode.CONSTELLATION?null:target(e,targetId);
        if(mode!=Mode.CONSTELLATION&&victim==null){discard();return;}
        if(age==1){
            if(mode!=Mode.CONSTELLATION){packageExposure=e.claimBlasterExposure("entry",java.util.stream.IntStream.range(0,mode.nodes).toArray());if(packageExposure==null){discard();return;}}
            if(mode==Mode.FINAL&&!SansNativeEvade.beginJudgmentCommitment(owner,getUUID(),()->!isRemoved()&&leaseValid())){discard();return;}
            if(mode==Mode.ARMAGEDDON)e.effect(PowerEffectEntity.AURA,owner.position(),owner.getEyePosition(),3,30);
        }
        if(mode==Mode.FINAL&&age<=16&&(owner.getHealth()+owner.getAbsorptionAmount()<startHealth||owner.position().distanceToSqr(startPosition)>.25||owner.swinging||owner.isUsingItem())){discard();return;}
        if(mode==Mode.FINAL&&age==17&&!SansNativeEvade.judgmentCommitmentComplete(owner,getUUID())){discard();return;}
        if(mode==Mode.CONSTELLATION){
            if(age%20==0&&!e.spend("upkeep",SansAutomaticControls.reserve(owner))){discard();return;}
            if(age>=nextVolley&&SansAutomaticControls.blasters(owner)){
                var selected=SansBlasterProfiles.aimed(owner,acquisition());
                if(selected==null)selected=SansSoulRefinements.priority(owner);
                if(selected==null)selected=SansBlasterProfiles.targets(owner,acquisition(),1).stream().findFirst().orElse(null);
                if(selected!=null)volley(selected,true);
            }
        }else if(mode==Mode.ARMAGEDDON){
            if(age%20==0&&age<=240&&!e.spend("upkeep",SansAutomaticControls.reserve(owner))){discard();return;}
            if(age>=30&&age<=205&&(age-30)%25==0){
                int wave=(age-30)/25;
                double weights=java.util.stream.IntStream.range(0,48).mapToDouble(profiles::damageMultiplier).sum();
                for(int i=0;i<6;i++){int index=wave*6+i,charge=Math.min(42,profiles.chargeTicks(index,24));
                    var placement=director.place(owner,victim,index,48,muzzle(owner,index,48),nodeRange(index),acquisition(),profiles.width(index),charge);
                    if(placement!=null&&clearMuzzle(e,placement.origin())){
                        var shot=new Shot(index,age,charge,30,PowerConstructEntity.BLASTER,placement.origin(),victim,packageExposure,profiles.damageMultiplier(index)/weights);
                        shot.placementMode=placement.mode();shot.direction=placement.aimPoint().subtract(shot.origin).normalize();shots.add(shot);}}
            }
        }else{
            judgmentTick(e,owner,victim,age);
            if(age==SansJudgmentNativePlan.VOLLEY_START)for(int i=0;i<6;i++){Vec3 origin=muzzle(owner,i,6);if(clearMuzzle(e,origin))shots.add(new Shot(i,age,20,20,PowerConstructEntity.BLASTER,origin,victim,packageExposure,.40/6));}
            if(age==SansJudgmentNativePlan.OVERHEAD_START){Vec3 origin=victim.position().add(0,8,0);if(clearMuzzle(e,origin))shots.add(new Shot(0,age,20,20,PowerConstructEntity.BLASTER,origin,victim,packageExposure,.30));}
        }
        shots.removeIf(s->age>=s.end);simulate(e,age);publish(e,age);
        if(mode==Mode.ARMAGEDDON&&age>260&&shots.isEmpty())discard();
    }
    private void simulate(FamilyExecution e,int age){
        // Final Judgment owns one captured victim for its whole finite package.
        // A nearby crowd must neither consume that victim's observation slot nor
        // receive another copy of the package's per-victim exposure budget.
        var selected=mode==Mode.FINAL?target(e,targetId):null;
        var observed=mode==Mode.FINAL?(selected==null?List.<LivingEntity>of():List.of(selected))
                :SansBlasterProfiles.targets(e.actor(),acquisition(),16);
        var groups=new IdentityHashMap<FamilyExecution.Exposure,Map<LivingEntity,List<Shot>>>();
        for(var shot:shots){
            var target=target(e,shot.target);int local=age-shot.start;
            if(!clearShot(e,shot)){shot.length=0;shot.rays=List.of();continue;}
            if(shot.kind==PowerConstructEntity.BLASTER&&target!=null&&local<shot.charge-4){
                var aim=director.aimPoint(e.actor(),target,shot.placementMode,shot.charge-local);
                if(aim!=null)shot.direction=SansBlasterProfiles.turn(shot.direction,aim.subtract(shot.origin).normalize(),
                        mode==Mode.FINAL?Math.toRadians(90)/20:profiles.aimRadiansPerTick(shot.index,false));
            }
            shot.length=0;
            if(shot.kind==PowerConstructEntity.BLASTER){
                var trace=SansCorridorController.trace(e,shot.origin,shot.direction,nodeRange(shot.index),.18*profiles.width(shot.index));
                shot.rays=trace.segments();
            }
            if(local<shot.charge)continue;
            if(shot.kind==PowerConstructEntity.BLASTER)shot.length=shot.rays.isEmpty()?0:shot.rays.getFirst().length();
            for(var victim:observed){
                if(shot.attempted.contains(victim.getUUID())||!SansBlasterProfiles.observed(e.actor(),victim,nodeRange(shot.index))
                        ||!SansRemoteCues.canAffect(this,victim,shot.index))continue;
                boolean touches=shot.kind==PowerConstructEntity.BONE
                        ?SansJudgmentBones.touches(shot.origin,shot.direction,victim.getBoundingBox())
                        :shot.rays.stream().anyMatch(ray->victim.getBoundingBox().inflate(.18*profiles.width(shot.index)).clip(ray.start(),ray.end()).isPresent()
                                &&PowerCombat.blockedEnd(e.level(),this,ray.start(),victim.getEyePosition()).distanceToSqr(victim.getEyePosition())<.001);
                if(!touches)continue;
                groups.computeIfAbsent(shot.exposure,k->new LinkedHashMap<>()).computeIfAbsent(victim,k->new ArrayList<>()).add(shot);
            }
        }
        for(var allocation:groups.entrySet())for(var entry:allocation.getValue().entrySet()){
            if(!com.huntersandgates.formation.FormationCombatBudget.mayHit(e.actor(),entry.getKey().getUUID()))continue;
            double fraction=entry.getValue().stream().mapToDouble(s->s.fraction).sum();
            int[] indices=entry.getValue().stream().mapToInt(s->s.index).toArray();
            double[] weights=entry.getValue().stream().mapToDouble(s->s.fraction).toArray();
            profiles.aroundHits(e.actor(),entry.getKey(),e.lease(),indices,weights,
                    ()->e.hitExposure(allocation.getKey(),entry.getKey(),Math.min(1,fraction)));
            for(var shot:entry.getValue())shot.attempted.add(entry.getKey().getUUID());
        }
    }
    private void publish(FamilyExecution e,int age){
        int[] packed=new int[mode.nodes*STRIDE];Arrays.fill(packed,0);
        boolean remoteDue=(age-1)%SansRemoteCues.REFRESH==0;
        var remote=new ArrayList<SansRemoteCues.Node>();
        for(int i=0;i<mode.nodes;i++){
            final int index=i;var shot=shots.stream().filter(s->s.index==index).findFirst().orElse(null);
            Vec3 origin=shot==null?muzzle(e.actor(),i,mode.nodes):shot.origin;
            Vec3 direction=shot==null?PowerTargets.aim(e.actor()):shot.direction;
            int offset=i*STRIDE;var relative=origin.subtract(position());
            packed[offset]=(int)Math.round(relative.x*4096);packed[offset+1]=(int)Math.round(relative.y*4096);packed[offset+2]=(int)Math.round(relative.z*4096);
            packed[offset+3]=(int)(direction.x*32767);packed[offset+4]=(int)(direction.y*32767);packed[offset+5]=(int)(direction.z*32767);
            packed[offset+6]=shot==null?0:(int)Math.round(shot.length*4096);
            packed[offset+7]=!(shot==null?clearMuzzle(e,origin):clearShot(e,shot))||shot==null&&mode!=Mode.CONSTELLATION?-1:shot==null?0:age-shot.start;
            packed[offset+8]=shot==null?profiles.chargeTicks(i,20):shot.charge;packed[offset+9]=shot==null?PowerConstructEntity.BLASTER:shot.kind;
            packed[offset+10]=(int)Math.round(profiles.width(i)*1000);packed[offset+11]=profiles.profile(i).ordinal();
            if(remoteDue&&packed[offset+7]>=0){
                if(packed[offset+9]==PowerConstructEntity.BLASTER){
                    var node=SansRemoteCues.blaster(this,i,origin,direction,shot==null?0:(float)shot.length,nodeRange(i),
                            packed[offset+7],packed[offset+8],packed[offset+11],profiles.width(i));
                    var legs=shot==null?List.<SansRemoteCues.Ray>of():shot.rays.stream().skip(1)
                            .map(ray->new SansRemoteCues.Ray(ray.start(),ray.end())).toList();
                    float preview=shot!=null&&node.age()<node.charge()?(shot.rays.isEmpty()?0:(float)shot.rays.getFirst().length()):node.previewLength();
                    remote.add(new SansRemoteCues.Node(node.slot(),node.origin(),node.direction(),node.length(),preview,
                            node.age(),node.charge(),node.profile(),node.width(),node.kind(),legs));
                }else remote.add(new SansRemoteCues.Node(i,origin,direction.normalize(),0,0,packed[offset+7],packed[offset+8],
                        packed[offset+11],(float)profiles.width(i),PowerConstructEntity.BONE));
            }
        }
        var extra=new ArrayList<Integer>();
        for(var shot:shots)if(shot.kind==PowerConstructEntity.BLASTER&&shot.length>0)for(int i=1;i<shot.rays.size();i++){
            var ray=shot.rays.get(i);Vec3 start=ray.start().subtract(position()),end=ray.end().subtract(position());
            for(double value:new double[]{start.x,start.y,start.z,end.x,end.y,end.z})extra.add((int)Math.round(value*4096));
            extra.add((int)Math.round(profiles.width(shot.index)*1000));
        }
        var frame=new CompoundTag();frame.putIntArray("nodes",packed);frame.putIntArray("corridor_rays",extra.stream().mapToInt(Integer::intValue).toArray());entityData.set(FRAME,frame);
        if(remoteDue)SansRemoteCues.publish(this,e.actor().getUUID(),sourceAbility(),appearance(),remote);
    }
    public List<VisualNode> visualNodes(){
        var frame=entityData.get(FRAME);if(frame.equals(cachedFrame)&&position().equals(cachedPosition))return cached;
        cachedFrame=frame.copy();cachedPosition=position();int[] values=frame.getIntArray("nodes");var result=new ArrayList<VisualNode>();
        if(values.length%STRIDE!=0||values.length>48*STRIDE)return List.of();
        for(int o=0;o<values.length;o+=STRIDE)if(values[o+7]>=0)result.add(new VisualNode(position().add(values[o]/4096.0,values[o+1]/4096.0,values[o+2]/4096.0),
                new Vec3(values[o+3]/32767.0,values[o+4]/32767.0,values[o+5]/32767.0),values[o+6]/4096f,values[o+7],values[o+8],values[o+9],values[o+10]/1000f,values[o+11]));
        return cached=List.copyOf(result);
    }
    public List<VisualBeam> visualCorridorBeams(){
        int[] data=entityData.get(FRAME).getIntArray("corridor_rays");if(data.length%7!=0||data.length>48*2*7)return List.of();
        var result=new ArrayList<VisualBeam>();for(int i=0;i<data.length;i+=7)result.add(new VisualBeam(
                position().add(data[i]/4096.0,data[i+1]/4096.0,data[i+2]/4096.0),
                position().add(data[i+3]/4096.0,data[i+4]/4096.0,data[i+5]/4096.0),data[i+6]/1000f));
        return List.copyOf(result);
    }
    @Override public AABB getBoundingBoxForCulling(){
        var bounds=getBoundingBox();
        for(var node:visualNodes()){
            bounds=bounds.minmax(new AABB(node.position(),node.position()).inflate(2*node.width()));
            if(node.length()>0)bounds=bounds.minmax(new AABB(node.position(),node.position().add(node.direction().scale(node.length()))).inflate(node.width()));
        }
        for(var ray:visualCorridorBeams())bounds=bounds.minmax(new AABB(ray.start(),ray.end()).inflate(ray.width()));
        return bounds;
    }
    @Override protected void cleanup(FamilyExecution e){SansFormationAdmission.release(this);shots.clear();judgmentThrows.clear();
        if(judgmentMotion!=null){judgmentMotion.close();judgmentMotion=null;}
        entityData.set(FRAME,new CompoundTag());if(mode==Mode.FINAL&&e.actor() instanceof ServerPlayer p){
        SansCastMotions.cue(p).filter(c->c.lease()==e.lease()).ifPresent(c->SansCastMotions.clear(p));
        SansNativeEvade.revokeJudgmentCommitment(p,getUUID());}}
}
