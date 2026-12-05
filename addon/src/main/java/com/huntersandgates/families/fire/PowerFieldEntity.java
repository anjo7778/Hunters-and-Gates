package com.huntersandgates.families.fire;

import com.huntersandgates.entity.*;

import com.huntersandgates.formation.*;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.*;
import com.huntersandgates.power.*;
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

/** A shared simulation for bounded elemental/control cells. It never edits blocks or loads chunks. */
public final class PowerFieldEntity extends Entity implements com.huntersandgates.platform.extensions.BoundedFamilyConstruct {
    public static final int EMBER=0,WARD=1,SPENT=2,STRIDE=7;
    private static final EntityDataAccessor<CompoundTag> FRAME=SynchedEntityData.defineId(PowerFieldEntity.class,EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<String> SOURCE=SynchedEntityData.defineId(PowerFieldEntity.class,EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> FAMILY=SynchedEntityData.defineId(PowerFieldEntity.class,EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> MODE=SynchedEntityData.defineId(PowerFieldEntity.class,EntityDataSerializers.STRING);
    public record Cell(Vec3 position,float radius,float height,int role,int age){}
    private UUID ownerId;private PowerEngine.StepLease lease;private PowerCatalog.Step spec;
    private final List<Vec3> centers=new ArrayList<>();private int[] roles,wardUntil;
    private int age,charge,duration,interceptions,pulses,recycled;private Vec3 forward;private double radius,height;
    private CompoundTag cached;private List<Cell> visual=List.of();
    private static final Map<LivingEntity,List<PowerFieldEntity>> DEFENSES=new WeakHashMap<>();
    public PowerFieldEntity(EntityType<? extends PowerFieldEntity> type,Level level){super(type,level);noPhysics=true;}
    public static boolean spawn(LivingEntity actor,String id,PowerCatalog.Step step){
        if(!(actor.level()instanceof ServerLevel level)||step.type()!=PowerCatalog.Operator.FIELD||!PowerCombat.canUseStep(actor,id,step)||PowerOperations.suppressed(actor))return false;
        var definition=PowerCombat.operationAbility(id);if(definition==null||!definition.family().equals("fire")||!PowerEvolution.canUse(actor,definition))return false;
        int count=step.integer("node_count",1);if(count<1||count>FieldLayout.MAXIMUM||count>FormationLayout.capacity(PowerProgression.effective(actor,definition.family()).ordinal()))return false;
        var nearby=level.getEntitiesOfClass(PowerFieldEntity.class,actor.getBoundingBox().inflate(128));
        if(nearby.stream().mapToInt(f->f.centers.size()).sum()+count>256||nearby.stream().anyMatch(f->f.ownedBy(actor)&&f.sourceAbility().equals(definition.id())))return false;
        var field=new PowerFieldEntity(PowerEntities.FIELD.get(),level);field.ownerId=actor.getUUID();field.lease=PowerEngine.lease(actor,id,step);if(field.lease==null)return false;
        field.spec=step;field.charge=step.integer("charge_ticks",12);field.duration=step.integer("duration_ticks",120);
        field.radius=step.number("radius",1.6);field.height=step.number("height",3);field.forward=PowerTargets.aim(actor).multiply(1,0,1).normalize();
        field.entityData.set(SOURCE,definition.id());field.entityData.set(FAMILY,definition.family());field.entityData.set(MODE,step.text("mode","pillar"));field.setPos(actor.position());
        if(field.mode().equals("primordial"))field.forward=field.forward.scale(-1);
        var pattern=FieldLayout.Pattern.valueOf(step.text("formation","pillar").toUpperCase(Locale.ROOT));var root=actor.position();
        if(pattern==FieldLayout.Pattern.PILLAR){var target=PowerTargets.aimed(actor,step.number("range",16));if(target==null)return false;root=target.position();}
        for(var offset:FieldLayout.offsets(pattern,count,new FieldLayout.Point(field.forward.x,0,field.forward.z))){
            var point=root.add(offset.x(),.08,offset.z());var body=new AABB(point.add(-.3,0,-.3),point.add(.3,Math.min(2,field.height),.3));
            if(PowerCombat.isLoadedAndUnobstructed(level,actor,body)&&PowerCombat.blockedEnd(level,actor,actor.getEyePosition(),point.add(0,.7,0)).distanceToSqr(point.add(0,.7,0))<.001)field.centers.add(point);
        }
        if(field.centers.isEmpty())return false;field.roles=new int[field.centers.size()];field.wardUntil=new int[field.centers.size()];
        Arrays.fill(field.roles,field.mode().equals("firebreak")?WARD:EMBER);Arrays.fill(field.wardUntil,field.charge+field.duration);field.publish();
        if(!level.addFreshEntity(field)){field.discard();return false;}PowerCombat.trackField(actor,field);
        var list=DEFENSES.computeIfAbsent(actor,k->new ArrayList<>());list.removeIf(Entity::isRemoved);list.add(field);
        FireResearchAccess.fieldCreated(actor,field,field.lease);return true;
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder){builder.define(FRAME,new CompoundTag());builder.define(SOURCE,"");builder.define(FAMILY,"fire");builder.define(MODE,"pillar");}
    public String sourceAbility(){return entityData.get(SOURCE);}
    public String family(){return entityData.get(FAMILY);}
    public String mode(){return entityData.get(MODE);}
    public boolean ownedBy(LivingEntity actor){return actor.getUUID().equals(ownerId);}
    public int interceptions(){return interceptions;}
    public int pulses(){return pulses;}
    public int recycled(){return recycled;}
    /** A research observer can authenticate only this exact original field/lease; it cannot alter geometry or payment. */
    public boolean researchSource(LivingEntity actor,PowerEngine.StepLease expected){
        return expected!=null&&lease==expected&&spec==expected.step()&&ownedBy(actor)&&level()==actor.level()
                &&level()instanceof ServerLevel level&&level.getEntity(getUUID())==this&&isAddedToLevel()
                &&sourceAbility().equals(expected.abilityId())&&!centers.isEmpty()&&valid(actor);
    }
    public List<Cell> cells(){
        var frame=entityData.get(FRAME);if(frame==cached)return visual;cached=frame;int[] packed=frame.getIntArray("cells");
        if(packed.length>FieldLayout.MAXIMUM*STRIDE||packed.length%STRIDE!=0)return visual=List.of();var result=new ArrayList<Cell>();
        for(int i=0;i<packed.length;i+=STRIDE)result.add(new Cell(position().add(packed[i]/4096.0,packed[i+1]/4096.0,packed[i+2]/4096.0),packed[i+3]/4096f,packed[i+4]/4096f,packed[i+5],packed[i+6]));return visual=List.copyOf(result);
    }
    private boolean valid(LivingEntity actor){return !isRemoved()&&lease!=null&&lease.valid(actor)&&!PowerOperations.suppressed(actor)&&actor.distanceToSqr(this)<=48*48;}
    @Override public void tick(){
        super.tick();if(!(level()instanceof ServerLevel level))return;age++;var owner=ownerId==null?null:level.getEntity(ownerId);
        if(!(owner instanceof LivingEntity actor)||!valid(actor)||age>charge+duration){discard();return;}
        for(int i=0;i<roles.length;i++)if(roles[i]==WARD&&age>=wardUntil[i])roles[i]=SPENT;
        if(age%2==0){if(age>=charge)intercept(level,actor);publish();}
        if(age>=charge&&(age-charge)%Math.max(10,spec.integer("pulse_ticks",20))==0){
            var targets=PowerTargets.hostiles(actor,Math.min(32,spec.number("range",16)),16);var exposed=new ArrayList<LivingEntity>();
            var controls=PowerPreferences.controls(actor,family()).orElse(AutomationControls.DEFAULT);
            if(mode().equals("primordial")&&controls.reposition())forward=PowerTargets.aim(actor).multiply(1,0,1).normalize().scale(-1);
            for(var target:targets){
                if(target.fireImmune()||target.isInWaterRainOrBubble()||target.isFullyFrozen()||mode().equals("primordial")&&!controls.offense())continue;
                if(mode().equals("primordial")&&FieldLayout.corridor(new FieldLayout.Point(target.getX()-getX(),0,target.getZ()-getZ()),new FieldLayout.Point(forward.x,0,forward.z),1.1))continue;
                for(int i=0;i<centers.size();i++)if(roles[i]==EMBER&&inside(target,centers.get(i),radius)&&PowerCombat.blockedEnd(level,actor,centers.get(i).add(0,1,0),target.getEyePosition()).distanceToSqr(target.getEyePosition())<.001){exposed.add(target);break;}
            }
            if(!exposed.isEmpty()&&(!mode().equals("primordial")||PowerSustain.spend(actor,lease,PowerPreferences.controls(actor,family()).orElse(AutomationControls.DEFAULT)))){
                pulses++;
                for(var target:exposed){
                    if(mode().equals("primordial")&&!PowerMarks.has(actor,target,"fire"))PowerMarks.kindle(actor,target,lease,100);
                    if(FormationCombatBudget.mayHit(actor,target.getUUID())&&FireResearchAccess.hit(actor,this,target,target,lease,
                            ()->PowerTargets.hit(actor,target,PowerEngine.damage(actor,spec.number("damage",5)),spec,lease))){
                        FormationCombatBudget.hit(actor,target.getUUID());
                        if(PowerMarks.has(actor,target,"fire"))for(var secondary:targets){
                            if(secondary==target||secondary.fireImmune()||secondary.isInWaterRainOrBubble()||secondary.distanceToSqr(target)>9
                                    ||!FormationCombatBudget.mayHit(actor,secondary.getUUID())||!PowerCombat.hasLoadedLineOfSight(target,secondary))continue;
                            if(FireResearchAccess.hit(actor,this,target,secondary,lease,()->PowerTargets.hit(actor,secondary,PowerEngine.damage(actor,2),spec,lease))){
                                FormationCombatBudget.hit(actor,secondary.getUUID());PowerMarks.consume(actor,target,"fire",secondary,lease);
                                PowerEffectEntity.spawn(actor,sourceAbility(),PowerEffectEntity.ARC,target.getEyePosition(),secondary.getEyePosition(),.12f,12);break;
                            }
                        }
                    }
                }
            }
        }
        if(Arrays.stream(roles).allMatch(r->r==SPENT))discard();
    }
    private boolean inside(LivingEntity target,Vec3 center,double reach){return Math.abs(target.getY()-center.y)<=height&&Math.pow(target.getX()-center.x,2)+Math.pow(target.getZ()-center.z,2)<=reach*reach;}
    private AABB ward(int i){return new AABB(centers.get(i).add(-radius,0,-radius),centers.get(i).add(radius,height,radius));}
    private boolean block(LivingEntity actor,LivingEntity attacker,Vec3 from,Vec3 to){
        if(age<charge||!valid(actor)||!NativeHunterAccess.isValidTarget(actor,attacker)||!PowerCombat.hasLoadedLineOfSight(actor,attacker)||!FormationCombatBudget.mayReact(actor))return false;
        if(mode().equals("primordial")&&!PowerPreferences.controls(actor,family()).orElse(AutomationControls.DEFAULT).defense())return false;
        for(int i=0;i<roles.length;i++)if(roles[i]==WARD&&(ward(i).contains(from)||ward(i).clip(from,to).isPresent())){
            roles[i]=SPENT;interceptions++;FormationCombatBudget.react(actor);publish();
            PowerMasteryEvents.defended(actor,attacker,sourceAbility(),MasteryEvidence.Kind.INTERCEPT,1);return true;
        }
        return false;
    }
    private void intercept(ServerLevel level,LivingEntity actor){
        for(var projectile:level.getEntitiesOfClass(Projectile.class,getBoundingBox().inflate(16),p->!p.isRemoved()&&!(p instanceof ThrownTrident)&&!(p instanceof FishingHook)&&!(p instanceof ThrownEnderpearl)).stream().limit(16).toList()){
            if(!(projectile.getOwner()instanceof LivingEntity attacker)||projectile.getDeltaMovement().lengthSqr()<.01
                    ||actor.getBoundingBox().inflate(.5).clip(projectile.position(),projectile.position().add(projectile.getDeltaMovement().scale(6))).isEmpty())continue;
            if(block(actor,attacker,projectile.position(),projectile.position().add(projectile.getDeltaMovement().scale(6)))){projectile.discard();break;}
        }
    }
    public static boolean action(LivingEntity actor,String id,PowerCatalog.Step spec){
        var lease=PowerEngine.lease(actor,id,spec);if(lease==null||spec.type()!=PowerCatalog.Operator.FIELD_ACTION||!(actor.level()instanceof ServerLevel level))return false;
        if(spec.text("mode","").equals("kindle")){
            var target=PowerTargets.aimed(actor,spec.number("range",14));if(target==null||target.isInWaterRainOrBubble()||!PowerMarks.kindle(actor,target,lease,spec.integer("duration_ticks",120)))return false;
            PowerEffectEntity.spawn(actor,lease.abilityId(),PowerEffectEntity.SIGIL,target.position(),target.getEyePosition(),.8f,30);return true;
        }
        if(!spec.text("mode","").equals("warmth_transfer"))return false;
        var ally=PowerTargets.allies(actor,6).stream().filter(a->a.getHealth()<a.getMaxHealth()).min(Comparator.comparingDouble(a->a.getHealth()/Math.max(1,a.getMaxHealth()))).orElse(null);if(ally==null)return false;
        for(var field:level.getEntitiesOfClass(PowerFieldEntity.class,actor.getBoundingBox().inflate(16),f->f.ownedBy(actor)&&f.family().equals("fire")&&f.valid(actor))){
            for(int i=0;i<field.roles.length;i++)if(field.roles[i]==EMBER&&field.age>=field.charge){
                if(field.mode().equals("primordial")){field.roles[i]=WARD;field.wardUntil[i]=Math.min(field.charge+field.duration,field.age+80);field.recycled++;}
                else field.roles[i]=SPENT;
                float before=ally.getHealth();ally.heal((float)Math.min(4,spec.number("heal",3)));PowerMasteryEvents.healed(actor,ally,lease.abilityId(),ally.getHealth()-before);
                PowerEffectEntity.spawn(actor,lease.abilityId(),PowerEffectEntity.TETHER,field.centers.get(i).add(0,1,0),ally.getEyePosition(),.12f,20);field.publish();return true;
            }
        }
        return false;
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)public static void incoming(LivingIncomingDamageEvent event){
        if(event.isCanceled()||event.getEntity().level().isClientSide||!Float.isFinite(event.getAmount())||event.getAmount()<=0
                ||event.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)||!(event.getSource().getEntity()instanceof LivingEntity attacker))return;
        var actor=event.getEntity();var direct=event.getSource().getDirectEntity();if(!(direct instanceof Projectile)&&!(direct==attacker&&actor.distanceToSqr(attacker)<=16))return;
        var fields=DEFENSES.get(actor);if(fields==null)return;fields.removeIf(Entity::isRemoved);
        for(var field:List.copyOf(fields))if(field.block(actor,attacker,attacker.getEyePosition(),actor.getEyePosition())){
            event.setAmount(Math.max(0,event.getAmount()-(float)field.spec.number("capacity",8)));if(event.getAmount()<=0)event.setCanceled(true);break;
        }
        if(fields.isEmpty())DEFENSES.remove(actor);
    }
    private void publish(){
        int[] packed=new int[centers.size()*STRIDE];for(int i=0;i<centers.size();i++){var p=centers.get(i).subtract(position());int o=i*STRIDE;
            packed[o]=(int)Math.round(p.x*4096);packed[o+1]=(int)Math.round(p.y*4096);packed[o+2]=(int)Math.round(p.z*4096);packed[o+3]=(int)Math.round(radius*4096);packed[o+4]=(int)Math.round(height*4096);
            packed[o+5]=roles[i]==EMBER&&mode().equals("primordial")&&FieldLayout.corridor(new FieldLayout.Point(p.x,0,p.z),new FieldLayout.Point(forward.x,0,forward.z),1.1)?3:roles[i];packed[o+6]=age-charge;}
        var frame=new CompoundTag();frame.putIntArray("cells",packed);entityData.set(FRAME,frame);
    }
    public static void clear(LivingEntity actor){DEFENSES.remove(actor);PowerMarks.clear(actor);FireResearchAccess.clear(actor);}
    @SubscribeEvent public static void serverTick(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event){if(event.getServer().getTickCount()%20==0){PowerMarks.sweep();FireResearchAccess.sweep(event.getServer());}}
    @SubscribeEvent public static void stopped(net.neoforged.neoforge.event.server.ServerStoppedEvent event){DEFENSES.clear();PowerMarks.clearAll();FireResearchAccess.stopped(event.getServer());}
    @Override public void remove(RemovalReason reason){FireResearchAccess.removed(this);if(level()instanceof ServerLevel level&&ownerId!=null&&level.getEntity(ownerId)instanceof LivingEntity owner)PowerMarks.release(owner,lease);super.remove(reason);}
    @Override public AABB getBoundingBoxForCulling(){return getBoundingBox().inflate(32);}
    @Override public boolean shouldRenderAtSqrDistance(double distance){return distance<96*96;}
    @Override protected void readAdditionalSaveData(CompoundTag tag){ownerId=null;}
    @Override protected void addAdditionalSaveData(CompoundTag tag){}
}
