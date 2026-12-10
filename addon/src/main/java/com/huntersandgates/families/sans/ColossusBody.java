package com.huntersandgates.families.sans;

import com.huntersandgates.destruction.DestructionProfile;
import com.huntersandgates.destruction.DestructionService;
import java.nio.charset.StandardCharsets;
import com.huntersandgates.appearance.AppearanceProfiles;
import com.huntersandgates.appearance.SansAppearance;
import com.huntersandgates.formation.FormationCombatBudget;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.*;
import com.huntersandgates.platform.extensions.FamilyExecution;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.progression.PowerMasteryEvents;
import java.util.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

/**
 * Attackable, unsaved dragon body linked to a separately funded ownership anchor.
 * The eventual entity registration must be noSave/noSummon. No ability is registered here.
 */
public final class ColossusBody extends PathfinderMob implements ColossusVisual {
    public static final float WIDTH=3.2f,HEIGHT=3.2f;
    private static final EntityDataAccessor<CompoundTag> FRAME=SynchedEntityData.defineId(ColossusBody.class,EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<String> PALETTE=SynchedEntityData.defineId(ColossusBody.class,EntityDataSerializers.STRING);
    private ColossusLeaseAnchor source;
    private ServerPlayer owner;
    private ColossusCombatController.Command command=ColossusCombatController.Command.FOLLOW;
    private UUID markedTarget,attackTarget;
    private Vec3 guardPosition,landPosition,facing=new Vec3(0,0,1);
    private ColossusCombatController.Ticket attack;
    private ColossusBeamGeometry.Beam ray;
    private long lastDrive=-1,showUntil=-1,assemblyUntil=-1;
    private boolean mountRequested;
    public ColossusBody(EntityType<? extends PathfinderMob> type,Level level){
        super(type,level);setNoAi(true);setNoGravity(true);setPersistenceRequired();setCanPickUpLoot(false);
    }
    public static AttributeSupplier.Builder attributes(){
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH,64).add(Attributes.MOVEMENT_SPEED,.25).add(Attributes.ATTACK_DAMAGE,8);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder){
        super.defineSynchedData(builder);builder.define(FRAME,new CompoundTag());builder.define(PALETTE,SansAppearance.CLASSIC.encode());
    }
    public CompoundTag visualFrame(){return entityData.get(FRAME).copy();}
    public SansAppearance appearance(){return SansAppearance.decode(entityData.get(PALETTE)).orElse(SansAppearance.CLASSIC);}
    public static AABB boundsAt(Vec3 p){double h=WIDTH/2.0;return new AABB(p.x-h,p.y,p.z-h,p.x+h,p.y+HEIGHT,p.z+h);}
    static boolean available(ServerLevel level,Entity context,Vec3 p){
        if(p==null||!Double.isFinite(p.lengthSqr()))return false;
        AABB box=boundsAt(p);
        return PowerCombat.isLoadedAndUnobstructed(level,context,box)
                &&level.getEntitiesOfClass(LivingEntity.class,box,e->e.isAlive()&&e!=context).isEmpty();
    }
    boolean bind(ColossusLeaseAnchor anchor,ServerPlayer actor,Vec3 p,float healthFraction){
        if(source!=null||anchor==null||actor==null||!(level() instanceof ServerLevel level)
                ||!level.getServer().isSameThread()||!anchor.ownedBy(actor)||!anchor.fundedActive()||!anchor.leaseValid()
                ||actor.level()!=level||!available(level,this,p)||!Float.isFinite(healthFraction)||healthFraction<=0||healthFraction>1
                ||!PowerRuntime.markTemporarySummon(actor,this))return false;
        source=anchor;owner=actor;setPos(p);
        // Provisional native attribute sizing; the separate uncapped balance work owns final tuning.
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(Math.max(32,Math.min(1024,actor.getMaxHealth()*2.0)));
        setHealth(getMaxHealth()*healthFraction);
        entityData.set(PALETTE,AppearanceProfiles.saved(actor).encode());face(actor.getLookAngle());
        assemblyUntil=level.getGameTime()+22;publish("assemble",assemblyUntil,null);return true;
    }
    boolean combatReady(){return live()&&level().getGameTime()>=assemblyUntil;}
    boolean trialOwnedBy(ServerPlayer player){return owner==player&&live();}
    boolean corridorReady(ServerPlayer player,Vec3 destination){return trialOwnedBy(player)&&combatReady()&&attack==null
            &&!isPassenger()&&!isVehicle()&&destination.distanceToSqr(player.position())<=40*40&&available((ServerLevel)level(),this,destination);}
    private boolean live(){
        return source!=null&&owner!=null&&owner.isAlive()&&!owner.isRemoved()&&!isRemoved()&&isAlive()
                &&owner.level()==level()&&source.level()==level()&&!source.isRemoved()
                &&source.ownsBody(this)&&source.fundedActive()&&source.leaseValid()&&distanceToSqr(owner)<=40*40;
    }
    @Override public void tick(){
        if(level() instanceof ServerLevel&&!live()){discard();return;}
        // The funded anchor owns movement/attacks. Do not let vanilla drift bypass swept-volume checks.
        if(!level().isClientSide)setDeltaMovement(Vec3.ZERO);
        super.tick();
        if(!level().isClientSide){setDeltaMovement(Vec3.ZERO);if(source!=null)source.snapshotHealth(this);}
    }
    @Override public boolean hurt(DamageSource damage,float amount){
        boolean hit=super.hurt(damage,amount);
        if(!level().isClientSide&&source!=null)source.snapshotHealth(this);
        return hit;
    }
    @Override protected boolean canAddPassenger(Entity passenger){
        return !level().isClientSide&&mountRequested&&passenger==owner&&live()&&getPassengers().isEmpty();
    }
    private Vec3 seat(Vec3 at){return at.add(0,HEIGHT+.12,0);}
    @Override public Vec3 getPassengerRidingPosition(Entity passenger){return seat(position());}
    private boolean safeLanding(LivingEntity passenger,Vec3 candidate,Vec3 dragonAt){
        if(!(level() instanceof ServerLevel level)||!PowerTargets.standable(passenger,candidate))return false;
        var box=passenger.getDimensions(Pose.STANDING).makeBoundingBox(candidate);
        if(box.intersects(boundsAt(dragonAt))||!PowerCombat.isLoadedAndUnobstructed(level,passenger,box))return false;
        // Refuse crossing walls; the native loaded-only trace treats unavailable terrain as solid.
        Vec3 start=seat(dragonAt).add(0,1,0),end=candidate.add(0,1,0);
        if(PowerCombat.blockedEnd(level,this,start,end).distanceToSqr(end)>.001)return false;
        var feet=net.minecraft.core.BlockPos.containing(candidate);
        if(!level.hasChunkAt(feet)||!level.hasChunkAt(feet.below()))return false;
        var support=level.getBlockState(feet.below());var air=level.getBlockState(feet);
        for(var hazard:List.of(net.minecraft.world.level.block.Blocks.MAGMA_BLOCK,net.minecraft.world.level.block.Blocks.CAMPFIRE,
                net.minecraft.world.level.block.Blocks.SOUL_CAMPFIRE,net.minecraft.world.level.block.Blocks.CACTUS,
                net.minecraft.world.level.block.Blocks.FIRE,net.minecraft.world.level.block.Blocks.SOUL_FIRE,
                net.minecraft.world.level.block.Blocks.POWDER_SNOW,net.minecraft.world.level.block.Blocks.SWEET_BERRY_BUSH,
                net.minecraft.world.level.block.Blocks.WITHER_ROSE))
            if(support.is(hazard)||air.is(hazard))return false;
        return true;
    }
    private Vec3 landing(LivingEntity passenger,Vec3 dragonAt){
        if(!(level() instanceof ServerLevel))return null;
        // A conservative first riding implementation: every move must retain a nearby supported exit.
        for(int down=0;down<=12;down++)for(int[] offset:new int[][]{{3,0},{-3,0},{0,3},{0,-3},{3,3},{-3,3},{3,-3},{-3,-3}}){
            Vec3 p=new Vec3(Math.floor(dragonAt.x)+.5+offset[0],Math.floor(dragonAt.y)+1-down,Math.floor(dragonAt.z)+.5+offset[1]);
            if(safeLanding(passenger,p,dragonAt))return p;
        }
        return null;
    }
    @Override public Vec3 getDismountLocationForPassenger(LivingEntity passenger){
        Vec3 p=landing(passenger,position());
        return p==null?super.getDismountLocationForPassenger(passenger):p;
    }
    boolean prepareDismiss(){
        if(owner==null||owner.getVehicle()!=this)return true;
        if(landing(owner,position())==null)return false;
        owner.stopRiding();return owner.getVehicle()!=this;
    }
    private boolean mount(){
        if(owner.getVehicle()==this)return true;
        if(owner.isPassenger()||owner.distanceToSqr(this)>25||attack!=null||level().getGameTime()<showUntil
                ||!getPassengers().isEmpty()||landing(owner,position())==null||!PowerCombat.hasLoadedLineOfSight(owner,this)
                ||!PowerCombat.isLoadedAndUnobstructed((ServerLevel)level(),owner,owner.getDimensions(Pose.STANDING).makeBoundingBox(seat(position()))))return false;
        mountRequested=true;
        try{return owner.startRiding(this);}finally{mountRequested=false;}
    }
    boolean menuReady(){return live()&&level().getGameTime()>=assemblyUntil;}
    String menuPhase(){return level().getGameTime()<assemblyUntil?"Assembling":command.name().toLowerCase(Locale.ROOT);}
    boolean changeCommand(ColossusCombatController.Command next,LivingEntity target,Vec3 location){
        if(!live()||next==null||level().getGameTime()<assemblyUntil)return false;
        if(next==ColossusCombatController.Command.RIDE&&!mount())return false;
        if(next==ColossusCombatController.Command.ATTACK&&!hostile(target))return false;
        if(next==ColossusCombatController.Command.GUARD&&(location==null||!Double.isFinite(location.lengthSqr())
                ||location.distanceToSqr(owner.position())>24*24))return false;
        if(next!=ColossusCombatController.Command.RIDE&&next!=ColossusCombatController.Command.LAND&&!prepareDismiss())return false;
        if(command!=next){attack=null;attackTarget=null;ray=null;publish("idle",-1,null);}
        command=next;markedTarget=next==ColossusCombatController.Command.ATTACK?target.getUUID():null;
        guardPosition=next==ColossusCombatController.Command.GUARD?location:null;landPosition=null;return true;
    }
    private boolean hostile(LivingEntity target){
        return target!=null&&target!=this&&target.isAlive()&&!target.isRemoved()&&target.level()==level()
                &&target.distanceToSqr(owner)<=36*36&&NativeHunterAccess.isValidTarget(owner,target)&&!PowerTargets.ally(owner,target);
    }
    private LivingEntity enemy(FamilyExecution e){
        if(command==ColossusCombatController.Command.ATTACK){
            var target=e.level().getEntity(markedTarget);
            return target instanceof LivingEntity living&&hostile(living)?living:null;
        }
        if(command!=ColossusCombatController.Command.GUARD&&command!=ColossusCombatController.Command.FOLLOW)return null;
        return e.hostiles(28,16).stream().filter(this::hostile)
                .filter(t->t instanceof Mob m&&(m.getTarget()==owner||m.getTarget()==this))
                .min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
    }
    private void face(Vec3 direction){
        if(direction.lengthSqr()<1e-8)return;
        facing=direction.normalize();float yaw=(float)Math.toDegrees(Math.atan2(-facing.x,facing.z));
        setYRot(yaw);yBodyRot=yaw;yHeadRot=yaw;
        setXRot((float)-Math.toDegrees(Math.atan2(facing.y,Math.hypot(facing.x,facing.z))));
    }
    private boolean clearMove(ColossusMotion.Step step){
        Vec3 delta=new Vec3(step.x(),step.y(),step.z());AABB box=getBoundingBox().expandTowards(delta).deflate(.01);
        if(!PowerCombat.isLoadedAndUnobstructed((ServerLevel)level(),this,box))return false;
        if(!level().getEntitiesOfClass(LivingEntity.class,box,e->e!=this&&e.isAlive()&&e.getVehicle()!=this).isEmpty())return false;
        if(owner!=null&&owner.getVehicle()==this){
            var passenger=owner.getDimensions(Pose.STANDING).makeBoundingBox(seat(position())).expandTowards(delta);
            if(!PowerCombat.isLoadedAndUnobstructed((ServerLevel)level(),owner,passenger)||landing(owner,position().add(delta))==null)return false;
        }
        return true;
    }
    private void travelToward(Vec3 goal,boolean flying){
        if(goal==null||!Double.isFinite(goal.lengthSqr()))return;
        Vec3 delta=goal.subtract(position());
        var desired=new ColossusMotion.Step(delta.x,delta.y,delta.z);
        // Prefer grounded steps when both current and next feet are supported;
        // climb or fly only when the grounded route is unavailable.
        boolean grounded=Math.abs(delta.y)<=1&&PowerTargets.standable(this,position());
        var step=grounded?ColossusMotion.choose(desired,.20,false,s->clearMove(s)
                &&PowerTargets.standable(this,position().add(s.x(),s.y(),s.z()))):ColossusMotion.Step.ZERO;
        boolean airborne=!grounded||step.length()==0;
        if(airborne&&flying)step=ColossusMotion.choose(desired,.28,true,this::clearMove);
        if(step.length()>0){Vec3 motion=new Vec3(step.x(),step.y(),step.z());face(motion);move(MoverType.SELF,motion);publish(airborne?"fly":"walk",-1,null);}
        else publish("idle",-1,null);
    }
    private Vec3 followGoal(){
        Vec3 back=owner.getLookAngle().multiply(1,0,1).normalize();
        if(back.lengthSqr()<.1)back=new Vec3(0,0,1);
        double side=source.slot()==0?0:source.slot()==1?4.5:-4.5;
        return owner.position().subtract(back.scale(5)).add(-back.z*side,.8,back.x*side);
    }
    private void land(){
        if(landPosition==null){
            for(int i=0;i<=8;i++){
                Vec3 p=new Vec3(getX(),Math.floor(getY())-i,getZ());
                if(PowerTargets.standable(this,p)){landPosition=p;break;}
            }
        }
        if(landPosition!=null&&PowerTargets.standable(this,landPosition)){
            if(distanceToSqr(landPosition)<.04){prepareDismiss();publish("landed",-1,null);return;}
            travelToward(landPosition,true);
        }else {landPosition=null;publish("idle",-1,null);}
    }
    private static ColossusBeamGeometry.Vec vec(Vec3 p){return new ColossusBeamGeometry.Vec(p.x,p.y,p.z);}
    private static Vec3 vec(ColossusBeamGeometry.Vec p){return new Vec3(p.x(),p.y(),p.z());}
    private Vec3 mouth(){
        var p=ColossusRig.mouth(new ColossusRig.V(getX(),getY(),getZ()),new ColossusRig.V(facing.x,facing.y,facing.z));
        return new Vec3(p.x(),p.y(),p.z());
    }
    @Override public AABB getBoundingBoxForCulling(){
        // Wing/tail extent and the bounded beam are presentation, not multipart hitboxes.
        var tag=entityData.get(FRAME);
        return getBoundingBox().inflate(tag.getString("phase").startsWith("beam_")?36:5);
    }
    private ColossusBeamGeometry.Beam clipped(ColossusBeamGeometry.Beam candidate){
        Vec3 start=vec(candidate.mouth()),end=vec(candidate.end());
        Vec3 stop=PowerCombat.blockedEnd((ServerLevel)level(),this,start,end);
        return candidate.clip(start.distanceTo(stop));
    }
    void drive(FamilyExecution e,ColossusNativeRuntime runtime,UUID sourceId){
        if(!live()||!e.valid()||!e.level().getServer().isSameThread())return;
        long now=e.level().getGameTime();if(now==lastDrive)return;lastDrive=now;
        if(now<assemblyUntil)return;
        if(attack!=null){
            if(now<attack.strikeTick)return;
            var ticket=attack;attack=null;var admittedTarget=attackTarget;attackTarget=null;
            var fixedRay=ray;ray=null;
            if(now==ticket.strikeTick)strike(e,runtime,ticket,fixedRay,admittedTarget);
            else publish("idle",-1,null);
            return;
        }
        if(now<showUntil)return;
        if(command==ColossusCombatController.Command.RIDE){
            if(owner.getVehicle()!=this){
                command=ColossusCombatController.Command.FOLLOW;
                runtime.command(sourceId,command);publish("idle",-1,null);return;
            }
            var desired=ColossusRiding.direction(owner.getYRot(),owner.getXRot(),owner.zza,owner.xxa);
            if(desired.length()<1e-6){publish("idle",-1,null);return;}
            var step=ColossusMotion.choose(desired,.38,true,this::clearMove);
            if(step.length()>0){
                Vec3 move=new Vec3(step.x(),step.y(),step.z());face(move);move(MoverType.SELF,move);publish("fly",-1,null);
            }else publish("idle",-1,null);
            return; // No automatic or free attacks from mounted input.
        }
        if(command==ColossusCombatController.Command.HOLD){publish("idle",-1,null);return;}
        if(command==ColossusCombatController.Command.LAND){land();return;}
        LivingEntity target=enemy(e);
        if(target==null){
            Vec3 goal=guardPosition==null?followGoal():guardPosition.add(0,.8,0);
            if(distanceToSqr(goal)>1)travelToward(goal,true);else publish("idle",-1,null);
            return;
        }
        double distance=distanceToSqr(target);face(target.getBoundingBox().getCenter().subtract(position().add(0,1.8,0)));
        if(distance<=5*5){
            boolean inReach=false;
            for(var candidate:List.of(ColossusCombatController.Attack.CLAW,ColossusCombatController.Attack.BITE,
                    ColossusCombatController.Attack.TAIL_SWEEP,ColossusCombatController.Attack.GROUND_SLAM)){
                if(candidate==ColossusCombatController.Attack.GROUND_SLAM&&!PowerTargets.standable(this,position()))continue;
                if(!physicalReach(target,candidate))continue;
                inReach=true;
                var ticket=runtime.begin(sourceId,candidate,false);
                if(ticket.isPresent()){attack=ticket.get();attackTarget=target.getUUID();publish(candidate.name().toLowerCase(Locale.ROOT),attack.strikeTick,null);return;}
            }
            if(inReach){publish("idle",-1,null);return;}
        }
        if(distance<=28*28&&PowerCombat.hasLoadedLineOfSight(this,target)){
            var plan=ColossusBeamGeometry.aim(vec(mouth()),vec(target.getBoundingBox().getCenter()),32).map(this::clipped).orElse(null);
            if(plan!=null&&plan.length()>1){
                var ticket=runtime.begin(sourceId,ColossusCombatController.Attack.GASTER_BEAM,false);
                if(ticket.isPresent()){attack=ticket.get();attackTarget=target.getUUID();ray=plan;publish("beam_charge",attack.strikeTick,ray);return;}
            }
        }
        // Insufficient beam mana never stops ordinary pursuit/melee.
        Vec3 offset=position().subtract(target.position()).multiply(1,0,1).normalize().scale(3.5);
        travelToward(target.position().add(offset).add(0,.4,0),true);
    }
    boolean manualStrike(ColossusNativeRuntime runtime,UUID sourceId,ColossusCombatController.Attack kind,LivingEntity target){
        long now=level().getGameTime();
        if(!live()||kind==null||!hostile(target)||attack!=null||now<showUntil||now<assemblyUntil
                ||command==ColossusCombatController.Command.RIDE&&owner.getVehicle()!=this)return false;
        face(target.getBoundingBox().getCenter().subtract(position().add(0,1.8,0)));
        ColossusBeamGeometry.Beam plan=null;
        if(kind==ColossusCombatController.Attack.GASTER_BEAM){
            if(distanceToSqr(target)>28*28||!PowerCombat.hasLoadedLineOfSight(this,target))return false;
            plan=ColossusBeamGeometry.aim(vec(mouth()),vec(target.getBoundingBox().getCenter()),32).map(this::clipped).orElse(null);
            if(plan==null||plan.length()<1)return false;
        }else if(!physicalReach(target,kind)||kind==ColossusCombatController.Attack.GROUND_SLAM&&!PowerTargets.standable(this,position()))return false;
        var ticket=runtime.begin(sourceId,kind,true);
        if(ticket.isEmpty())return false;
        attack=ticket.get();attackTarget=target.getUUID();ray=plan;
        publish(kind==ColossusCombatController.Attack.GASTER_BEAM?"beam_charge":kind.name().toLowerCase(Locale.ROOT),attack.strikeTick,ray);
        return true;
    }
    private boolean physicalReach(LivingEntity target,ColossusCombatController.Attack kind){
        if(!hostile(target)||!PowerCombat.hasLoadedLineOfSight(this,target))return false;
        Vec3 delta=target.getBoundingBox().getCenter().subtract(position().add(0,1.4,0));
        double radius=switch(kind){case CLAW->4.7;case BITE->4.2;case TAIL_SWEEP->5.0;case GROUND_SLAM->4.5;default->0;};
        if(delta.lengthSqr()>radius*radius)return false;
        return switch(kind){case CLAW,BITE->delta.normalize().dot(facing)>.2;case TAIL_SWEEP->Math.abs(delta.y)<2.5;case GROUND_SLAM->Math.abs(delta.y)<1.8;default->false;};
    }
    private void strike(FamilyExecution e,ColossusNativeRuntime runtime,ColossusCombatController.Ticket ticket,ColossusBeamGeometry.Beam fixedRay,UUID admittedTarget){
        if(!live()||!e.valid()){publish("idle",-1,null);return;}
        var kind=ticket.attack;
        if(kind==ColossusCombatController.Attack.GASTER_BEAM){
            var shot=fixedRay==null?null:clipped(fixedRay);
            var observed=admittedTarget==null?null:e.level().getEntity(admittedTarget);
            boolean current=observed instanceof LivingEntity target&&hostile(target)&&distanceToSqr(target)<=28*28
                    &&e.loaded(target.getBoundingBox())&&PowerCombat.hasLoadedLineOfSight(this,target);
            // The original target must still authorize this queued shot before its
            // debit. The admitted ray stays fixed: a real dodge may miss a paid beam.
            if(!runtime.resolve(ticket,current&&shot!=null&&shot.length()>=.1)){publish("idle",-1,null);return;}
            showUntil=e.level().getGameTime()+6;publish("beam_fire",showUntil,shot);
            for(var target:e.level().getEntitiesOfClass(LivingEntity.class,new AABB(vec(shot.mouth()),vec(shot.end())).inflate(.1),this::hostile).stream().limit(16).toList()){
                if(!live()||!e.valid())break;AABB b=target.getBoundingBox();
                float before=target.getHealth()+target.getAbsorptionAmount();
                boolean witness=masteryTarget(target);
                if(shot.hits(new ColossusBeamGeometry.Box(vec(new Vec3(b.minX,b.minY,b.minZ)),vec(new Vec3(b.maxX,b.maxY,b.maxZ))))
                        &&FormationCombatBudget.mayHit(owner,target.getUUID())
                        &&PowerTargets.hit(owner,target,PowerEngine.damage(owner,e.step().number("damage",0)),e.step(),e.lease())){
                    FormationCombatBudget.hit(owner,target.getUUID());
                    if(live()&&e.valid()){
                        double actual=Math.max(0,before-target.getHealth()-target.getAbsorptionAmount());
                        JudgmentHall.colossusOutcome(owner,source,this,target,actual);
                        if(witness)source.confirmedHit(target.getUUID(),actual,e.level().getGameTime());
                    }
                }
            }
            if(live()&&e.valid())DestructionService.beam(owner,terrainId(ticket),vec(shot.mouth()),vec(shot.end()),
                    DestructionProfile.COLOSSUS,.9,PowerEngine.damage(owner,e.step().number("damage",0)));
            return;
        }
        var candidates=e.level().getEntitiesOfClass(LivingEntity.class,getBoundingBox().inflate(5),t->physicalReach(t,kind)).stream()
                .sorted(Comparator.comparingDouble(this::distanceToSqr)).limit(kind==ColossusCombatController.Attack.BITE?1:4).toList();
        if(!runtime.resolve(ticket,!candidates.isEmpty())){publish("idle",-1,null);return;}
        publish(kind.name().toLowerCase(Locale.ROOT)+"_impact",e.level().getGameTime()+6,null);showUntil=e.level().getGameTime()+6;
        // Native physical damage with separate direct body and owning player attribution; verify SLR compatibility in GameTests.
        double terrainPower=0;
        for(var target:candidates){
            if(!live()||!e.valid())break;
            if(!physicalReach(target,kind)||!FormationCombatBudget.mayHit(owner,target.getUUID()))continue;
            double base=e.step().number("damage",0)*switch(kind){case CLAW->.55;case BITE->.75;case TAIL_SWEEP->.60;case GROUND_SLAM->.85;default->0;};
            if(base<=0)continue;
            float damage=(float)Math.min(1024,base+Math.sqrt(Math.max(0,NativeHunterAccess.strength(owner)))*.65);
            if(!Float.isFinite(damage)||damage<=0)continue;
            terrainPower=Math.max(terrainPower,damage);
            float before=target.getHealth()+target.getAbsorptionAmount();
            boolean witness=masteryTarget(target);
            var type=e.level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(DamageTypes.MOB_ATTACK);
            if(target.hurt(new DamageSource(type,this,owner),damage)){
                FormationCombatBudget.hit(owner,target.getUUID());
                if(live()&&e.valid()){
                    double actual=Math.max(0,before-target.getHealth()-target.getAbsorptionAmount());
                    PowerMasteryEvents.damage(owner,target,e.step(),e.lease(),actual,true);
                    JudgmentHall.colossusOutcome(owner,source,this,target,actual);
                    if(witness)source.confirmedHit(target.getUUID(),actual,e.level().getGameTime());
                }
            }
        }
        if(terrainPower>0&&live()&&e.valid()){
            double radius=switch(kind){case GROUND_SLAM->2.5;case TAIL_SWEEP->2;case CLAW->1.2;case BITE->.9;default->0;};
            Vec3 contact=kind==ColossusCombatController.Attack.GROUND_SLAM?position().add(0,-.02,0):candidates.getFirst().position();
            DestructionService.impact(owner,terrainId(ticket),contact,DestructionProfile.COLOSSUS,radius,terrainPower);
        }
    }
    private UUID terrainId(ColossusCombatController.Ticket ticket){
        return UUID.nameUUIDFromBytes((getUUID()+":"+ticket.attack+":"+ticket.strikeTick).getBytes(StandardCharsets.UTF_8));
    }
    /** Only naturally encountered actual attacking mobs contribute to the earned summon certificates. */
    private boolean masteryTarget(LivingEntity target){
        return hostile(target)&&target instanceof Mob mob&&(mob.getTarget()==owner||mob.getTarget()==this)
                &&!target.getPersistentData().contains("huntersgates_summoner")
                &&!target.getPersistentData().getBoolean("huntersgates_mastery_farm");
    }
    private void publish(String phase,long until,ColossusBeamGeometry.Beam beam){
        if(level().isClientSide)return;CompoundTag tag=new CompoundTag();tag.putString("phase",phase);tag.putLong("until",until);
        tag.putDouble("look_x",facing.x);tag.putDouble("look_y",facing.y);tag.putDouble("look_z",facing.z);
        if(beam!=null){
            tag.putDouble("mouth_x",beam.mouth().x());tag.putDouble("mouth_y",beam.mouth().y());tag.putDouble("mouth_z",beam.mouth().z());
            tag.putDouble("end_x",beam.end().x());tag.putDouble("end_y",beam.end().y());tag.putDouble("end_z",beam.end().z());
        }
        if(!tag.equals(entityData.get(FRAME)))entityData.set(FRAME,tag);
    }
    @Override protected boolean shouldDropLoot(){return false;}
    @Override public boolean shouldDropExperience(){return false;}
    @Override public void readAdditionalSaveData(CompoundTag data){super.readAdditionalSaveData(data);source=null;owner=null;}
}
