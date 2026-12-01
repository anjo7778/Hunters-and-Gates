package com.huntersandgates.entity;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.appearance.SansAppearance;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

/** Short-lived networked geometry. No world edits, items, player skeleton changes or saves. */
public final class PowerEffectEntity extends Entity {
    public static final int ARC=0,WAVE=1,AURA=2,DOME=3;
    public static final int SIGIL=4,BURST=5,VORTEX=6,SLASH=7,FORM=8,PORTAL=9,TETHER=10,SHRINE=11;
    private static final EntityDataAccessor<String> FAMILY=SynchedEntityData.defineId(PowerEffectEntity.class,EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> ACTOR=SynchedEntityData.defineId(PowerEffectEntity.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> FOLLOW=SynchedEntityData.defineId(PowerEffectEntity.class,EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<String> MODE=SynchedEntityData.defineId(PowerEffectEntity.class,EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> SOURCE=SynchedEntityData.defineId(PowerEffectEntity.class,EntityDataSerializers.STRING);
    public static final int SHORTCUT=12,SOUL_STATE=13;
    private static final EntityDataAccessor<Integer> TARGET=SynchedEntityData.defineId(PowerEffectEntity.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> COLOR=SynchedEntityData.defineId(PowerEffectEntity.class,EntityDataSerializers.INT), AURA_COLOR=SynchedEntityData.defineId(PowerEffectEntity.class,EntityDataSerializers.INT), SOUL_COLOR=SynchedEntityData.defineId(PowerEffectEntity.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<java.util.Optional<UUID>> VISUAL_OWNER=SynchedEntityData.defineId(PowerEffectEntity.class,EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<Integer> EYE_COLOR=SynchedEntityData.defineId(PowerEffectEntity.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> STYLE=SynchedEntityData.defineId(PowerEffectEntity.class,EntityDataSerializers.INT),AGE=SynchedEntityData.defineId(PowerEffectEntity.class,EntityDataSerializers.INT),LIFE=SynchedEntityData.defineId(PowerEffectEntity.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> X=SynchedEntityData.defineId(PowerEffectEntity.class,EntityDataSerializers.FLOAT),Y=SynchedEntityData.defineId(PowerEffectEntity.class,EntityDataSerializers.FLOAT),Z=SynchedEntityData.defineId(PowerEffectEntity.class,EntityDataSerializers.FLOAT),RADIUS=SynchedEntityData.defineId(PowerEffectEntity.class,EntityDataSerializers.FLOAT);
    private UUID owner,session;
    private String abilityId;
    public PowerEffectEntity(EntityType<? extends PowerEffectEntity> type,Level level){super(type,level);noPhysics=true;}
    public static PowerEffectEntity spawn(LivingEntity actor,int style,Vec3 from,Vec3 to,float radius,int life){
        return spawn(actor,com.huntersandgates.platform.PowerEngine.currentAbility(actor),style,from,to,radius,life);
    }
    public static PowerEffectEntity spawn(LivingEntity actor,String abilityId,int style,Vec3 from,Vec3 to,float radius,int life){
        if(actor==null||!PowerCombat.canUseAbility(actor,abilityId))return null;
        if(!(actor.level() instanceof ServerLevel level)||!level.getServer().isSameThread()
                ||level.getEntitiesOfClass(PowerEffectEntity.class,actor.getBoundingBox().inflate(128)).size()>=128)return null;
        PowerEffectEntity e=new PowerEffectEntity(PowerEntities.EFFECT.get(),level);
        e.owner=actor.getUUID();e.abilityId=abilityId;e.session=PowerCombat.castSession(actor);e.setPos(from);
        var source=PowerCombat.operationAbility(abilityId);
        e.entityData.set(FAMILY,source!=null?source.family():actor instanceof net.minecraft.server.level.ServerPlayer p?com.huntersandgates.power.PowerProfiles.family(p).map(f->f.id()).orElse("sans"):actor instanceof net.solocraft.entity.HunterEntity h?com.huntersandgates.platform.NpcPowerProfiles.family(h).map(f->f.id()).orElse("sans"):"sans");
        e.entityData.set(ACTOR,actor.getId());e.entityData.set(SOURCE,abilityId==null?"":abilityId);
        e.entityData.set(STYLE,style);e.entityData.set(LIFE,Math.max(1,Math.min(style>=DOME?1200:40,life)));e.entityData.set(RADIUS,Math.min(64,Math.max(.01f,radius)));
        Vec3 d=to.subtract(from);e.entityData.set(X,(float)d.x);e.entityData.set(Y,(float)d.y);e.entityData.set(Z,(float)d.z);
        if(!level.addFreshEntity(e)){e.discard();return null;}PowerCombat.trackEffect(actor,e);return e;
    }
    public PowerEffectEntity follow(){entityData.set(FOLLOW,true);return this;}
    public PowerEffectEntity mode(String mode){entityData.set(MODE,mode);return this;}
    public String mode(){return entityData.get(MODE);}
    public String sourceAbility(){return entityData.get(SOURCE);}
    public String family(){return entityData.get(FAMILY);}
    public Entity actor(){return level().getEntity(entityData.get(ACTOR));}
    @Override protected void defineSynchedData(SynchedEntityData.Builder b){b.define(STYLE,0);b.define(AGE,0);b.define(LIFE,8);b.define(X,0f);b.define(Y,0f);b.define(Z,0f);b.define(RADIUS,.1f);b.define(FAMILY,"sans");b.define(ACTOR,0);b.define(TARGET,-1);b.define(FOLLOW,false);b.define(MODE,"");b.define(SOURCE,"");b.define(COLOR,0xFFFFFFFF);b.define(AURA_COLOR,0xFF253A59);b.define(SOUL_COLOR,0);b.define(VISUAL_OWNER,java.util.Optional.empty());b.define(EYE_COLOR,0);}
    /** Persistent mechanical marker, deliberately separate from cosmetic Shortcut soul echoes. */
    public static PowerEffectEntity soulState(LivingEntity actor,LivingEntity target,String source,String mode,int ticks){
        if(!com.huntersandgates.integration.NativeHunterAccess.isValidTarget(actor,target))return null;
        var position=target.position().add(0,target.getBbHeight()+.55,0);
        var effect=spawn(actor,source,SOUL_STATE,position,position,.42f,ticks);
        if(effect==null)return null;
        effect.entityData.set(TARGET,target.getId());effect.entityData.set(MODE,mode);return effect;
    }

    /** Cosmetic endpoints after a successful, server-validated teleport. */
    public static boolean spawnShortcut(LivingEntity actor,Vec3 from,Vec3 to,SansAppearance palette){
        return spawnShortcut(actor,com.huntersandgates.platform.PowerEngine.currentAbility(actor),from,to,palette);
    }
    public static boolean spawnShortcut(LivingEntity actor,String source,Vec3 from,Vec3 to,SansAppearance palette){
        if(palette==null||!finite(from)||!finite(to)||from.distanceToSqr(to)<1e-6||from.distanceToSqr(to)>64*64)return false;
        PowerEffectEntity effect=spawn(actor,source,SHORTCUT,from,to,.72f,16);
        if(effect==null)return false;
        effect.entityData.set(COLOR,palette.glowArgb(SansAppearance.Channel.SHORTCUT));
        effect.entityData.set(AURA_COLOR,palette.opaqueArgb(SansAppearance.Channel.AURA));
        effect.entityData.set(SOUL_COLOR,palette.glowArgb(SansAppearance.Channel.SOUL));
        effect.entityData.set(EYE_COLOR,palette.glowArgb(SansAppearance.Channel.EYE));
        if(actor instanceof net.minecraft.server.level.ServerPlayer)effect.entityData.set(VISUAL_OWNER,java.util.Optional.of(actor.getUUID()));
        return true;
    }
    private static boolean finite(Vec3 point){return point!=null&&Double.isFinite(point.x)&&Double.isFinite(point.y)&&Double.isFinite(point.z);}
    public int style(){return entityData.get(STYLE);}public int age(){return entityData.get(AGE);}public int lifetime(){return entityData.get(LIFE);}
    public int colorArgb(){return entityData.get(COLOR);}public int auraArgb(){return entityData.get(AURA_COLOR);}
    /** Immutable optional soul-echo color; not a mechanical soul-state marker. */
    public int soulArgb(){return entityData.get(SOUL_COLOR);}
    public int eyeArgb(){return entityData.get(EYE_COLOR);}
    public java.util.Optional<UUID> visualOwner(){return entityData.get(VISUAL_OWNER);}
    public boolean ownedBy(LivingEntity actor){return actor.getUUID().equals(owner);}
    public float radius(){return entityData.get(RADIUS);}public Vec3 end(){return new Vec3(entityData.get(X),entityData.get(Y),entityData.get(Z));}
    public String abilityId(){return abilityId;}
    @Override public void tick(){super.tick();if(level() instanceof ServerLevel l){int age=age()+1;entityData.set(AGE,age);Entity o=owner==null?null:l.getEntity(owner);if(age>=lifetime()||!(o instanceof LivingEntity living)||!living.isAlive()||!PowerCombat.canUseAbility(living,abilityId)||!PowerCombat.isCurrentSession(living,session))discard();else if(entityData.get(TARGET)>=0){
        var target=l.getEntity(entityData.get(TARGET));if(target instanceof LivingEntity victim&&com.huntersandgates.integration.NativeHunterAccess.isValidTarget(living,victim))setPos(victim.position().add(0,victim.getBbHeight()+.55,0));else discard();
    }else if(entityData.get(FOLLOW))setPos(living.position());}}
    @Override protected void readAdditionalSaveData(CompoundTag tag){owner=null;}
    @Override protected void addAdditionalSaveData(CompoundTag tag){}
    @Override public boolean isPickable(){return false;}
    @Override public boolean shouldRenderAtSqrDistance(double distance){
        double range=Math.min(128,Math.max(32,radius()*4+end().length()));return distance<range*range;
    }
    @Override public AABB getBoundingBoxForCulling(){return super.getBoundingBoxForCulling().expandTowards(end()).inflate(radius()+1);}
}
