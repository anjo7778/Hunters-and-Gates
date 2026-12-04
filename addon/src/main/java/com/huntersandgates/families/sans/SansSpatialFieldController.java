package com.huntersandgates.families.sans;

import com.huntersandgates.appearance.*;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.*;
import com.huntersandgates.platform.extensions.*;
import com.huntersandgates.power.PowerCombat;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.minecraft.nbt.*;
import java.util.*;
import com.huntersandgates.entity.PowerConstructEntity;

/** Paid world-anchored fields. They never freeze ordinary input or create an enclosing collision body. */
public final class SansSpatialFieldController extends LeasedFamilyController {
    public enum Mode {
        PRISON("spatial_prison",18,6,160,0), ABSOLUTE("absolute_dominion",30,10,200,.35), LAST_CORRIDOR("last_corridor",20,12,400,.25);
        public final String handler;public final double percent,radius,slow;public final int activeTicks;
        Mode(String handler,double percent,double radius,int activeTicks,double slow){this.handler=handler;this.percent=percent;this.radius=radius;this.activeTicks=activeTicks;this.slow=slow;}
        public int lifetime(){return CHARGE+activeTicks;}
        static Mode from(String handler){for(var mode:values())if(("sans:"+mode.handler).equals(handler))return mode;return null;}
    }
    public static final int CHARGE=20;
    private static final EntityDataAccessor<Integer> MODE=SynchedEntityData.defineId(SansSpatialFieldController.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> AGE=SynchedEntityData.defineId(SansSpatialFieldController.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<String> PALETTE=SynchedEntityData.defineId(SansSpatialFieldController.class,EntityDataSerializers.STRING);
    private static final EntityDataAccessor<CompoundTag> NODES=SynchedEntityData.defineId(SansSpatialFieldController.class,EntityDataSerializers.COMPOUND_TAG);
    public record Node(Vec3 origin,Vec3 direction,double length,int age,int kind){}
    private record Attack(UUID target,Vec3 bone,Vec3 origin,Vec3 direction,int start,FamilyExecution.Exposure budget){}
    private final List<Attack> attacks=new ArrayList<>();
    private Mode mode;private FamilyExecution retained;private Vec3 center;private boolean registered;
    public SansSpatialFieldController(EntityType<? extends SansSpatialFieldController> type,Level level){super(type,level);}
    @Override protected void defineFamilyData(SynchedEntityData.Builder builder){builder.define(MODE,0);builder.define(AGE,0);builder.define(PALETTE,SansAppearance.CLASSIC.encode());builder.define(NODES,new CompoundTag());}
    @Override protected boolean initialize(FamilyExecution e){
        mode=Mode.from(e.step().text("handler",""));retained=e;
        if(mode==null||!(e.actor() instanceof ServerPlayer)||e.actor().isPassenger())return false;
        var aimed=PowerTargets.aimed(e.actor(),24);
        Vec3 horizontal=PowerTargets.aim(e.actor()).multiply(1,0,1).normalize();
        center=(mode==Mode.LAST_CORRIDOR?e.actor().position():aimed==null?e.actor().position().add(horizontal.scale(8)):aimed.position()).add(0,.1,0);
        if(mode==Mode.LAST_CORRIDOR&&e.level().getEntitiesOfClass(SansSpatialFieldController.class,e.actor().getBoundingBox().inflate(48),
                field->field.ownedBy(e.actor())&&field.mode==Mode.LAST_CORRIDOR&&!field.isRemoved()).size()>0)return false;
        setPos(center);entityData.set(MODE,mode.ordinal());entityData.set(PALETTE,AppearanceProfiles.snapshotForCast(e.actor()).encode());
        return plan(e)&&(mode!=Mode.LAST_CORRIDOR||SansFormationAdmission.reserve(e.actor(),e.lease(),this,16));
    }
    private boolean plan(FamilyExecution e){
        if(center==null||center.distanceToSqr(e.actor().position())>24*24||!e.planningValid()||!loadedField(e))return false;
        Vec3 at=center.add(0,.5,0);
        return PowerCombat.blockedEnd(e.level(),e.actor(),e.actor().getEyePosition(),at).distanceToSqr(at)<.001;
    }
    private boolean loadedField(FamilyExecution e){
        // Terrain may pass through a field; unavailable chunks may not. Never request or generate a chunk.
        var min=BlockPos.containing(center.subtract(mode.radius,0,mode.radius));var max=BlockPos.containing(center.add(mode.radius,0,mode.radius));
        if(!e.level().getWorldBorder().isWithinBounds(min)||!e.level().getWorldBorder().isWithinBounds(max))return false;
        for(int x=min.getX()>>4;x<=max.getX()>>4;x++)for(int z=min.getZ()>>4;z<=max.getZ()>>4;z++)
            if(e.level().getChunkSource().getChunkNow(x,z)==null)return false;
        return true;
    }
    @Override protected boolean validateFundedPlan(FamilyExecution e){return mode!=null&&plan(e);}
    @Override protected void serverTick(FamilyExecution e,int age){
        entityData.set(AGE,age);
        if(!registered){registered=SansSpatialFields.add(this);if(!registered){discard();return;}}
        if(!loadedField(e)){discard();return;}
        if(mode==Mode.LAST_CORRIDOR){
            if(e.actor().distanceToSqr(center)>mode.radius*mode.radius){discard();return;}
            if(age>=CHARGE&&age%20==0){
                if(!e.spend("pulse",SansAutomaticControls.reserve((ServerPlayer)e.actor()))){discard();return;}
                var budget=e.claimExposure("pulse");if(budget==null){discard();return;}
                var targets=e.level().getEntitiesOfClass(LivingEntity.class,getBoundingBox().inflate(mode.radius),
                        t->hostile(t)&&contains(t.position())&&visible(t.position()))
                        .stream().sorted(java.util.Comparator.comparingDouble(this::distanceToSqr)).limit(SansQualification.trueAuthority((ServerPlayer)e.actor())?8:4).toList();
                int index=0;
                for(var target:targets){
                    double angle=2*Math.PI*index++/Math.max(1,targets.size());
                    Vec3 origin=center.add(Math.cos(angle)*3,3,Math.sin(angle)*3),direction=target.getEyePosition().subtract(origin).normalize();
                    if(e.loaded(new AABB(origin.subtract(.4,.4,.4),origin.add(.4,.4,.4)))&&visible(origin))
                        attacks.add(new Attack(target.getUUID(),target.position(),origin,direction,age,budget));
                }
                e.effect(com.huntersandgates.entity.PowerEffectEntity.SIGIL,center,center.add(0,1,0),3,20);
            }
            simulate(e,age);
        }
    }
    private boolean hostile(LivingEntity t){return retained!=null&&t!=null&&t.level()==level()&&t.isAlive()&&!t.isRemoved()
            &&!PowerTargets.ally(retained.actor(),t)&&NativeHunterAccess.isValidTarget(retained.actor(),t);}
    private void simulate(FamilyExecution e,int age){
        attacks.removeIf(a->age-a.start()>=16);var nodes=new ListTag();
        for(var a:attacks){
            int local=age-a.start();Vec3 end=PowerCombat.blockedEnd(e.level(),this,a.origin(),a.origin().add(a.direction().scale(24)));
            boolean clear=e.loaded(new AABB(a.origin().subtract(.4,.4,.4),a.origin().add(.4,.4,.4)))&&visible(a.origin());
            boolean boneClear=e.loaded(new AABB(a.bone().subtract(.45,0,.45),a.bone().add(.45,2,.45)))&&visible(a.bone());
            if(clear)pack(nodes,new Node(a.origin(),a.direction(),local>=12?a.origin().distanceTo(end):0,local,PowerConstructEntity.BLASTER));
            if(boneClear)pack(nodes,new Node(a.bone(),new Vec3(0,1,0),0,local,PowerConstructEntity.BONE));
            var entity=e.level().getEntity(a.target());
            if(local==12&&entity instanceof LivingEntity target&&hostile(target)&&contains(target.position())&&visible(target.position())){
                boolean beam=clear&&target.getBoundingBox().inflate(.18).clip(a.origin(),end).isPresent();
                boolean bone=boneClear&&new AABB(a.bone().subtract(.45,0,.45),a.bone().add(.45,2,.45)).intersects(target.getBoundingBox());
                double share=(beam?.6:0)+(bone?.4:0);
                int karma=PowerOperations.karmicOutcomes(e.actor(),target);
                share*=SansV2Scaling.karmicEffectiveness(.85+.15*Math.min(8,karma)/8.0,karma,e.lease().sansRefinement());
                if(share>0&&e.hitExposure(a.budget(),target,share)&&bone)e.moveTarget(target,new Vec3(0,-.6,0),4);
            }
        }
        var frame=new CompoundTag();frame.put("nodes",nodes);entityData.set(NODES,frame);
    }
    private static void pack(ListTag nodes,Node n){
        var t=new CompoundTag();t.putDouble("x",n.origin().x);t.putDouble("y",n.origin().y);t.putDouble("z",n.origin().z);
        t.putDouble("dx",n.direction().x);t.putDouble("dy",n.direction().y);t.putDouble("dz",n.direction().z);
        t.putDouble("length",n.length());t.putInt("age",n.age());t.putInt("kind",n.kind());nodes.add(t);
    }
    public List<Node> visualNodes(){
        var entries=entityData.get(NODES).getList("nodes",10);if(entries.size()>16)return List.of();var nodes=new ArrayList<Node>();
        for(int i=0;i<entries.size();i++){var t=entries.getCompound(i);
            var origin=new Vec3(t.getDouble("x"),t.getDouble("y"),t.getDouble("z"));var direction=new Vec3(t.getDouble("dx"),t.getDouble("dy"),t.getDouble("dz"));
            double length=t.getDouble("length");int age=t.getInt("age"),kind=t.getInt("kind");
            if(!Double.isFinite(origin.lengthSqr()+direction.lengthSqr()+length)||origin.distanceToSqr(position())>256||length<0||length>24||age<0||age>16
                    ||kind!=PowerConstructEntity.BONE&&kind!=PowerConstructEntity.BLASTER)return List.of();
            nodes.add(new Node(origin,direction,length,age,kind));
        }return List.copyOf(nodes);
    }
    public boolean active(){return mode!=null&&fundedActive()&&leaseValid()&&controllerAge()>=CHARGE&&controllerAge()<mode.lifetime();}
    boolean contains(Vec3 feet){return center!=null&&feet.distanceToSqr(center)<=mode.radius*mode.radius;}
    boolean visible(Vec3 feet){
        if(retained==null)return false;Vec3 from=center.add(0,.5,0),to=feet.add(0,.5,0);
        return PowerCombat.blockedEnd(retained.level(),retained.actor(),from,to).distanceToSqr(to)<.001;
    }
    boolean eligible(LivingEntity target){
        if(target==null||retained==null||!active()||target.level()!=level()||!target.isAlive()||target.isRemoved()
                ||target.isPassenger()||NewControlAdmission.immune(target)||PowerTargets.ally(retained.actor(),target)
                ||!NativeHunterAccess.isValidTarget(retained.actor(),target))return false;
        var resistance=target.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        return resistance==null||Double.isFinite(resistance.getValue())&&resistance.getValue()<1;
    }
    boolean slows(LivingEntity target){return mode!=null&&mode.slow>0&&eligible(target)&&contains(target.position())&&visible(target.position());}
    boolean blocksTeleport(LivingEntity instigator,LivingEntity traveller,Vec3 destination){
        if(!eligible(instigator)||traveller==null||traveller.level()!=level()||!traveller.isAlive()||traveller.isRemoved()
                ||NewControlAdmission.immune(traveller))return false;
        // The initiated hostile action is tested at both endpoints. Neither this query nor its denial applies a root.
        return contains(traveller.position())&&visible(traveller.position())||contains(destination)&&visible(destination);
    }
    public Mode mode(){return mode==null?Mode.values()[Math.max(0,Math.min(Mode.values().length-1,entityData.get(MODE)))]:mode;}
    public int visualAge(){return entityData.get(AGE);}
    public SansAppearance appearance(){return SansAppearance.decode(entityData.get(PALETTE)).orElse(SansAppearance.CLASSIC);}
    @Override public AABB getBoundingBoxForCulling(){return getBoundingBox().inflate(mode().radius);}
    @Override protected void cleanup(FamilyExecution e){SansSpatialFields.remove(this);SansFormationAdmission.release(this);attacks.clear();entityData.set(NODES,new CompoundTag());}
}
