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

/** Paid world-anchored fields. They never freeze ordinary input or create an enclosing collision body. */
public final class SansSpatialFieldController extends LeasedFamilyController {
    public enum Mode {
        PRISON("spatial_prison",18,6,160,0), ABSOLUTE("absolute_dominion",30,10,200,.35);
        public final String handler;public final double percent,radius,slow;public final int activeTicks;
        Mode(String handler,double percent,double radius,int activeTicks,double slow){this.handler=handler;this.percent=percent;this.radius=radius;this.activeTicks=activeTicks;this.slow=slow;}
        public int lifetime(){return CHARGE+activeTicks;}
        static Mode from(String handler){for(var mode:values())if(("sans:"+mode.handler).equals(handler))return mode;return null;}
    }
    public static final int CHARGE=20;
    private static final EntityDataAccessor<Integer> MODE=SynchedEntityData.defineId(SansSpatialFieldController.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> AGE=SynchedEntityData.defineId(SansSpatialFieldController.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<String> PALETTE=SynchedEntityData.defineId(SansSpatialFieldController.class,EntityDataSerializers.STRING);
    private Mode mode;private FamilyExecution retained;private Vec3 center;private boolean registered;
    public SansSpatialFieldController(EntityType<? extends SansSpatialFieldController> type,Level level){super(type,level);}
    @Override protected void defineFamilyData(SynchedEntityData.Builder builder){builder.define(MODE,0);builder.define(AGE,0);builder.define(PALETTE,SansAppearance.CLASSIC.encode());}
    @Override protected boolean initialize(FamilyExecution e){
        mode=Mode.from(e.step().text("handler",""));retained=e;
        if(mode==null||!(e.actor() instanceof ServerPlayer)||e.actor().isPassenger())return false;
        var aimed=PowerTargets.aimed(e.actor(),24);
        Vec3 horizontal=PowerTargets.aim(e.actor()).multiply(1,0,1).normalize();
        center=(aimed==null?e.actor().position().add(horizontal.scale(8)):aimed.position()).add(0,.1,0);
        setPos(center);entityData.set(MODE,mode.ordinal());entityData.set(PALETTE,AppearanceProfiles.snapshotForCast(e.actor()).encode());
        return plan(e);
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
    @Override protected void cleanup(FamilyExecution e){SansSpatialFields.remove(this);}
}
