package com.huntersandgates.families.sans;

import com.huntersandgates.appearance.*;
import com.huntersandgates.platform.PowerTargets;
import com.huntersandgates.platform.extensions.*;
import com.huntersandgates.power.PowerCombat;
import java.util.*;
import net.minecraft.network.syncher.*;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

/** One paid, finite stationary-target hazard; semantic orange never changes the owner's saved appearance. */
public final class SansOrangeController extends LeasedFamilyController {
    public static final int COLOR=0xFFA326,CHARGE=15,LIFETIME=175,NODES=12;
    private static final EntityDataAccessor<Integer> MASK=SynchedEntityData.defineId(SansOrangeController.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> AGE=SynchedEntityData.defineId(SansOrangeController.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<String> PALETTE=SynchedEntityData.defineId(SansOrangeController.class,EntityDataSerializers.STRING);
    private final Map<UUID,Vec3> previous=new HashMap<>();
    private Vec3 center;private int mask;private boolean registered;
    public SansOrangeController(EntityType<? extends SansOrangeController> type,Level level){super(type,level);}
    @Override protected void defineFamilyData(SynchedEntityData.Builder builder){builder.define(MASK,0);builder.define(AGE,0);builder.define(PALETTE,SansAppearance.CLASSIC.encode());}
    public static Vec3 offset(int index){double radius=index<8?3.5:1.7,angle=(index<8?index:index-8)*Math.PI*2/(index<8?8:4);return new Vec3(Math.sin(angle)*radius,.1,Math.cos(angle)*radius);}
    private boolean nodeClear(FamilyExecution e,int index){
        Vec3 at=center.add(offset(index));AABB body=new AABB(at.x-.22,at.y,at.z-.22,at.x+.22,at.y+1.8,at.z+.22);
        return PowerCombat.isLoadedAndUnobstructed(e.level(),e.actor(),body)
                &&PowerCombat.blockedEnd(e.level(),e.actor(),e.actor().getEyePosition(),at.add(0,.5,0)).distanceToSqr(at.add(0,.5,0))<.001;
    }
    @Override protected boolean initialize(FamilyExecution e){
        var target=PowerTargets.aimed(e.actor(),16);Vec3 aim=PowerTargets.aim(e.actor()).multiply(1,0,1).normalize();
        center=target==null?e.actor().position().add(aim.scale(8)):target.position();setPos(center);
        for(int i=0;i<NODES;i++)if(nodeClear(e,i))mask|=1<<i;
        var palette=AppearanceProfiles.snapshotForCast(e.actor());var colors=new EnumMap<SansAppearance.Channel,Integer>(SansAppearance.Channel.class);colors.putAll(palette.colors());
        colors.put(SansAppearance.Channel.BONE_GLOW,COLOR);entityData.set(PALETTE,new SansAppearance(palette.intensity(),colors).encode());entityData.set(MASK,mask);
        return mask!=0&&center.distanceToSqr(e.actor().position())<=16*16;
    }
    @Override protected boolean validateFundedPlan(FamilyExecution e){
        if(center==null||mask==0||center.distanceToSqr(e.actor().position())>16*16)return false;
        for(int i=0;i<NODES;i++)if((mask&(1<<i))!=0&&!nodeClear(e,i))return false;
        return true;
    }
    @Override protected void serverTick(FamilyExecution e,int age){
        entityData.set(AGE,age);
        if(!registered){registered=SansBoneMotionRules.register(this,e.actor(),false,center,4,2.5,()->fundedActive()&&leaseValid()&&controllerAge()>=CHARGE);if(!registered){discard();return;}}
        if(age%2!=0&&age!=1)return;
        for(int i=0;i<NODES;i++)if((mask&(1<<i))!=0&&!nodeClear(e,i))mask&=~(1<<i);
        entityData.set(MASK,mask);if(mask==0){discard();return;}
        var targets=e.hostiles(24,16);
        for(var target:targets){
            boolean inside=target.position().multiply(1,0,1).distanceToSqr(center.multiply(1,0,1))<16&&Math.abs(target.getY()-center.y)<2.5;
            if(age>=CHARGE&&inside&&SansBoneMotionRules.ruleAllowed(this,target)
                    &&SansBoneMotionRules.voluntarilyStill(target,previous.get(target.getUUID())))e.hit(target,e.step().number("damage",0));
        }
        previous.clear();for(var target:targets)previous.put(target.getUUID(),target.position());
    }
    public int visualMask(){return entityData.get(MASK);}
    public int visualAge(){return entityData.get(AGE);}
    public SansAppearance appearance(){return SansAppearance.decode(entityData.get(PALETTE)).orElse(SansAppearance.CLASSIC);}
    @Override protected void cleanup(FamilyExecution e){SansBoneMotionRules.remove(this);previous.clear();}
}
