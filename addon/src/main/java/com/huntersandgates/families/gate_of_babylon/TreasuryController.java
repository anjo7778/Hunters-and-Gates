package com.huntersandgates.families.gate_of_babylon;

import com.huntersandgates.formation.*;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.*;
import com.huntersandgates.platform.extensions.*;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.progression.*;
import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import static com.huntersandgates.families.gate_of_babylon.TreasuryAllocation.Role.*;

/** One controller; an open aperture and its released weapon are the same finite channel. */
public final class TreasuryController extends LeasedFamilyController {
    private static final EntityDataAccessor<CompoundTag> FRAME=SynchedEntityData.defineId(TreasuryController.class,EntityDataSerializers.COMPOUND_TAG);
    public record Node(Vec3 aperture,Vec3 weapon,Vec3 direction,TreasuryAllocation.Role role,int pattern){}
    private TreasuryAllocation allocation;
    private FamilyExecution execution;
    private Vec3[] apertures,weapons,directions;
    private UUID[] targets;
    private int[] launched;
    private UUID protectedId;
    private int charge,hits,interceptions,volleys,commands;
    private boolean closed;
    private String mode="";
    private List<Node> visual=List.of();private CompoundTag cached;
    public TreasuryController(EntityType<? extends TreasuryController> type,Level level){super(type,level);}
    @Override protected void defineFamilyData(SynchedEntityData.Builder builder){builder.define(FRAME,new CompoundTag());}
    @Override protected boolean initialize(FamilyExecution value){
        execution=value;mode=value.step().text("mode","");charge=value.step().integer("charge_ticks",16);
        int count=value.step().integer("node_count",1);
        int maximum=switch(PowerProgression.effective(value.actor(),value.family())){case BEGINNER->6;case INTERMEDIATE->8;case ADVANCED->16;case EXPERT->24;case MASTER->32;case TRANSCENDENT->64;};
        if(count>maximum)return false;
        if(mode.equals("dominion"))count=Math.min(count,controls().maximumConstructs());
        int region=value.level().getEntitiesOfClass(TreasuryController.class,value.actor().getBoundingBox().inflate(64)).stream().mapToInt(TreasuryController::nodeCount).sum();
        if(region+count>256)return false;
        if(mode.equals("cover")){
            var ally=value.allies(6).stream().filter(a->a!=value.actor()).min(Comparator.comparingDouble(a->a.getHealth()/a.getMaxHealth())).orElse(null);
            if(ally==null)return false;protectedId=ally.getUUID();
        }
        allocation=new TreasuryAllocation(count,defensive());apertures=new Vec3[count];weapons=new Vec3[count];directions=new Vec3[count];targets=new UUID[count];launched=new int[count];
        setPos(value.actor().position().add(0,.4,0));
        for(int i=0;i<count;i++){
            apertures[i]=home(i);weapons[i]=apertures[i];directions[i]=PowerTargets.aim(value.actor());
            if(!clearNode(apertures[i])||PowerCombat.blockedEnd(value.level(),value.actor(),value.actor().getEyePosition(),apertures[i]).distanceToSqr(apertures[i])>.001)allocation.channels().get(i).retire();
        }
        if(allocation.active()==0)return false;
        if(mode.equals("dominion"))reserve();publish();return true;
    }
    private AutomationControls controls(){return PowerProgression.get(execution.actor()).map(p->p.controlsFor("gate_of_babylon")).orElse(AutomationControls.DEFAULT);}
    public String mode(){return level().isClientSide?entityData.get(FRAME).getString("mode"):mode;}
    public int nodeCount(){return allocation==null?nodes().size():allocation.channels().size();}
    public int hits(){return hits;}public int interceptions(){return interceptions;}public int volleys(){return volleys;}public int commands(){return commands;}
    private boolean live(){return !closed&&!isRemoved()&&leaseValid();}
    public boolean canRetask(){return live()&&allocation.channels().stream().anyMatch(TreasuryAllocation.Channel::aperture);}
    public boolean retask(){if(!canRetask())return false;int changed=allocation.retask();if(changed>0){commands++;publish();return true;}return false;}
    private boolean defensive(){return Set.of("shutter","cover","return","rampart").contains(mode);}
    private LivingEntity protectedActor(){
        if(protectedId!=null&&execution.level().getEntity(protectedId)instanceof LivingEntity ally&&ally.isAlive()&&execution.actor().distanceToSqr(ally)<=64
                &&PowerTargets.ally(execution.actor(),ally)&&PowerCombat.hasLoadedLineOfSight(execution.actor(),ally))return ally;
        return execution.actor();
    }
    private Vec3 home(int index){
        var actor=execution.actor();var aim=PowerTargets.aim(actor);var p=new FormationLayout.Point(aim.x,aim.y,aim.z);
        var shape=FormationLayout.Shape.valueOf(execution.step().text("formation","wall").toUpperCase(Locale.ROOT));
        var offset=FormationLayout.offset(shape,index,nodeCount(),execution.step().integer("columns",8),execution.step().number("spacing",1.1),p,0);
        return protectedActor().position().add(offset.x(),.9+offset.y(),offset.z());
    }
    private boolean clearNode(Vec3 point){return execution.loaded(new AABB(point.subtract(.16,.16,.16),point.add(.16,.16,.16)));}
    private void reserve(){
        var settings=controls();int count=allocation.active(),guards=settings.defense()?(settings.offense()?Math.max(1,count/3):count):0,assigned=0;
        for(var channel:allocation.channels())if(channel.aperture())channel.reserve(assigned++<guards);
    }
    @Override protected void serverTick(FamilyExecution value,int age){
        if(!live())return;
        setPos(value.actor().position().add(0,.4,0));if(mode.equals("dominion"))reserve();
        var enemies=value.hostiles(Math.min(value.step().number("range",24),mode.equals("dominion")?controls().range():32),16);
        boolean opening=age>=charge&&(age-charge)%30==0;
        if(mode.equals("procession"))opening=age>=charge&&age<charge+80&&(age-charge)%10==0;
        if(opening&&!defensive()&&(!mode.equals("dominion")||controls().offense())&&!enemies.isEmpty()){
            // Only an unobstructed channel in this opening's batch can justify native upkeep.
            var launchable=new ArrayList<Integer>();
            for(int i=0;i<nodeCount();i++){
                var channel=allocation.channels().get(i);if(channel.role()!=READY)continue;
                if(mode.equals("procession")&&i/8!=(age-charge)/10)continue;
                if(!clearNode(apertures[i])){channel.retire();continue;}
                launchable.add(i);
            }
            boolean paid=!launchable.isEmpty()&&(!mode.equals("dominion")||value.upkeep(controls()));
            if(!live())return;int released=0;
            if(paid)for(int i:launchable){
                var channel=allocation.channels().get(i);if(channel.role()!=READY)continue;
                if(mode.equals("dominion")&&!controls().offense())break;
                if(!clearNode(apertures[i])){channel.retire();continue;}
                if(!NativeHunterAccess.isValidTarget(value.actor(),enemies.get(i%enemies.size())))continue;
                channel.launch();targets[i]=enemies.get(i%enemies.size()).getUUID();launched[i]=age;released++;
            }
            if(released>0)volleys++;
        }
        for(int i=0;i<nodeCount();i++){
            var channel=allocation.channels().get(i);if(channel.role()==RETIRED)continue;
            if(channel.aperture()){
                Vec3 next=home(i);if(!clearNode(next)||PowerCombat.blockedEnd(value.level(),value.actor(),apertures[i],next).distanceToSqr(next)>.001){channel.retire();continue;}
                apertures[i]=next;weapons[i]=next;directions[i]=PowerTargets.aim(value.actor());continue;
            }
            if(channel.role()==PINNING){if(age-launched[i]>40){release(i);if(!live())return;channel.retire();}continue;}
            var entity=targets[i]==null?null:value.level().getEntity(targets[i]);
            if(channel.role()==FLIGHT&&(!(entity instanceof LivingEntity target)||!NativeHunterAccess.isValidTarget(value.actor(),target)||age-launched[i]>60)){
                if(mode.equals("dominion"))channel.recall();else channel.retire();continue;
            }
            Vec3 destination=channel.role()==RETURNING?home(i):entity.getBoundingBox().getCenter();
            Vec3 before=weapons[i];directions[i]=destination.subtract(before).normalize();
            Vec3 desired=before.add(directions[i].scale(Math.min(value.step().number("speed",1.2),before.distanceTo(destination))));
            Vec3 end=PowerCombat.blockedEnd(value.level(),value.actor(),before,desired);weapons[i]=end;
            if(end.distanceToSqr(desired)>.001||!clearNode(end)){channel.retire();continue;}
            if(channel.role()==RETURNING){if(end.distanceToSqr(destination)<.2)channel.returnHome();continue;}
            for(var target:enemies){
                var body=target.getBoundingBox().inflate(.25);if(!body.contains(end)&&body.clip(before,end).isEmpty())continue;
                boolean hit=value.hit(target,value.step().number("damage",0));
                if(hit)hits++;
                // Native damage/effect listeners may synchronously discard this exact source
                // while its actor/session lease remains valid. Never resume its allocation.
                if(!live())return;
                if(hit){
                    boolean pinned=mode.equals("net")&&value.control(target,"root",40);
                    if(!live()){PowerOperations.releaseControls(value.actor(),value.lease());return;}
                    if(pinned){channel.pin();targets[i]=target.getUUID();launched[i]=age;}
                    else if(mode.equals("dominion"))channel.recall();else channel.retire();
                }else if(mode.equals("dominion"))channel.recall();else channel.retire();
                break;
            }
        }
        if(age>=charge&&age%2==0)interceptProjectiles();
        if(!live())return;
        if(age%2==0)publish();if(allocation.active()==0)discard();
    }
    private boolean intercept(LivingEntity attacker,Vec3 location){
        if(!live()||controllerAge()<charge||!NativeHunterAccess.isValidTarget(execution.actor(),attacker)
                ||!PowerCombat.hasLoadedLineOfSight(execution.actor(),attacker)||!FormationCombatBudget.mayReact(execution.actor())
                ||mode.equals("dominion")&&!controls().defense())return false;
        int chosen=-1;double distance=Double.MAX_VALUE;
        for(int i=0;i<nodeCount();i++)if(allocation.channels().get(i).role()==SHUTTER&&apertures[i].distanceToSqr(location)<distance){chosen=i;distance=apertures[i].distanceToSqr(location);}
        if(chosen<0||!clearNode(location)||PowerCombat.blockedEnd(execution.level(),execution.actor(),apertures[chosen],location).distanceToSqr(location)>.01
                ||mode.equals("dominion")&&!execution.upkeep(controls()))return false;
        if(!live()||allocation.channels().get(chosen).role()!=SHUTTER||!NativeHunterAccess.isValidTarget(execution.actor(),attacker)
                ||mode.equals("dominion")&&!controls().defense())return false;
        FormationCombatBudget.react(execution.actor());interceptions++;
        var channel=allocation.channels().get(chosen);weapons[chosen]=location;
        if(mode.equals("return")){channel.launch();targets[chosen]=attacker.getUUID();launched[chosen]=controllerAge();}
        else channel.retire();
        // A real admitted hostile interception is the existing server-owned evidence producer.
        PowerMasteryEvents.defended(execution.actor(),attacker,sourceAbility(),MasteryEvidence.Kind.INTERCEPT,1);
        publish();return true;
    }
    private void interceptProjectiles(){
        var victim=protectedActor();
        for(var projectile:execution.level().getEntitiesOfClass(Projectile.class,victim.getBoundingBox().inflate(6),p->!p.isRemoved()).stream().limit(16).toList()){
            if(projectile instanceof ThrownTrident||projectile instanceof FishingHook||projectile instanceof ThrownEnderpearl
                    ||!(projectile.getOwner()instanceof LivingEntity attacker)||projectile.getDeltaMovement().lengthSqr()<.01
                    ||projectile.getDeltaMovement().dot(victim.getEyePosition().subtract(projectile.position()))<=0
                    ||victim.getBoundingBox().inflate(.4).clip(projectile.position(),projectile.position().add(projectile.getDeltaMovement().scale(5))).isEmpty())continue;
            if(intercept(attacker,projectile.position())){projectile.discard();break;}
        }
    }
    public static void incoming(LivingIncomingDamageEvent event){
        if(event.isCanceled()||!(event.getEntity().level()instanceof ServerLevel level)||event.getAmount()<=0||!Float.isFinite(event.getAmount())
                ||event.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)||!(event.getSource().getEntity()instanceof LivingEntity attacker))return;
        var victim=event.getEntity();var direct=event.getSource().getDirectEntity();if(!(direct instanceof Projectile)&&!(direct==attacker&&victim.distanceToSqr(attacker)<=16))return;
        for(var field:level.getEntitiesOfClass(TreasuryController.class,victim.getBoundingBox().inflate(12),c->c.live()).stream().limit(8).toList()){
            if(field.protectedActor()!=victim||!field.intercept(attacker,victim.getEyePosition()))continue;
            event.setAmount(Math.max(0,event.getAmount()-(float)field.execution.step().number("capacity",6)));if(event.getAmount()==0)event.setCanceled(true);break;
        }
    }
    private void release(int index){var id=targets[index];targets[index]=null;if(id!=null&&execution.level().getEntity(id)instanceof LivingEntity target)PowerOperations.releaseControl(execution.actor(),target,execution.lease());}
    @Override protected void cleanup(FamilyExecution value){closed=true;PowerOperations.releaseControls(value.actor(),value.lease());}
    private void publish(){
        if(closed||isRemoved())return;
        int[] data=new int[nodeCount()*11];for(int i=0;i<nodeCount();i++){
            int o=i*11;Vec3 a=apertures[i].subtract(position()),w=weapons[i].subtract(position()),d=directions[i];
            data[o]=(int)Math.round(a.x*4096);data[o+1]=(int)Math.round(a.y*4096);data[o+2]=(int)Math.round(a.z*4096);
            data[o+3]=(int)Math.round(w.x*4096);data[o+4]=(int)Math.round(w.y*4096);data[o+5]=(int)Math.round(w.z*4096);
            data[o+6]=(int)Math.round(d.x*32767);data[o+7]=(int)Math.round(d.y*32767);data[o+8]=(int)Math.round(d.z*32767);
            data[o+9]=allocation.channels().get(i).role().ordinal();data[o+10]=allocation.channels().get(i).pattern();
        }
        var frame=new CompoundTag();frame.putIntArray("nodes",data);frame.putString("mode",mode);frame.putInt("age",controllerAge());frame.putInt("charge",charge);entityData.set(FRAME,frame);
    }
    public List<Node> nodes(){
        var frame=entityData.get(FRAME);if(frame==cached)return visual;cached=frame;var data=frame.getIntArray("nodes");
        if(data.length>64*11||data.length%11!=0)return visual=List.of();var result=new ArrayList<Node>();
        for(int o=0;o<data.length;o+=11){
            if(data[o+9]<0||data[o+9]>=TreasuryAllocation.Role.values().length)return visual=List.of();
            result.add(new Node(position().add(data[o]/4096.,data[o+1]/4096.,data[o+2]/4096.),position().add(data[o+3]/4096.,data[o+4]/4096.,data[o+5]/4096.),
                    new Vec3(data[o+6]/32767.,data[o+7]/32767.,data[o+8]/32767.),TreasuryAllocation.Role.values()[data[o+9]],Math.floorMod(data[o+10],3)));
        }
        return visual=List.copyOf(result);
    }
}
