package com.huntersandgates.monster;

import com.huntersandgates.destruction.DestructionProfile;
import com.huntersandgates.destruction.DestructionService;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.UUID;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Path;
import net.solocraft.entity.HunterEntity;

/** One real conserved guard. Server-owned AI and synchronized species data share the same native combat entity. */
public final class MonsterGuardEntity extends Monster {
    private static final EntityDataAccessor<Integer> SPECIES = SynchedEntityData.defineId(MonsterGuardEntity.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ROLE = SynchedEntityData.defineId(MonsterGuardEntity.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> RETREAT = SynchedEntityData.defineId(MonsterGuardEntity.class,EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Optional<UUID>> INDIVIDUAL = SynchedEntityData.defineId(MonsterGuardEntity.class,EntityDataSerializers.OPTIONAL_UUID);
    private MonsterPresences.Lease lease;
    private BlockPos homeAnchor;
    private EliteTactics.Posture elitePosture=EliteTactics.Posture.DEFEND;
    private boolean personalRecovery;
    private boolean terrainSafe = true;
    private long lastAbility = Long.MIN_VALUE / 2;
    public MonsterGuardEntity(EntityType<? extends Monster> type, Level level) { super(type, level); }
    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.ARMOR,0).add(Attributes.FOLLOW_RANGE,24);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder); builder.define(SPECIES,0); builder.define(ROLE,1); builder.define(RETREAT,false); builder.define(INDIVIDUAL,Optional.empty());
    }
    public static MonsterGuardEntity create(ServerLevel level, MonsterPresences.Lease lease) { return create(level,lease,1); }
    public static MonsterGuardEntity create(ServerLevel level, MonsterPresences.Lease lease, float healthFraction) {
        if (!Float.isFinite(healthFraction) || healthFraction <= 0 || healthFraction > 1) throw new IllegalArgumentException("Invalid saved guard health");
        var guard = new MonsterGuardEntity(MonsterEntities.GUARD.get(),level);
        guard.lease = java.util.Objects.requireNonNull(lease); guard.setUUID(lease.id());
        guard.individualId(lease.id());
        guard.entityData.set(SPECIES,lease.species().ordinal()); guard.entityData.set(ROLE,lease.role().ordinal());
        var profile = MonsterPresences.profile(lease.species(),lease.role());
        guard.getAttribute(Attributes.MAX_HEALTH).setBaseValue(profile.health());
        guard.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(profile.damage());
        guard.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(profile.speed());
        guard.getAttribute(Attributes.ARMOR).setBaseValue(profile.armor());
        guard.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(24);
        guard.setHealth(guard.getMaxHealth()*healthFraction); guard.setPersistenceRequired(); guard.refreshDimensions();
        guard.setCustomName(Component.literal(label(lease.species().name())+" "+label(lease.role().name())));
        return guard;
    }
    private static String label(String value) { return value.substring(0,1)+value.substring(1).toLowerCase(java.util.Locale.ROOT); }
    public MonsterPresences.Lease lease() { return lease; }
    public UUID individualId() { return entityData.get(INDIVIDUAL).orElse(getUUID()); }
    public void individualId(UUID id) { entityData.set(INDIVIDUAL,Optional.of(id)); }
    /** Scale from attributes of real transferred monsters, never from an invented gate-rank curve. */
    public void nativeProfile(MonsterDisasters.CombatProfile original,float healthFraction) {
        var roleProfile=MonsterPresences.profile(species(),role());
        double baseHealth=MonsterPresences.profile(species(),MonsterPresences.Role.STRIKER).health();
        double baseDamage=MonsterPresences.profile(species(),MonsterPresences.Role.DEFENDER).damage();
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(original.health()*roleProfile.health()/baseHealth);
        // Some native monsters (for example SLR's club goblin) keep this attribute at zero
        // and deal procedure-owned damage instead. Zero is not evidence that they are harmless.
        double attack=original.damage()>0 ? original.damage()*roleProfile.damage()/baseDamage : roleProfile.damage();
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(attack);
        getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(Math.min(2,original.speed()*roleProfile.speed()/.25));
        getAttribute(Attributes.ARMOR).setBaseValue(original.armor()+roleProfile.armor());
        setHealth(getMaxHealth()*healthFraction);
    }
    /** NeoForge may cancel LivingDeathEvent; health zero alone is not a committed death. */
    public boolean confirmedDead() { return dead || getRemovalReason()==Entity.RemovalReason.KILLED; }
    public MonsterSocietyState.Species species() { return MonsterSocietyState.Species.values()[Math.floorMod(entityData.get(SPECIES),MonsterSocietyState.Species.values().length)]; }
    public MonsterPresences.Role role() { return MonsterPresences.Role.values()[Math.floorMod(entityData.get(ROLE),MonsterPresences.Role.values().length)]; }
    public void setHome(BlockPos pos) {
        homeAnchor=pos.immutable();
        restrictTo(homeAnchor,role()==MonsterPresences.Role.EXCEPTIONAL?elitePosture.radius:
            role()==MonsterPresences.Role.SCOUT?28:20);
    }
    public EliteTactics.Posture elitePosture(){return elitePosture;}
    void personalRecovery(boolean active){personalRecovery=active;}
    void elitePosture(EliteTactics.Posture next){
        if(role()!=MonsterPresences.Role.EXCEPTIONAL||next==null||elitePosture==next)return;
        elitePosture=next;
        if(homeAnchor!=null)restrictTo(homeAnchor,next.radius);
        if(getTarget()!=null&&!withinHome(getTarget()))setTarget(null);
    }
    @Override protected EntityDimensions getDefaultDimensions(Pose pose) {
        if (entityData == null) return super.getDefaultDimensions(pose);
        EntityDimensions dimensions=switch (species()) {
            case INSECTOID -> EntityDimensions.scalable(1.1F,.85F);
            case GOBLIN -> EntityDimensions.scalable(.6F,1.2F);
            case ORC -> EntityDimensions.scalable(.85F,2.05F);
            case UNDEAD -> EntityDimensions.scalable(.6F,1.9F);
            case DRAGON -> EntityDimensions.scalable(1.6F,1.4F);
            case FUNGAL -> EntityDimensions.scalable(1.1F,1.65F);
            case DEMON -> EntityDimensions.scalable(.8F,2.1F);
            case BEAST -> EntityDimensions.scalable(.95F,1.0F);
        };
        return role()==MonsterPresences.Role.EXCEPTIONAL ? dimensions.scale(1.2F) : dimensions;
    }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key); if (SPECIES.equals(key) || ROLE.equals(key)) refreshDimensions();
    }
    public boolean retreating() {
        if (level().isClientSide) return entityData.get(RETREAT);
        if(role()==MonsterPresences.Role.EXCEPTIONAL&&personalRecovery)return true;
        double threshold = switch (role()) { case SCOUT -> .45; case DEFENDER -> .20; case STRIKER -> .30; case EXCEPTIONAL -> elitePosture.retreatBelow; };
        return getHealth() < getMaxHealth()*threshold;
    }
    @Override public boolean isNoAi() { return super.isNoAi() || !level().isClientSide && !terrainSafe; }
    @Override protected PathNavigation createNavigation(Level level) {
        return new GroundPathNavigation(this,level) {
            @Override protected Path createPath(Set<BlockPos> targets,int radius,boolean above,int reach,float range) {
                int bound = Math.min(64,(int)Math.ceil(range+radius)+2);
                if (!MonsterTerrain.loadedArea(level,mob.blockPosition(),bound)) return null;
                return super.createPath(targets,radius,above,reach,range);
            }
        };
    }
    @Override protected void registerGoals() {
        goalSelector.addGoal(0,new FloatGoal(this));
        goalSelector.addGoal(1,new AvoidEntityGoal<Player>(this,Player.class,10,1.1,1.3) {
            @Override public boolean canUse() { return retreating() && super.canUse(); }
            @Override public boolean canContinueToUse() { return retreating() && super.canContinueToUse(); }
        });
        goalSelector.addGoal(1,new AvoidEntityGoal<HunterEntity>(this,HunterEntity.class,10,1.1,1.3) {
            @Override public boolean canUse() { return retreating() && super.canUse(); }
            @Override public boolean canContinueToUse() { return retreating() && super.canContinueToUse(); }
        });
        goalSelector.addGoal(2,new MoveTowardsRestrictionGoal(this,1.1));
        goalSelector.addGoal(3,new LeapAtTargetGoal(this,.35F) {
            @Override public boolean canUse() { return !retreating() && (species()==MonsterSocietyState.Species.INSECTOID || species()==MonsterSocietyState.Species.BEAST) && super.canUse(); }
        });
        goalSelector.addGoal(4,new MeleeAttackGoal(this,1.0,false) {
            @Override public boolean canUse() { return !retreating() && withinHome(getTarget()) && super.canUse(); }
            @Override public boolean canContinueToUse() { return !retreating() && withinHome(getTarget()) && super.canContinueToUse(); }
        });
        goalSelector.addGoal(5,new WaterAvoidingRandomStrollGoal(this,.8));
        goalSelector.addGoal(6,new LookAtPlayerGoal(this,Player.class,8));
        goalSelector.addGoal(7,new RandomLookAroundGoal(this));
        targetSelector.addGoal(1,new Goal(){
            private LivingEntity chosen;
            {setFlags(java.util.EnumSet.of(Goal.Flag.TARGET));}
            @Override public boolean canUse(){chosen=retreating()?null:EliteObjectiveRuntime.target(MonsterGuardEntity.this);return chosen!=null;}
            @Override public boolean canContinueToUse(){return !retreating()&&chosen!=null&&chosen==EliteObjectiveRuntime.target(MonsterGuardEntity.this);}
            @Override public void start(){setTarget(chosen);}
            @Override public void tick(){if(getTarget()!=chosen)setTarget(chosen);}
            @Override public void stop(){if(getTarget()==chosen)setTarget(null);chosen=null;}
        });
        targetSelector.addGoal(2,new NearestAttackableTargetGoal<Player>(this,Player.class,true) {
            @Override public boolean canUse() { return !retreating() && super.canUse() && withinHome(target); }
            @Override public boolean canContinueToUse() { return !retreating() && withinHome(getTarget()) && super.canContinueToUse(); }
        });
        targetSelector.addGoal(3,new NearestAttackableTargetGoal<HunterEntity>(this,HunterEntity.class,true) {
            @Override public boolean canUse() { return !retreating() && super.canUse() && withinHome(target); }
            @Override public boolean canContinueToUse() { return !retreating() && withinHome(getTarget()) && super.canContinueToUse(); }
        });
        targetSelector.addGoal(4,new NearestAttackableTargetGoal<MonsterGuardEntity>(this,MonsterGuardEntity.class,10,true,false,
                candidate->candidate instanceof MonsterGuardEntity other&&MonsterGuardRuntime.hostile(this,other)) {
            @Override public boolean canUse() { return !retreating()&&super.canUse()&&withinHome(target); }
            @Override public boolean canContinueToUse() { return !retreating()&&getTarget() instanceof MonsterGuardEntity other
                    &&MonsterGuardRuntime.hostile(MonsterGuardEntity.this,other)&&withinHome(other)&&super.canContinueToUse(); }
        });
    }
    private boolean withinHome(LivingEntity target) { return target != null && (!hasRestriction() || isWithinRestriction(target.blockPosition())); }
    @Override public boolean doHurtTarget(Entity target) {
        if (retreating()) return false;
        double before=target instanceof LivingEntity living?living.getHealth()+living.getAbsorptionAmount():0;
        boolean hit = super.doHurtTarget(target);
        if (hit && target instanceof LivingEntity living) {
            EliteObjectiveRuntime.hit(this,living,before);
            if (species()==MonsterSocietyState.Species.FUNGAL) living.addEffect(new MobEffectInstance(MobEffects.POISON,60,0),this);
            if (species()==MonsterSocietyState.Species.UNDEAD) living.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,50,0),this);
            if (role()==MonsterPresences.Role.EXCEPTIONAL) living.knockback(.5F,getX()-living.getX(),getZ()-living.getZ());
            boolean heavy=switch(species()){case ORC,BEAST,DRAGON,DEMON->true;default->false;};
            DestructionService.impact(this,terrainId("melee:"+tickCount),living.position(),
                    heavy?DestructionProfile.HEAVY_IMPACT:DestructionProfile.FRAIL_BREACH,heavy?1.2:.6,
                    getAttributeValue(Attributes.ATTACK_DAMAGE));
        }
        return hit;
    }
    @Override public boolean killedEntity(ServerLevel level,LivingEntity victim){
        boolean accepted=super.killedEntity(level,victim);
        EliteObjectiveRuntime.killed(this,level,victim);
        return accepted;
    }
    @Override public void tick() {
        if (!level().isClientSide && lease == null) { discard(); return; }
        if (!level().isClientSide) {
            terrainSafe = MonsterTerrain.loadedArea(level(),blockPosition(),40);
            if (!terrainSafe) { getNavigation().stop(); setDeltaMovement(0,getDeltaMovement().y,0); }
            entityData.set(RETREAT,retreating());
            if (retreating() || getTarget()!=null && !withinHome(getTarget())) setTarget(null);
        }
        super.tick();
        if (!(level() instanceof ServerLevel level) || isNoAi() || !isAlive()) return;
        LivingEntity target = getTarget();
        boolean recovering=role()==MonsterPresences.Role.EXCEPTIONAL&&elitePosture==EliteTactics.Posture.RECOVER;
        if (target!=null && !retreating() && !recovering && tickCount%20==0) MonsterGuardRuntime.rally(this,target);
        if (target!=null && !retreating() && !recovering && (species()==MonsterSocietyState.Species.DRAGON || species()==MonsterSocietyState.Species.DEMON)
                && withinHome(target) && distanceToSqr(target)<=64
                && level.getGameTime()-lastAbility>=(role()==MonsterPresences.Role.EXCEPTIONAL?elitePosture.abilityCooldown:80)
                && com.huntersandgates.power.PowerCombat.hasLoadedLineOfSight(this,target)) {
            lastAbility=level.getGameTime();
            if (target.hurt(level.damageSources().mobAttack(this),(float)getAttributeValue(Attributes.ATTACK_DAMAGE)*.6F)){
                level.sendParticles(species()==MonsterSocietyState.Species.DRAGON ? ParticleTypes.FLAME : ParticleTypes.SOUL_FIRE_FLAME,
                        target.getX(),target.getY()+.6,target.getZ(),6,.25,.3,.25,.01);
                DestructionService.impact(this,terrainId("ranged:"+lastAbility),target.position(),
                        DestructionProfile.FIRE,1.2,getAttributeValue(Attributes.ATTACK_DAMAGE)*.6);
            }
        }
        if(role()==MonsterPresences.Role.EXCEPTIONAL&&tickCount%20==0)
            level.sendParticles(ParticleTypes.ENCHANT,getX(),getY()+getBbHeight()*.6,getZ(),3,.35,.5,.35,.05);
    }
    private UUID terrainId(String phase){
        return UUID.nameUUIDFromBytes((getUUID()+":"+phase).getBytes(StandardCharsets.UTF_8));
    }
    @Override protected boolean shouldDropLoot() { return false; }
    @Override public boolean shouldDropExperience() { return false; }
}
