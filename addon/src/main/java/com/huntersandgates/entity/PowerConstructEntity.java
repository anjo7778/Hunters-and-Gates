package com.huntersandgates.entity;

import com.huntersandgates.destruction.DestructionProfile;
import com.huntersandgates.destruction.DestructionService;
import java.nio.charset.StandardCharsets;
import com.huntersandgates.appearance.AppearanceProfiles;
import com.huntersandgates.appearance.SansAppearance;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.families.sans.SansBlasterProfiles;
import com.huntersandgates.families.sans.SansBlasterPlacement;
import com.huntersandgates.power.NativeCastCommits;
import java.util.Comparator;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Short-lived server-authoritative magical constructs with standalone visual assets.
 */
public final class PowerConstructEntity extends Entity implements software.bernie.geckolib.animatable.GeoEntity,com.huntersandgates.platform.extensions.BoundedFamilyConstruct {
    public static final int BONE = 0;
    public static final int SWORD = 1;
    public static final int BLASTER = 2;
    public static final int SPELL=3,SPELL_BEAM=4;
    private static final EntityDataAccessor<String> FAMILY=SynchedEntityData.defineId(PowerConstructEntity.class,EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> SOURCE=SynchedEntityData.defineId(PowerConstructEntity.class,EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> MODE=SynchedEntityData.defineId(PowerConstructEntity.class,EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(PowerConstructEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> FLYING = SynchedEntityData.defineId(PowerConstructEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> AGE = SynchedEntityData.defineId(PowerConstructEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> BEAM_LENGTH = SynchedEntityData.defineId(PowerConstructEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> CHARGE = SynchedEntityData.defineId(PowerConstructEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> PROFILE=SynchedEntityData.defineId(PowerConstructEntity.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> PROFILE_ADMITTED=SynchedEntityData.defineId(PowerConstructEntity.class,EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> AIM_X=SynchedEntityData.defineId(PowerConstructEntity.class,EntityDataSerializers.FLOAT),AIM_Y=SynchedEntityData.defineId(PowerConstructEntity.class,EntityDataSerializers.FLOAT),AIM_Z=SynchedEntityData.defineId(PowerConstructEntity.class,EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> MUZZLE_X=SynchedEntityData.defineId(PowerConstructEntity.class,EntityDataSerializers.FLOAT),MUZZLE_Y=SynchedEntityData.defineId(PowerConstructEntity.class,EntityDataSerializers.FLOAT),MUZZLE_Z=SynchedEntityData.defineId(PowerConstructEntity.class,EntityDataSerializers.FLOAT);
    // Immutable appearance snapshot, sent as ordinary tracked entity data once.
    private static final EntityDataAccessor<String> SANS_VISUAL = SynchedEntityData.defineId(PowerConstructEntity.class, EntityDataSerializers.STRING);
    // Client-only presentation association. Never used for damage or ownership checks.
    private static final EntityDataAccessor<java.util.Optional<UUID>> VISUAL_OWNER = SynchedEntityData.defineId(PowerConstructEntity.class, EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<Integer> EYE_LIFE = SynchedEntityData.defineId(PowerConstructEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<CompoundTag> CORRIDOR_RAYS=SynchedEntityData.defineId(PowerConstructEntity.class,EntityDataSerializers.COMPOUND_TAG);
    private String cachedVisualEncoding = "";
    private SansAppearance cachedVisual = SansAppearance.CLASSIC;
    private final software.bernie.geckolib.animatable.instance.AnimatableInstanceCache animations=software.bernie.geckolib.util.GeckoLibUtil.createInstanceCache(this);
    private UUID ownerId;
    private UUID castSession;
    private float damage;
    private int age;
    private int slot;
    private Vec3 aim = new Vec3(0, 0, 1);
    private String familyId;
    private String abilityId;
    private boolean npcOwner;
    private int lifetime=70,chargeTicks=24,durationTicks=7,intervalTicks=7;
    private double beamRange=24,projectileSpeed=1.25;
    private double projectilePathLeft=1024;
    private final java.util.Set<UUID> projectileCorridors=new java.util.HashSet<>();
    private com.huntersandgates.platform.PowerCatalog.Step specification;
    private com.huntersandgates.platform.PowerEngine.StepLease lease;
    private SansBlasterProfiles.Quote blasters;private UUID blasterTarget;private boolean profiled;
    private SansBlasterPlacement.Director placementDirector;private SansBlasterPlacement.Placement placedBlaster;
    private double presentationWidth=-1;
    private int formationCount=3,pierce=1;
    private String formationMode="";
    private final java.util.Set<UUID> struck=new java.util.HashSet<>();

    public PowerConstructEntity(EntityType<? extends PowerConstructEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    public static PowerConstructEntity create(ServerPlayer owner, int kind, Vec3 position, Vec3 aim, float damage, int slot) {
        return create(owner,kind==SWORD?PowerFamily.SPIRIT_ARSENAL:PowerFamily.SANS,kind,position,aim,damage,slot);
    }
    public static PowerConstructEntity create(LivingEntity owner,PowerFamily family,int kind,Vec3 position,Vec3 aim,float damage,int slot) {
        return create(owner,family,com.huntersandgates.platform.PowerEngine.currentAbility(owner),kind,position,aim,damage,slot);
    }
    public static PowerConstructEntity create(LivingEntity owner,PowerFamily family,String abilityId,int kind,Vec3 position,Vec3 aim,float damage,int slot) {
        PowerConstructEntity entity = new PowerConstructEntity(PowerEntities.CONSTRUCT.get(), owner.level());
        entity.familyId=family.id();
        entity.abilityId=abilityId;
        entity.npcOwner=owner instanceof net.solocraft.entity.HunterEntity;
        entity.entityData.set(FAMILY,family.id());
        entity.entityData.set(SOURCE,abilityId==null?"":abilityId);
        entity.ownerId = owner.getUUID();
        if(owner instanceof net.solocraft.entity.HunterEntity){
            var ability=abilityId==null?null:com.huntersandgates.platform.PowerCatalog.get().abilities().get(abilityId);
            var operator=kind==BONE||kind==SPELL?com.huntersandgates.platform.PowerCatalog.Operator.PROJECTILE
                    :kind==SWORD?com.huntersandgates.platform.PowerCatalog.Operator.FORMATION
                    :com.huntersandgates.platform.PowerCatalog.Operator.BEAM;
            if(!PowerCombat.canUseAbility(owner,abilityId)||ability==null||!ability.family().equals(family.id())
                    ||!com.huntersandgates.platform.PowerEngine.definesOperator(owner,abilityId,operator)){
                entity.discard();return entity;
            }
        }
        entity.castSession = PowerCombat.castSession(owner);
        PowerCombat.trackConstruct(owner,entity);
        entity.entityData.set(KIND, kind);
        if(PowerFamily.SANS.equals(family)&&kind!=SWORD) {
            entity.entityData.set(SANS_VISUAL,AppearanceProfiles.snapshotForCast(owner).encode());
            if(owner instanceof ServerPlayer){
                entity.entityData.set(VISUAL_OWNER,java.util.Optional.of(owner.getUUID()));
                entity.refreshEyeLifetime();
            }
        }
        entity.damage = damage;
        entity.slot = slot;
        entity.aim = aim.normalize();
        entity.entityData.set(AIM_X,(float)entity.aim.x);entity.entityData.set(AIM_Y,(float)entity.aim.y);entity.entityData.set(AIM_Z,(float)entity.aim.z);
        entity.setPos(position);
        entity.face(entity.aim);
        if (kind == BONE||kind==SPELL) {
            entity.entityData.set(FLYING, true);
            entity.setDeltaMovement(entity.aim.scale(1.1));
        }
        return entity;
    }
    public PowerConstructEntity configure(com.huntersandgates.platform.PowerCatalog.Step spec) {
        if(isRemoved())return this;
        if(npcOwner){
            Entity source=level() instanceof ServerLevel level&&ownerId!=null?level.getEntity(ownerId):null;
            if(!(source instanceof LivingEntity actor)||!PowerCombat.canUseStep(actor,abilityId,spec)){
                discard();return this;
            }
        }
        Entity owner=level() instanceof ServerLevel level&&ownerId!=null?level.getEntity(ownerId):null;
        if(owner instanceof LivingEntity actor)lease=com.huntersandgates.platform.PowerEngine.lease(actor,abilityId,spec);
        if(npcOwner&&lease==null){discard();return this;}
        specification=spec;formationCount=spec.integer("count",3);formationMode=spec.text("mode","");pierce=spec.integer("pierce",1);
        entityData.set(MODE,formationMode);
        lifetime=spec.integer("lifetime",70);chargeTicks=spec.integer("charge_ticks",kind()==SWORD?16:24);
        durationTicks=spec.integer("duration_ticks",7);intervalTicks=spec.integer("interval_ticks",7);
        beamRange=spec.number("range",24);projectileSpeed=spec.number("speed",kind()==BONE?1.1:1.25);
        if(kind()==BLASTER&&familyId.equals("sans")&&lease!=null&&owner instanceof LivingEntity actor){
            blasters=lease.blasters();profiled=blasters.modified();
            if(profiled){
                if(slot>=blasters.size()||!blasters.eligible(actor)){discard();return this;}
                chargeTicks=blasters.chargeTicks(slot,chargeTicks);beamRange=blasters.range(actor,slot);
                lifetime=Math.max(lifetime,chargeTicks+durationTicks+1);damage*=blasters.damageMultiplier(slot);
                entityData.set(PROFILE,blasters.profile(slot).ordinal());entityData.set(PROFILE_ADMITTED,false);
                var target=SansBlasterProfiles.aimed(actor,beamRange);if(target!=null)blasterTarget=target.getUUID();
                if(blasters.placement().mode()!=SansBlasterPlacement.Mode.PERSONAL){
                    if(lease.nativeCastIdentity()==null){discard();return this;}
                    placementDirector=SansBlasterPlacement.forQuote(blasters,lease.nativeCastIdentity());
                    placedBlaster=placementDirector.place(actor,target,slot,blasters.size(),position(),beamRange,beamRange,blasters.width(slot),chargeTicks);
                    if(placedBlaster==null){discard();return this;}
                    // Keep the admitted entity beside its owner for tracking and
                    // allocation. Its synchronized muzzle is the actual ray origin.
                    Vec3 offset=placedBlaster.origin().subtract(position());
                    entityData.set(MUZZLE_X,(float)offset.x);entityData.set(MUZZLE_Y,(float)offset.y);entityData.set(MUZZLE_Z,(float)offset.z);
                    placedBlaster=new SansBlasterPlacement.Placement(muzzlePosition(),placedBlaster.aimPoint(),placedBlaster.mode());
                    aim=placedBlaster.aimPoint().subtract(muzzlePosition()).normalize();
                    entityData.set(AIM_X,(float)aim.x);entityData.set(AIM_Y,(float)aim.y);entityData.set(AIM_Z,(float)aim.z);face(aim);
                }
                double radius=.35*Math.max(1,blasters.width(slot));
                if(!PowerCombat.isLoadedAndUnobstructed((ServerLevel)level(),actor,new AABB(muzzlePosition().subtract(radius,radius,radius),muzzlePosition().add(radius,radius,radius)))
                        ||!com.huntersandgates.families.sans.SansFormationAdmission.reserve(actor,lease,this,1)
                        ||!NativeCastCommits.stageProfile(actor,lease,this,()->entityData.set(PROFILE_ADMITTED,true))){discard();return this;}
            }
        }
        entityData.set(CHARGE,chargeTicks);
        refreshEyeLifetime();
        if(kind()==BONE||kind()==SPELL){setDeltaMovement(aim.scale(projectileSpeed));projectilePathLeft=Math.min(1024,lifetime*projectileSpeed);}return this;
    }
    /** A paid eight-bone refinement keeps the exact original source and its revocable native permission. */
    public boolean inheritPaidSource(LivingEntity owner,com.huntersandgates.platform.PowerEngine.StepLease source){
        if(source==null||kind()!=BONE||slot<0||slot>=8||!ownedBy(owner)||!source.valid(owner)
                ||source.nativeCastIdentity()==null||source.step()!=specification||!source.abilityId().equals(abilityId)
                ||source.refinement().mode()!=com.huntersandgates.families.sans.SansSustainedProfiles.Mode.BONE_BARRAGE
                ||isRemoved()||isAddedToLevel())return false;
        lease=source;return true;
    }

    private void refreshEyeLifetime(){
        if(visualOwner().isEmpty())return;
        long active=kind()==BLASTER?Math.min((long)lifetime+1,(long)chargeTicks+durationTicks):Math.min((long)lifetime+1,12L);
        entityData.set(EYE_LIFE,(int)Math.max(0,Math.min(200L,active)));
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(KIND, BONE);
        builder.define(FLYING, false);
        builder.define(AGE,0);builder.define(BEAM_LENGTH,0f);
        builder.define(CHARGE,24);
        builder.define(PROFILE,0);builder.define(PROFILE_ADMITTED,true);
        builder.define(SANS_VISUAL,SansAppearance.CLASSIC.encode());
        builder.define(VISUAL_OWNER,java.util.Optional.empty());
        builder.define(EYE_LIFE,0);
        builder.define(CORRIDOR_RAYS,new CompoundTag());
        builder.define(AIM_X,0f);builder.define(AIM_Y,0f);builder.define(AIM_Z,1f);
        builder.define(MUZZLE_X,0f);builder.define(MUZZLE_Y,0f);builder.define(MUZZLE_Z,0f);
        builder.define(FAMILY,"sans");
        builder.define(SOURCE,"");
        builder.define(MODE,"");
    }

    public int kind() { return entityData.get(KIND); }
    public boolean flying() { return entityData.get(FLYING); }
    public String family(){return entityData.get(FAMILY);}
    public String sourceAbility(){return entityData.get(SOURCE);}
    public String mode(){return entityData.get(MODE);}
    public boolean beam(){return kind()==BLASTER||kind()==SPELL_BEAM;}
    public int chargeTicks(){return entityData.get(CHARGE);}
    public boolean renderAdmitted(){return entityData.get(PROFILE_ADMITTED)&&!isRemoved();}
    public SansBlasterProfiles.Profile blasterProfile(){return SansBlasterProfiles.Profile.values()[Math.max(0,Math.min(3,entityData.get(PROFILE)))];}
    public double blasterWidth(){return presentationWidth>0?presentationWidth:blasterProfile().width;}
    public void presentBlasterProfile(int ordinal){if(!level().isClientSide)throw new IllegalStateException("Presentation-only profile");entityData.set(PROFILE,Math.max(0,Math.min(3,ordinal)));presentationWidth=-1;}
    public void presentBlasterProfile(int ordinal,double actualWidth){
        presentBlasterProfile(ordinal);
        if(!Double.isFinite(actualWidth)||actualWidth<=0||actualWidth>1.5)throw new IllegalArgumentException("Unbounded presentation width");
        presentationWidth=actualWidth;
    }
    public boolean ownedBy(LivingEntity player) { return player.getUUID().equals(ownerId); }
    public String abilityId() { return abilityId; }
    public int visualAge(){return entityData.get(AGE);}
    /** Client-only presentation instance; it is never spawned, ticked, saved or used for collision. */
    public void presentFormationNode(String family,String source,Vec3 origin,Vec3 direction,float length,int localAge,int charge,
                                     SansAppearance appearance,java.util.Optional<UUID> owner){
        if(!level().isClientSide)throw new IllegalStateException("Formation presentation cannot alter a server construct");
        entityData.set(KIND,BLASTER);entityData.set(FAMILY,family);entityData.set(SOURCE,source);
        entityData.set(AGE,localAge);entityData.set(CHARGE,charge);entityData.set(BEAM_LENGTH,length);
        entityData.set(AIM_X,(float)direction.x);entityData.set(AIM_Y,(float)direction.y);entityData.set(AIM_Z,(float)direction.z);
        entityData.set(SANS_VISUAL,appearance.encode());entityData.set(VISUAL_OWNER,owner);entityData.set(EYE_LIFE,Math.min(200,charge+30));
        tickCount=localAge;setPos(origin);xo=origin.x;yo=origin.y;zo=origin.z;
        face(direction);yRotO=getYRot();xRotO=getXRot();
    }
    public void presentBoneFieldNode(String family,String source,Vec3 origin,int age,int charge,SansAppearance appearance){
        presentFormationNode(family,source,origin,new Vec3(0,0,1),0,age,charge,appearance,java.util.Optional.empty());
        entityData.set(KIND,BONE);entityData.set(EYE_LIFE,0);
    }
    public void presentAutonomous(boolean autonomous){
        if(!level().isClientSide)throw new IllegalStateException("Presentation is client-only");
        entityData.set(MODE,autonomous?"absolute_judgment":"");
    }
    /** Only present on an actual player-owned Sans construct. */
    public java.util.Optional<UUID> visualOwner(){return entityData.get(VISUAL_OWNER);}
    public int visualEyeLifetime(){return entityData.get(EYE_LIFE);}
    public float beamLength(){return entityData.get(BEAM_LENGTH);}
    public int visualChargeTicks(){return Math.max(1,entityData.get(CHARGE));}
    public SansAppearance visualAppearance(){
        String raw=entityData.get(SANS_VISUAL);
        if(!raw.equals(cachedVisualEncoding)){
            cachedVisualEncoding=raw;
            cachedVisual=SansAppearance.decode(raw).orElse(SansAppearance.CLASSIC);
        }
        return cachedVisual;
    }
    public Vec3 visualDirection(){if(beam())return new Vec3(entityData.get(AIM_X),entityData.get(AIM_Y),entityData.get(AIM_Z)).normalize();double y=Math.toRadians(getYRot()),p=Math.toRadians(getXRot());return new Vec3(Math.sin(y)*Math.cos(p),-Math.sin(p),Math.cos(y)*Math.cos(p));}
    public Vec3 muzzlePosition(){return position().add(entityData.get(MUZZLE_X),entityData.get(MUZZLE_Y),entityData.get(MUZZLE_Z));}
    public java.util.List<com.huntersandgates.families.sans.SansRemoteCues.Ray> visualCorridorRays(){
        int[] values=entityData.get(CORRIDOR_RAYS).getIntArray("rays");if(values.length%6!=0||values.length>12)return java.util.List.of();
        var result=new java.util.ArrayList<com.huntersandgates.families.sans.SansRemoteCues.Ray>();
        for(int i=0;i<values.length;i+=6)result.add(new com.huntersandgates.families.sans.SansRemoteCues.Ray(
                position().add(values[i]/4096.0,values[i+1]/4096.0,values[i+2]/4096.0),position().add(values[i+3]/4096.0,values[i+4]/4096.0,values[i+5]/4096.0)));
        return java.util.List.copyOf(result);
    }
    private void syncCorridorRays(java.util.List<com.huntersandgates.families.sans.SansCorridorGeometry.Segment> rays){
        if(rays.size()>2)throw new IllegalArgumentException("At most two continuation rays");int[] values=new int[rays.size()*6];
        for(int i=0;i<rays.size();i++){var start=rays.get(i).start().subtract(position());var end=rays.get(i).end().subtract(position());
            double[] points={start.x,start.y,start.z,end.x,end.y,end.z};for(int j=0;j<6;j++)values[i*6+j]=(int)Math.round(points[j]*4096);}
        var frame=new CompoundTag();frame.putIntArray("rays",values);entityData.set(CORRIDOR_RAYS,frame);
    }
    @Override public software.bernie.geckolib.animatable.instance.AnimatableInstanceCache getAnimatableInstanceCache(){return animations;}
    @Override public void registerControllers(software.bernie.geckolib.animation.AnimatableManager.ControllerRegistrar controllers){
        controllers.add(new software.bernie.geckolib.animation.AnimationController<>(this,"cast",0,state->{
            state.getController().setAnimationSpeed(20.0/Math.max(1,entityData.get(CHARGE)));
            if(kind()!=BLASTER)return state.setAndContinue(software.bernie.geckolib.animation.RawAnimation.begin().thenPlayAndHold("fadeIn"));
            if(mode().equals("absolute_judgment"))return state.setAndContinue(software.bernie.geckolib.animation.RawAnimation.begin()
                    .thenPlayAndHold(beamLength()>0?"fire":"charge"));
            return state.setAndContinue(software.bernie.geckolib.animation.RawAnimation.begin().thenPlay("charge").thenPlayAndHold("fire"));
        }));
    }
    @Override public AABB getBoundingBoxForCulling(){
        AABB bounds=beam()?getBoundingBox().inflate(2).minmax(new AABB(muzzlePosition(),muzzlePosition().add(visualDirection().scale(beamLength()))).inflate(2)):super.getBoundingBoxForCulling().inflate(.6);
        for(var ray:visualCorridorRays())bounds=bounds.minmax(new AABB(ray.start(),ray.end()).inflate(2));return bounds;
    }
    @Override public boolean shouldRenderAtSqrDistance(double distance){double reach=96+beamLength();return distance<reach*reach;}

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        if(profiled&&level.getEntity(ownerId) instanceof LivingEntity pendingOwner&&lease.profilePending(pendingOwner))return;
        age++;
        entityData.set(AGE,age);
        Entity owner = ownerId == null ? null : level.getEntity(ownerId);
        if (!(owner instanceof LivingEntity player) || !PowerCombat.eligible(player,PowerFamily.fromId(familyId).orElse(null))
                || !PowerCombat.canUseAbility(player,abilityId)
                || lease!=null&&!lease.valid(player)
                || !PowerCombat.isCurrentSession(player, castSession) || age > lifetime) {
            discard();
            return;
        }
        if (beam()) {
            if(age==1)com.huntersandgates.monster.intelligence.MonsterIntelligenceRuntime.observeAttack(this,player,
                    sourceAbility().isBlank()?"gaster_blaster":sourceAbility(),aim,beamRange,.7,Math.max(0,chargeTicks-1));
            tickBlaster(level, player);
        } else if (kind() == SWORD && !flying()) {
            double angle = age * .10 + slot * Math.PI * 2 / Math.max(1,formationCount);
            Vec3 eye = player.getEyePosition();
            Vec3 proposed = player.position().add(Math.cos(angle) * 1.15,
                    1.45 + Math.sin(age * .1) * .08, Math.sin(angle) * 1.15);
            if(formationMode.equals("portal_volley")){
                Vec3 direction=com.huntersandgates.platform.PowerTargets.aim(player).multiply(1,0,1).normalize();Vec3 side=new Vec3(-direction.z,0,direction.x);
                proposed=player.position().subtract(direction.scale(1)).add(side.scale((slot%3-1)*.9)).add(0,1.7+slot/3*.8,0);
            }
            Vec3 clipped = PowerCombat.blockedEnd(level, player, eye, proposed);
            if (clipped.distanceToSqr(proposed) > .0001) {
                clipped = clipped.add(eye.subtract(clipped).normalize().scale(.25));
            }
            // The ray checks a center point. Retract the whole visual/projectile
            // volume as well when its edge grazes a pane or another thin shape.
            Vec3 safeOrbit = null;
            for (int step = 0; step <= 8; step++) {
                Vec3 candidate = clipped.lerp(eye, step / 8.0);
                if (PowerCombat.isLoadedAndUnobstructed(level, player,
                        new AABB(candidate.subtract(.1, .1, .1), candidate.add(.1, .1, .1)))) {
                    safeOrbit = candidate;
                    break;
                }
            }
            if (safeOrbit == null) {
                discard();
                return;
            }
            setPos(safeOrbit);
            face(player instanceof ServerPlayer?player.getLookAngle():PowerCombat.aim(player));
            if (age >= chargeTicks + slot * intervalTicks) {
                // Preserve player live aim; NPC blades require a still-valid visible native target.
                aim = PowerCombat.aim(player);
                if(aim.lengthSqr()<.001){discard();return;}
                var aimedTarget=com.huntersandgates.platform.PowerTargets.aimed(player,32);
                Vec3 aimPoint=aimedTarget!=null?aimedTarget.getEyePosition():player.getEyePosition().add(aim.scale(24));
                aim=aimPoint.subtract(position()).normalize();
                setDeltaMovement(aim.scale(projectileSpeed));
                entityData.set(FLYING, true);
                com.huntersandgates.monster.intelligence.MonsterIntelligenceRuntime.observeAttack(this,player,
                        sourceAbility().isBlank()?"native_projectile":sourceAbility(),aim,Math.min(32,projectileSpeed*20),.4,20);
            }
        } else {
            if(age==1)com.huntersandgates.monster.intelligence.MonsterIntelligenceRuntime.observeAttack(this,player,
                    sourceAbility().isBlank()?"native_projectile":sourceAbility(),aim,Math.min(32,projectileSpeed*20),.4,20);
            tickProjectile(level, player);
        }
    }

    private void tickProjectile(ServerLevel level, LivingEntity player) {
        if(kind()==BONE&&familyId.equals("sans")&&lease!=null&&(com.huntersandgates.families.sans.SansCorridorController.hasActiveRoute(player,lease)||!projectileCorridors.isEmpty())){
            tickCorridorProjectile(level,player);return;
        }
        Vec3 start = position();
        Vec3 fullEnd = start.add(getDeltaMovement());
        Vec3 end = PowerCombat.blockedEnd(level, this, start, fullEnd);
        java.util.List<LivingEntity> hits = level.getEntitiesOfClass(LivingEntity.class, new AABB(start, end).inflate(.4),
                        target -> NativeHunterAccess.isValidTarget(player, target)
                                && !struck.contains(target.getUUID())
                                && target.getBoundingBox().inflate(.18).clip(start, end).isPresent()
                                && clearLineTo(level, start, target))
                .stream().sorted(Comparator.comparingDouble(target -> target.getBoundingBox().inflate(.18)
                        .clip(start, end).orElse(end).distanceToSqr(start))).limit(pierce).toList();
        for(LivingEntity hit:hits){
            struck.add(hit.getUUID());
            com.huntersandgates.monster.intelligence.NativeAttackOutcomes.withDamageSource(this,()->{
                if(specification==null)NativeHunterAccess.hurt(player,hit,damage);else com.huntersandgates.platform.PowerTargets.hit(player,hit,damage,specification,lease);
            });
            level.sendParticles(ParticleTypes.CRIT, hit.getX(), hit.getY() + .8, hit.getZ(), 6, .2, .3, .2, .03);
            if(--pierce<=0){discard();return;}
        }
        com.huntersandgates.monster.intelligence.NativeAttackOutcomes.projectileAdvanced(this,player,start,end,.18);
        setPos(end);
        projectilePathLeft=Math.max(0,projectilePathLeft-start.distanceTo(end));
        face(getDeltaMovement());
        if (end.distanceToSqr(fullEnd) > .0001) {
            terrainImpact(player,end,getDeltaMovement());
            discard(); return;
        }
        if (age % 2 == 0) level.sendParticles(kind()==SPELL?com.huntersandgates.platform.FamilyParticles.ambient(family()):kind() == SWORD ? ParticleTypes.ENCHANT : ParticleTypes.END_ROD,
                getX(), getY(), getZ(), kind()==SPELL?3:1, .04, .04, .04, .01);
    }

    private void tickCorridorProjectile(ServerLevel level,LivingEntity player){
        double speed=getDeltaMovement().length();if(speed<.000001||projectilePathLeft<.000001){discard();return;}
        var route=com.huntersandgates.families.sans.SansCorridorController.trace(player,lease,position(),getDeltaMovement().normalize(),projectilePathLeft,.4,projectileCorridors);
        var advance=com.huntersandgates.families.sans.SansCorridorProjectile.advance(route,getDeltaMovement().normalize(),speed,projectilePathLeft);
        for(var segment:advance.segments()){
            Vec3 start=segment.start(),end=segment.end();
            var hits=level.getEntitiesOfClass(LivingEntity.class,new AABB(start,end).inflate(.4),target->NativeHunterAccess.isValidTarget(player,target)
                    &&!struck.contains(target.getUUID())&&target.getBoundingBox().inflate(.18).clip(start,end).isPresent()&&clearLineTo(level,start,target))
                    .stream().sorted(Comparator.comparingDouble(target->target.getBoundingBox().inflate(.18).clip(start,end).orElse(end).distanceToSqr(start))).limit(pierce).toList();
            for(var hit:hits){
                struck.add(hit.getUUID());
                com.huntersandgates.monster.intelligence.NativeAttackOutcomes.withDamageSource(this,()->{
                    if(specification==null)NativeHunterAccess.hurt(player,hit,damage);else com.huntersandgates.platform.PowerTargets.hit(player,hit,damage,specification,lease);
                });
                level.sendParticles(ParticleTypes.CRIT,hit.getX(),hit.getY()+.8,hit.getZ(),6,.2,.3,.2,.03);
                if(--pierce<=0){discard();return;}
            }
        }
        for(var segment:advance.segments())com.huntersandgates.monster.intelligence.NativeAttackOutcomes.projectileAdvanced(this,player,segment.start(),segment.end(),.18);
        projectileCorridors.addAll(advance.crossed());projectilePathLeft=Math.max(0,projectilePathLeft-advance.consumed());
        setPos(advance.end());setDeltaMovement(advance.direction().scale(speed));face(advance.direction());
        if(advance.ended()){
            // Route exhaustion is not a collision. Only an actual clipped terminal face may breach.
            Vec3 probe=advance.end().add(advance.direction().scale(.05));
            if(projectilePathLeft>.0001&&PowerCombat.blockedEnd(level,this,advance.end(),probe).distanceToSqr(probe)>.000001)
                terrainImpact(player,advance.end(),advance.direction());
            discard();return;
        }
        if(age%2==0)level.sendParticles(ParticleTypes.END_ROD,getX(),getY(),getZ(),1,.04,.04,.04,.01);
    }

    private void tickBlaster(ServerLevel level, LivingEntity player) {
        Vec3 muzzle=muzzlePosition();
        if(placedBlaster!=null){
            LivingEntity selected=blasterTarget!=null&&level.getEntity(blasterTarget) instanceof LivingEntity living?living:null;
            if(blasterTarget!=null&&selected==null||!SansBlasterPlacement.valid(player,selected,placedBlaster,beamRange,beamRange,blasters.width(slot))){
                entityData.set(BEAM_LENGTH,0f);return;
            }
        }
        if(profiled&&age<chargeTicks-4&&blasterTarget!=null&&level.getEntity(blasterTarget) instanceof LivingEntity target
                &&SansBlasterProfiles.observed(player,target,beamRange)){
            Vec3 point=placedBlaster==null?target.getEyePosition():placementDirector.aimPoint(player,target,placedBlaster.mode(),chargeTicks-age);
            if(point!=null)aim=SansBlasterProfiles.turn(aim,point.subtract(muzzle),blasters.aimRadiansPerTick(slot,false));
            entityData.set(AIM_X,(float)aim.x);entityData.set(AIM_Y,(float)aim.y);entityData.set(AIM_Z,(float)aim.z);face(aim);
        }
        boolean firing=age>=chargeTicks&&age<chargeTicks+durationTicks;
        double width=profiled?blasters.width(slot):1;
        boolean remoteDue=com.huntersandgates.families.sans.SansRemoteCues.due(this);
        var routed=(firing||remoteDue)&&kind()==BLASTER&&familyId.equals("sans")&&com.huntersandgates.families.sans.SansCorridorController.hasActiveRoute(player,lease)
                ?com.huntersandgates.families.sans.SansCorridorController.trace(player,lease,muzzle,aim,beamRange,.7*width,java.util.Set.of()):null;
        var paths=routed==null?java.util.List.of(new com.huntersandgates.families.sans.SansCorridorGeometry.Segment(muzzle,
                firing?PowerCombat.blockedEnd(level,this,muzzle,muzzle.add(aim.scale(beamRange))):muzzle)):routed.segments();
        Vec3 end=firing?paths.getFirst().end():muzzle;
        entityData.set(BEAM_LENGTH,(float)muzzle.distanceTo(end));
        syncCorridorRays(firing?paths.stream().skip(1).toList():java.util.List.of());
        if(remoteDue&&(profiled||routed!=null)){
            var cue=com.huntersandgates.families.sans.SansRemoteCues.blaster(this,muzzle,aim,beamLength(),beamRange,age,chargeTicks,blasterProfile().ordinal(),width);
            if(routed!=null)cue=new com.huntersandgates.families.sans.SansRemoteCues.Node(0,muzzle,aim,beamLength(),(float)paths.getFirst().length(),
                    age,chargeTicks,blasterProfile().ordinal(),(float)width,BLASTER,paths.stream().skip(1).map(ray->new com.huntersandgates.families.sans.SansRemoteCues.Ray(ray.start(),ray.end())).toList());
            com.huntersandgates.families.sans.SansRemoteCues.publish(this,ownerId,sourceAbility(),visualAppearance(),java.util.List.of(cue));
        }
        if(age==1)level.playSound(null,net.minecraft.core.BlockPos.containing(muzzle),kind()==BLASTER?PowerSounds.CHARGE.get():SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.PLAYERS,.55f,1f);
        if (age < chargeTicks) {
            level.sendParticles(kind()==BLASTER?ParticleTypes.SOUL_FIRE_FLAME:com.huntersandgates.platform.FamilyParticles.ambient(family()), muzzle.x,muzzle.y,muzzle.z, 2, .18, .18, .18, .01);
        }
        if (firing) {
            for(var path:paths)PowerCombat.particles(level,kind()==BLASTER?ParticleTypes.END_ROD:com.huntersandgates.platform.FamilyParticles.tint(family()),path.start(),path.end(),30);
            if (age == chargeTicks) {
                level.playSound(null, net.minecraft.core.BlockPos.containing(muzzle), kind()==BLASTER?PowerSounds.FIRE.get():SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, .6f, 1f);
                var victims=new java.util.LinkedHashMap<UUID,LivingEntity>();
                for(var path:paths)level.getEntitiesOfClass(LivingEntity.class, new AABB(path.start(),path.end()).inflate(.7*width),
                                target -> NativeHunterAccess.isValidTarget(player, target)
                                        && (!profiled||SansBlasterProfiles.observed(player,target,beamRange))
                                        && (!(profiled||routed!=null)||com.huntersandgates.families.sans.SansRemoteCues.canAffect(this,target,0))
                                        && target.getBoundingBox().inflate(.45*width).clip(path.start(),path.end()).isPresent()
                                        && clearLineTo(level,path.start(),target))
                        .stream().sorted(Comparator.comparingDouble(target->target.position().distanceToSqr(path.start()))).limit(5)
                        .forEach(target->{if(victims.size()<5)victims.putIfAbsent(target.getUUID(),target);});
                victims.values().forEach(target -> com.huntersandgates.monster.intelligence.NativeAttackOutcomes.withDamageSource(this,()->{if(specification==null)NativeHunterAccess.hurt(player,target,damage);
                            else if(profiled)SansBlasterProfiles.aroundHit(player,target,lease,slot,()->com.huntersandgates.platform.PowerTargets.hit(player,target,damage,specification,lease));
                            else com.huntersandgates.platform.PowerTargets.hit(player,target,damage,specification,lease);}));
                for(var path:paths)com.huntersandgates.monster.intelligence.NativeAttackOutcomes.beamResolved(this,player,path.start(),path.end(),.45*width);
                // Queue the admitted shot after entity combat; keep routed legs separate.
                if(terrainActive(player))for(int i=0;i<paths.size();i++){
                    var path=paths.get(i);
                    DestructionService.beam(player,terrainId("beam:"+slot+":"+i),path.start(),path.end(),
                            DestructionProfile.BEAM,Math.max(.35,.45*width),damage);
                }
            }
        }
        if (age >= chargeTicks+durationTicks) discard();
    }

    private boolean terrainActive(LivingEntity player){
        return !isRemoved()&&player.isAlive()&&(lease==null||lease.valid(player))
                &&PowerCombat.isCurrentSession(player,castSession)&&PowerCombat.canUseAbility(player,abilityId);
    }
    private UUID terrainId(String phase){
        return UUID.nameUUIDFromBytes((getUUID()+":"+phase).getBytes(StandardCharsets.UTF_8));
    }
    private void terrainImpact(LivingEntity player,Vec3 contact,Vec3 direction){
        if(!terrainActive(player))return;
        boolean fire=familyId.equals("fire");
        DestructionService.impact(player,terrainId("projectile"),contact.add(direction.normalize().scale(.02)),
                fire?DestructionProfile.FIRE:DestructionProfile.FRAIL_BREACH,fire?.9:.6,damage);
    }

    private void face(Vec3 direction) {
        setYRot((float) (Mth.atan2(direction.x, direction.z) * 180 / Math.PI));
        setXRot((float) (-Mth.atan2(direction.y, Math.sqrt(direction.x * direction.x + direction.z * direction.z)) * 180 / Math.PI));
    }

    private boolean clearLineTo(ServerLevel level, Vec3 start, LivingEntity target) {
        // Inflated hit boxes must not let a target immediately behind a thin wall be hit.
        Vec3 point = target.getEyePosition();
        return PowerCombat.blockedEnd(level, this, start, point).distanceToSqr(point) < .0001;
    }
    @Override public void remove(RemovalReason reason){
        com.huntersandgates.families.sans.SansFormationAdmission.release(this);super.remove(reason);
    }

    @Override protected void readAdditionalSaveData(CompoundTag tag) {
        // noSave() means no active casts are restored. Reject externally constructed saved entities too.
        ownerId = null;
    }
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
    @Override public boolean isPickable() { return false; }
}
