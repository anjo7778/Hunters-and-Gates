package com.huntersandgates.entity;

import com.huntersandgates.appearance.AppearanceProfiles;
import com.huntersandgates.appearance.SansAppearance;
import com.huntersandgates.formation.FormationLayout;
import com.huntersandgates.formation.FormationCombatBudget;
import com.huntersandgates.formation.BoneLayout;
import com.huntersandgates.families.sans.SkeletalCataclysmRules;
import com.huntersandgates.families.sans.SansBlasterProfiles;
import com.huntersandgates.families.sans.SansSustainedProfiles;
import com.huntersandgates.families.sans.SansAutomaticControls;
import com.huntersandgates.families.sans.SansCombatStates;
import com.huntersandgates.families.sans.SansBlasterPlacement;
import com.huntersandgates.families.sans.SansFormationAdmission;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import com.huntersandgates.formation.JudgmentAllocation;
import com.huntersandgates.formation.FormationLayout.*;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.*;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.PowerProgression;
import com.huntersandgates.progression.PowerPreferences;
import com.huntersandgates.progression.AutomationControls;
import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/** One authoritative simulation for up to 64 independently presented skulls or bones. No node entities tick. */
public final class PowerFormationEntity extends Entity implements com.huntersandgates.platform.extensions.BoundedFamilyConstruct, SansCombatStates.Source {
    public static final int MAX_NODES=64,REGION_NODE_BUDGET=384,STRIDE=9;
    private static final EntityDataAccessor<CompoundTag> FRAME=SynchedEntityData.defineId(PowerFormationEntity.class,EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<CompoundTag> CORRIDOR_BEAMS=SynchedEntityData.defineId(PowerFormationEntity.class,EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<String> SOURCE=SynchedEntityData.defineId(PowerFormationEntity.class,EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> FAMILY=SynchedEntityData.defineId(PowerFormationEntity.class,EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> APPEARANCE=SynchedEntityData.defineId(PowerFormationEntity.class,EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> CHARGE=SynchedEntityData.defineId(PowerFormationEntity.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> KIND=SynchedEntityData.defineId(PowerFormationEntity.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> PROFILE_ADMITTED=SynchedEntityData.defineId(PowerFormationEntity.class,EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Optional<UUID>> VISUAL_OWNER=SynchedEntityData.defineId(PowerFormationEntity.class,EntityDataSerializers.OPTIONAL_UUID);
    public record Node(Vec3 position,Vec3 direction,float length,int age,int kind) {public boolean enabled(){return age>=0;}}
    public record CorridorBeam(Vec3 start,Vec3 end,float width) {}
    private UUID ownerId,session;
    private PowerCatalog.Step spec;
    private PowerEngine.StepLease lease;
    private SansBlasterProfiles.Quote blasters;private boolean profiled;private int maximumCharge;
    private Vec3[] profiledAim;
    private SansBlasterPlacement.Director placementDirector;
    private SansBlasterPlacement.Placement[] placedBlasters;private Vec3[] directedTargets;private UUID placementTarget,matrixManualTarget;
    private final Map<UUID,BitSet> profileExposures=new HashMap<>();
    private final Map<UUID,Double> matrixDamageSpent=new HashMap<>();
    private int count,columns,charge,duration,gap,age;
    private Shape shape;
    private Mode mode;
    private String behavior="offense";
    private BoneLayout.Pattern bonePattern;
    private final Map<UUID,Vec3> previousPositions=new HashMap<>();
    private final BitSet cataclysmCells=new BitSet(SkeletalCataclysmRules.NODES);
    private int reactions,counterUntil;
    private final BitSet profiledDefenses=new BitSet();
    private int volleyUntil,nextVolley,lastReaction=-100,lastEvasion=-100,evasions,emergencies,volleys;
    private UUID lastThreat;
    private Vec3 defenseAimPoint;
    private static final Map<LivingEntity,List<PowerFormationEntity>> DEFENSES=new WeakHashMap<>();
    private static final Map<ServerPlayer,Set<PowerFormationEntity>> REFINEMENTS=new WeakHashMap<>();
    private Vec3 anchor,initialAim,aimPoint;
    private float damage;
    private double spacing,range;
    private List<LivingEntity> targets=List.of();
    private final Map<UUID,Integer> damagedAt=new HashMap<>();
    private final Map<Integer,List<com.huntersandgates.families.sans.SansCorridorGeometry.Segment>> beamPaths=new HashMap<>();
    private CompoundTag cachedFrame;
    private List<Node> cachedNodes=List.of();
    private boolean firedSound;
    private SansSustainedProfiles.Quote refinement;
    private NativeCastCommits.ProfileFunding refinementFunding;
    private SansBlasterPlacement.Director refinementDirector;
    private final List<RefinedShot> refinementShots=new ArrayList<>();
    private final List<PowerConstructEntity> refinementBones=new ArrayList<>();
    private PowerEffectEntity refinementAura;
    private int nextRefinedSlot;private long nextAutomaticAttempt;
    private static final class RefinedShot {
        final int node,started,charge,duration;final UUID target;final SansBlasterPlacement.Placement placement;
        Vec3 direction;boolean fired;
        RefinedShot(int node,int started,int charge,int duration,LivingEntity target, SansBlasterPlacement.Placement placement){
            this.node=node;this.started=started;this.charge=charge;this.duration=duration;this.target=target.getUUID();this.placement=placement;
            direction=placement.aimPoint().subtract(placement.origin()).normalize();
        }
    }
    private static final Map<LivingEntity,String> REJECTIONS=new WeakHashMap<>();
    public static String lastRejection(LivingEntity actor){return REJECTIONS.getOrDefault(actor,"");}
    private static boolean reject(LivingEntity actor,String reason){REJECTIONS.put(actor,reason);return false;}
    public PowerFormationEntity(EntityType<? extends PowerFormationEntity> type,Level level){super(type,level);noPhysics=true;}
    /** Original root and canonical first step are retained; all newly selected behavior waits for its real native receipt. */
    public static boolean spawnRefinement(LivingEntity actor,String abilityId,PowerCatalog.Step step){
        if(!(actor instanceof ServerPlayer owner)||!owner.server.isSameThread())return false;
        var ability=PowerCombat.operationAbility(abilityId);var quote=NativeCastCommits.refinementQuote(actor,abilityId);
        if(ability==null||ability.steps().getFirst()!=step||!quote.active()||!quote.mayBegin(actor)||!PowerCombat.canUseStep(actor,abilityId,step))return false;
        var level=owner.serverLevel();var entity=new PowerFormationEntity(PowerEntities.FORMATION.get(),level);
        entity.ownerId=owner.getUUID();entity.session=PowerCombat.castSession(owner);entity.spec=step;
        entity.lease=PowerEngine.lease(owner,abilityId,step);if(entity.lease==null||entity.lease.refinement()!=quote)return false;
        entity.refinement=quote;entity.blasters=entity.lease.blasters();entity.count=quote.nodes();entity.columns=4;entity.spacing=1.25;
        entity.charge=step.integer("charge_ticks",20);entity.duration=step.integer("duration_ticks",20);entity.gap=0;
        entity.shape=Shape.ORBIT;entity.mode=Mode.INDEPENDENT;entity.behavior="refinement";entity.maximumCharge=entity.charge;
        entity.initialAim=PowerTargets.aim(owner);entity.anchor=owner.getEyePosition();entity.aimPoint=entity.anchor.add(entity.initialAim.scale(24));
        entity.damage=PowerEngine.damage(owner,step.number("damage",0));
        boolean skulls=quote.mode()==SansSustainedProfiles.Mode.GUARDIAN||quote.mode()==SansSustainedProfiles.Mode.ORBIT||quote.mode()==SansSustainedProfiles.Mode.LEGION;
        if(skulls&&entity.blasters.size()!=entity.count)return false;
        entity.range=skulls?entity.blasters.maximumRange(owner):step.number("range",16);
        entity.bonePattern=skulls?null:BoneLayout.Pattern.ARMOR;
        entity.entityData.set(KIND,skulls?PowerConstructEntity.BLASTER:PowerConstructEntity.BONE);
        entity.entityData.set(SOURCE,abilityId);entity.entityData.set(FAMILY,"sans");entity.entityData.set(CHARGE,entity.charge);
        entity.entityData.set(APPEARANCE,AppearanceProfiles.snapshotForCast(owner).encode());entity.entityData.set(VISUAL_OWNER,Optional.of(owner.getUUID()));
        entity.entityData.set(PROFILE_ADMITTED,false);entity.setPos(owner.getEyePosition());
        if(skulls)entity.refinementDirector=SansBlasterPlacement.forQuote(entity.blasters,entity.lease.nativeCastIdentity());
        entity.refinementFrame(level,owner,false);
        if(entity.visualNodes().stream().noneMatch(Node::enabled))return false;
        if(!SansFormationAdmission.reserve(owner,entity.lease,entity,skulls?entity.count:0)){entity.discard();return false;}
        entity.refinementFunding=NativeCastCommits.stageRefinement(owner,entity.lease,entity);
        if(entity.refinementFunding==null||!level.addFreshEntity(entity)){entity.discard();return false;}
        PowerCombat.trackFormation(owner,entity);return true;
    }
    public SansSustainedProfiles.Mode refinementMode(){return refinement==null?SansSustainedProfiles.Mode.NONE:refinement.mode();}
    public boolean refinementPlanValid(){
        return refinement!=null&&ownerId!=null&&level() instanceof ServerLevel level&&level.getEntity(ownerId) instanceof ServerPlayer owner
                &&refinement.mayBegin(owner)&&lease!=null&&lease.planningValid(owner)&&!isRemoved()
                &&owner.distanceToSqr(this)<=36&&visualNodes().stream().anyMatch(node->node.enabled()
                    &&PowerCombat.isLoadedAndUnobstructed(level,owner,refinedBody(node.position(),node.kind(),1.5))
                    &&PowerCombat.blockedEnd(level,owner,owner.getEyePosition(),node.position()).distanceToSqr(node.position())<.001);
    }
    @Override public boolean fundedActive(){return refinementFunding!=null&&refinementFunding.active();}
    @Override public boolean leaseValid(){return lease!=null&&level() instanceof ServerLevel level&&ownerId!=null
            &&level.getEntity(ownerId) instanceof LivingEntity owner&&lease.valid(owner)&&!isRemoved();}
    public void refinementCommitted(NativeCastCommits.ProfileFunding token){
        if(token!=refinementFunding||!token.active()){discard();return;}
        var owner=token.owner();
        if(refinement.mode().stance()&&!SansCombatStates.activate(owner,this,refinement.mode()==SansSustainedProfiles.Mode.LEGION?SansCombatStates.Mode.LEGION:SansCombatStates.Mode.AUTHORITY)){discard();return;}
        retireSameRoot(owner,this);
        REFINEMENTS.computeIfAbsent(owner,ignored->Collections.newSetFromMap(new IdentityHashMap<>())).add(this);
        if(refinement.mode()==SansSustainedProfiles.Mode.ARMOR||refinement.mode()==SansSustainedProfiles.Mode.GUARDIAN)
            DEFENSES.computeIfAbsent(owner,ignored->new ArrayList<>()).add(this);
        entityData.set(PROFILE_ADMITTED,true);owner.serverLevel().playSound(null,blockPosition(),PowerSounds.CHARGE.get(),SoundSource.PLAYERS,.55f,1);
        com.huntersandgates.platform.extensions.FamilyModules.afterExecution(owner,PowerCombat.operationAbility(sourceAbility()));
    }
    private static void retireSameRoot(LivingEntity owner,PowerFormationEntity retained){
        owner.level().getEntitiesOfClass(PowerFormationEntity.class,owner.getBoundingBox().inflate(128),other->other!=retained&&other.ownedBy(owner)
                &&other.sourceAbility().equals(retained.sourceAbility())&&(retained.refinement!=null||other.refinement!=null)).forEach(PowerFormationEntity::discard);
    }
    @SubscribeEvent public static void followRefinements(net.neoforged.neoforge.event.tick.PlayerTickEvent.Post event){
        if(!(event.getEntity() instanceof ServerPlayer owner))return;
        var sources=REFINEMENTS.get(owner);if(sources==null)return;
        for(var source:List.copyOf(sources)){
            if(source.isRemoved()||source.level()!=owner.level()||!source.leaseValid()){source.discard();continue;}
            // Reattach the source on the real owner tick, including a permitted teleport out of its old ticking chunk.
            source.setPos(owner.getEyePosition());
        }
    }
    public static boolean spawn(LivingEntity actor,String abilityId,PowerCatalog.Step step){
        if(!(actor.level() instanceof ServerLevel level)||!level.getServer().isSameThread())return false;
        REJECTIONS.remove(actor);
        var ability=PowerCombat.operationAbility(abilityId);
        if(ability==null||!PowerCombat.canUseStep(actor,abilityId,step)||PowerOperations.suppressed(actor)
                ||!PowerEvolution.canUse(actor,ability)||!PowerProgression.owns(actor,ability.family()))return reject(actor,"ability admission");
        int requested=step.integer("node_count",1);
        if(ability.family().equals("sans")&&step.type()==PowerCatalog.Operator.BEAM&&actor instanceof net.minecraft.server.level.ServerPlayer
                &&!step.text("behavior","").equals("absolute_judgment"))
            requested=Math.min(requested,NativeCastCommits.blasterQuote(actor,abilityId).size());
        boolean autonomous=step.text("behavior","").equals("absolute_judgment");
        if(autonomous&&actor instanceof net.minecraft.server.level.ServerPlayer player
                &&com.huntersandgates.families.sans.SansCombatStates.hasPaidActive(player))return reject(actor,"exclusive combat stance active; finish stance first");
        var nearby=level.getEntitiesOfClass(PowerFormationEntity.class,actor.getBoundingBox().inflate(128),e->!e.isRemoved());
        int allocated=nearby.stream().filter(e->e.ownedBy(actor)&&!e.isAutonomous()).mapToInt(PowerFormationEntity::nodeCount).sum()
                +(int)level.getEntitiesOfClass(PowerConstructEntity.class,actor.getBoundingBox().inflate(96),e->e.ownedBy(actor)&&e.kind()==PowerConstructEntity.BLASTER).size();
        if(autonomous&&nearby.stream().anyMatch(e->e.ownedBy(actor)&&e.isAutonomous()))return reject(actor,"autonomous stance already active");
        if(requested<1||requested>MAX_NODES||autonomous&&requested>JudgmentAllocation.MAXIMUM
                ||!autonomous&&allocated+requested>FormationLayout.capacity(PowerProgression.effective(actor,ability.family()).ordinal())
                ||nearby.stream().mapToInt(e->e.isAutonomous()?JudgmentAllocation.MAXIMUM:e.nodeCount()).sum()+requested>REGION_NODE_BUDGET)return reject(actor,"node allocation: requested="+requested+", allocated="+allocated+", mastery="+PowerProgression.effective(actor,ability.family()));
        Vec3 aim=PowerTargets.aim(actor);if(aim.lengthSqr()<.5)return reject(actor,"no aim");
        var entity=new PowerFormationEntity(PowerEntities.FORMATION.get(),level);
        entity.ownerId=actor.getUUID();entity.session=PowerCombat.castSession(actor);entity.spec=step;
        entity.lease=PowerEngine.lease(actor,abilityId,step);if(entity.lease==null)return reject(actor,"no canonical step lease");
        entity.count=requested;entity.columns=step.integer("columns",6);entity.spacing=step.number("spacing",1.25);
        boolean bone=step.type()==PowerCatalog.Operator.BONE_FIELD;
        entity.bonePattern=bone?BoneLayout.Pattern.valueOf(step.text("bone_pattern","spikes").toUpperCase(Locale.ROOT)):null;
        entity.entityData.set(KIND,bone?PowerConstructEntity.BONE:PowerConstructEntity.BLASTER);
        entity.shape=Shape.valueOf(step.text("formation","wall").toUpperCase(Locale.ROOT));
        entity.mode=bone?Mode.PARALLEL:Mode.valueOf(step.text("mode","parallel").toUpperCase(Locale.ROOT));
        entity.behavior=step.text("behavior","offense");
        entity.charge=step.integer("charge_ticks",30);entity.duration=step.integer("duration_ticks",20);entity.gap=step.integer("firing_gap",2);
        entity.range=step.number("range",32);entity.damage=PowerEngine.damage(actor,step.number("damage",12));
        entity.maximumCharge=entity.charge;
        entity.blasters=entity.lease.blasters();entity.profiled=!bone&&entity.blasters.modified();
        if(!bone&&entity.blasters.matrix().active()){
            entity.shape=entity.blasters.matrix().formation().shape;entity.mode=entity.blasters.matrix().firing().mode;
            if(entity.blasters.matrix().firing()==com.huntersandgates.families.sans.SansV2BlasterMatrix.Firing.RAPID_FIRE)entity.gap=4;
        }
        if(entity.profiled){
            if(entity.blasters.size()!=requested||!entity.blasters.eligible(actor))return reject(actor,"quoted profile composition changed");
            entity.range=entity.blasters.maximumRange(actor);entity.profiledAim=new Vec3[requested];
            if(entity.blasters.placement().mode()!=SansBlasterPlacement.Mode.PERSONAL){
                if(entity.lease.nativeCastIdentity()==null)return reject(actor,"no native placement source");
                entity.placementDirector=SansBlasterPlacement.forQuote(entity.blasters,entity.lease.nativeCastIdentity());
                entity.placedBlasters=new SansBlasterPlacement.Placement[requested];entity.directedTargets=new Vec3[requested];
            }
            for(int i=0;i<requested;i++)entity.maximumCharge=Math.max(entity.maximumCharge,entity.blasters.chargeTicks(i,entity.charge));
            entity.entityData.set(PROFILE_ADMITTED,false);
            if(!SansFormationAdmission.reserve(actor,entity.lease,entity,requested)){entity.discard();return reject(actor,"new formation admission cap");}
            if(!NativeCastCommits.stageProfile(actor,entity.lease,entity,()->{entity.entityData.set(PROFILE_ADMITTED,true);level.playSound(null,entity.blockPosition(),PowerSounds.CHARGE.get(),SoundSource.PLAYERS,.55f,1);})){entity.discard();return reject(actor,"no current native profile quote");}
        }
        entity.initialAim=aim;entity.anchor=actor.getEyePosition().add(0,.4,0);entity.aimPoint=entity.anchor.add(aim.scale(entity.range));
        var target=entity.profiled?SansBlasterProfiles.aimed(actor,entity.range):PowerTargets.aimed(actor,entity.range);if(target!=null)entity.aimPoint=target.getEyePosition();
        if(entity.blasters.matrix().active()){
            if(target!=null)entity.matrixManualTarget=target.getUUID();
            if(entity.blasters.matrix().targeting()==com.huntersandgates.families.sans.SansV2BlasterMatrix.Targeting.MANUAL)
                entity.aimPoint=entity.anchor.add(aim.scale(entity.range));
        }
        if(entity.placementDirector!=null&&target!=null)entity.placementTarget=target.getUUID();
        if(bone){
            var ground=actor.position().add(0,.1,0);var horizontal=aim.multiply(1,0,1).normalize();
            entity.anchor=switch(entity.bonePattern){
                case ARMOR,AUTONOMOUS -> ground;
                case WALL -> ground.add(horizontal.scale(3));
                case WAVE -> ground.add(horizontal.scale(1.5));
                default -> target==null?ground.add(horizontal.scale(5)):target.position().add(0,.1,0);
            };
        }
        entity.setPos(entity.anchor);entity.entityData.set(SOURCE,ability.id());entity.entityData.set(FAMILY,ability.family());
        entity.entityData.set(CHARGE,entity.charge);entity.entityData.set(APPEARANCE,AppearanceProfiles.snapshotForCast(actor).encode());
        if(entity.bonePattern==BoneLayout.Pattern.BLUE){
            var palette=AppearanceProfiles.snapshotForCast(actor);var colors=new EnumMap<SansAppearance.Channel,Integer>(SansAppearance.Channel.class);colors.putAll(palette.colors());
            colors.put(SansAppearance.Channel.BONE_GLOW,SansAppearance.SEMANTIC_BLUE);entity.entityData.set(APPEARANCE,new SansAppearance(palette.intensity(),colors).encode());
        }
        if(actor instanceof net.minecraft.server.level.ServerPlayer)entity.entityData.set(VISUAL_OWNER,Optional.of(actor.getUUID()));
        if(autonomous){entity.targets=PowerTargets.hostiles(actor,entity.range,16);entity.simulateAutonomy(level,actor,false);}
        else if(bone){entity.targets=PowerTargets.hostiles(actor,entity.range,16);entity.simulateBones(level,actor,false);}
        else if(entity.profiled){entity.targets=SansBlasterProfiles.targets(actor,entity.range,16);entity.simulateProfiled(level,actor,false);}
        else entity.simulate(level,actor,false);
        if(entity.visualNodes().stream().noneMatch(Node::enabled)){entity.discard();return reject(actor,"no loaded, unobstructed skull origin");}
        if(!level.addFreshEntity(entity)){entity.discard();return reject(actor,"world allocation canceled");}
        PowerCombat.trackFormation(actor,entity);
        if(SansSustainedProfiles.forRoot(ability.id())!=SansSustainedProfiles.Mode.NONE)
            NativeCastCommits.afterCommit(actor,entity.lease,receipt->retireSameRoot(actor,entity));
        if(entity.bonePattern==BoneLayout.Pattern.BLUE)
            com.huntersandgates.families.sans.SansBoneMotionRules.register(entity,actor,true,entity.anchor,3.2,2.5,
                    ()->!entity.isRemoved()&&entity.lease.valid(actor)&&entity.age>=entity.charge&&entity.age<entity.charge+entity.duration);
        if(!entity.behavior.equals("offense")){
            var defenders=DEFENSES.computeIfAbsent(actor,k->new ArrayList<>());defenders.removeIf(Entity::isRemoved);defenders.add(entity);
        }
        if(!entity.profiled)level.playSound(null,entity.blockPosition(),bone?net.minecraft.sounds.SoundEvents.SKELETON_AMBIENT:PowerSounds.CHARGE.get(),SoundSource.PLAYERS,.55f,1);
        return true;
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder b){
        b.define(CORRIDOR_BEAMS,new CompoundTag());
        b.define(FRAME,new CompoundTag());b.define(SOURCE,"");b.define(FAMILY,"sans");b.define(CHARGE,30);b.define(KIND,PowerConstructEntity.BLASTER);
        b.define(APPEARANCE,SansAppearance.CLASSIC.encode());b.define(VISUAL_OWNER,Optional.empty());
        b.define(PROFILE_ADMITTED,true);
    }
    public boolean ownedBy(LivingEntity actor){return actor.getUUID().equals(ownerId);}
    public String sourceAbility(){return entityData.get(SOURCE);}
    public String family(){return entityData.get(FAMILY);}
    public int chargeTicks(){return entityData.get(CHARGE);}
    public boolean renderAdmitted(){return entityData.get(PROFILE_ADMITTED)&&!isRemoved();}
    /** Shared native presentation for ordinary and refined beam continuations.
     * At most two extra legs per logical node; callers keep one original hit budget. */
    public void syncCorridorBeams(java.util.List<CorridorBeam> rays){
        if(level().isClientSide||rays.size()>MAX_NODES*2)throw new IllegalArgumentException("Unbounded server beam frame");
        int[] values=new int[rays.size()*7];
        for(int i=0;i<rays.size();i++){
            var ray=rays.get(i);var start=ray.start().subtract(position());var end=ray.end().subtract(position());
            if(!Double.isFinite(start.lengthSqr())||!Double.isFinite(end.lengthSqr())||start.lengthSqr()>4096*4096||end.lengthSqr()>4096*4096
                    ||ray.start().distanceToSqr(ray.end())>1024*1024+.01||!Float.isFinite(ray.width())||ray.width()<=0||ray.width()>1.5)throw new IllegalArgumentException("Invalid continuation geometry");
            double[] coords={start.x,start.y,start.z,end.x,end.y,end.z};for(int j=0;j<6;j++)values[i*7+j]=(int)Math.round(coords[j]*4096);values[i*7+6]=(int)Math.round(ray.width()*1000);
        }
        var frame=new CompoundTag();frame.putIntArray("rays",values);entityData.set(CORRIDOR_BEAMS,frame);
    }
    public java.util.List<CorridorBeam> visualCorridorBeams(){
        int[] values=entityData.get(CORRIDOR_BEAMS).getIntArray("rays");if(values.length%7!=0||values.length>MAX_NODES*2*7)return java.util.List.of();
        var result=new java.util.ArrayList<CorridorBeam>();for(int i=0;i<values.length;i+=7)result.add(new CorridorBeam(
                position().add(values[i]/4096.0,values[i+1]/4096.0,values[i+2]/4096.0),position().add(values[i+3]/4096.0,values[i+4]/4096.0,values[i+5]/4096.0),values[i+6]/1000f));
        return java.util.List.copyOf(result);
    }
    public int visualProfile(int index){var profiles=entityData.get(FRAME).getIntArray("profiles");return index<profiles.length?Math.max(0,Math.min(3,profiles[index])):0;}
    public int visualCharge(int index){var charges=entityData.get(FRAME).getIntArray("charges");return index<charges.length?charges[index]:chargeTicks();}
    public int visualKind(){return entityData.get(KIND);}
    public boolean isAutonomous(){return behavior.equals("absolute_judgment")||refinementMode()==SansSustainedProfiles.Mode.LEGION;}
    public Optional<UUID> visualOwner(){return entityData.get(VISUAL_OWNER);}
    public SansAppearance appearance(){return SansAppearance.decode(entityData.get(APPEARANCE)).orElse(SansAppearance.CLASSIC);}
    public int nodeCount(){return level().isClientSide?visualNodes().size():count;}
    public int interceptions(){return reactions;}
    public int autonomousVolleys(){return volleys;}
    public int evasions(){return evasions+emergencies;}
    public int firingNodes(){return (int)visualNodes().stream().filter(n->n.enabled()&&n.kind()==PowerConstructEntity.BLASTER&&n.length()>0).count();}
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
                new Vec3(packed[i+3]/32767.0,packed[i+4]/32767.0,packed[i+5]/32767.0).normalize(),packed[i+6]/4096f,packed[i+7],packed[i+8]));
        cachedNodes=List.copyOf(result);return cachedNodes;
    }
    @Override public void tick(){
        super.tick();if(!(level() instanceof ServerLevel level))return;
        if(refinement!=null){tickRefinement(level);return;}
        if(profiled&&level.getEntity(ownerId) instanceof LivingEntity pendingOwner&&lease.profilePending(pendingOwner))return;
        age++;var owner=ownerId==null?null:level.getEntity(ownerId);
        var ability=PowerCatalog.get().abilities().get(sourceAbility());
        if(!(owner instanceof LivingEntity actor)||ability==null||!PowerCombat.eligible(actor,PowerFamily.fromId(family()).orElse(null))
                ||lease==null||!lease.valid(actor)||!PowerCombat.canUseAbility(actor,sourceAbility())||!PowerEvolution.canUse(actor,ability)||!PowerPolicyServer.healthy(actor.getServer())
                ||PowerOperations.suppressed(actor)||!PowerCombat.isCurrentSession(actor,session)||actor.distanceToSqr(this)>96*96
                ||count>FormationLayout.capacity(PowerProgression.effective(actor,family()).ordinal())
                ||age>maximumCharge+duration+FormationLayout.offsetTicks(mode,count-1,gap)+2){discard();return;}
        if(age%4==0)targets=profiled?SansBlasterProfiles.targets(actor,isAutonomous()?Math.min(range,controls(actor).range()):range,16):PowerTargets.hostiles(actor,isAutonomous()?controls(actor).range():range,16);
        if(lastThreat!=null&&level.getEntity(lastThreat) instanceof LivingEntity threat&&NativeHunterAccess.isValidTarget(actor,threat)
                &&actor.distanceToSqr(threat)<=range*range&&PowerCombat.hasLoadedLineOfSight(actor,threat)){
            var ordered=new ArrayList<LivingEntity>();ordered.add(threat);for(var target:targets)if(target!=threat)ordered.add(target);targets=List.copyOf(ordered);
        }
        if(age%2==0&&ready(actor)&&!behavior.equals("offense"))interceptProjectiles(level,actor);
        if(age%2==0||age==1){if(isAutonomous())simulateAutonomy(level,actor,true);else if(bonePattern!=null)simulateBones(level,actor,true);else if(profiled)simulateProfiled(level,actor,true);else simulate(level,actor,true);}
        if(!isAutonomous()&&bonePattern==null&&(profiled||com.huntersandgates.families.sans.SansCorridorController.hasActiveRoute(actor,lease)))publishOrdinaryCues(actor);
    }
    private void tickRefinement(ServerLevel level){
        if(ownerId==null||!(level.getEntity(ownerId) instanceof ServerPlayer owner)){discard();return;}
        if(lease.profilePending(owner))return;
        if(!lease.valid(owner)||PowerOperations.suppressed(owner)){discard();return;}
        setPos(owner.getEyePosition());
        if(!fundedActive()){discard();return;}
        age++;
        if(refinement.lifetimeTicks()>0&&age>refinement.lifetimeTicks()
                ||refinement.mode().stance()&&SansCombatStates.exitRequested(owner,this)&&SansCombatStates.safeExit(owner)){discard();return;}
        if(refinement.spends().containsKey("upkeep")&&age>1&&age%20==1&&!refinementFunding.spend("upkeep",SansAutomaticControls.reserve(owner))){discard();return;}
        refinementBones.removeIf(Entity::isRemoved);
        if(age%4==1)targets=SansBlasterProfiles.targets(owner,range,16);
        if(refinement.mode()==SansSustainedProfiles.Mode.GUARDIAN&&age%2==0)refinedProjectileGuard(level,owner);
        if(refinement.mode()==SansSustainedProfiles.Mode.AUTHORITY&&(age==1||age%20==1)){
            if(refinementAura!=null)refinementAura.discard();
            refinementAura=PowerEffectEntity.spawn(owner,sourceAbility(),PowerEffectEntity.AURA,owner.position(),owner.getEyePosition(),1.1f,20);
            if(refinementAura!=null)refinementAura.follow().mode("sans_authority");
        }
        boolean automated=refinement.mode()==SansSustainedProfiles.Mode.LEGION&&SansAutomaticControls.blasters(owner)
                ||refinement.mode()==SansSustainedProfiles.Mode.BONE_BARRAGE&&SansAutomaticControls.bones(owner);
        if(automated&&level.getGameTime()>=nextAutomaticAttempt){nextAutomaticAttempt=level.getGameTime()+4;refinementVolley(owner,true);}
        refinementFrame(level,owner,true);
    }
    public boolean releaseRefinement(ServerPlayer owner){
        if(!ownedBy(owner)||!fundedActive())return false;
        if(refinement.mode().stance())return SansCombatStates.requestExit(owner);
        discard();return true;
    }
    public boolean refinementVolley(ServerPlayer owner){return refinementVolley(owner,false);}
    private boolean refinementVolley(ServerPlayer owner,boolean automatic){
        if(refinement==null||!ownedBy(owner)||!fundedActive()||age<charge||PowerOperations.suppressed(owner))return false;
        if(refinement.mode()==SansSustainedProfiles.Mode.BONE_BARRAGE)return launchRefinedBones(owner,automatic);
        if(refinement.mode()!=SansSustainedProfiles.Mode.ORBIT&&refinement.mode()!=SansSustainedProfiles.Mode.LEGION)return false;
        var target=automatic?SansBlasterProfiles.targets(owner,range,16).stream().findFirst().orElse(null):SansBlasterProfiles.aimed(owner,range);
        if(target==null)return false;
        var shots=new ArrayList<RefinedShot>();int[] indices=new int[4];
        for(int i=0;i<4;i++){
            int index=(nextRefinedSlot+i)%count;indices[i]=index;
            if(refinementShots.stream().anyMatch(shot->shot.node==index&&age<shot.started+shot.charge+shot.duration))return false;
            int delay=blasters.chargeTicks(index,charge);double nodeRange=blasters.range(owner,index);
            var placement=refinementDirector.place(owner,target,index,count,refinedOrigin(owner,index),nodeRange,range,blasters.width(index),delay);
            if(placement==null)return false;
            shots.add(new RefinedShot(index,age,delay,refinement.mode()==SansSustainedProfiles.Mode.LEGION?8:duration,target,placement));
        }
        if(!refinementFunding.spend("volley",automatic?SansAutomaticControls.reserve(owner):0,indices))return false;
        refinementShots.addAll(shots);nextRefinedSlot=(nextRefinedSlot+4)%count;volleys++;
        owner.serverLevel().playSound(null,blockPosition(),PowerSounds.CHARGE.get(),SoundSource.PLAYERS,.55f,1);return true;
    }
    private boolean launchRefinedBones(ServerPlayer owner,boolean automatic){
        refinementBones.removeIf(Entity::isRemoved);
        if(!refinementBones.isEmpty()||!PowerCombat.constructBudget(owner,8))return false;
        var target=automatic?SansBlasterProfiles.targets(owner,range,16).stream().findFirst().orElse(null):SansBlasterProfiles.aimed(owner,range);
        if(target==null)return false;
        var origins=new ArrayList<Vec3>();
        for(int i=0;i<8;i++){
            Vec3 point=owner.getEyePosition().add(vector(BoneLayout.offset(BoneLayout.Pattern.ARMOR,i,8,point(initialAim),age,charge)));
            if(!PowerCombat.isLoadedAndUnobstructed(owner.serverLevel(),owner,new AABB(point.subtract(.15,.15,.15),point.add(.15,.15,.15)))
                    ||PowerCombat.blockedEnd(owner.serverLevel(),owner,owner.getEyePosition(),point).distanceToSqr(point)>.001)return false;
            origins.add(point);
        }
        if(!refinementFunding.spend("volley",automatic?SansAutomaticControls.reserve(owner):0))return false;
        var retained=lease.narrow(owner,()->!isRemoved()&&fundedActive());
        for(int i=0;i<8;i++){
            var origin=origins.get(i);var bone=PowerConstructEntity.create(owner,PowerFamily.SANS,sourceAbility(),PowerConstructEntity.BONE,
                    origin,target.getEyePosition().subtract(origin),damage/8,i).configure(spec);
            if(bone.inheritPaidSource(owner,retained)&&!bone.isRemoved()&&owner.serverLevel().addFreshEntity(bone))refinementBones.add(bone);else bone.discard();
        }
        volleys++;return true;
    }
    private Vec3 refinedOrigin(ServerPlayer owner,int index){
        if(bonePattern!=null)return owner.position().add(0,.1,0).add(vector(BoneLayout.offset(BoneLayout.Pattern.ARMOR,index,count,point(initialAim),age,charge)));
        double angle=age*.025+Math.PI*2*index/count;return owner.getEyePosition().add(Math.cos(angle)*2.2,.6+Math.sin(angle*.5)*.3,Math.sin(angle)*2.2);
    }
    private static AABB refinedBody(Vec3 origin,int kind,double width){
        if(kind==PowerConstructEntity.BONE)return new AABB(origin.x-.35,origin.y,origin.z-.35,origin.x+.35,origin.y+1.8,origin.z+.35);
        double radius=.35*Math.max(1,width);return new AABB(origin.subtract(radius,radius,radius),origin.add(radius,radius,radius));
    }
    private void refinementFrame(ServerLevel level,ServerPlayer owner,boolean effects){
        refinementShots.removeIf(shot->age>=shot.started+shot.charge+shot.duration);
        int[] packed=new int[count*STRIDE],profiles=new int[count],charges=new int[count];
        Map<LivingEntity,List<RefinedShot>> hits=new LinkedHashMap<>();
        var cues=new ArrayList<com.huntersandgates.families.sans.SansRemoteCues.Node>();
        var continuations=new ArrayList<CorridorBeam>();
        boolean routing=bonePattern==null&&com.huntersandgates.families.sans.SansCorridorController.hasActiveRoute(owner,lease);
        boolean cueDue=effects&&bonePattern==null&&com.huntersandgates.families.sans.SansRemoteCues.due(this);
        for(int i=0;i<count;i++){
            final int index=i;var shot=refinementShots.stream().filter(value->value.node==index).findFirst().orElse(null);
            boolean skull=bonePattern==null;Vec3 origin=shot==null?refinedOrigin(owner,i):shot.placement.origin();
            Vec3 direction=shot==null?initialAim:shot.direction,end=origin;
            List<com.huntersandgates.families.sans.SansCorridorGeometry.Segment> paths=List.of();
            int delay=shot==null?skull?blasters.chargeTicks(i,charge):charge:shot.charge;
            int local=shot==null?Math.min(age,skull?Math.max(0,delay-1):charge+1):age-shot.started;double width=skull?blasters.width(i):1;
            boolean clear=PowerCombat.isLoadedAndUnobstructed(level,owner,refinedBody(origin,skull?PowerConstructEntity.BLASTER:PowerConstructEntity.BONE,width))
                    &&PowerCombat.blockedEnd(level,owner,owner.getEyePosition(),origin).distanceToSqr(origin)<.001;
            if(shot!=null){
                var tracked=level.getEntity(shot.target);double nodeRange=blasters.range(owner,i);
                boolean observed=tracked instanceof LivingEntity target&&SansBlasterProfiles.observed(owner,target,Math.min(range,nodeRange));
                if(observed&&local<delay-4){shot.direction=SansBlasterProfiles.turn(shot.direction,((LivingEntity)tracked).getEyePosition().subtract(origin),blasters.aimRadiansPerTick(i,false));direction=shot.direction;}
                boolean valid=clear&&observed&&SansBlasterPlacement.valid(owner,(LivingEntity)tracked,shot.placement,nodeRange,range,width);
                if(local>=delay){
                    if(valid){
                        paths=ordinaryPaths(level,owner,origin,direction,nodeRange,.3*width,routing);end=paths.getFirst().end();
                        for(var ray:paths.stream().skip(1).toList())continuations.add(new CorridorBeam(ray.start(),ray.end(),(float)width));
                    }
                    if(effects&&!shot.fired){
                        shot.fired=true;
                        if(valid){
                            level.playSound(null,BlockPos.containing(origin),PowerSounds.FIRE.get(),SoundSource.PLAYERS,.5f,1);
                            for(var target:targets)if(SansBlasterProfiles.observed(owner,target,Math.min(range,nodeRange))
                                    &&com.huntersandgates.families.sans.SansRemoteCues.canAffect(this,target,i)
                                    &&paths.stream().anyMatch(path->target.getBoundingBox().inflate(.3*width).clip(path.start(),path.end()).isPresent()
                                        &&PowerCombat.blockedEnd(level,this,path.start(),target.getEyePosition()).distanceToSqr(target.getEyePosition())<.001))
                                hits.computeIfAbsent(target,ignored->new ArrayList<>()).add(shot);
                        }
                    }
                }else if(cueDue&&valid)paths=ordinaryPaths(level,owner,origin,direction,nodeRange,.3*width,routing);
            }
            if(cueDue&&shot!=null&&clear){
                float preview=paths.isEmpty()?0:(float)paths.getFirst().length();
                var extra=paths.stream().skip(1).map(path->new com.huntersandgates.families.sans.SansRemoteCues.Ray(path.start(),path.end())).toList();
                cues.add(new com.huntersandgates.families.sans.SansRemoteCues.Node(i,origin,direction,(float)origin.distanceTo(end),preview,
                        local,delay,blasters.profile(i).ordinal(),(float)width,PowerConstructEntity.BLASTER,extra));
            }
            profiles[i]=skull?blasters.profile(i).ordinal():0;charges[i]=delay;int offset=i*STRIDE;Vec3 relative=origin.subtract(position());
            packed[offset]=(int)Math.round(relative.x*4096);packed[offset+1]=(int)Math.round(relative.y*4096);packed[offset+2]=(int)Math.round(relative.z*4096);
            packed[offset+3]=(int)Math.round(direction.x*32767);packed[offset+4]=(int)Math.round(direction.y*32767);packed[offset+5]=(int)Math.round(direction.z*32767);
            packed[offset+6]=(int)Math.round(origin.distanceTo(end)*4096);packed[offset+7]=clear?local:-1;packed[offset+8]=skull?PowerConstructEntity.BLASTER:PowerConstructEntity.BONE;
        }
        if(effects)for(var hit:hits.entrySet()){
            var target=hit.getKey();if(!FormationCombatBudget.mayHit(owner,target.getUUID()))continue;
            int[] indices=hit.getValue().stream().mapToInt(shot->shot.node).toArray();double[] shares=Arrays.stream(indices).mapToDouble(i->blasters.damageMultiplier(i)/4).toArray();
            float amount=(float)(damage*Arrays.stream(shares).sum());
            if(blasters.aroundHits(owner,target,lease,indices,shares,()->PowerTargets.hit(owner,target,amount,spec,lease)))FormationCombatBudget.hit(owner,target.getUUID());
        }
        var frame=new CompoundTag();frame.putIntArray("nodes",packed);frame.putIntArray("profiles",profiles);frame.putIntArray("charges",charges);entityData.set(FRAME,frame);
        syncCorridorBeams(continuations);
        if(cueDue)com.huntersandgates.families.sans.SansRemoteCues.publish(this,owner.getUUID(),sourceAbility(),appearance(),cues);
    }
    private boolean refinedGuardianReady(ServerPlayer owner){
        if(refinementMode()!=SansSustainedProfiles.Mode.GUARDIAN||!fundedActive()||!lease.valid(owner))return false;
        for(int i=0;i<count;i++)if(age>=blasters.chargeTicks(i,charge)){
            var origin=refinedOrigin(owner,i);double radius=.35*Math.max(1,blasters.width(i));
            if(PowerCombat.isLoadedAndUnobstructed(owner.serverLevel(),owner,new AABB(origin.subtract(radius,radius,radius),origin.add(radius,radius,radius)))
                    &&PowerCombat.blockedEnd(owner.serverLevel(),owner,owner.getEyePosition(),origin).distanceToSqr(origin)<.001)return true;
        }
        return false;
    }
    private static boolean supportedArrow(Projectile projectile){return projectile.getType()==EntityType.ARROW||projectile.getType()==EntityType.SPECTRAL_ARROW;}
    private boolean refinedIntercept(ServerPlayer owner,LivingEntity attacker){
        if(!refinedGuardianReady(owner)||!NativeHunterAccess.isValidTarget(owner,attacker)||!PowerCombat.hasLoadedLineOfSight(owner,attacker)
                ||!FormationCombatBudget.mayReact(owner)||!refinementFunding.spend("intercept",SansAutomaticControls.reserve(owner)))return false;
        FormationCombatBudget.react(owner);reactions++;lastReaction=age;
        com.huntersandgates.progression.PowerMasteryEvents.defended(owner,attacker,sourceAbility(),com.huntersandgates.progression.MasteryEvidence.Kind.INTERCEPT,1);
        return true;
    }
    private void refinedProjectileGuard(ServerLevel level,ServerPlayer owner){
        if(!refinedGuardianReady(owner))return;
        for(var projectile:level.getEntitiesOfClass(Projectile.class,owner.getBoundingBox().inflate(6),p->!p.isRemoved()&&supportedArrow(p)).stream().limit(16).toList()){
            if(!(projectile.getOwner() instanceof LivingEntity attacker)||projectile.getDeltaMovement().lengthSqr()<.01
                    ||projectile.getDeltaMovement().dot(owner.getEyePosition().subtract(projectile.position()))<=0
                    ||owner.getBoundingBox().inflate(.5).clip(projectile.position(),projectile.position().add(projectile.getDeltaMovement().scale(4))).isEmpty()
                    ||PowerCombat.blockedEnd(level,owner,owner.getEyePosition(),projectile.position()).distanceToSqr(projectile.position())>.001)continue;
            if(refinedIntercept(owner,attacker)){projectile.discard();break;}
        }
    }
    private AutomationControls controls(LivingEntity actor){return PowerPreferences.controls(actor,family()).orElse(AutomationControls.DEFAULT);}
    private void simulateAutonomy(ServerLevel level,LivingEntity actor,boolean damageEnabled){
        var controls=controls(actor);range=Math.min(spec.number("range",32),controls.range());
        var ordered=new ArrayList<>(targets.stream().filter(t->NativeHunterAccess.isValidTarget(actor,t)
                &&actor.distanceToSqr(t)<=range*range&&PowerCombat.hasLoadedLineOfSight(actor,t)).toList());
        Comparator<LivingEntity> order=Comparator.comparingDouble(actor::distanceToSqr);
        if(controls.targets()==AutomationControls.TargetPreference.STRONGEST)order=Comparator.<LivingEntity>comparingDouble(LivingEntity::getMaxHealth).reversed().thenComparing(order);
        if(controls.targets()==AutomationControls.TargetPreference.THREATS_TO_ALLIES)order=Comparator.<LivingEntity>comparingInt(t->
                t instanceof Mob mob&&mob.getTarget()!=null&&PowerTargets.ally(actor,mob.getTarget())?0:1).thenComparing(order);
        ordered.sort(order);targets=List.copyOf(ordered);
        var roles=JudgmentAllocation.plan(controls,targets.size(),targets.stream().mapToDouble(LivingEntity::getMaxHealth).max().orElse(0),controls.counters()&&age<counterUntil);
        count=roles.size();setPos(actor.getEyePosition().add(0,.4,0));
        if(damageEnabled&&age>=charge&&age>=nextVolley&&!targets.isEmpty()&&controls.offense()
                &&roles.stream().anyMatch(r->r!=JudgmentAllocation.Role.GUARD)){
            nextVolley=age+20;
            if(PowerSustain.spend(actor,lease,controls)){
                volleyUntil=age+8;volleys++;
                level.playSound(null,blockPosition(),PowerSounds.FIRE.get(),SoundSource.PLAYERS,.5f,1.05f);
            }
        }
        var exposed=new HashSet<UUID>();int[] packed=new int[count*STRIDE];
        boolean volley=controls.offense()&&age<volleyUntil,counter=controls.counters()&&age<counterUntil;
        for(int i=0;i<count;i++){
            var role=roles.get(i);boolean bone=role==JudgmentAllocation.Role.BONE;
            var target=targets.isEmpty()?null:targets.get(i%targets.size());
            double angle=(controls.reposition()?age*.025:0)+Math.PI*2*i/Math.max(1,count);
            Vec3 origin=actor.getEyePosition().add(Math.cos(angle)*(role==JudgmentAllocation.Role.GUARD?1.2:2.4),.6+Math.sin(angle*.5)*.3,Math.sin(angle)*(role==JudgmentAllocation.Role.GUARD?1.2:2.4));
            if(bone&&target!=null)origin=target.position().add(Math.cos(angle)*.6,.1,Math.sin(angle)*.6);
            var body=bone?new AABB(origin.add(-.35,0,-.35),origin.add(.35,1.8,.35)):new AABB(origin.subtract(.35,.35,.35),origin.add(.35,.35,.35));
            boolean clear=PowerCombat.isLoadedAndUnobstructed(level,actor,body)
                    &&PowerCombat.blockedEnd(level,actor,actor.getEyePosition(),origin.add(0,bone?.5:0,0)).distanceToSqr(origin.add(0,bone?.5:0,0))<.001;
            Vec3 direction=target==null?initialAim:target.getEyePosition().subtract(origin).normalize();
            boolean active=clear&&age>=charge&&(bone?volley:role==JudgmentAllocation.Role.BLASTER&&(volley||counter));
            Vec3 end=active&&!bone?PowerCombat.blockedEnd(level,this,origin,origin.add(direction.scale(range))):origin;
            if(active&&damageEnabled)for(var victim:targets){
                if(bone?body.inflate(.4).intersects(victim.getBoundingBox()):victim.getBoundingBox().inflate(.3).clip(origin,end).isPresent())exposed.add(victim.getUUID());
            }
            int o=i*STRIDE;var delta=origin.subtract(position());
            packed[o]=(int)Math.round(delta.x*4096);packed[o+1]=(int)Math.round(delta.y*4096);packed[o+2]=(int)Math.round(delta.z*4096);
            packed[o+3]=(int)Math.round(direction.x*32767);packed[o+4]=(int)Math.round(direction.y*32767);packed[o+5]=(int)Math.round(direction.z*32767);
            packed[o+6]=(int)Math.round(origin.distanceTo(end)*4096);packed[o+7]=clear?age:-1;packed[o+8]=bone?PowerConstructEntity.BONE:PowerConstructEntity.BLASTER;
        }
        if(damageEnabled)for(var target:targets)if(exposed.contains(target.getUUID())&&lease.valid(actor)
                &&NativeHunterAccess.isValidTarget(actor,target)&&FormationCombatBudget.mayHit(actor,target.getUUID())
                &&PowerCombat.hasLoadedLineOfSight(actor,target)&&PowerTargets.hit(actor,target,damage,spec,lease))FormationCombatBudget.hit(actor,target.getUUID());
        var frame=new CompoundTag();frame.putIntArray("nodes",packed);entityData.set(FRAME,frame);
    }
    private void simulateBones(ServerLevel level,LivingEntity actor,boolean damageEnabled){
        int[] packed=new int[count*STRIDE];boolean active=age>=charge&&age<charge+duration;
        Vec3 root=bonePattern==BoneLayout.Pattern.ARMOR||bonePattern==BoneLayout.Pattern.AUTONOMOUS?actor.position().add(0,.1,0):anchor;
        boolean cataclysm=bonePattern==BoneLayout.Pattern.CATACLYSM;
        var exposed=new HashSet<UUID>();var touching=new HashSet<UUID>();
        var observed=targets.stream().filter(t->NativeHunterAccess.isValidTarget(actor,t)&&PowerCombat.hasLoadedLineOfSight(actor,t)).limit(16).toList();
        for(int i=0;i<count;i++){
            Vec3 origin=root.add(vector(BoneLayout.offset(bonePattern,i,count,point(initialAim),age,charge)));
            if(bonePattern==BoneLayout.Pattern.AUTONOMOUS&&!targets.isEmpty())origin=targets.get(i%targets.size()).position().add(0,.1,0)
                    .add(vector(BoneLayout.offset(bonePattern,i,count,point(initialAim),age,charge)));
            var body=new AABB(origin.x-.35,origin.y,origin.z-.35,origin.x+.35,origin.y+1.8,origin.z+.35);
            boolean clear=PowerCombat.isLoadedAndUnobstructed(level,actor,body)
                    &&PowerCombat.blockedEnd(level,actor,actor.getEyePosition(),origin.add(0,.5,0)).distanceToSqr(origin.add(0,.5,0))<.001;
            boolean cellActive=active;
            boolean cellVisible=true;
            int localAge=age;
            if(cataclysm){
                BlockPos floor=BlockPos.containing(origin).below();
                clear=clear&&level.hasChunkAt(floor)&&level.getBlockState(floor).isFaceSturdy(level,floor,Direction.UP);
                // No unmarked or obstructed cell may become a surprise eruption later.
                if(age==0){if(clear)cataclysmCells.set(i);}
                else if(!clear)cataclysmCells.clear(i);
                clear=clear&&cataclysmCells.get(i);
                cellActive=SkeletalCataclysmRules.active(i,age);
                cellVisible=age<SkeletalCataclysmRules.end(i);
                localAge=SkeletalCataclysmRules.localAge(i,age);
                if(clear&&damageEnabled&&age%4==0&&SkeletalCataclysmRules.marker(i,age))
                    level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,origin.x,origin.y+.12,origin.z,2,.22,.03,.22,0);
            }
            if(clear&&cellActive)for(var victim:observed){
                double horizontal=victim.position().multiply(1,0,1).distanceToSqr(root.multiply(1,0,1));
                boolean inField=horizontal<10.24&&Math.abs(victim.getY()-root.y)<2.5;
                boolean contact=body.inflate(.1).intersects(victim.getBoundingBox());
                if(contact)touching.add(victim.getUUID());
                boolean moved=bonePattern==BoneLayout.Pattern.BLUE
                        &&com.huntersandgates.families.sans.SansBoneMotionRules.voluntarilyMoving(victim,previousPositions.get(victim.getUUID()))
                        &&com.huntersandgates.families.sans.SansBoneMotionRules.ruleAllowed(this,victim);
                if((bonePattern==BoneLayout.Pattern.BLUE?inField&&moved:bonePattern==BoneLayout.Pattern.STORM?inField:contact))exposed.add(victim.getUUID());
            }
            int o=i*STRIDE;Vec3 relative=origin.subtract(position());
            packed[o]=(int)Math.round(relative.x*4096);packed[o+1]=(int)Math.round(relative.y*4096);packed[o+2]=(int)Math.round(relative.z*4096);
            packed[o+3]=0;packed[o+4]=0;packed[o+5]=32767;packed[o+6]=cellActive&&clear?8192:0;packed[o+7]=clear&&cellVisible?localAge:-1;packed[o+8]=PowerConstructEntity.BONE;
        }
        for(var victim:targets){
            if(damageEnabled&&active&&lease.valid(actor)&&NativeHunterAccess.isValidTarget(actor,victim)){
                double horizontal=victim.position().multiply(1,0,1).distanceToSqr(root.multiply(1,0,1));
                if(spec.text("mode","").equals("root")&&(bonePattern==BoneLayout.Pattern.PRISON&&horizontal<2.7
                        &&Math.abs(victim.getY()-root.y)<2.5||bonePattern==BoneLayout.Pattern.WALL&&touching.contains(victim.getUUID())))
                    PowerOperations.applyControl(actor,victim,"root",10,lease);
                if(!behavior.equals("shield")&&spec.number("damage",0)>0&&exposed.contains(victim.getUUID())&&FormationCombatBudget.mayHit(actor,victim.getUUID()))
                    if(PowerTargets.hit(actor,victim,damage,spec,lease))FormationCombatBudget.hit(actor,victim.getUUID());
            }
        }
        previousPositions.clear();for(var victim:targets)previousPositions.put(victim.getUUID(),victim.position());
        var frame=new CompoundTag();frame.putIntArray("nodes",packed);entityData.set(FRAME,frame);
    }
    private void simulateProfiled(ServerLevel level,LivingEntity actor,boolean damageEnabled){
        boolean routing=family().equals("sans")&&com.huntersandgates.families.sans.SansCorridorController.hasActiveRoute(actor,lease);
        beamPaths.clear();var continuations=new ArrayList<CorridorBeam>();
        int[] packed=new int[count*STRIDE],profiles=new int[count],charges=new int[count];
        var matrix=blasters.matrix();
        Vec3 root=matrix.active()?(matrix.follows()?actor.getEyePosition().add(0,.4,0):anchor):shape==Shape.ORBIT||shape==Shape.DOME?actor.getEyePosition().add(0,.4,0):anchor;
        var forward=point(initialAim);Map<LivingEntity,Map<Integer,Integer>> exposed=new LinkedHashMap<>();boolean firing=false;
        int windows=Math.max(1,(duration+9)/10);
        for(int i=0;i<count;i++){
            int nodeCharge=blasters.chargeTicks(i,charge);profiles[i]=blasters.profile(i).ordinal();charges[i]=nodeCharge;
            double nodeRange=blasters.range(actor,i),width=blasters.width(i),bodyRadius=.35*Math.max(1,width);
            Vec3 origin=root.add(vector(FormationLayout.offset(shape,i,count,columns,spacing,forward,matrix.active()&&!matrix.follows()?0:age)));
            int local=age-FormationLayout.offsetTicks(mode,i,gap);
            LivingEntity selected=placementTarget!=null&&level.getEntity(placementTarget) instanceof LivingEntity living?living:null;
            SansBlasterPlacement.Placement placed=null;
            if(placementDirector!=null){
                // Freeze every admitted warned origin. A rejected node cannot
                // appear late with the source's already-completed charge.
                if(age==0){
                    placedBlasters[i]=placementDirector.place(actor,selected,i,count,origin,nodeRange,nodeRange,width,nodeCharge);
                    if(placedBlasters[i]!=null)directedTargets[i]=placedBlasters[i].aimPoint();
                }
                placed=placedBlasters[i];if(placed!=null)origin=placed.origin();
            }
            boolean clear=placementDirector==null?nodeRange>0&&PowerCombat.isLoadedAndUnobstructed(level,actor,new AABB(origin.subtract(bodyRadius,bodyRadius,bodyRadius),origin.add(bodyRadius,bodyRadius,bodyRadius)))
                    &&PowerCombat.blockedEnd(level,actor,actor.getEyePosition(),origin).distanceToSqr(origin)<.001
                    :placed!=null&&(placementTarget==null||selected!=null)&&SansBlasterPlacement.valid(actor,selected,placed,nodeRange,nodeRange,width);
            Vec3 target=aimPoint;
            if(behavior.equals("shield")&&defenseAimPoint!=null)target=defenseAimPoint;
            else if((mode==Mode.INDEPENDENT||mode==Mode.TRACKING)&&!targets.isEmpty()){
                var eligible=targets.stream().filter(t->SansBlasterProfiles.observed(actor,t,nodeRange)).toList();
                if(!eligible.isEmpty()){selected=eligible.get(mode==Mode.INDEPENDENT?i%eligible.size():0);target=selected.getEyePosition();}
            }
            if(placed!=null){
                if(selected!=null&&(local<nodeCharge-4||(mode==Mode.TRACKING||mode==Mode.INDEPENDENT)&&local>=nodeCharge)){
                    Vec3 observed=placementDirector.aimPoint(actor,selected,placed.mode(),Math.max(0,nodeCharge-local));
                    if(observed!=null)directedTargets[i]=observed;
                }
                target=directedTargets[i];
            }
            if(matrix.active()){
                var candidates=targets.stream().filter(t->SansBlasterProfiles.observed(actor,t,nodeRange));
                var pool=matrix.targeting()==com.huntersandgates.families.sans.SansV2BlasterMatrix.Targeting.EXECUTION
                        ?candidates.sorted(Comparator.comparingDouble(LivingEntity::getHealth)).toList():candidates.toList();
                selected=matrix.targeting()==com.huntersandgates.families.sans.SansV2BlasterMatrix.Targeting.MANUAL||pool.isEmpty()?null:
                        pool.get(matrix.targeting()==com.huntersandgates.families.sans.SansV2BlasterMatrix.Targeting.EXECUTION?0:i%pool.size());
                if(selected==null&&matrix.targeting()==com.huntersandgates.families.sans.SansV2BlasterMatrix.Targeting.MANUAL
                        &&matrix.firing()==com.huntersandgates.families.sans.SansV2BlasterMatrix.Firing.PURSUIT&&matrixManualTarget!=null
                        &&level.getEntity(matrixManualTarget) instanceof LivingEntity marked&&SansBlasterProfiles.observed(actor,marked,nodeRange))selected=marked;
                Vec3 manual=matrix.firing()==com.huntersandgates.families.sans.SansV2BlasterMatrix.Firing.MANUAL&&local<nodeCharge-4?PowerTargets.aim(actor):initialAim;
                if(matrix.commonManualPoint())manual=aimPoint.subtract(origin).normalize();
                if(selected!=null&&matrix.firing()==com.huntersandgates.families.sans.SansV2BlasterMatrix.Firing.PURSUIT
                        &&matrix.targeting()==com.huntersandgates.families.sans.SansV2BlasterMatrix.Targeting.MANUAL)manual=selected.getEyePosition().subtract(origin).normalize();
                target=origin.add(matrix.aim(actor,selected,origin,manual,nodeCharge-local).scale(nodeRange));
            }
            var nodeForward=placed==null&&!matrix.active()?forward:point(target.subtract(origin).normalize());
            Vec3 desired=vector(FormationLayout.direction(mode,point(origin),nodeForward,point(target),i,count,Math.max(0,local-nodeCharge)));
            boolean authoredSweep=mode==Mode.SWEEP||mode==Mode.STAGGERED_SWEEP;
            if(profiledAim[i]==null)profiledAim[i]=desired;
            else if(authoredSweep&&local>=nodeCharge)profiledAim[i]=desired;
            else if(local<nodeCharge-4||(mode==Mode.TRACKING||mode==Mode.INDEPENDENT||matrix.active()&&matrix.targeting()==com.huntersandgates.families.sans.SansV2BlasterMatrix.Targeting.TRACKING)&&local>=nodeCharge)
                profiledAim[i]=SansBlasterProfiles.turn(profiledAim[i],desired,blasters.aimRadiansPerTick(i,local>=nodeCharge)*2);
            Vec3 direction=profiledAim[i],end=origin;
            boolean active=clear&&local>=nodeCharge&&local<nodeCharge+duration&&(behavior.equals("offense")||age<counterUntil);
            if(active){
                var paths=ordinaryPaths(level,actor,origin,direction,nodeRange,.3*width,routing);beamPaths.put(i,paths);
                end=paths.getFirst().end();firing=true;for(var ray:paths.stream().skip(1).toList())continuations.add(new CorridorBeam(ray.start(),ray.end(),(float)width));
                if(damageEnabled&&!behavior.equals("shield"))for(var victim:targets){
                    if(!SansBlasterProfiles.observed(actor,victim,nodeRange)
                            ||!com.huntersandgates.families.sans.SansRemoteCues.canAffect(this,victim,i))continue;
                    int phase=i*windows+(local-nodeCharge)/10;var paid=profileExposures.get(victim.getUUID());
                    if(!blasters.standardOnly()&&paid!=null&&paid.get(phase))continue;
                    if(paths.stream().anyMatch(path->victim.getBoundingBox().inflate(.3*width).clip(path.start(),path.end()).isPresent()
                            &&PowerCombat.blockedEnd(level,this,path.start(),victim.getEyePosition()).distanceToSqr(victim.getEyePosition())<.001))
                        exposed.computeIfAbsent(victim,k->new LinkedHashMap<>()).put(i,phase);
                }
            }
            int o=i*STRIDE;Vec3 relative=origin.subtract(position());
            packed[o]=(int)Math.round(relative.x*4096);packed[o+1]=(int)Math.round(relative.y*4096);packed[o+2]=(int)Math.round(relative.z*4096);
            packed[o+3]=(int)Math.round(direction.x*32767);packed[o+4]=(int)Math.round(direction.y*32767);packed[o+5]=(int)Math.round(direction.z*32767);
            packed[o+6]=(int)Math.round(origin.distanceTo(end)*4096);packed[o+7]=clear&&local>=0&&local<nodeCharge+duration?local:-1;packed[o+8]=PowerConstructEntity.BLASTER;
        }
        if(firing&&!firedSound){level.playSound(null,blockPosition(),PowerSounds.FIRE.get(),SoundSource.PLAYERS,.65f,.9f);firedSound=true;}
        if(damageEnabled)for(var exposure:exposed.entrySet()){
            var target=exposure.getKey();if(age-damagedAt.getOrDefault(target.getUUID(),-100)<10||!FormationCombatBudget.mayHit(actor,target.getUUID())
                    ||profileExposures.size()>=128&&!profileExposures.containsKey(target.getUUID()))continue;
            int[] indices=exposure.getValue().keySet().stream().mapToInt(Integer::intValue).toArray();
            double[] shares=java.util.Arrays.stream(indices).mapToDouble(i->blasters.damageMultiplier(i)/blasters.size()).toArray();
            double requested=damage*blasters.matrixDamageMultiplier()*(blasters.standardOnly()?1:java.util.Arrays.stream(shares).sum());
            if(matrix.active())requested=Math.min(requested,Math.max(0,blasters.matrixDamageBudget(damage,duration)-matrixDamageSpent.getOrDefault(target.getUUID(),0.0)));
            float submitted=(float)requested;if(submitted<=.0001)continue;
            if(blasters.aroundHits(actor,target,lease,indices,shares,()->PowerTargets.hit(actor,target,submitted,spec,lease))){
                if(matrix.active())matrixDamageSpent.merge(target.getUUID(),(double)submitted,Double::sum);
                damagedAt.put(target.getUUID(),age);FormationCombatBudget.hit(actor,target.getUUID());
                var paid=profileExposures.computeIfAbsent(target.getUUID(),key->new BitSet());for(int phase:exposure.getValue().values())paid.set(phase);
            }
        }
        var frame=new CompoundTag();frame.putIntArray("nodes",packed);frame.putIntArray("profiles",profiles);frame.putIntArray("charges",charges);entityData.set(FRAME,frame);
        syncCorridorBeams(continuations);
    }
    private void simulate(ServerLevel level,LivingEntity actor,boolean damageEnabled){
        boolean routing=family().equals("sans")&&com.huntersandgates.families.sans.SansCorridorController.hasActiveRoute(actor,lease);
        beamPaths.clear();var continuations=new ArrayList<CorridorBeam>();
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
            if(behavior.equals("shield")&&defenseAimPoint!=null)target=defenseAimPoint;
            else if((mode==Mode.INDEPENDENT||mode==Mode.TRACKING)&&!targets.isEmpty()){
                LivingEntity chosen=targets.get(mode==Mode.INDEPENDENT?i%targets.size():0);
                if(NativeHunterAccess.isValidTarget(actor,chosen))target=chosen.getEyePosition();
            }
            Vec3 direction=vector(FormationLayout.direction(mode,point(origin),forward,point(target),i,count,Math.max(0,local-charge)));
            Vec3 end=origin;boolean active=clear&&local>=charge&&local<charge+duration&&(behavior.equals("offense")||age<counterUntil);
            if(active){
                var paths=ordinaryPaths(level,actor,origin,direction,range,.3,routing);beamPaths.put(i,paths);
                end=paths.getFirst().end();firing=true;for(var ray:paths.stream().skip(1).toList())continuations.add(new CorridorBeam(ray.start(),ray.end(),1));
                if(damageEnabled&&!behavior.equals("shield")&&(behavior.equals("offense")||age<counterUntil))for(var victim:targets){
                    if(exposed.contains(victim.getUUID())||!NativeHunterAccess.isValidTarget(actor,victim))continue;
                    if(routing&&!com.huntersandgates.families.sans.SansRemoteCues.canAffect(this,victim,i))continue;
                    if(paths.stream().anyMatch(path->victim.getBoundingBox().inflate(.3).clip(path.start(),path.end()).isPresent()
                            &&PowerCombat.blockedEnd(level,this,path.start(),victim.getEyePosition()).distanceToSqr(victim.getEyePosition())<.001))exposed.add(victim.getUUID());
                }
            }
            int o=i*STRIDE;Vec3 relative=origin.subtract(position());
            packed[o]=(int)Math.round(relative.x*4096);packed[o+1]=(int)Math.round(relative.y*4096);packed[o+2]=(int)Math.round(relative.z*4096);
            packed[o+3]=(int)Math.round(direction.x*32767);packed[o+4]=(int)Math.round(direction.y*32767);packed[o+5]=(int)Math.round(direction.z*32767);
            packed[o+6]=(int)Math.round(origin.distanceTo(end)*4096);packed[o+7]=clear&&local>=0&&local<charge+duration?local:-1;
            packed[o+8]=PowerConstructEntity.BLASTER;
        }
        if(firing&&!firedSound){level.playSound(null,blockPosition(),PowerSounds.FIRE.get(),SoundSource.PLAYERS,.65f,.9f);firedSound=true;}
        // Shared exposure budget: convergence never multiplies damage by the visible skull count.
        if(damageEnabled)for(var target:targets){
            if(!exposed.contains(target.getUUID())||age-damagedAt.getOrDefault(target.getUUID(),-100)<10
                    ||!FormationCombatBudget.mayHit(actor,target.getUUID()))continue;
            if(PowerTargets.hit(actor,target,damage,spec,lease)){damagedAt.put(target.getUUID(),age);FormationCombatBudget.hit(actor,target.getUUID());}
        }
        damagedAt.entrySet().removeIf(e->age-e.getValue()>100);
        var frame=new CompoundTag();frame.putIntArray("nodes",packed);entityData.set(FRAME,frame);
        syncCorridorBeams(continuations);
    }
    private List<com.huntersandgates.families.sans.SansCorridorGeometry.Segment> ordinaryPaths(ServerLevel level,LivingEntity actor,Vec3 origin,Vec3 direction,double distance,double radius,boolean routing){
        return routing?com.huntersandgates.families.sans.SansCorridorController.trace(actor,lease,origin,direction,distance,radius,Set.of()).segments()
                :List.of(new com.huntersandgates.families.sans.SansCorridorGeometry.Segment(origin,PowerCombat.blockedEnd(level,this,origin,origin.add(direction.scale(distance)))));
    }
    private void publishOrdinaryCues(LivingEntity actor){
        if(!com.huntersandgates.families.sans.SansRemoteCues.due(this))return;
        var level=(ServerLevel)level();boolean routing=family().equals("sans")&&com.huntersandgates.families.sans.SansCorridorController.hasActiveRoute(actor,lease);
        var cues=new ArrayList<com.huntersandgates.families.sans.SansRemoteCues.Node>();var nodes=visualNodes();
        for(int i=0;i<nodes.size();i++){
            var node=nodes.get(i);int local=age-FormationLayout.offsetTicks(mode,i,gap),nodeCharge=visualCharge(i);
            if(!node.enabled()||local<0||local>=nodeCharge+duration)continue;
            double reach=profiled?blasters.range(actor,i):range,width=profiled?blasters.width(i):1;
            var paths=local<nodeCharge?ordinaryPaths(level,actor,node.position(),node.direction(),reach,.3*width,routing):beamPaths.getOrDefault(i,List.of());
            float preview=paths.isEmpty()?0:(float)paths.getFirst().length();
            var extras=paths.stream().skip(1).map(ray->new com.huntersandgates.families.sans.SansRemoteCues.Ray(ray.start(),ray.end())).toList();
            cues.add(new com.huntersandgates.families.sans.SansRemoteCues.Node(i,node.position(),node.direction(),node.length(),preview,local,nodeCharge,
                    visualProfile(i),(float)width,PowerConstructEntity.BLASTER,extras));
        }
        com.huntersandgates.families.sans.SansRemoteCues.publish(this,actor.getUUID(),sourceAbility(),appearance(),cues);
    }
    private int readyProfileNode(){
        for(int i=0;i<count;i++){
            int local=age-FormationLayout.offsetTicks(mode,i,gap),ready=blasters.chargeTicks(i,charge);
            if(!profiledDefenses.get(i)&&local>=ready&&local<ready+duration)return i;
        }
        return -1;
    }
    private boolean ready(LivingEntity actor){
        return !isRemoved()&&(profiled?readyProfileNode()>=0:age>=charge&&age<charge+duration)&&(isAutonomous()?controls(actor).defense()&&age-lastReaction>=20:reactions<count)&&lease!=null&&lease.valid(actor)
                &&!PowerOperations.suppressed(actor)&&actor.distanceToSqr(this)<=96*96;
    }
    private boolean reaction(LivingEntity actor,LivingEntity attacker,Vec3 intercept){
        if(!ready(actor)||!NativeHunterAccess.isValidTarget(actor,attacker)||!PowerCombat.hasLoadedLineOfSight(actor,attacker)
                ||!FormationCombatBudget.mayReact(actor)||isAutonomous()&&!PowerSustain.spend(actor,lease,controls(actor)))return false;
        FormationCombatBudget.react(actor);lastReaction=age;
        if(profiled)profiledDefenses.set(readyProfileNode());
        reactions++;lastThreat=attacker.getUUID();defenseAimPoint=intercept;
        if(!isAutonomous()||controls(actor).counters())counterUntil=age+12;
        com.huntersandgates.progression.PowerMasteryEvents.defended(actor,attacker,sourceAbility(),
                com.huntersandgates.progression.MasteryEvidence.Kind.INTERCEPT,1);
        return true;
    }
    private void interceptProjectiles(ServerLevel level,LivingEntity actor){
        var protectedActors=isAutonomous()&&controls(actor).protectAllies()?PowerTargets.allies(actor,6):List.of(actor);
        // Do not destroy recoverable tridents, fishing hooks or teleport items.
        for(var projectile:level.getEntitiesOfClass(Projectile.class,actor.getBoundingBox().inflate(8),p->!p.isRemoved()
                &&!(p instanceof ThrownTrident)&&!(p instanceof FishingHook)&&!(p instanceof ThrownEnderpearl)).stream().limit(16).toList()){
            if(!(projectile.getOwner() instanceof LivingEntity attacker)||projectile.getDeltaMovement().lengthSqr()<.01
                    ||protectedActors.stream().noneMatch(p->projectile.getDeltaMovement().dot(p.getEyePosition().subtract(projectile.position()))>0
                        &&p.getBoundingBox().inflate(.5).clip(projectile.position(),projectile.position().add(projectile.getDeltaMovement().scale(5))).isPresent())
                    ||PowerCombat.blockedEnd(level,this,position(),projectile.position()).distanceToSqr(projectile.position())>.001)continue;
            if(reaction(actor,attacker,projectile.position())){projectile.discard();break;}
        }
    }
    private boolean protects(LivingEntity owner,LivingEntity victim){
        return owner==victim||isAutonomous()&&controls(owner).protectAllies()&&PowerTargets.ally(owner,victim)
                &&owner.distanceToSqr(victim)<=36&&PowerCombat.hasLoadedLineOfSight(owner,victim);
    }
    private float evade(LivingEntity actor,LivingEntity attacker,float amount){
        if(!isAutonomous()||!ready(actor)||actor.isPassenger()||!FormationCombatBudget.mayReact(actor))return 0;
        var controls=controls(actor);boolean emergency=amount>=actor.getHealth()+actor.getAbsorptionAmount()||actor.getHealth()<=actor.getMaxHealth()*.25;
        if(emergency?(!controls.emergency()||emergencies>=1):(!controls.reposition()||evasions>=4||age-lastEvasion<40||actor.distanceToSqr(attacker)>9))return 0;
        var before=actor.position();var away=before.subtract(attacker.position()).multiply(1,0,1).normalize();
        if(away.lengthSqr()<.5)away=new Vec3(0,0,-1);var side=new Vec3(-away.z,0,away.x);
        for(var direction:List.of(away,side,side.scale(-1),away.add(side).normalize(),away.subtract(side).normalize())){
            var destination=before.add(direction.scale(emergency?5:1.5));
            if(!PowerTargets.standable(actor,destination))continue;
            if(!PowerSustain.spend(actor,lease,controls))return 0;
            if(!PowerTargets.safeTeleport(actor,destination,lease))return 0;
            FormationCombatBudget.react(actor);lastReaction=age;lastEvasion=age;if(emergency)emergencies++;else evasions++;
            float blocked=Math.min(amount,emergency?1024:12);
            com.huntersandgates.progression.PowerMasteryEvents.defended(actor,attacker,sourceAbility(),com.huntersandgates.progression.MasteryEvidence.Kind.DODGE,blocked);
            PowerEffectEntity.spawnShortcut(actor,sourceAbility(),before.add(0,1,0),actor.position().add(0,1,0),AppearanceProfiles.snapshotForCast(actor));return blocked;
        }
        return 0;
    }
    /** A finite charged skull intercepts a supported real attack, then may counter on a later simulation tick. */
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void incoming(LivingIncomingDamageEvent event){
        if(event.isCanceled()||event.getEntity().level().isClientSide||!Float.isFinite(event.getAmount())||event.getAmount()<=0
                ||event.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)
                ||!(event.getSource().getEntity() instanceof LivingEntity attacker))return;
        var actor=event.getEntity();var defenders=DEFENSES.get(actor);
        var direct=event.getSource().getDirectEntity();
        if(!(direct instanceof Projectile)&&!(direct==attacker&&attacker.distanceToSqr(actor)<=16))return;
        var candidates=new ArrayList<PowerFormationEntity>();if(defenders!=null){defenders.removeIf(Entity::isRemoved);candidates.addAll(defenders);}
        candidates.addAll(actor.level().getEntitiesOfClass(PowerFormationEntity.class,actor.getBoundingBox().inflate(8),f->f.isAutonomous()&&!f.isRemoved()&&!candidates.contains(f)).stream().limit(8).toList());
        for(var formation:candidates){
            var owner=formation.ownerId==null?null:((ServerLevel)actor.level()).getEntity(formation.ownerId);
            if(!(owner instanceof LivingEntity source)||!formation.protects(source,actor))continue;
            if(formation.refinement!=null){
                if(source instanceof ServerPlayer player&&source==actor&&formation.refinementMode()==SansSustainedProfiles.Mode.GUARDIAN
                        &&eligibleGuardianDamage(event)&&formation.refinedIntercept(player,attacker)){
                    event.setCanceled(true);break;
                }
                continue;
            }
            float dodged=source==actor?formation.evade(source,attacker,event.getAmount()):0;
            if(dodged>0){event.setAmount(event.getAmount()-dodged);if(event.getAmount()<=0)event.setCanceled(true);break;}
            if(!formation.reaction(source,attacker,attacker.getEyePosition()))continue;
            float blocked=(float)Math.min(event.getAmount(),formation.spec.number("capacity",10));
            event.setAmount(event.getAmount()-blocked);if(event.getAmount()<=0)event.setCanceled(true);
            break;
        }
        if(defenders!=null&&defenders.isEmpty())DEFENSES.remove(actor);
    }
    private static boolean eligibleGuardianDamage(LivingIncomingDamageEvent event){
        var source=event.getSource();
        if(source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_SHIELD)||source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_ARMOR)
                ||source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)||source.is(net.minecraft.tags.DamageTypeTags.IS_EXPLOSION)
                ||source.is(net.minecraft.tags.DamageTypeTags.IS_FIRE)||source.is(yesman.epicfight.world.damagesource.EpicFightDamageTypeTags.UNBLOCKALBE))return false;
        var direct=source.getDirectEntity();
        if(direct instanceof Projectile projectile)return supportedArrow(projectile);
        return direct==source.getEntity()&&direct instanceof LivingEntity attacker&&attacker.distanceToSqr(event.getEntity())<=16
                &&!source.is(net.minecraft.world.damagesource.DamageTypes.MAGIC)&&!source.is(net.minecraft.tags.DamageTypeTags.IS_PROJECTILE);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void refinedArmor(LivingDamageEvent.Pre event){
        if(!(event.getEntity() instanceof ServerPlayer owner)||event.getNewDamage()<=0
                ||event.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)
                ||event.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_RESISTANCE)
                ||!(event.getSource().getEntity() instanceof LivingEntity attacker)||!NativeHunterAccess.isValidTarget(owner,attacker))return;
        var sources=DEFENSES.get(owner);if(sources==null)return;
        for(var source:sources)if(source.refinementMode()==SansSustainedProfiles.Mode.ARMOR&&source.age>=source.charge
                &&source.fundedActive()&&source.leaseValid()){
            event.setNewDamage(event.getNewDamage()*.85f);break;
        }
    }
    public static void clearDefenses(LivingEntity actor){DEFENSES.remove(actor);FormationCombatBudget.clear(actor);}
    @Override public void remove(RemovalReason reason){
        SansFormationAdmission.release(this);
        com.huntersandgates.families.sans.SansBoneMotionRules.remove(this);
        if(refinementFunding!=null){
            var owner=refinementFunding.owner();refinementFunding.retire();SansCombatStates.remove(owner,this);
            var sources=REFINEMENTS.get(owner);if(sources!=null){sources.remove(this);if(sources.isEmpty())REFINEMENTS.remove(owner);}
            var defenses=DEFENSES.get(owner);if(defenses!=null){defenses.remove(this);if(defenses.isEmpty())DEFENSES.remove(owner);}
            refinementBones.forEach(PowerConstructEntity::discard);refinementBones.clear();refinementShots.clear();
            if(refinementAura!=null)refinementAura.discard();
        }
        if(level() instanceof ServerLevel level&&ownerId!=null&&lease!=null&&level.getEntity(ownerId) instanceof LivingEntity owner)
            PowerOperations.releaseControls(owner,lease);
        super.remove(reason);
    }
    private static Point point(Vec3 v){return new Point(v.x,v.y,v.z);}
    private static Vec3 vector(Point p){return new Vec3(p.x(),p.y(),p.z());}
    @Override public AABB getBoundingBoxForCulling(){
        AABB bounds=getBoundingBox().inflate(80);
        for(var node:visualNodes())if(node.enabled())bounds=bounds.minmax(new AABB(node.position(),node.position().add(node.direction().scale(node.length()))).inflate(2));
        for(var ray:visualCorridorBeams())bounds=bounds.minmax(new AABB(ray.start(),ray.end()).inflate(2));
        return bounds;
    }
    @Override public boolean shouldRenderAtSqrDistance(double distance){
        double range=128+visualNodes().stream().mapToDouble(Node::length).max().orElse(0);return distance<range*range;
    }
    @Override protected void readAdditionalSaveData(CompoundTag tag){ownerId=null;}
    @Override protected void addAdditionalSaveData(CompoundTag tag){}
    @Override public boolean isPickable(){return false;}
}
