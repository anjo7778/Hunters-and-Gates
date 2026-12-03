package com.huntersandgates.families.spirit_arsenal;

import com.huntersandgates.entity.*;

import com.huntersandgates.formation.FormationCombatBudget;
import com.huntersandgates.formation.FormationLayout;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.*;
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
import net.neoforged.bus.api.*;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/** One server entity conserves a finite allocation of projected weapons between useful roles.
 * Blades have no inventories, item passives, mining behavior, entity AI or independent ticks. */
public final class PowerArmamentEntity extends Entity implements com.huntersandgates.platform.extensions.BoundedFamilyConstruct {
    public static final int READY=0,FLYING=1,RETURNING=2,PINNED=3,SPENT=4,GUARD=5,STRIDE=8;
    private static final EntityDataAccessor<CompoundTag> FRAME=SynchedEntityData.defineId(PowerArmamentEntity.class,EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<String> SOURCE=SynchedEntityData.defineId(PowerArmamentEntity.class,EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> FAMILY=SynchedEntityData.defineId(PowerArmamentEntity.class,EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> MODE=SynchedEntityData.defineId(PowerArmamentEntity.class,EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Optional<UUID>> VISUAL_OWNER=SynchedEntityData.defineId(PowerArmamentEntity.class,EntityDataSerializers.OPTIONAL_UUID);
    public record Blade(Vec3 position,Vec3 direction,int role,int variant){}
    private static final class Slot {
        final int layoutIndex;Vec3 position,direction=new Vec3(0,0,1);int role=READY,changed;UUID target;boolean counterAttack;
        Slot(int index,Vec3 position){this.layoutIndex=index;this.position=position;}
    }
    private UUID ownerId,escortId;private PowerEngine.StepLease lease;private PowerCatalog.Step spec;
    private final List<Slot> slots=new ArrayList<>();private int layoutCount,age,charge,duration,hits,interceptions,recalls,volleys;private boolean recalled,closed;
    private CompoundTag cached;private List<Blade> visual=List.of(),previousVisual=List.of();private int frameAt;
    public PowerArmamentEntity(EntityType<? extends PowerArmamentEntity> type,Level level){super(type,level);noPhysics=true;}
    public static boolean activate(LivingEntity actor,String id,PowerCatalog.Step spec){
        if(!(actor.level()instanceof ServerLevel level)||spec.type()!=PowerCatalog.Operator.FORMATION
                ||!PowerCombat.canUseStep(actor,id,spec)||PowerOperations.suppressed(actor))return false;
        var ability=PowerCombat.operationAbility(id);
        if(ability==null||!ability.family().equals("spirit_arsenal")||!PowerEvolution.canUse(actor,ability))return false;
        if(spec.text("behavior","").equals("arsenal_recall")){
            boolean changed=false;
            for(var formation:level.getEntitiesOfClass(PowerArmamentEntity.class,actor.getBoundingBox().inflate(64),f->f.ownedBy(actor)&&f.valid(actor))){
                var origin=formation.slots.stream().filter(s->s.role!=SPENT).map(s->s.position).findFirst().orElse(actor.getEyePosition());
                if(formation.recall(actor)){
                    if(!changed&&formation.valid(actor))PowerEffectEntity.spawn(actor,ability.id(),PowerEffectEntity.ARC,origin,actor.getEyePosition(),.1f,24);
                    changed=true;
                }
            }
            return changed;
        }
        if(!spec.text("behavior","").equals("armament"))return false;
        int count=spec.integer("node_count",1);
        if(spec.text("mode","").equals("dominion"))count=Math.min(count,PowerPreferences.controls(actor,"spirit_arsenal").orElse(AutomationControls.DEFAULT).maximumConstructs());
        if(count<1||count>64||count>FormationLayout.capacity(PowerProgression.effective(actor,"spirit_arsenal").ordinal()))return false;
        var formations=level.getEntitiesOfClass(PowerArmamentEntity.class,actor.getBoundingBox().inflate(128));
        if(formations.stream().mapToInt(f->f.slots.size()).sum()+count>384||formations.stream().anyMatch(f->f.ownedBy(actor)&&f.sourceAbility().equals(ability.id())))return false;
        var field=new PowerArmamentEntity(PowerEntities.ARMAMENT.get(),level);field.ownerId=actor.getUUID();field.spec=spec;field.lease=PowerEngine.lease(actor,id,spec);
        if(field.lease==null)return false;
        field.lease=field.lease.narrow(actor,()->!field.closed&&!field.isRemoved());if(field.lease==null)return false;
        field.entityData.set(SOURCE,ability.id());field.entityData.set(FAMILY,ability.family());field.entityData.set(MODE,spec.text("mode","volley"));
        field.entityData.set(VISUAL_OWNER,Optional.of(actor.getUUID()));
        field.layoutCount=count;field.charge=spec.integer("charge_ticks",16);field.duration=spec.integer("duration_ticks",120);field.setPos(actor.position());
        if(field.mode().equals("escort")){
            var ally=PowerTargets.allies(actor,6).stream().filter(a->a!=actor).min(Comparator.comparingDouble(a->a.getHealth()/Math.max(1,a.getMaxHealth()))).orElse(actor);
            field.escortId=ally.getUUID();
        }
        for(int i=0;i<count;i++){
            Vec3 point=field.home(actor,i,0);var body=new AABB(point.subtract(.2,.2,.2),point.add(.2,.2,.2));
            if(!PowerCombat.isLoadedAndUnobstructed(level,actor,body)
                    ||PowerCombat.blockedEnd(level,actor,actor.getEyePosition(),point).distanceToSqr(point)>.001)continue;
            var slot=new Slot(i,point);if(field.defensive())slot.role=GUARD;field.slots.add(slot);
        }
        if(field.slots.isEmpty())return false;field.publish();
        if(!level.addFreshEntity(field)||!field.valid(actor)){field.discard();return false;}PowerCombat.trackArmament(actor,field);return true;
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder){builder.define(FRAME,new CompoundTag());builder.define(SOURCE,"");builder.define(FAMILY,"spirit_arsenal");builder.define(MODE,"");builder.define(VISUAL_OWNER,Optional.empty());}
    public String sourceAbility(){return entityData.get(SOURCE);}public String family(){return entityData.get(FAMILY);}public String mode(){return entityData.get(MODE);}
    public boolean ownedBy(LivingEntity actor){return actor!=null&&actor.getUUID().equals(ownerId);}
    /** Presentation association only; server authorization uses the canonical private lease. */
    public Optional<UUID> visualOwner(){return entityData.get(VISUAL_OWNER);}
    public int nodeCount(){return slots.size();}public int hits(){return hits;}public int interceptions(){return interceptions;}public int recalls(){return recalls;}public int volleys(){return volleys;}
    public int visualAge(){return entityData.get(FRAME).getInt("age");}public int chargeTicks(){return entityData.get(FRAME).getInt("charge");}
    public boolean autonomous(){return mode().equals("dominion");}
    private boolean defensive(){return Set.of("guard","parry","escort","citadel").contains(mode());}
    public List<Blade> blades(){
        var frame=entityData.get(FRAME);if(frame==cached)return visual;cached=frame;previousVisual=visual;frameAt=tickCount;int[] packed=frame.getIntArray("blades");
        if(packed.length>64*STRIDE||packed.length%STRIDE!=0)return visual=List.of();var result=new ArrayList<Blade>();
        for(int i=0;i<packed.length;i+=STRIDE)result.add(new Blade(position().add(packed[i]/4096.,packed[i+1]/4096.,packed[i+2]/4096.),
                new Vec3(packed[i+3]/32767.,packed[i+4]/32767.,packed[i+5]/32767.).normalize(),packed[i+6],packed[i+7]));
        return visual=List.copyOf(result);
    }
    public Blade previousBlade(int index){return index<previousVisual.size()?previousVisual.get(index):visual.get(index);}
    public float interpolation(float partial){return Math.max(0,Math.min(1,(tickCount-frameAt+partial)/2f));}
    private boolean valid(LivingEntity actor){return !closed&&!isRemoved()&&lease!=null&&lease.valid(actor)&&!PowerOperations.suppressed(actor)&&actor.distanceToSqr(this)<=64*64;}
    private LivingEntity protectedActor(LivingEntity actor){
        if(escortId!=null&&level()instanceof ServerLevel level&&level.getEntity(escortId)instanceof LivingEntity ally
                &&ally.isAlive()&&actor.distanceToSqr(ally)<=64&&PowerTargets.ally(actor,ally)&&PowerCombat.hasLoadedLineOfSight(actor,ally))return ally;
        return actor;
    }
    private Vec3 home(LivingEntity actor,int index,double animationAge){
        LivingEntity center=protectedActor(actor);var aim=PowerTargets.aim(actor);var point=new FormationLayout.Point(aim.x,aim.y,aim.z);
        var shape=FormationLayout.Shape.valueOf(spec.text("formation","orbit").toUpperCase(Locale.ROOT));
        var offset=FormationLayout.offset(shape,index,layoutCount,spec.integer("columns",8),spec.number("spacing",1.1),point,animationAge);
        double scale=recalled?.35:1;
        return center.position().add(offset.x()*scale,.8+offset.y()*scale,offset.z()*scale);
    }
    private AutomationControls controls(LivingEntity actor){return PowerPreferences.controls(actor,family()).orElse(AutomationControls.DEFAULT);}
    @Override public void tick(){
        if(closed||isRemoved())return;super.tick();if(!(level()instanceof ServerLevel level))return;age++;
        var owner=ownerId==null?null:level.getEntity(ownerId);if(!(owner instanceof LivingEntity actor)||!valid(actor)||age>charge+duration){discard();return;}
        var preferences=controls(actor);
        if(autonomous()&&slots.size()>preferences.maximumConstructs()){
            for(int i=preferences.maximumConstructs();i<slots.size();i++){
                var slot=slots.get(i);if(slot.role==PINNED&&slot.target!=null&&level.getEntity(slot.target)instanceof LivingEntity pinned)PowerOperations.releaseControl(actor,pinned,lease);
                if(!valid(actor))return;slot.role=SPENT;slot.target=null;
            }
        }
        if(autonomous()){
            int remaining=(int)slots.stream().filter(s->s.role!=SPENT).count();
            int guards=preferences.defense()?(preferences.offense()&&!recalled?Math.max(1,remaining/4):remaining):0,assigned=0;
            for(var slot:slots){
                if(slot.role==FLYING&&(!preferences.offense()&&!slot.counterAttack||slot.counterAttack&&!preferences.counters())){slot.role=RETURNING;slot.target=null;}
                if(slot.role==READY||slot.role==GUARD){slot.role=assigned++<guards?GUARD:READY;}
            }
        }
        if(age>=charge&&age%2==0){interceptProjectiles(level,actor);if(!valid(actor))return;}
        if(age>=charge&&(age-charge)%30==0){
            var targets=PowerTargets.hostiles(actor,Math.min(spec.number("range",24),autonomous()?preferences.range():32),16);
            if(!recalled&&!defensive()&&(!autonomous()||preferences.offense())&&!targets.isEmpty()){
                boolean available=slots.stream().anyMatch(s->s.role==READY);
                boolean paid=available&&(!autonomous()||PowerSustain.spend(actor,lease,preferences));if(!valid(actor))return;int launched=0;
                if(paid)for(int i=0;i<slots.size();i++){
                    var slot=slots.get(i);if(slot.role!=READY)continue;
                    var target=targets.get(i%targets.size());slot.role=FLYING;slot.counterAttack=false;slot.target=target.getUUID();slot.changed=age;launched++;
                }
                if(launched>0)volleys++;
            }
        }
        var nearby=age>=charge?PowerTargets.hostiles(actor,32,16):List.<LivingEntity>of();
        for(int i=0;i<slots.size();i++){
            // Full native validation occurs at entry and after callbacks;
            // pure node iteration only needs the immediate source-removal check.
            if(closed||isRemoved())return;var slot=slots.get(i);if(slot.role==SPENT)continue;
            if(slot.role==READY||slot.role==GUARD){
                var destination=home(actor,slot.layoutIndex,preferences.reposition()?age:0);
                slot.position=PowerCombat.blockedEnd(level,actor,slot.position,destination);slot.direction=PowerTargets.aim(actor);continue;
            }
            if(slot.role==PINNED){
                var target=slot.target==null?null:level.getEntity(slot.target);
                if(!(target instanceof LivingEntity living)||!living.isAlive()||age-slot.changed>=40){
                    if(target instanceof LivingEntity pinnedTarget)PowerOperations.releaseControl(actor,pinnedTarget,lease);
                    if(!valid(actor))return;slot.role=autonomous()?RETURNING:SPENT;slot.target=null;
                }
                else slot.position=living.position().add(0,.7,0);
                continue;
            }
            Vec3 destination;
            if(slot.role==RETURNING)destination=home(actor,slot.layoutIndex,preferences.reposition()?age:0);
            else{
                var target=slot.target==null?null:level.getEntity(slot.target);
                if(!(target instanceof LivingEntity living)||!NativeHunterAccess.isValidTarget(actor,living)
                        ||!PowerCombat.hasLoadedLineOfSight(actor,living)||age-slot.changed>55){slot.role=autonomous()?RETURNING:SPENT;continue;}
                destination=living.getBoundingBox().getCenter();
            }
            Vec3 before=slot.position;slot.direction=destination.subtract(before).normalize();
            Vec3 desired=before.add(slot.direction.scale(Math.min(1.5,Math.min(spec.number("speed",1.2),before.distanceTo(destination)))));
            Vec3 end=PowerCombat.blockedEnd(level,actor,before,desired);slot.position=end;
            if(end.distanceToSqr(desired)>.001){slot.role=autonomous()?RETURNING:SPENT;slot.target=null;continue;}
            if(slot.role==RETURNING){if(end.distanceToSqr(destination)<.25){slot.role=autonomous()?READY:GUARD;slot.target=null;}continue;}
            for(var target:nearby){
                if(target.getBoundingBox().inflate(.25).clip(before,end).isEmpty()&&!target.getBoundingBox().inflate(.25).contains(end))continue;
                boolean admitted=FormationCombatBudget.mayHit(actor,target.getUUID())&&PowerTargets.hit(actor,target,PowerEngine.damage(actor,spec.number("damage",6)),spec,lease);
                if(admitted){FormationCombatBudget.hit(actor,target.getUUID());hits++;}
                // Native damage may synchronously discard this exact source.
                // Preserve the admitted hit, but never resume pinning or slots.
                if(!valid(actor))return;
                if(admitted){
                    if(mode().equals("pinning")){
                        slot.role=PINNED;slot.changed=age;slot.target=target.getUUID();PowerOperations.applyControl(actor,target,"root",40,lease);
                        if(!valid(actor)){PowerOperations.releaseControls(actor,lease);return;}
                    }else slot.role=autonomous()?RETURNING:SPENT;
                }else slot.role=autonomous()?RETURNING:SPENT;
                break;
            }
        }
        if(age%2==0)publish();if(slots.stream().allMatch(s->s.role==SPENT))discard();
    }
    private boolean recall(LivingEntity actor){
        if(!valid(actor)||recalled)return false;boolean changed=false;
        for(var slot:slots)if(slot.role==FLYING||slot.role==PINNED||slot.role==READY||slot.role==GUARD){slot.role=RETURNING;slot.target=null;changed=true;}
        if(changed){recalls++;recalled=true;escortId=null;PowerOperations.releaseControls(actor,lease);if(valid(actor))publish();}return changed;
    }
    private boolean reaction(LivingEntity actor,LivingEntity attacker,Vec3 intercept){
        if(age<charge||!valid(actor)||!NativeHunterAccess.isValidTarget(actor,attacker)||!PowerCombat.hasLoadedLineOfSight(actor,attacker)
                ||!FormationCombatBudget.mayReact(actor)||autonomous()&&!controls(actor).defense())return false;
        var slot=slots.stream().filter(s->s.role==GUARD).min(Comparator.comparingDouble(s->s.position.distanceToSqr(intercept))).orElse(null);
        if(slot==null)return false;
        var destination=PowerCombat.blockedEnd((ServerLevel)level(),actor,slot.position,intercept);
        if(destination.distanceToSqr(intercept)>.25||autonomous()&&!PowerSustain.spend(actor,lease,controls(actor)))return false;
        if(!valid(actor)||slot.role!=GUARD||!NativeHunterAccess.isValidTarget(actor,attacker))return false;
        slot.position=destination;
        slot.role=SPENT;interceptions++;FormationCombatBudget.react(actor);
        PowerMasteryEvents.defended(actor,attacker,sourceAbility(),MasteryEvidence.Kind.INTERCEPT,1);
        if(!valid(actor))return true;
        if(mode().equals("parry")||autonomous()&&controls(actor).counters()){
            var counter=slots.stream().filter(s->s.role==GUARD||s.role==READY).findFirst().orElse(null);
            if(counter!=null){counter.role=FLYING;counter.counterAttack=true;counter.target=attacker.getUUID();counter.changed=age;}
        }
        publish();return true;
    }
    private void interceptProjectiles(ServerLevel level,LivingEntity actor){
        var protectedActor=protectedActor(actor);
        for(var projectile:level.getEntitiesOfClass(Projectile.class,protectedActor.getBoundingBox().inflate(8),p->!p.isRemoved()
                &&!(p instanceof ThrownTrident)&&!(p instanceof FishingHook)&&!(p instanceof ThrownEnderpearl)).stream().limit(16).toList()){
            if(!valid(actor))return;
            if(!(projectile.getOwner()instanceof LivingEntity attacker)||projectile.getDeltaMovement().lengthSqr()<.01
                    ||projectile.getDeltaMovement().dot(protectedActor.getEyePosition().subtract(projectile.position()))<=0
                    ||protectedActor.getBoundingBox().inflate(.5).clip(projectile.position(),projectile.position().add(projectile.getDeltaMovement().scale(5))).isEmpty())continue;
            if(reaction(actor,attacker,projectile.position())){projectile.discard();break;}
        }
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)public static void incoming(LivingIncomingDamageEvent event){
        if(event.isCanceled()||!(event.getEntity().level()instanceof ServerLevel level)||event.getAmount()<=0||!Float.isFinite(event.getAmount())
                ||event.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)||!(event.getSource().getEntity()instanceof LivingEntity attacker))return;
        var victim=event.getEntity();var direct=event.getSource().getDirectEntity();if(!(direct instanceof Projectile)&&!(direct==attacker&&victim.distanceToSqr(attacker)<=16))return;
        for(var formation:level.getEntitiesOfClass(PowerArmamentEntity.class,victim.getBoundingBox().inflate(12),f->!f.isRemoved()).stream().limit(8).toList()){
            var owner=formation.ownerId==null?null:level.getEntity(formation.ownerId);
            if(!(owner instanceof LivingEntity actor)||formation.protectedActor(actor)!=victim||!formation.reaction(actor,attacker,attacker.getEyePosition()))continue;
            event.setAmount(Math.max(0,event.getAmount()-(float)formation.spec.number("capacity",8)));if(event.getAmount()<=0)event.setCanceled(true);break;
        }
    }
    private void publish(){
        if(closed||isRemoved())return;int[] packed=new int[slots.size()*STRIDE];for(int i=0;i<slots.size();i++){
            var slot=slots.get(i);var point=slot.position.subtract(position());int o=i*STRIDE;
            packed[o]=(int)Math.round(point.x*4096);packed[o+1]=(int)Math.round(point.y*4096);packed[o+2]=(int)Math.round(point.z*4096);
            packed[o+3]=(int)Math.round(slot.direction.x*32767);packed[o+4]=(int)Math.round(slot.direction.y*32767);packed[o+5]=(int)Math.round(slot.direction.z*32767);packed[o+6]=slot.role;packed[o+7]=i%3;
        }var frame=new CompoundTag();frame.putIntArray("blades",packed);frame.putInt("age",age);frame.putInt("charge",charge);entityData.set(FRAME,frame);
    }
    @Override public void remove(RemovalReason reason){
        if(closed){if(isAddedToLevel())super.remove(reason);return;}closed=true;
        try{if(level()instanceof ServerLevel level&&ownerId!=null&&level.getEntity(ownerId)instanceof LivingEntity actor)PowerOperations.releaseControls(actor,lease);}
        finally{super.remove(reason);}
    }
    @Override public AABB getBoundingBoxForCulling(){return getBoundingBox().inflate(64);}
    @Override public boolean shouldRenderAtSqrDistance(double distance){return distance<128*128;}
    @Override protected void readAdditionalSaveData(CompoundTag tag){ownerId=null;}
    @Override protected void addAdditionalSaveData(CompoundTag tag){}
}
