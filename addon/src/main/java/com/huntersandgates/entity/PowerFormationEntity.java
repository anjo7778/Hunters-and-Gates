package com.huntersandgates.entity;

import com.huntersandgates.appearance.AppearanceProfiles;
import com.huntersandgates.appearance.SansAppearance;
import com.huntersandgates.formation.FormationLayout;
import com.huntersandgates.formation.FormationLayout.*;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.*;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.PowerProgression;
import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

/** One authoritative simulation for up to 64 independently presented blasters. No node entities tick. */
public final class PowerFormationEntity extends Entity {
    public static final int MAX_NODES=64,REGION_NODE_BUDGET=384,STRIDE=8;
    private static final EntityDataAccessor<CompoundTag> FRAME=SynchedEntityData.defineId(PowerFormationEntity.class,EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<String> SOURCE=SynchedEntityData.defineId(PowerFormationEntity.class,EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> FAMILY=SynchedEntityData.defineId(PowerFormationEntity.class,EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> APPEARANCE=SynchedEntityData.defineId(PowerFormationEntity.class,EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> CHARGE=SynchedEntityData.defineId(PowerFormationEntity.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Optional<UUID>> VISUAL_OWNER=SynchedEntityData.defineId(PowerFormationEntity.class,EntityDataSerializers.OPTIONAL_UUID);
    public record Node(Vec3 position,Vec3 direction,float length,int age) {public boolean enabled(){return age>=0;}}
    private UUID ownerId,session;
    private PowerCatalog.Step spec;
    private PowerEngine.StepLease lease;
    private int count,columns,charge,duration,gap,age;
    private Shape shape;
    private Mode mode;
    private Vec3 anchor,initialAim,aimPoint;
    private float damage;
    private double spacing,range;
    private List<LivingEntity> targets=List.of();
    private final Map<UUID,Integer> damagedAt=new HashMap<>();
    private CompoundTag cachedFrame;
    private List<Node> cachedNodes=List.of();
    private boolean firedSound;
    private static final Map<LivingEntity,String> REJECTIONS=new WeakHashMap<>();
    public static String lastRejection(LivingEntity actor){return REJECTIONS.getOrDefault(actor,"");}
    private static boolean reject(LivingEntity actor,String reason){REJECTIONS.put(actor,reason);return false;}
    public PowerFormationEntity(EntityType<? extends PowerFormationEntity> type,Level level){super(type,level);noPhysics=true;}
    public static boolean spawn(LivingEntity actor,String abilityId,PowerCatalog.Step step){
        if(!(actor.level() instanceof ServerLevel level)||!level.getServer().isSameThread())return false;
        REJECTIONS.remove(actor);
        var ability=PowerCombat.operationAbility(abilityId);
        if(ability==null||!PowerCombat.canUseStep(actor,abilityId,step)||PowerOperations.suppressed(actor)
                ||!PowerEvolution.canUse(actor,ability)||!PowerProgression.owns(actor,ability.family()))return reject(actor,"ability admission");
        int requested=step.integer("node_count",1);
        var nearby=level.getEntitiesOfClass(PowerFormationEntity.class,actor.getBoundingBox().inflate(128),e->!e.isRemoved());
        int allocated=nearby.stream().filter(e->e.ownedBy(actor)).mapToInt(PowerFormationEntity::nodeCount).sum()
                +(int)level.getEntitiesOfClass(PowerConstructEntity.class,actor.getBoundingBox().inflate(96),e->e.ownedBy(actor)&&e.kind()==PowerConstructEntity.BLASTER).size();
        if(requested<1||requested>MAX_NODES||allocated+requested>FormationLayout.capacity(PowerProgression.effective(actor,ability.family()).ordinal())
                ||nearby.stream().mapToInt(PowerFormationEntity::nodeCount).sum()+requested>REGION_NODE_BUDGET)return reject(actor,"node allocation: requested="+requested+", allocated="+allocated+", mastery="+PowerProgression.effective(actor,ability.family()));
        Vec3 aim=PowerTargets.aim(actor);if(aim.lengthSqr()<.5)return reject(actor,"no aim");
        var entity=new PowerFormationEntity(PowerEntities.FORMATION.get(),level);
        entity.ownerId=actor.getUUID();entity.session=PowerCombat.castSession(actor);entity.spec=step;
        entity.lease=PowerEngine.lease(actor,abilityId,step);if(entity.lease==null)return reject(actor,"no canonical step lease");
        entity.count=requested;entity.columns=step.integer("columns",6);entity.spacing=step.number("spacing",1.25);
        entity.shape=Shape.valueOf(step.text("formation","wall").toUpperCase(Locale.ROOT));
        entity.mode=Mode.valueOf(step.text("mode","parallel").toUpperCase(Locale.ROOT));
        entity.charge=step.integer("charge_ticks",30);entity.duration=step.integer("duration_ticks",20);entity.gap=step.integer("firing_gap",2);
        entity.range=step.number("range",32);entity.damage=PowerEngine.damage(actor,step.number("damage",12));
        entity.initialAim=aim;entity.anchor=actor.getEyePosition().add(0,.4,0);entity.aimPoint=entity.anchor.add(aim.scale(entity.range));
        var target=PowerTargets.aimed(actor,entity.range);if(target!=null)entity.aimPoint=target.getEyePosition();
        entity.setPos(entity.anchor);entity.entityData.set(SOURCE,ability.id());entity.entityData.set(FAMILY,ability.family());
        entity.entityData.set(CHARGE,entity.charge);entity.entityData.set(APPEARANCE,AppearanceProfiles.snapshotForCast(actor).encode());
        if(actor instanceof net.minecraft.server.level.ServerPlayer)entity.entityData.set(VISUAL_OWNER,Optional.of(actor.getUUID()));
        entity.simulate(level,actor,false);
        if(entity.visualNodes().stream().noneMatch(Node::enabled)){entity.discard();return reject(actor,"no loaded, unobstructed skull origin");}
        if(!level.addFreshEntity(entity)){entity.discard();return reject(actor,"world allocation canceled");}
        PowerCombat.trackFormation(actor,entity);
        level.playSound(null,entity.blockPosition(),PowerSounds.CHARGE.get(),SoundSource.PLAYERS,.55f,1);
        return true;
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder b){
        b.define(FRAME,new CompoundTag());b.define(SOURCE,"");b.define(FAMILY,"sans");b.define(CHARGE,30);
        b.define(APPEARANCE,SansAppearance.CLASSIC.encode());b.define(VISUAL_OWNER,Optional.empty());
    }
    public boolean ownedBy(LivingEntity actor){return actor.getUUID().equals(ownerId);}
    public String sourceAbility(){return entityData.get(SOURCE);}
    public String family(){return entityData.get(FAMILY);}
    public int chargeTicks(){return entityData.get(CHARGE);}
    public Optional<UUID> visualOwner(){return entityData.get(VISUAL_OWNER);}
    public SansAppearance appearance(){return SansAppearance.decode(entityData.get(APPEARANCE)).orElse(SansAppearance.CLASSIC);}
    public int nodeCount(){return level().isClientSide?visualNodes().size():count;}
    public int firingNodes(){return (int)visualNodes().stream().filter(n->n.enabled()&&n.length()>0).count();}
    public int visualAge(){return Math.max(0,visualNodes().stream().mapToInt(Node::age).max().orElse(0));}
    public int visualEyeLifetime(){
        var ability=PowerCatalog.get().abilities().get(sourceAbility());if(ability==null)return 0;
        return ability.steps().stream().filter(s->s.integer("node_count",0)>0).mapToInt(s->Math.min(200,s.integer("charge_ticks",30)+s.integer("duration_ticks",20))).max().orElse(0);
    }
    public List<Node> visualNodes(){
        var frame=entityData.get(FRAME);if(frame==cachedFrame)return cachedNodes;
        cachedFrame=frame;int[] packed=frame.getIntArray("nodes");
        if(packed.length>MAX_NODES*STRIDE||packed.length%STRIDE!=0){cachedNodes=List.of();return cachedNodes;}
        var result=new ArrayList<Node>(packed.length/STRIDE);
        for(int i=0;i<packed.length;i+=STRIDE)result.add(new Node(position().add(packed[i]/4096.0,packed[i+1]/4096.0,packed[i+2]/4096.0),
                new Vec3(packed[i+3]/32767.0,packed[i+4]/32767.0,packed[i+5]/32767.0).normalize(),packed[i+6]/4096f,packed[i+7]));
        cachedNodes=List.copyOf(result);return cachedNodes;
    }
    @Override public void tick(){
        super.tick();if(!(level() instanceof ServerLevel level))return;
        age++;var owner=ownerId==null?null:level.getEntity(ownerId);
        var ability=PowerCatalog.get().abilities().get(sourceAbility());
        if(!(owner instanceof LivingEntity actor)||ability==null||!PowerCombat.eligible(actor,PowerFamily.fromId(family()).orElse(null))
                ||lease==null||!lease.valid(actor)||!PowerCombat.canUseAbility(actor,sourceAbility())||!PowerEvolution.canUse(actor,ability)||!PowerPolicyServer.healthy(actor.getServer())
                ||PowerOperations.suppressed(actor)||!PowerCombat.isCurrentSession(actor,session)||actor.distanceToSqr(this)>96*96
                ||count>FormationLayout.capacity(PowerProgression.effective(actor,family()).ordinal())
                ||age>charge+duration+FormationLayout.offsetTicks(mode,count-1,gap)+2){discard();return;}
        if(age%4==0)targets=PowerTargets.hostiles(actor,range,16);
        if(age%2==0||age==1)simulate(level,actor,true);
    }
    private void simulate(ServerLevel level,LivingEntity actor,boolean damageEnabled){
        int[] packed=new int[count*STRIDE];
        Vec3 root=shape==Shape.ORBIT||shape==Shape.DOME?actor.getEyePosition().add(0,.4,0):anchor;
        var forward=point(initialAim);
        Set<UUID> exposed=new HashSet<>();boolean firing=false;
        for(int i=0;i<count;i++){
            Vec3 origin=root.add(vector(FormationLayout.offset(shape,i,count,columns,spacing,forward,age)));
            int local=age-FormationLayout.offsetTicks(mode,i,gap);
            boolean clear=PowerCombat.isLoadedAndUnobstructed(level,actor,new AABB(origin.subtract(.35,.35,.35),origin.add(.35,.35,.35)))
                    &&PowerCombat.blockedEnd(level,actor,actor.getEyePosition(),origin).distanceToSqr(origin)<.001;
            Vec3 target=aimPoint;
            if((mode==Mode.INDEPENDENT||mode==Mode.TRACKING)&&!targets.isEmpty()){
                LivingEntity chosen=targets.get(mode==Mode.INDEPENDENT?i%targets.size():0);
                if(NativeHunterAccess.isValidTarget(actor,chosen))target=chosen.getEyePosition();
            }
            Vec3 direction=vector(FormationLayout.direction(mode,point(origin),forward,point(target),i,count,Math.max(0,local-charge)));
            Vec3 end=origin;boolean active=clear&&local>=charge&&local<charge+duration;
            if(active){
                end=PowerCombat.blockedEnd(level,this,origin,origin.add(direction.scale(range)));firing=true;
                if(damageEnabled)for(var victim:targets){
                    if(exposed.contains(victim.getUUID())||!NativeHunterAccess.isValidTarget(actor,victim))continue;
                    if(victim.getBoundingBox().inflate(.3).clip(origin,end).isPresent()
                            &&PowerCombat.blockedEnd(level,this,origin,victim.getEyePosition()).distanceToSqr(victim.getEyePosition())<.001)exposed.add(victim.getUUID());
                }
            }
            int o=i*STRIDE;Vec3 relative=origin.subtract(position());
            packed[o]=(int)Math.round(relative.x*4096);packed[o+1]=(int)Math.round(relative.y*4096);packed[o+2]=(int)Math.round(relative.z*4096);
            packed[o+3]=(int)Math.round(direction.x*32767);packed[o+4]=(int)Math.round(direction.y*32767);packed[o+5]=(int)Math.round(direction.z*32767);
            packed[o+6]=(int)Math.round(origin.distanceTo(end)*4096);packed[o+7]=clear&&local>=0&&local<charge+duration?local:-1;
        }
        if(firing&&!firedSound){level.playSound(null,blockPosition(),PowerSounds.FIRE.get(),SoundSource.PLAYERS,.65f,.9f);firedSound=true;}
        // Shared exposure budget: convergence never multiplies damage by the visible skull count.
        if(damageEnabled)for(var target:targets){
            if(!exposed.contains(target.getUUID())||age-damagedAt.getOrDefault(target.getUUID(),-100)<10)continue;
            if(PowerTargets.hit(actor,target,damage,spec,lease))damagedAt.put(target.getUUID(),age);
        }
        damagedAt.entrySet().removeIf(e->age-e.getValue()>100);
        var frame=new CompoundTag();frame.putIntArray("nodes",packed);entityData.set(FRAME,frame);
    }
    private static Point point(Vec3 v){return new Point(v.x,v.y,v.z);}
    private static Vec3 vector(Point p){return new Vec3(p.x(),p.y(),p.z());}
    @Override public AABB getBoundingBoxForCulling(){return getBoundingBox().inflate(80);}
    @Override public boolean shouldRenderAtSqrDistance(double distance){return distance<128*128;}
    @Override protected void readAdditionalSaveData(CompoundTag tag){ownerId=null;}
    @Override protected void addAdditionalSaveData(CompoundTag tag){}
    @Override public boolean isPickable(){return false;}
}
